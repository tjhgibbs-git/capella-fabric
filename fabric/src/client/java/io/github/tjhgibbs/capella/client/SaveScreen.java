package io.github.tjhgibbs.capella.client;

import com.mojang.blaze3d.Blaze3D;
import io.github.tjhgibbs.capella.core.GeneratedBuilding;
import io.github.tjhgibbs.capella.core.export.ExportMeta;
import io.github.tjhgibbs.capella.core.export.Exporter;
import io.github.tjhgibbs.capella.core.export.SchematicFormat;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import io.github.tjhgibbs.capella.mod.ExportPaths;
import io.github.tjhgibbs.capella.mod.Generation;
import io.github.tjhgibbs.capella.mod.McBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Save one building, several copies with fresh seeds, or the variations picked in the grid, to every
 * checked format at once. Saving runs in the background with a progress bar and can be stopped.
 */
final class SaveScreen extends Screen {
    /** One building to write. {@code building} is reused when it is already grown. */
    record Item(BuildingParams params, GeneratedBuilding building) {
    }

    private enum State { EDIT, SAVING, DONE }

    private static final int PANEL_W = 260;
    /** Native blueprint first, followed by schematic and structure formats. */
    private static final List<SchematicFormat> ORDER = List.of(SchematicFormat.byId("axiom"), SchematicFormat.byId("sponge"),
            SchematicFormat.byId("14eredit"), SchematicFormat.byId("structure"));
    private static final int ROW = 22;
    private static final int CHECK_ROW = 19;
    /** Height of the edit-state panel, title to buttons. */
    private static final int PANEL_H = 224;
    private static final int LABEL = 0xFFFFD866, SOFT = 0xFFA0A0A0, BAD = 0xFFFF6B5E;

    private final Screen parent;
    private final List<Item> sources;
    private final String defaultName;
    private final Consumer<Component> onSaved;

    private State state = State.EDIT;
    private EditBox nameBox;
    private String name;
    private final List<Checkbox> formatBoxes = new ArrayList<>();
    private EditBox folderBox;
    /** The folder as typed; only saved to {@link ExportPaths} when the player saves. */
    private String folder = ExportPaths.folderSetting();
    private Copies copiesSlider;
    private Button saveButton, cancelButton, openButton;
    /** Label rows, set by init(). */
    private int saveToY, folderY, hintY;
    private final Runnable closeAll;

    private final AtomicInteger done = new AtomicInteger();
    private final AtomicBoolean stop = new AtomicBoolean();
    private volatile int total;
    private volatile Component result = Component.empty();
    private final Map<Path, Integer> written = new LinkedHashMap<>();

    SaveScreen(Screen parent, List<Item> sources, String defaultName, Consumer<Component> onSaved, Runnable closeAll) {
        super(Component.translatable(sources.size() > 1 ? "capella.save.title_many" : "capella.save.title", sources.size()));
        this.parent = parent;
        this.sources = sources;
        this.defaultName = defaultName;
        this.name = defaultName;
        this.onSaved = onSaved;
        this.closeAll = closeAll;
    }

    private int left() {
        return (width - panelW()) / 2;
    }

    private int panelW() {
        return Math.min(PANEL_W, width - 20);
    }

    private int top() {
        return Math.max(4, (height - PANEL_H) / 2);
    }

    @Override
    protected void init() {
        formatBoxes.clear();
        int x = left(), w = panelW(), y = top() + 26;
        nameBox = new EditBox(font, x, y, w, 18, Component.translatable("capella.label.name"));
        nameBox.setMaxLength(64);
        nameBox.setValue(name);
        nameBox.setHint(Component.literal(defaultName));
        nameBox.setResponder(s -> name = s);
        addRenderableWidget(nameBox);
        y += ROW + 2;
        saveToY = y;
        y += 10;
        for (SchematicFormat f : ORDER) {
            Checkbox box = Checkbox.builder(Component.translatable("capella.format." + f.id()), font)
                    .pos(x, y)
                    .selected(ClientPrefs.formats.contains(f.id()))
                    .onValueChange((cb, on) -> {
                        if (on) {
                            ClientPrefs.formats.add(f.id());
                        } else {
                            ClientPrefs.formats.remove(f.id());
                        }
                        updateState();
                    })
                    .build();
            formatBoxes.add(addRenderableWidget(box));
            y += CHECK_ROW;
        }

        // Folder: [ typed path, or empty for each format's own folder ][Open]
        y += 3;
        folderY = y;
        int labelW = font.width(Component.translatable("capella.save.folder_label")) + 6;
        int openW = Math.max(40, font.width(Component.translatable("capella.button.open_folder")) + 12);
        folderBox = new EditBox(font, x + labelW, y, w - labelW - openW - 2, 18, Component.translatable("capella.save.folder_label"));
        folderBox.setMaxLength(512);
        folderBox.setValue(folder);
        folderBox.setHint(Component.translatable("capella.save.folder_hint"));
        folderBox.setResponder(s -> {
            folder = s;
            updateState();
        });
        addRenderableWidget(folderBox);
        openButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.open_folder"), b -> openFolder())
                .bounds(x + w - openW, y, openW, 18).build());
        y += ROW + 4;

        if (sources.size() == 1) {
            copiesSlider = addRenderableWidget(new Copies(x, y, w, 20));
        }
        hintY = y + ROW + 2;
        y += ROW + 16;
        int bw = (w - 4) / 2;
        cancelButton = addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (state == State.DONE) {
                stop.set(true);
                closeAll.run();
            } else {
                onClose();
            }
        }).bounds(x, y, bw, 20).build());
        saveButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.save"), b -> start()).bounds(x + w - bw, y, bw, 20).build());
        updateState();
        setInitialFocus(saveButton);
    }

    private int count() {
        return sources.size() == 1 ? ClientPrefs.copies : sources.size();
    }

    private void updateState() {
        boolean edit = state == State.EDIT;
        nameBox.setVisible(edit);
        formatBoxes.forEach(b -> b.setVisible(edit));
        folderBox.setVisible(edit);
        boolean folderOk = folderValid();
        folderBox.setTextColor(folderOk ? EditBox.DEFAULT_TEXT_COLOR : BAD);
        folderBox.setTooltip(Tooltip.create(folderOk
                ? Component.translatable("capella.tooltip.folder", folder.isBlank()
                        ? Component.translatable("capella.save.folder_hint") : Component.literal(display(customDir())))
                : Component.translatable("capella.tooltip.folder_invalid")));
        for (int i = 0; i < ORDER.size(); i++) {
            Path dir = folderOk ? dirFor(ORDER.get(i)) : ExportPaths.defaultDirFor(ORDER.get(i));
            formatBoxes.get(i).setTooltip(Tooltip.create(Component.translatable("capella.save.folder", display(dir))));
        }
        // Edit: opens where the first checked format goes. Done: opens where the files went.
        openButton.setVisible(edit || state == State.DONE && !written.isEmpty());
        openButton.active = !edit || folderOk && !ClientPrefs.formats.isEmpty();
        if (state == State.DONE) {
            int rows;
            synchronized (written) {
                rows = written.size();
            }
            Component open = Component.translatable("capella.button.open_folder_long");
            openButton.setMessage(open);
            openButton.setWidth(Math.max(80, font.width(open) + 16));
            openButton.setHeight(20);
            openButton.setPosition((width - openButton.getWidth()) / 2, top() + 56 + rows * 11 + 6);
        }
        if (copiesSlider != null) {
            copiesSlider.setVisible(edit);
        }
        saveButton.setVisible(state != State.SAVING);
        saveButton.active = state == State.DONE || !ClientPrefs.formats.isEmpty() && folderOk;
        cancelButton.setMessage(Component.translatable(switch (state) {
            case EDIT -> "gui.cancel";
            case SAVING -> "capella.button.stop";
            case DONE -> "gui.done";
        }));
        saveButton.setMessage(state == State.DONE ? Component.translatable("capella.button.keep_editing")
                : count() > 1 ? Component.translatable("capella.button.save_n", count()) : Component.translatable("capella.button.save"));
    }

    // ---- saving ----------------------------------------------------------------------------------

    private void start() {
        if (state == State.DONE) {
            onClose();
            return;
        }
        List<SchematicFormat> targets = new ArrayList<>();
        for (SchematicFormat f : SchematicFormat.all()) {
            if (ClientPrefs.formats.contains(f.id())) {
                targets.add(f);
            }
        }
        ClientPrefs.save(); // next time the dialog opens with exactly these choices
        if (!folder.strip().equals(ExportPaths.folderSetting())) {
            ExportPaths.setFolder(folder);
        }
        List<Item> items = new ArrayList<>(sources);
        if (sources.size() == 1 && ClientPrefs.copies > 1) {
            Random rng = new Random(ThreadLocalRandom.current().nextLong());
            BuildingParams base = sources.getFirst().params();
            for (int i = 1; i < ClientPrefs.copies; i++) {
                items.add(new Item(base.copy().seed(rng.nextLong(1, 1L << 40)), null));
            }
        }
        String base = Exporter.safeName(name.isBlank() ? defaultName : name);
        String author = Minecraft.getInstance().getUser().getName();
        int dataVersion = McBlocks.dataVersion();
        total = items.size();
        done.set(0);
        stop.set(false);
        written.clear();
        state = State.SAVING;
        updateState();
        Map<SchematicFormat, Path> dirs = new LinkedHashMap<>();
        targets.forEach(f -> dirs.put(f, ExportPaths.dirFor(f)));

        Thread t = new Thread(() -> {
            String error = null;
            int buildings = 0;
            for (int i = 0; i < items.size() && !stop.get(); i++) {
                Item item = items.get(i);
                try {
                    GeneratedBuilding building = item.building() != null ? item.building() : Generation.generate(item.params()).join();
                    String file = unique(items.size() == 1 ? base : base + "_" + (i + 1), dirs);
                    ExportMeta meta = new ExportMeta(file, author, dataVersion, item.params().encode(), System.currentTimeMillis());
                    for (SchematicFormat f : targets) {
                        Path out = Exporter.write(f, building.volume(), meta, dirs.get(f));
                        synchronized (written) {
                            written.merge(out.getParent(), 1, Integer::sum);
                        }
                    }
                    buildings++;
                } catch (Exception e) {
                    error = String.valueOf(e.getMessage());
                    break;
                }
                done.incrementAndGet();
            }
            int saved = buildings;
            String err = error;
            Minecraft.getInstance().execute(() -> finish(saved, err));
        }, "Capella save");
        t.setDaemon(true);
        t.start();
    }

    /** A file name that none of the target formats has used yet: name, name_2, name_3... */
    private static String unique(String name, Map<SchematicFormat, Path> dirs) {
        for (int n = 1; ; n++) {
            String candidate = n == 1 ? name : name + "_" + n;
            boolean free = true;
            for (Map.Entry<SchematicFormat, Path> e : dirs.entrySet()) {
                if (Files.exists(e.getValue().resolve(candidate + e.getKey().extension()))) {
                    free = false;
                    break;
                }
            }
            if (free) {
                return candidate;
            }
        }
    }

    private void finish(int buildings, String error) {
        state = State.DONE;
        if (error != null) {
            result = Component.translatable("capella.msg.failed", error);
        } else {
            result = buildings == 1 ? Component.translatable("capella.save.done_one") : Component.translatable("capella.save.done_many", buildings);
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(Holder.direct(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT), 1.0f, 0.25f));
            onSaved.accept(result);
        }
        updateState();
    }

    // ---- rendering ---------------------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int x = left(), w = panelW(), y = top();
        g.centeredText(font, title, width / 2, y, 0xFFFFFFFF);
        switch (state) {
            case EDIT -> {
                g.text(font, Component.translatable("capella.label.name"), x, y + 16, LABEL);
                g.text(font, Component.translatable("capella.save.to"), x, saveToY, LABEL);
                g.text(font, Component.translatable("capella.save.folder_label"), x, folderY + 5, LABEL);
                Component hint = sources.size() > 1 ? Component.translatable("capella.save.picked_hint", sources.size())
                        : ClientPrefs.copies > 1 ? Component.translatable("capella.save.copies_hint") : Component.translatable("capella.save.single_hint");
                g.text(font, hint, x, sources.size() == 1 ? hintY : folderY + ROW + 4, SOFT);
            }
            case SAVING -> {
                int by = y + 70;
                int n = done.get();
                g.centeredText(font, Component.translatable("capella.save.progress", n, total), width / 2, by - 14, 0xFFFFFFFF);
                g.fill(x, by, x + w, by + 8, 0xFF000000);
                g.outline(x, by, w, 8, 0xFF808080);
                g.fill(x + 1, by + 1, x + 1 + (w - 2) * n / Math.max(1, total), by + 7, 0xFF5BBF4A);
            }
            case DONE -> {
                int ly = y + 40;
                g.centeredText(font, result, width / 2, ly, 0xFFFFFFFF);
                ly += 16;
                synchronized (written) {
                    for (Map.Entry<Path, Integer> e : written.entrySet()) {
                        g.centeredText(font, filesIn(e.getValue(), display(e.getKey()), w), width / 2, ly, SOFT);
                        ly += 11;
                    }
                }
            }
        }
    }

    /** "N files → dir", dropping the start of a long dir (the end names the folder). */
    private Component filesIn(int n, String dir, int maxWidth) {
        Component line = Component.translatable("capella.save.files_in", n, dir);
        for (int cut = 1; font.width(line) > maxWidth && cut < dir.length(); cut++) {
            line = Component.translatable("capella.save.files_in", n, "…" + dir.substring(cut));
        }
        return line;
    }

    // ---- folders --------------------------------------------------------------------------------------

    private boolean folderValid() {
        return folder.isBlank() || customDir() != null;
    }

    private Path customDir() {
        return ExportPaths.resolve(folder);
    }

    /** Where {@code f} would be written with the folder as currently typed. */
    private Path dirFor(SchematicFormat f) {
        Path custom = customDir();
        return custom != null ? custom : ExportPaths.defaultDirFor(f);
    }

    /** Short form for the screen: relative inside the game folder, ~ for home, else absolute. */
    static String display(Path p) {
        Path abs = p.toAbsolutePath().normalize();
        Path game = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize();
        if (abs.startsWith(game)) {
            return game.relativize(abs).toString();
        }
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        return abs.startsWith(home) ? "~" + java.io.File.separator + home.relativize(abs) : abs.toString();
    }

    private void openFolder() {
        Path dir;
        if (state == State.DONE) {
            synchronized (written) {
                dir = written.keySet().iterator().next();
            }
        } else {
            SchematicFormat first = ORDER.stream().filter(f -> ClientPrefs.formats.contains(f.id())).findFirst().orElse(ORDER.getFirst());
            dir = dirFor(first);
        }
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            CapellaMod.LOG.warn("Could not create {}: {}", dir, e.toString());
            return;
        }
        Blaze3D.openPath(dir);
    }

    @Override
    public void onClose() {
        stop.set(true);
        minecraft.setScreenAndShow(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- sliders -------------------------------------------------------------------------------------

    private static final int MAX_COPIES = 32;

    private final class Copies extends AbstractSliderButton {
        Copies(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), (ClientPrefs.copies - 1) / (double) (MAX_COPIES - 1));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("capella.save.copies", 1 + (int) Math.round(value * (MAX_COPIES - 1))));
        }

        @Override
        protected void applyValue() {
            ClientPrefs.copies = 1 + (int) Math.round(value * (MAX_COPIES - 1));
            updateState();
        }
    }
}
