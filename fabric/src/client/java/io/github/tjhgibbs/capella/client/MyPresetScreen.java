package io.github.tjhgibbs.capella.client;

import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.PresetFolder;
import io.github.tjhgibbs.capella.core.params.SavedPreset;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.function.Consumer;

/**
 * The dialog for the player's own presets: names and saves the current settings (or ones pasted
 * as text), or renames, copies and deletes a preset there already is.
 */
final class MyPresetScreen extends Screen {
    private static final int PANEL_W = 260, PANEL_H = 118, GAP = 4;
    private static final int SOFT = 0xFFD0D0D0, GOOD = 0xFF9BE08A, BAD = 0xFFFF8080;

    private final Screen parent;
    /** The preset being edited, or null when saving a new one. */
    private final PresetFolder.Entry editing;
    /** Told about a preset that was saved. */
    private final Consumer<PresetFolder.Entry> onSaved;
    private final Runnable onDeleted;

    private BuildingParams params;
    private String name;
    private boolean exact;
    private boolean pasted;
    private Component note;
    private int noteColor = SOFT;
    private Button saveButton, copyButton;

    /** Saves {@code params} as a preset, by default called {@code name}. */
    static MyPresetScreen save(Screen parent, BuildingParams params, String name, boolean exact, Consumer<PresetFolder.Entry> onSaved) {
        return new MyPresetScreen(parent, null, params, name, exact, onSaved, () -> {
        });
    }

    static MyPresetScreen edit(Screen parent, PresetFolder.Entry entry, Consumer<PresetFolder.Entry> onSaved, Runnable onDeleted) {
        return new MyPresetScreen(parent, entry, entry.preset().params(0), entry.preset().name(), entry.preset().exact(), onSaved, onDeleted);
    }

    private MyPresetScreen(Screen parent, PresetFolder.Entry editing, BuildingParams params, String name, boolean exact,
                           Consumer<PresetFolder.Entry> onSaved, Runnable onDeleted) {
        super(Component.translatable(editing == null ? "capella.my.title_save" : "capella.my.title_edit"));
        this.parent = parent;
        this.editing = editing;
        this.params = params.copy();
        this.name = name;
        this.exact = exact;
        this.onSaved = onSaved;
        this.onDeleted = onDeleted;
        this.note = about();
    }

    /** What type of building it is, and whether it came from the clipboard or has a seed of its own. */
    private Component about() {
        Component type = Component.translatable("capella.value.type." + params.get(Params.TYPE).id());
        return Component.translatable(pasted ? "capella.my.about_pasted" : editing == null ? "capella.my.about_new"
                : exact ? "capella.my.about_exact" : "capella.my.about", type);
    }

    private int panelW() {
        return Math.min(PANEL_W, width - 20);
    }

    private int left() {
        return (width - panelW()) / 2;
    }

    private int top() {
        return Math.max(4, (height - PANEL_H) / 2);
    }

    @Override
    protected void init() {
        int x = left(), w = panelW(), y = top() + 16, half = (w - GAP) / 2;
        EditBox nameBox = new EditBox(font, x, y, w, 20, Component.translatable("capella.label.name"));
        nameBox.setMaxLength(SavedPreset.MAX_NAME);
        nameBox.setValue(name);
        nameBox.setResponder(s -> {
            name = s;
            update();
        });
        addRenderableWidget(nameBox);
        y += 38; // the note goes in between

        Component copy = Component.translatable("capella.button.copy_text");
        copyButton = Button.builder(copy, b -> copy()).tooltip(Tooltip.create(Component.translatable("capella.tooltip.copy_text"))).build();
        if (editing == null) {
            addRenderableWidget(Checkbox.builder(Component.translatable("capella.my.exact"), font).pos(x, y).selected(exact)
                    .onValueChange((box, on) -> exact = on)
                    .tooltip(Tooltip.create(Component.translatable("capella.tooltip.exact"))).build());
        }
        y += 21;
        copyButton.setRectangle(half, 20, x, y);
        addRenderableWidget(copyButton);
        if (editing == null) {
            addRenderableWidget(Button.builder(Component.translatable("capella.button.paste_text"), b -> paste()).bounds(x + w - half, y, half, 20)
                    .tooltip(Tooltip.create(Component.translatable("capella.tooltip.paste_text"))).build());
        } else {
            addRenderableWidget(Button.builder(Component.translatable("capella.button.delete_preset"), b -> askToDelete()).bounds(x + w - half, y, half, 20).build());
        }
        y += 23;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(x, y, half, 20).build());
        saveButton = addRenderableWidget(Button.builder(Component.translatable(editing == null ? "capella.button.save" : "capella.button.rename_preset"), b -> save())
                .bounds(x + w - half, y, half, 20).build());
        update();
        setInitialFocus(nameBox);
    }

    private void update() {
        boolean named = !SavedPreset.cleanName(name).isEmpty();
        saveButton.active = named && (editing == null || !SavedPreset.cleanName(name).equals(editing.preset().name()));
        copyButton.active = named;
    }

    private void note(int color, Component text) {
        note = text;
        noteColor = color;
    }

    private void copy() {
        minecraft.keyboardHandler.setClipboard(new SavedPreset(name, params, exact).toLine());
        note(GOOD, Component.translatable("capella.my.copied"));
    }

    private void paste() {
        try {
            SavedPreset p = SavedPreset.parse(minecraft.keyboardHandler.getClipboard());
            params = p.params(params.seed());
            name = p.name();
            exact = p.exact();
            pasted = true;
            note(GOOD, about());
            rebuildWidgets();
        } catch (IllegalArgumentException e) {
            note(BAD, Component.translatable("capella.my.bad_paste"));
        }
    }

    /** Saves, or first asks when that would replace another preset. */
    private void save() {
        MyPresets.FOLDER.reload(); // files may have come or gone since the list was made
        PresetFolder.Entry same = MyPresets.FOLDER.named(name);
        if (same == null || editing != null && same.id().equals(editing.id())) {
            write(editing);
            return;
        }
        if (editing != null) {
            note(BAD, Component.translatable("capella.my.name_taken"));
            return;
        }
        ask(Component.translatable("capella.my.replace", same.preset().name()), Component.translatable("capella.my.replace.desc"),
                Component.translatable("capella.button.replace"), () -> write(same));
    }

    private void write(PresetFolder.Entry old) {
        SavedPreset p = new SavedPreset(name, params, exact);
        try {
            PresetFolder.Entry saved = old == null ? MyPresets.FOLDER.add(p) : MyPresets.FOLDER.replace(old, p);
            MyPresets.open = true;
            onSaved.accept(saved);
            onClose();
        } catch (IOException e) {
            failed(e);
        }
    }

    private void askToDelete() {
        ask(Component.translatable("capella.my.delete", editing.preset().name()), Component.translatable("capella.my.delete.desc"),
                Component.translatable("capella.button.delete_preset"), () -> {
                    try {
                        MyPresets.FOLDER.delete(editing);
                        onDeleted.run();
                        onClose();
                    } catch (IOException e) {
                        failed(e);
                    }
                });
    }

    private void ask(Component title, Component message, Component yes, Runnable then) {
        minecraft.setScreenAndShow(new ConfirmScreen(ok -> {
            minecraft.setScreenAndShow(this);
            if (ok) {
                then.run();
            }
        }, title, message, yes, Component.translatable("gui.cancel")));
    }

    private void failed(IOException e) {
        CapellaMod.LOG.warn("Could not change the preset {}", name, e);
        note(BAD, Component.translatable("capella.my.failed"));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        // Enter in the name box saves; on a button it presses that button.
        if (event.isConfirmation() && getFocused() instanceof EditBox && saveButton.active) {
            save();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, top(), 0xFFFFFFFF);
        g.text(font, font.plainSubstrByWidth(note.getString(), panelW()), left(), top() + 41, noteColor);
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
