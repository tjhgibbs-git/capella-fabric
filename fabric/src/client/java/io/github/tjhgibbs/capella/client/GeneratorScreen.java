package io.github.tjhgibbs.capella.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.tjhgibbs.capella.core.GeneratedBuilding;
import io.github.tjhgibbs.capella.core.ground.Foundations;
import io.github.tjhgibbs.capella.core.params.History;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.PresetFolder;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.params.SavedPreset;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.mod.Generation;
import io.github.tjhgibbs.capella.mod.PlaceBuildingPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The generator GUI. One screen, three columns, one footer:
 *
 * <pre>
 * +-----------+--------------------------------+------------------------+
 * | My presets| Cathedral        131x118x116   | Settings [Undo][Redo]  |
 * |  ...      |                                |  Length (bays)    7    |
 * | Churches  |   the building on a sky        |  Aisles           1    |
 * |  Parish   |   background                   |  (All: every setting,  |
 * |  ...      |                                |   by section, scrolls) |
 * | [Compose] |  [<] [Above][Level][Plan]  [>] | [All] [Reset] [Keep..] |
 * +-----------+--------------------------------+------------------------+
 * | [New seed] [Variations]   [Save...] [Place...] [Fit] [Y] [Build here] [Done] |
 * +---------------------------------------------------------------------+
 * </pre>
 *
 * The preview shows fixed camera angles ({@link BuildingViews}): only the current one is rendered
 * until the player switches, then the rest render in the background. "Variations" swaps the
 * preview for a grid of re-seeded variants ({@link VariationGrid}); click one to use it, or
 * right- or shift-click several and save them together. Saving (one building, N copies, or picked variants,
 * to every checked format) happens in {@link SaveScreen}.
 *
 * <p>"Place..." closes the screen and hands the building to {@link GhostPlacement}. The player's own
 * presets ({@link MyPresets}, saved with {@link MyPresetScreen}) are a group above the others, once
 * there are any.
 */
public final class GeneratorScreen extends Screen {
    private static final int PAD = 6;
    private static final int ROW = 20;
    private static final int FOOTER = 20;
    private static final int VIEW_BAR = 22;
    private static final long DEBOUNCE_MS = 150;
    private static final int VARIATIONS = 6;
    /** GUI pixels to drag across the preview for one step of the camera. */
    private static final int DRAG_STEP = 36;
    /** The camera's heights from the lowest up, which is the order a drag goes through them. */
    private static final List<BuildingViews.Angle> TILT = List.of(BuildingViews.Angle.LEVEL, BuildingViews.Angle.ABOVE, BuildingViews.Angle.PLAN);
    private static final int SKY_TOP = 0xFFB4D8F4, SKY_BOTTOM = 0xFFEAF4FC;
    private static final int INK = 0xFF27394A, INK_SOFT = 0xFF5B6E80;

    /** The type the settings column was built for; a change rebuilds it with that type's settings and ranges. */
    private Params.BuildingType shownType;

    /** One undo step: the settings and the preset they started from. */
    private record State(String preset, BuildingParams params) {
    }

    // Remembered across openings so the screen comes back the way it was left.
    private static final History<State> HISTORY = new History<>(100);
    private static BuildingParams lastParams;
    private static String lastPreset = "parish";
    private static boolean showAll;
    private static BuildingViews.Angle angle = BuildingViews.Angle.ABOVE;
    private static int turn;
    private static VariationGrid.Variety variety = VariationGrid.Variety.SUBTLE;
    private static int presetScroll = 0, settingsScroll = 0;

    private final Screen parent;
    private BuildingParams params;
    private String presetId;

    private final ScrollColumn presets = new ScrollColumn();
    private final ScrollColumn settings = new ScrollColumn();
    private final List<AbstractWidget> viewButtons = new ArrayList<>();
    private final List<AbstractWidget> gridButtons = new ArrayList<>();
    private Button yDown, yValue, yUp;
    private Button variationsButton, saveButton, buildButton, ghostButton, fitButton, resetButton, undoButton, redoButton;
    private boolean draggingView;
    private double dragX, dragY;
    /** Set before rebuilding, to bring the selected preset into view. */
    private boolean revealSelected;

    private GeneratedBuilding building;
    private BuildingViews views;
    private boolean shownGate;
    /** The last building's views, kept on screen until the new building's first view is ready (no blank flash). */
    private BuildingViews previousViews;
    private boolean lookedAround;
    private final VariationGrid grid = new VariationGrid();
    private boolean gridMode;

    private CompletableFuture<?> pending;
    private boolean closed;
    private int generation;
    private boolean dirty = true;
    /** "Build here" was pressed while the building was still generating. */
    private boolean buildWhenReady;
    private long changedAt;
    private Component toast = Component.empty();
    private long toastUntil;

    public GeneratorScreen(Screen parent) {
        super(Component.translatable("capella.screen.title"));
        this.parent = parent;
        MyPresets.FOLDER.reload();
        this.presetId = lastPreset;
        this.params = lastParams != null ? lastParams.copy() : MyPresets.params(presetId, newSeed());
        openGroup();
        HISTORY.commit(state());
    }

    /** The collection holding the current preset is always open on arrival, so its row is in view. */
    private void openGroup() {
        if (MyPresets.isMine(presetId)) MyPresets.open = true;
        else ClientPrefs.collapsed.remove(presetType().group);
    }

    private Params.BuildingType presetType() {
        return MyPresets.params(presetId, 1).get(Params.TYPE);
    }

    private State state() {
        return new State(presetId, params.copy());
    }

    /** Opens the generator with its Save dialog in front, for a building that is better pasted than placed. */
    static void openToSave() {
        GeneratorScreen screen = new GeneratorScreen(null);
        Minecraft.getInstance().setScreenAndShow(screen);
        screen.openSave();
    }

    /** The settings last left on this screen, for compose mode to place; null if it has not been opened. */
    static BuildingParams current() {
        return lastParams == null ? null : lastParams.copy();
    }

    private static long newSeed() {
        return ThreadLocalRandom.current().nextLong(1, 1L << 40);
    }

    // ---- layout --------------------------------------------------------------------------------

    private int leftW() {
        return Math.clamp(width / 5, 96, 130);
    }

    private int rightW() {
        return Math.clamp(width * 3 / 10, 136, 200);
    }

    private int bodyTop() {
        return PAD;
    }

    private int bodyBottom() {
        return height - FOOTER - PAD * 2;
    }

    private int previewX() {
        return PAD * 2 + leftW();
    }

    private int previewW() {
        return width - leftW() - rightW() - PAD * 4;
    }

    private int previewH() {
        return bodyBottom() - bodyTop();
    }

    /** The image area: the preview minus the info line on top and the view bar at the bottom. */
    private int imageY() {
        return bodyTop() + 12;
    }

    private int imageH() {
        return previewH() - 12 - VIEW_BAR;
    }

    private int rightX() {
        return width - rightW() - PAD;
    }

    @Override
    protected void init() {
        viewButtons.clear();
        gridButtons.clear();
        buildPresetList();
        buildSettings();
        buildViewBar();
        buildFooter();
        updateModeWidgets();
        if (views != null && !views.sized(viewWidth(), viewHeight())) {
            showBuilding(building); // window resized: re-render at the new resolution
        }
    }

    private void buildPresetList() {
        presets.clear();
        // Compose mode sits under the list: a different way of working, not another building.
        Button compose = addRenderableWidget(Button.builder(Component.translatable("capella.button.compose"), b -> openCompose())
                .bounds(PAD, bodyBottom() - ROW + 2, leftW(), ROW - 2).tooltip(Tooltip.create(Component.translatable("capella.tooltip.compose"))).build());
        compose.active = Minecraft.getInstance().level != null && ComposeClient.available();
        presets.bounds(PAD + 2, bodyTop() + 2, leftW() - 2, bodyBottom() - bodyTop() - ROW - 4);
        ListRow chosen = buildMyPresets();
        // One foldable collection per group: churches, abbey churches, cathedrals, towers, walls.
        Map<Params.Group, List<Presets.Preset>> byGroup = new EnumMap<>(Params.Group.class);
        for (Presets.Preset p : Presets.all()) {
            Params.Group g = p.params(1).get(Params.TYPE).group;
            // Parts are for joining up, which only compose mode does.
            if (g != Params.Group.PARTS) byGroup.computeIfAbsent(g, k -> new ArrayList<>()).add(p);
        }
        for (Map.Entry<Params.Group, List<Presets.Preset>> e : byGroup.entrySet()) {
            Params.Group g = e.getKey();
            GroupHeader header = new GroupHeader(Component.translatable("capella.group." + g.name().toLowerCase(Locale.ROOT)),
                    e.getValue().size(), presets.innerWidth(), () -> !ClientPrefs.collapsed.contains(g), () -> toggleGroup(g));
            presets.add(addRenderableWidget(header), GroupHeader.HEIGHT);
            if (ClientPrefs.collapsed.contains(g)) continue;
            for (Presets.Preset p : e.getValue()) {
                ListRow row = addPresetRow(p);
                if (p.id().equals(presetId)) chosen = row;
            }
        }
        presets.scroll(presetScroll);
        if (revealSelected && chosen != null) presets.reveal(chosen);
        revealSelected = false;
        presets.layout();
    }

    /** The player's own presets, the chosen one with a button to rename or delete it. Returns the chosen one's row. */
    private ListRow buildMyPresets() {
        List<PresetFolder.Entry> mine = MyPresets.FOLDER.entries();
        if (mine.isEmpty()) return null;
        int w = presets.innerWidth();
        presets.add(addRenderableWidget(new GroupHeader(Component.translatable("capella.my.group"), mine.size(), w, () -> MyPresets.open, () -> {
            MyPresets.open = !MyPresets.open;
            sound(SoundEvents.UI_BUTTON_CLICK, MyPresets.open ? 1.1f : 0.9f, 0.4f);
            rememberScroll();
            rebuildWidgets();
        })), GroupHeader.HEIGHT);
        ListRow selected = null;
        for (PresetFolder.Entry e : MyPresets.open ? mine : List.<PresetFolder.Entry>of()) {
            boolean chosen = e.id().equals(presetId);
            ListRow row = addRenderableWidget(new ListRow(Component.literal(e.preset().name()), chosen ? w - EDIT_W - 1 : w, () -> chosen, () -> selectPreset(e.id())));
            row.setTooltip(Tooltip.create(Component.literal(e.preset().name()).append("\n").append(Component.translatable(
                    e.preset().exact() ? "capella.my.about_exact" : "capella.my.about",
                    Component.translatable("capella.value.type." + e.preset().type().id())))));
            Button edit = !chosen ? null : addRenderableWidget(Button.builder(Component.literal("..."), b -> editMyPreset(e)).size(EDIT_W, ListRow.HEIGHT - 1)
                    .tooltip(Tooltip.create(Component.translatable("capella.tooltip.edit_preset"))).build());
            presets.add(row, edit, ListRow.HEIGHT);
            if (chosen) selected = row;
        }
        return selected;
    }

    private void openCompose() {
        lastParams = params.copy();
        lastPreset = presetId;
        Minecraft.getInstance().setScreenAndShow(new ComposeScreen(null));
    }

    private ListRow addPresetRow(Presets.Preset p) {
        ListRow row = new ListRow(Component.translatableWithFallback("capella.preset." + p.id(), p.name()), presets.innerWidth(),
                () -> p.id().equals(presetId), () -> selectPreset(p.id()));
        row.setTooltip(Tooltip.create(Component.translatableWithFallback("capella.preset." + p.id() + ".desc", p.description())));
        presets.add(addRenderableWidget(row), ListRow.HEIGHT);
        return row;
    }

    /** Folds a collection away or opens it; remembered across sessions. */
    private void toggleGroup(Params.Group g) {
        if (!ClientPrefs.collapsed.remove(g)) ClientPrefs.collapsed.add(g);
        ClientPrefs.save();
        sound(SoundEvents.UI_BUTTON_CLICK, ClientPrefs.collapsed.contains(g) ? 0.9f : 1.1f, 0.4f);
        rememberScroll();
        rebuildWidgets();
    }

    private void buildSettings() {
        int x = rightX(), w = rightW();
        // Undo and redo sit in the header, beside the settings they revert.
        int ux = x + w - 2 * UNDO_W - 1;
        undoButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.undo"), b -> stepHistory(true)).bounds(ux, bodyTop(), UNDO_W, 11)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.undo"))).build());
        redoButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.redo"), b -> stepHistory(false)).bounds(ux + UNDO_W + 1, bodyTop(), UNDO_W, 11)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.redo"))).build());

        // Bottom row: progressive disclosure, reset and keeping the settings as a preset.
        int by = bodyBottom() - ROW + 2, small = w / 4;
        addRenderableWidget(Button.builder(Component.translatable(showAll ? "capella.button.basic" : "capella.button.all"), b -> setShowAll(!showAll))
                .bounds(x, by, w - 2 * small - 4, ROW - 2)
                .tooltip(Tooltip.create(Component.translatable(showAll ? "capella.tooltip.basic" : "capella.tooltip.all"))).build());
        resetButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.reset"), b -> resetToPreset())
                .bounds(x + w - 2 * small - 2, by, small, ROW - 2)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.reset"))).build());
        addRenderableWidget(Button.builder(Component.translatable("capella.button.keep"), b -> keepSettings())
                .bounds(x + w - small, by, small, ROW - 2)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.keep"))).build());

        shownType = params.get(Params.TYPE);
        shownGate = params.bool(Params.GATEHOUSE);
        settings.clear();
        settings.bounds(x + 2, bodyTop() + 12, w - 2, by - 2 - bodyTop() - 12);
        int iw = settings.innerWidth();
        if (!showAll) {
            for (Param<?> p : Params.basic(params.get(Params.TYPE))) {
                // The preset list chooses the building; a type button here only reset the sizes.
                if (p == Params.TYPE || !ParamWidgets.shown(p, params)) continue;
                settings.add(addRenderableWidget(ParamWidgets.create(p, params, font, x, 0, iw, ROW - 2, this::paramsChanged)), ROW);
            }
        } else {
            settings.header(Component.translatable("capella.label.seed"));
            EditBox seedBox = new EditBox(font, x, 0, iw, ROW - 2, Component.translatable("capella.label.seed"));
            seedBox.setValue(Long.toString(params.seed()));
            seedBox.setResponder(s -> {
                try {
                    long seed = Long.parseLong(s.trim());
                    if (seed != params.seed()) {
                        params.seed(seed);
                        paramsChanged();
                    }
                } catch (NumberFormatException ignored) {
                    // Keep the old seed until the box holds a number again.
                }
            });
            settings.add(addRenderableWidget(seedBox), ROW);
            for (Param.Category c : Param.Category.values()) {
                List<Param<?>> shown = Params.in(c).stream()
                        .filter(p -> Params.applies(p, params.get(Params.TYPE)) && ParamWidgets.shown(p, params)).toList();
                if (shown.isEmpty()) continue;
                settings.header(Component.translatable("capella.tab." + c.name().toLowerCase(Locale.ROOT)));
                for (Param<?> p : shown) {
                    settings.add(addRenderableWidget(ParamWidgets.create(p, params, font, x, 0, iw, ROW - 2, this::paramsChanged)), ROW);
                }
            }
        }
        settings.scroll(showAll ? settingsScroll : 0);
        settings.layout();
    }

    private void buildViewBar() {
        int y = bodyBottom() - VIEW_BAR + 2, x = previewX() + 2, w = previewW() - 4, h = 16;
        // Single-building mode: [<] [Above] [Level] [Below] [>]
        int arrow = 16, seg = Math.min(64, (w - arrow * 2 - 8) / 3);
        int sx = x + (w - (arrow * 2 + seg * 3 + 8)) / 2;
        viewButtons.add(addRenderableWidget(Button.builder(Component.literal("◀"), b -> turn(-1)).bounds(sx, y, arrow, h)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.turn_left"))).build()));
        int cx = sx + arrow + 2;
        for (BuildingViews.Angle a : BuildingViews.Angle.values()) {
            Button b = Button.builder(Component.translatable("capella.view." + a.name().toLowerCase(Locale.ROOT)), btn -> setAngle(a))
                    .bounds(cx, y, seg, h).build();
            b.setOverrideRenderHighlightedSprite(() -> angle == a); // selected = lit, like a focused button
            viewButtons.add(addRenderableWidget(b));
            cx += seg + 2;
        }
        viewButtons.add(addRenderableWidget(Button.builder(Component.literal("▶"), b -> turn(1)).bounds(cx, y, arrow, h)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.turn_right"))).build()));

        // Grid mode: [Shuffle] [Variety: Subtle]
        int half = Math.min(110, (w - 2) / 2), gx = x + (w - half * 2 - 2) / 2;
        gridButtons.add(addRenderableWidget(Button.builder(Component.translatable("capella.button.shuffle"), b -> shuffle())
                .bounds(gx, y, half, h).build()));
        gridButtons.add(addRenderableWidget(CycleButton.builder((VariationGrid.Variety v) ->
                        Component.translatable("capella.variety." + v.name().toLowerCase(Locale.ROOT)), variety)
                .withValues(VariationGrid.Variety.values())
                .withTooltip(v -> Tooltip.create(Component.translatable("capella.variety." + v.name().toLowerCase(Locale.ROOT) + ".desc")))
                .create(gx + half + 2, y, half, h, Component.translatable("capella.label.variety"), (b, v) -> {
                    variety = v;
                    shuffle();
                })));
    }

    private void buildFooter() {
        int y = height - FOOTER - PAD;
        int x = PAD;
        boolean compact = width < 500;
        int doneW = compact ? 38 : 46, buildW = compact ? 56 : 68, ghostW = compact ? 46 : 56, saveW = compact ? 57 : 72;
        addRenderableWidget(Button.builder(Component.translatable("capella.button.reseed"), b -> reseed()).bounds(x, y, compact ? 56 : 66, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.reseed"))).build());
        x += compact ? 58 : 68;
        variationsButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleGrid()).bounds(x, y, compact ? 62 : 70, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.variations"))).build());

        int right = width - PAD;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(right - doneW, y, doneW, FOOTER).build());
        int gx = right - doneW - 2 - buildW;
        buildButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.place"), b -> placeHere())
                .bounds(gx, y, buildW, FOOTER).build());
        // Y stepper, joined to Build here: [-][Y -5][+]
        int sx = gx - 2 - Y_STEPPER_W;
        yDown = addRenderableWidget(Button.builder(Component.literal("-"), b -> setYOffset(ClientPrefs.yOffset - 1)).bounds(sx, y, Y_STEP, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.y_down"))).build());
        yValue = addRenderableWidget(Button.builder(Component.empty(), b -> setYOffset(0)).bounds(sx + Y_STEP + 1, y, Y_STEPPER_W - 2 * Y_STEP - 2, FOOTER).build());
        yUp = addRenderableWidget(Button.builder(Component.literal("+"), b -> setYOffset(ClientPrefs.yOffset + 1)).bounds(sx + Y_STEPPER_W - Y_STEP, y, Y_STEP, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.y_up"))).build());
        sx -= 2 + FIT_W;
        fitButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleFit()).bounds(sx, y, FIT_W, FOOTER).build());
        ghostButton = addRenderableWidget(Button.builder(Component.translatable("capella.button.ghost"), b -> placeGhost())
                .bounds(sx - 2 - ghostW, y, ghostW, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.ghost"))).build());
        saveButton = addRenderableWidget(Button.builder(Component.empty(), b -> openSave())
                .bounds(sx - 2 - ghostW - (compact ? 2 : 6) - saveW, y, saveW, FOOTER)
                .tooltip(Tooltip.create(Component.translatable("capella.tooltip.save"))).build());
        Minecraft mc = Minecraft.getInstance();
        buildButton.active = canPlaceOnServer(mc);
        updateYOffset();
    }

    /** A remote server must advertise our placement packet; the integrated server does so too. */
    static boolean canPlaceOnServer(Minecraft mc) {
        return mc.player != null && mc.player.isCreative()
                && mc.getConnection() != null
                && ClientPlayNetworking.canSend(PlaceBuildingPayload.TYPE);
    }

    private static final int UNDO_W = 32;
    private static final int EDIT_W = 14;
    private static final int FIT_W = 20;
    private static final int Y_STEP = 14;
    private static final int Y_STEPPER_W = Y_STEP + 1 + 36 + 1 + Y_STEP;

    private void setYOffset(int v) {
        int clamped = Math.clamp(v, -ClientPrefs.MAX_Y_OFFSET, ClientPrefs.MAX_Y_OFFSET);
        if (clamped != ClientPrefs.yOffset) {
            ClientPrefs.yOffset = clamped;
            ClientPrefs.save();
            sound(SoundEvents.UI_BUTTON_CLICK, clamped == 0 ? 1.0f : clamped > 0 ? 1.15f : 0.85f, 0.4f);
        }
        updateYOffset();
    }

    private void toggleFit() {
        ClientPrefs.fitGround = !ClientPrefs.fitGround;
        ClientPrefs.save();
        updateYOffset();
    }

    /** Label, tooltips and enabled state of the Y stepper, the Fit switch, Place... and Build here. */
    private void updateYOffset() {
        int v = ClientPrefs.yOffset;
        yValue.setMessage(Component.translatable("capella.button.y_offset", v == 0 ? "±0" : v > 0 ? "+" + v : Integer.toString(v)));
        yValue.setTooltip(Tooltip.create(Component.translatable("capella.tooltip.y_offset")));
        boolean active = buildButton.active;
        yDown.active = active && v > -ClientPrefs.MAX_Y_OFFSET;
        yUp.active = active && v < ClientPrefs.MAX_Y_OFFSET;
        yValue.active = active;
        ghostButton.active = active;
        boolean suits = Foundations.suit(params.get(Params.TYPE));
        fitButton.active = active && suits;
        fitButton.setMessage(Component.translatable("capella.button.fit").withStyle(!suits ? ChatFormatting.GRAY : ClientPrefs.fitGround ? ChatFormatting.GREEN : ChatFormatting.STRIKETHROUGH));
        fitButton.setTooltip(Tooltip.create(Component.translatable(!suits ? "capella.tooltip.fit_never" : ClientPrefs.fitGround ? "capella.tooltip.fit_on" : "capella.tooltip.fit_off")));
        Minecraft mc = Minecraft.getInstance();
        Component tip = mc.player != null && mc.player.isCreative() && !canPlaceOnServer(mc)
                ? Component.translatable("capella.tooltip.server_unavailable")
                : !active ? Component.translatable("capella.tooltip.place_disabled")
                : v == 0 ? Component.translatable("capella.tooltip.place")
                : Component.translatable("capella.tooltip.place").append("\n\n").append(Component.translatable(
                        v < 0 ? "capella.tooltip.place_sunk" : "capella.tooltip.place_raised", Math.abs(v)));
        buildButton.setTooltip(Tooltip.create(tip));
    }

    private boolean overYStepper(double x, double y) {
        return yDown != null && x >= yDown.getX() && x < yUp.getX() + yUp.getWidth() && y >= yDown.getY() && y < yDown.getY() + FOOTER;
    }

    /** Shows the widgets for the current mode and refreshes labels that depend on state. */
    private void updateModeWidgets() {
        viewButtons.forEach(b -> b.setVisible(!gridMode));
        gridButtons.forEach(b -> b.setVisible(gridMode));
        variationsButton.setMessage(Component.translatable(gridMode ? "capella.button.single" : "capella.button.variations"));
        int picked = gridMode ? grid.picked().size() : 0;
        saveButton.setMessage(picked > 0 ? Component.translatable("capella.button.save_picked", picked)
                : gridMode ? Component.translatable("capella.button.save_all") : Component.translatable("capella.button.save_dots"));
        saveButton.active = gridMode || building != null && !dirty;
        resetButton.active = !params.equals(MyPresets.params(presetId, params.seed()));
        boolean unsaved = HISTORY.differs(state());
        undoButton.active = HISTORY.canUndo() || unsaved;
        redoButton.active = HISTORY.canRedo() && !unsaved;
    }

    // ---- actions -------------------------------------------------------------------------------

    private static void sound(Holder<SoundEvent> event, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    private static void sound(SoundEvent event, float pitch, float volume) {
        sound(Holder.direct(event), pitch, volume);
    }

    private void selectPreset(String id) {
        if (id.equals(presetId)) {
            return;
        }
        use(id, MyPresets.params(id, params.seed()));
    }

    private void resetToPreset() {
        use(presetId, MyPresets.params(presetId, params.seed()));
    }

    /** Swaps every setting at once. The type and sizes come with them: that is not a type change, which would reset the sizes. */
    private void use(String preset, BuildingParams all) {
        HISTORY.commit(state()); // a change still waiting to be generated is a step of its own
        show(preset, all);
    }

    private void show(String preset, BuildingParams all) {
        presetId = preset;
        lastPreset = preset;
        params = all;
        shownType = params.get(Params.TYPE);
        shownGate = params.bool(Params.GATEHOUSE);
        paramsChanged();
        rememberScroll();
        rebuildWidgets();
    }

    /** Undo or redo: a change still waiting to be generated counts as the latest step. */
    private void stepHistory(boolean back) {
        HISTORY.commit(state());
        State s = back ? HISTORY.undo() : HISTORY.redo();
        if (s == null) return;
        presetId = s.preset();
        openGroup();
        revealSelected = true;
        gridMode = false;
        show(s.preset(), s.params().copy());
    }

    /** Asks for a name and saves the current settings as a preset. */
    private void keepSettings() {
        PresetFolder.Entry mine = MyPresets.FOLDER.get(presetId);
        String name = mine != null ? mine.preset().name()
                : SavedPreset.freeName(Component.translatable("capella.my.default_name", displayName()).getString(), MyPresets.FOLDER.names());
        rememberScroll();
        minecraft.setScreenAndShow(MyPresetScreen.save(this, params, name, mine != null && mine.preset().exact(), this::usePreset));
    }

    private void editMyPreset(PresetFolder.Entry entry) {
        rememberScroll();
        // Once deleted, its settings stay on screen; only the list has nothing selected any more.
        minecraft.setScreenAndShow(MyPresetScreen.edit(this, entry, renamed -> revealSelected = true, () -> {
        }));
    }

    /** Makes a preset just saved the current one. Saving what is on screen is not an undo step; other settings are. */
    private void usePreset(PresetFolder.Entry saved) {
        HISTORY.commit(state());
        presetId = saved.id();
        lastPreset = presetId;
        revealSelected = true;
        BuildingParams p = saved.preset().params(params.seed());
        if (p.equals(params)) {
            HISTORY.replace(state());
            return;
        }
        params = p;
        shownType = params.get(Params.TYPE);
        shownGate = params.bool(Params.GATEHOUSE);
        paramsChanged(); // the dialog closes next, and the widgets are made again with it
    }

    /** Whether the building is still of the type its preset is for, so that the preset's name fits it. */
    private boolean namedByPreset() {
        return params.get(Params.TYPE) == presetType();
    }

    private Component displayName() {
        return namedByPreset() ? MyPresets.name(presetId) : Component.translatable("capella.value.type." + params.get(Params.TYPE).id());
    }

    /** What the server calls it in chat; empty for just its type. */
    private String label() {
        return namedByPreset() ? MyPresets.label(presetId) : "";
    }

    private void setShowAll(boolean all) {
        rememberScroll();
        showAll = all;
        rebuildWidgets();
    }

    private void rememberScroll() {
        presetScroll = presets.scroll();
        if (showAll) {
            settingsScroll = settings.scroll();
        }
    }

    private void reseed() {
        params.seed(newSeed());
        sound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1.0f, 0.7f);
        paramsChanged();
        if (gridMode) {
            shuffle();
        }
        rememberScroll();
        rebuildWidgets(); // the seed box shows the new seed
    }

    private void paramsChanged() {
        Params.BuildingType type = params.get(Params.TYPE);
        if (shownType != null && type != shownType) {
            Params.changeType(params, type);
            shownType = type;
            dirty = true;
            changedAt = System.currentTimeMillis();
            lastParams = params.copy();
            rememberScroll();
            rebuildWidgets();
            return;
        }
        dirty = true;
        changedAt = System.currentTimeMillis();
        lastParams = params.copy();
        if (params.bool(Params.GATEHOUSE) != shownGate) {
            // The gate's own settings appear and disappear with the gatehouse.
            rememberScroll();
            rebuildWidgets();
            return;
        }
        if (saveButton != null) {
            updateModeWidgets();
        }
    }

    private void setAngle(BuildingViews.Angle a) {
        angle = a;
        lookAround();
    }

    private void turn(int by) {
        turn = Math.floorMod(turn + by, BuildingViews.TURNS);
        lookAround();
    }

    /** The player asked for another angle: render it now and the rest in the background. */
    private void lookAround() {
        sound(SoundEvents.BOOK_PAGE_TURN, 1.2f, 0.6f);
        lookedAround = true;
        if (views != null) {
            views.request(angle, turn);
            views.prefetch(angle, turn);
        }
    }

    private void toggleGrid() {
        gridMode = !gridMode;
        if (gridMode && grid.isEmpty()) {
            shuffle();
        }
        updateModeWidgets();
    }

    private void shuffle() {
        int[] tile = tileSize();
        double s = Minecraft.getInstance().getWindow().getGuiScale();
        grid.shuffle(params, variety, VARIATIONS, (int) Math.min(320, tile[0] * s), (int) Math.min(320, tile[1] * s));
        updateModeWidgets();
    }

    private void adopt(VariationGrid.Tile tile) {
        HISTORY.commit(state());
        params = tile.params.copy();
        shownType = params.get(Params.TYPE);
        lastParams = params.copy();
        HISTORY.commit(state());
        sound(SoundEvents.UI_STONECUTTER_TAKE_RESULT, 1.15f, 0.7f);
        gridMode = false;
        if (tile.building != null) {
            dirty = false;
            generation++; // whatever is still generating must not replace it
            pending = null;
            showBuilding(tile.building);
        } else {
            paramsChanged();
        }
        rememberScroll();
        rebuildWidgets();
    }

    private void placeHere() {
        Minecraft mc = Minecraft.getInstance();
        if (!canPlaceOnServer(mc)) {
            return;
        }
        // Still generating: build (or ask) once the building is ready.
        if (building == null || dirty || pending != null && !pending.isDone()) {
            buildWhenReady = true;
            return;
        }
        // Something this big is better pasted from a schematic: ask first, but let them build it.
        if (BigBuildScreen.isBig(building.volume())) {
            minecraft.setScreenAndShow(new BigBuildScreen(this, building.volume(), this::sendBuild, () -> {
                minecraft.setScreenAndShow(this);
                openSave();
            }));
            return;
        }
        sendBuild();
    }

    private void sendBuild() {
        Minecraft mc = Minecraft.getInstance();
        if (!canPlaceOnServer(mc)) {
            return;
        }
        sound(SoundEvents.DEEPSLATE_BRICKS.placeSound().orElseThrow(), 0.7f, 1.0f);
        ClientPlayNetworking.send(new PlaceBuildingPayload(params.encode(), buildTarget(mc, params.get(Params.TYPE).harbour()), mc.player.getDirection().get2DDataValue(), label(), ClientPrefs.fitGround));
        GhostPlacement.stop(); // a spot kept for this building is not one for the next
        onClose();
    }

    /** Back to the world with a ghost of this building to position before building it. */
    private void placeGhost() {
        if (!canPlaceOnServer(Minecraft.getInstance())) {
            return;
        }
        lastParams = params.copy(); // the way back to the generator leads to this very building
        GhostPlacement.start(params, label(), displayName());
        onClose();
        minecraft.setScreenAndShow(null); // the world, even if another screen opened this one
    }

    /**
     * The block the crosshair is on (the west door's threshold goes on the face you look at),
     * else the player's feet. Docks, ships and yards go on the water instead of the bed below it. The church is built facing away from the player.
     */
    private static BlockPos buildTarget(Minecraft mc, boolean water) {
        BlockPos aimed = aimed(mc, water);
        return aimed != null ? aimed : lifted(mc, mc.player.blockPosition(), water);
    }

    /** As {@link #buildTarget}, but null when looking at nothing. */
    static BlockPos aimed(Minecraft mc, boolean water) {
        return mc.player.pick(128, 0, water) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? lifted(mc, hit.getBlockPos().relative(hit.getDirection()), water) : null;
    }

    /** The surface first, then the player's own offset, so that a ship can be sunk or raised on purpose. */
    private static BlockPos lifted(Minecraft mc, BlockPos p, boolean water) {
        return (water ? io.github.tjhgibbs.capella.mod.CapellaMod.surface(mc.level, p) : p).above(ClientPrefs.yOffset);
    }

    private void openSave() {
        List<SaveScreen.Item> items = new ArrayList<>();
        String name;
        List<VariationGrid.Tile> picked = !gridMode ? List.of() : grid.picked().isEmpty() ? grid.tiles() : grid.picked();
        if (!picked.isEmpty()) {
            picked.forEach(t -> items.add(new SaveScreen.Item(t.params, t.building)));
            name = MyPresets.fileName(presetId) + "_set";
        } else {
            // While the next one is generating, the one on screen still has the old settings: Save then makes its own.
            items.add(new SaveScreen.Item(params.copy(), building != null && building.params().equals(params) ? building : null));
            name = MyPresets.fileName(presetId) + "_" + params.seed();
        }
        minecraft.setScreenAndShow(new SaveScreen(this, items, name, msg -> {
            toast = msg;
            toastUntil = System.currentTimeMillis() + 5000;
        }, this::onClose));
    }

    // ---- generation & preview --------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        boolean available = canPlaceOnServer(Minecraft.getInstance());
        if (buildButton != null && buildButton.active != available) {
            buildButton.active = available;
            updateYOffset();
        }
        boolean idle = pending == null || pending.isDone();
        if (dirty && idle && System.currentTimeMillis() - changedAt >= DEBOUNCE_MS) {
            dirty = false;
            HISTORY.commit(state());
            updateModeWidgets();
            int gen = ++generation;
            pending = Generation.generate(params.copy()).whenComplete((t, err) -> Minecraft.getInstance().execute(() -> {
                if (gen != generation || closed) {
                    return;
                }
                if (err != null) {
                    toast = Component.translatable("capella.msg.failed", String.valueOf(err.getMessage()));
                    toastUntil = System.currentTimeMillis() + 5000;
                    return;
                }
                showBuilding(t);
            }));
        }
    }

    private void showBuilding(GeneratedBuilding t) {
        building = t;
        if (previousViews != null) {
            previousViews.close();
        }
        previousViews = views;
        views = new BuildingViews(t, viewWidth(), viewHeight());
        views.request(angle, turn);
        if (lookedAround) {
            views.prefetch(angle, turn);
        }
        updateModeWidgets();
        if (buildWhenReady && !dirty) {
            buildWhenReady = false;
            placeHere();
        }
    }

    /** Preview resolution in physical pixels, so the image is crisp at any GUI scale. */
    private int viewWidth() {
        return (int) Math.min(512, Math.max(32, previewW() * Minecraft.getInstance().getWindow().getGuiScale()));
    }

    private int viewHeight() {
        return (int) Math.min(512, Math.max(32, imageH() * Minecraft.getInstance().getWindow().getGuiScale()));
    }

    private void closeViews() {
        if (views != null) {
            views.close();
            views = null;
        }
        if (previousViews != null) {
            previousViews.close();
            previousViews = null;
        }
    }

    private int[] tileSize() {
        int cols = cols();
        int rows = (VARIATIONS + cols - 1) / cols;
        return new int[]{(previewW() - (cols - 1) * 3) / cols, (imageH() - (rows - 1) * 3) / rows};
    }

    private int cols() {
        return previewW() >= imageH() * 1.1 ? 3 : 2;
    }

    // ---- rendering & input -----------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        // Panels behind the lists, sky behind the building.
        g.fill(PAD - 1, bodyTop() - 1, PAD + leftW() + 1, bodyBottom() + 1, 0x80000000);
        g.fill(rightX() - 1, bodyTop() - 1, rightX() + rightW() + 1, bodyBottom() + 1, 0x80000000);
        int px = previewX(), py = bodyTop(), pw = previewW(), ph = previewH();
        g.fillGradient(px, py, px + pw, py + ph, SKY_TOP, SKY_BOTTOM);
        g.outline(px - 1, py - 1, pw + 2, ph + 2, 0xFF000000);

        g.text(font, Component.translatable("capella.label.settings"), rightX() + 3, bodyTop() + 2, 0xFFFFD866);
        if (gridMode) {
            extractGrid(g, g.mouseX(), g.mouseY());
        } else {
            extractSingle(g);
        }
        presets.extract(g, font);
        settings.extract(g, font);
        super.extractRenderState(g);

        if (System.currentTimeMillis() < toastUntil) {
            int tw = font.width(toast) + 10;
            int tx = px + (pw - tw) / 2, ty = imageY() + imageH() - 16;
            g.fill(tx, ty, tx + tw, ty + 14, 0xC0000000);
            g.centeredText(font, toast, px + pw / 2, ty + 3, 0xFFFFFFFF);
        }
    }

    private void extractSingle(GuiGraphicsExtractor g) {
        int px = previewX(), pw = previewW();
        // The preset's name, or the building type once the type has been changed away from the preset's.
        String name = displayName().getString();
        boolean busy = dirty || pending != null && !pending.isDone();
        String info = "";
        if (building != null) {
            var v = building.volume();
            // Footprint, then height; the block count only when there is room for it.
            String size = Component.translatable("capella.info.size", v.width, v.length, v.height).getString();
            String full = size + " · " + Component.translatable("capella.info.blocks", String.format(Locale.ROOT, "%,d", v.blockCount())).getString();
            info = font.width(name) + font.width(full) + 16 <= pw ? full : size;
        }
        int infoW = font.width(info);
        int room = pw - infoW - 12;
        String label = font.width(name) <= room ? name : font.plainSubstrByWidth(name, room - font.width("…")) + "…";
        g.text(font, label, px + 4, bodyTop() + 3, INK, false);
        g.text(font, info, px + pw - 4 - infoW, bodyTop() + 3, INK_SOFT, false);
        boolean drawn = views != null && views.draw(g, angle, turn, px, imageY(), pw, imageH());
        if (drawn && previousViews != null) {
            previousViews.close();
            previousViews = null;
        } else if (!drawn && previousViews != null) {
            previousViews.draw(g, angle, turn, px, imageY(), pw, imageH());
        }
        if (busy || !drawn) {
            Component msg = Component.translatable("capella.msg.generating");
            int mw = font.width(msg) + 10, mx = px + (pw - mw) / 2, my = imageY() + 2;
            g.fill(mx, my, mx + mw, my + 13, 0x90000000);
            g.centeredText(font, msg, px + pw / 2, my + 3, 0xFFFFFFFF);
        }
    }

    private void extractGrid(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int px = previewX(), pw = previewW();
        g.text(font, font.plainSubstrByWidth(Component.translatable("capella.hint.grid").getString(), pw - 8), px + 4, bodyTop() + 3, INK_SOFT, false);
        List<VariationGrid.Tile> tiles = grid.tiles();
        for (int i = 0; i < tiles.size(); i++) {
            int[] r = tileRect(i);
            VariationGrid.Tile t = tiles.get(i);
            boolean hover = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + r[3];
            g.fill(r[0], r[1], r[0] + r[2], r[1] + r[3], hover ? 0x30FFFFFF : 0x18000000);
            if (t.ready()) {
                t.texture.draw(g, r[0], r[1], r[2], r[3]);
            } else {
                g.centeredText(font, Component.literal("…"), r[0] + r[2] / 2, r[1] + r[3] / 2 - 4, INK_SOFT);
            }
            if (t.picked) {
                g.outline(r[0], r[1], r[2], r[3], 0xFFFFC21A);
                g.outline(r[0] + 1, r[1] + 1, r[2] - 2, r[3] - 2, 0xFFFFC21A);
                g.fill(r[0] + r[2] - 11, r[1] + 2, r[0] + r[2] - 2, r[1] + 11, 0xFFFFC21A);
                g.text(font, "✔", r[0] + r[2] - 10, r[1] + 3, 0xFF000000, false);
            } else if (hover) {
                g.outline(r[0], r[1], r[2], r[3], 0xFFFFFFFF);
            }
        }
    }

    private int[] tileRect(int i) {
        int cols = cols();
        int[] size = tileSize();
        int c = i % cols, r = i / cols;
        return new int[]{previewX() + c * (size[0] + 3), imageY() + r * (size[1] + 3), size[0], size[1]};
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (gridMode) {
            List<VariationGrid.Tile> tiles = grid.tiles();
            for (int i = 0; i < tiles.size(); i++) {
                int[] r = tileRect(i);
                if (event.x() >= r[0] && event.x() < r[0] + r[2] && event.y() >= r[1] && event.y() < r[1] + r[3]) {
                    VariationGrid.Tile t = tiles.get(i);
                    if (event.hasShiftDown() || event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
                        t.picked = !t.picked;
                        sound(SoundEvents.UI_BUTTON_CLICK, t.picked ? 1.2f : 0.9f, 0.5f);
                        updateModeWidgets();
                    } else {
                        adopt(t);
                    }
                    return true;
                }
            }
        } else if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && overImage(event.x(), event.y())) {
            draggingView = true;
            dragX = 0;
            dragY = 0;
            return true;
        }
        return false;
    }

    private boolean overImage(double x, double y) {
        return x >= previewX() && x < previewX() + previewW() && y >= imageY() && y < imageY() + imageH();
    }

    /** Dragging the building turns it: sideways an eighth at a time, up and down through the three heights. */
    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingView) {
            return super.mouseDragged(event, dx, dy);
        }
        dragX += dx;
        dragY += dy;
        while (Math.abs(dragX) >= DRAG_STEP) {
            int way = dragX > 0 ? 1 : -1;
            dragX -= way * DRAG_STEP;
            dragY = 0; // a sideways drag that wobbles should not tilt as well
            turn(way);
        }
        if (Math.abs(dragY) >= DRAG_STEP) {
            // Pulling the building down tips its top towards the viewer.
            BuildingViews.Angle next = TILT.get(Math.clamp(TILT.indexOf(angle) + (dragY > 0 ? 1 : -1), 0, TILT.size() - 1));
            dragY = 0;
            dragX = 0;
            if (next != angle) setAngle(next);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingView = false;
        return super.mouseReleased(event);
    }

    /** Ctrl+Z undoes, Ctrl+Y or Ctrl+Shift+Z redoes (Cmd on a Mac). */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.hasControlDownWithQuirk()) {
            // The letter on the key, which is not where InputConstants says: Z and Y trade places on some keyboards.
            int key = event.shortcutKey();
            if (key == 'z' || key == 'y') {
                stepHistory(key == 'z' && !event.hasShiftDown());
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        if (overYStepper(x, y)) {
            if (buildButton.active && scrollY != 0) setYOffset(ClientPrefs.yOffset + (scrollY > 0 ? 1 : -1));
            return true;
        }
        if (presets.contains(x, y) && presets.mouseScrolled(scrollY)) {
            return true;
        }
        if (settings.contains(x, y)) {
            // The wheel always scrolls the panel; it never cycles a button the list scrolls past.
            settings.mouseScrolled(scrollY);
            return true;
        }
        if (!gridMode && scrollY != 0 && overImage(x, y)) {
            turn(scrollY > 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        closed = true;
        closeViews();
        grid.close();
        rememberScroll();
        minecraft.setScreenAndShow(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
