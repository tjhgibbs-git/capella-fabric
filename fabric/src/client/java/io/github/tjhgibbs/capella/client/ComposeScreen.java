package io.github.tjhgibbs.capella.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Door;
import io.github.tjhgibbs.capella.core.compose.Doors;
import io.github.tjhgibbs.capella.core.compose.JsonOut;
import io.github.tjhgibbs.capella.core.compose.Link;
import io.github.tjhgibbs.capella.core.compose.Piece;
import io.github.tjhgibbs.capella.core.compose.Project;
import io.github.tjhgibbs.capella.core.compose.Socket;
import io.github.tjhgibbs.capella.core.compose.Sockets;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Compose mode: an editor laid over the live world. The world stays in view and the player keeps flying (the usual
 * movement keys; drag with the right button to look), while the mouse picks, places, drags and joins buildings.
 *
 * <pre>
 * +----------------------------------------------------------------------+
 * | Castle ▾  [Select][Add][Connect][Doors]  Building 40%  [<][>] [Done]  |
 * +-----------+--------------------------------------------+--------------+
 * | what the  |                                            | the selected |
 * | tool      |             the world itself               | thing's      |
 * | offers    |                                            | settings     |
 * +-----------+--------------------------------------------+--------------+
 * | what the mouse does now                                               |
 * +----------------------------------------------------------------------+
 * </pre>
 */
public final class ComposeScreen extends Screen {
    enum Tool { SELECT, ADD, CONNECT, DOORS }

    private static final int TOP = 24, FOOT = 15, ROW = 20, PAD = 4, UNDO = 32;
    private static final int PANEL = 0xB4101418, LINE = 0x40FFFFFF, GOLD = 0xFFFFD866, GREY = 0xFFB8B8B8, AMBER = 0xFFFFB347, RED = 0xFFFF6B5E;
    private static final int BLUE = 0xFF59B7FF, GREEN = 0xFF7BE08A;
    private static final double REACH = 512;
    /** Quiet time after the last touch of a setting before it is built. */
    private static final long SETTLE_MS = 220;

    // Remembered while the game runs, so the editor comes back as it was left.
    private static Tool tool = Tool.SELECT;
    private static int selected;
    private static Link.Kind kind = Link.Kind.GALLERY;
    private static int leftScroll;
    /** What a click on a wall adds with the door tool. */
    private static Door.Kind doorKind = Door.Kind.SINGLE;
    private static boolean doorBalcony;

    private final Screen parent;
    private final ScrollColumn left = new ScrollColumn(), right = new ScrollColumn();
    private Button undo, redo;

    /** The building in hand (tool ADD), or the one being dragged. */
    private Piece held;
    private boolean dragging;
    /** Whether the building in hand is over land. */
    private boolean landed;
    private int grabX, grabZ;
    private Piece pressed;
    private double pressX, pressY;
    /** The first end of a new link. */
    private Link.End from;
    /** A link being given a new end: its id, or 0. */
    private boolean looking;
    private Hover hover = Hover.NONE;

    /** The selected thing as edited here, ahead of the server by {@link #SETTLE_MS} at most. */
    private Piece piece;
    private Link link;
    private BuildingParams params;
    private long touchedAt;
    private boolean rebuild;
    /** Whether the widgets there now are the ones for an open project. */
    private boolean built;

    private Component toast = Component.empty();
    private int toastColour;
    private long toastUntil;
    private boolean hidHud;
    private final List<KeyMapping> flying = new ArrayList<>();

    /** What the mouse is over. A socket, a door or a building, and always the ground behind if there is any. */
    private record Hover(int piece, int link, Socket socket, Doors.Mark door, BlockPos ground) {
        static final Hover NONE = new Hover(0, 0, null, null, null);
    }

    /** The door picked with the door tool, in the selected building: the change made to it if there is one, and its own place if it came with the building. */
    private record Pick(int change, Door.Spot was) {
    }

    private Pick pick;
    /** A door held down by the mouse, and whether it is being dragged. */
    private Doors.Mark pressedDoor;
    private boolean draggingDoor;
    /** Where the door in hand would go; null off any wall. */
    private DoorFitter.Place place;

    public ComposeScreen(Screen parent) {
        super(Component.translatable("capella.compose.title"));
        this.parent = parent;
    }

    private static Component tr(String key, Object... args) {
        return Component.translatable("capella.compose." + key, args);
    }

    private static Tooltip tip(String key) {
        return Tooltip.create(tr(key));
    }

    private static String low(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    static Component nameOf(Piece p) {
        if (!p.name.isEmpty()) return Component.literal(p.name);
        Presets.Preset preset = p.preset.isEmpty() ? null : Presets.get(p.preset);
        if (preset != null) return Component.translatableWithFallback("capella.preset." + preset.id(), preset.name());
        return Component.translatable("capella.value.type." + low(p.type()));
    }

    // ---- Coming and going ------------------------------------------------------------------------

    @Override
    public void added() {
        super.added();
        Minecraft mc = Minecraft.getInstance();
        if (!mc.gui.hud.isHidden()) {
            mc.gui.hud.toggle();
            hidHud = true;
        }
        if (mc.player != null && mc.player.getAbilities().mayfly && !mc.player.getAbilities().flying) {
            mc.player.getAbilities().flying = true;
            mc.player.onUpdateAbilities();
        }
        ComposeClient.op("open");
    }

    @Override
    public void removed() {
        flush();
        for (KeyMapping k : flying) k.setDown(false);
        flying.clear();
        Minecraft mc = Minecraft.getInstance();
        if (hidHud && mc.gui.hud.isHidden()) mc.gui.hud.toggle();
        hidHud = false;
        super.removed();
    }

    @Override
    public void onClose() {
        ComposeClient.op("close");
        Minecraft.getInstance().setScreenAndShow(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The world is the background. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
    }

    void problem(String key) {
        toast(tr("error." + key), RED);
        if (piece != null || link != null) load();
        rebuild = true;
    }

    private void toast(Component c, int colour) {
        toast = c;
        toastColour = colour;
        toastUntil = System.currentTimeMillis() + 3500;
    }

    /** New state from the server. */
    void updated(int select) {
        if (select != 0) {
            selected = select;
            if (tool == Tool.CONNECT) from = null;
        }
        if (touchedAt == 0) load();
        rebuild = true;
    }

    /** Takes the selected thing's settings from the project. */
    private void load() {
        piece = null;
        link = null;
        params = null;
        if (ComposeClient.project != null && selected != 0) load(ComposeClient.project);
        if (piece == null) {
            // It went while one of its doors was in hand.
            pressedDoor = null;
            draggingDoor = false;
            place = null;
        }
    }

    private void load(Project project) {
        Piece p = project.piece(selected);
        Link k = project.link(selected);
        if (p != null) {
            piece = p.copy();
            params = p.building();
        } else if (k != null) link = k.copy();
        else selected = 0;
    }

    private void select(int id) {
        flush();
        rebuild = true;
        // What is here may be newer than what the server has answered with so far.
        if (selected == id && (piece != null || link != null)) return;
        if (selected != id) {
            pick = null;
            selected = id;
            right.scroll(0);
        }
        load();
    }

    private void setTool(Tool t) {
        tool = t;
        from = null;
        pick = null;
        place = null;
        if (t != Tool.ADD) held = null;
        leftScroll = 0;
        rebuild = true;
    }

    /** A setting was touched: build it once the hand rests. */
    private void touched() {
        touchedAt = System.currentTimeMillis();
    }

    private void flush() {
        if (touchedAt == 0) return;
        touchedAt = 0;
        if (piece != null) {
            if (params != null) piece.params = params.encode();
            ComposeClient.put(piece);
        } else if (link != null) ComposeClient.put(link);
    }

    @Override
    public void tick() {
        super.tick();
        if (touchedAt != 0 && System.currentTimeMillis() - touchedAt > SETTLE_MS && !isDragging()) flush();
        if (stale()) rebuildWidgets();
    }

    /**
     * Widgets stay while the mouse is down, or a slider would be gone from under it. Not when a project was opened or closed:
     * the answer to "New project" comes while its button is still held, and without a rebuild there is no undo button to draw.
     */
    private boolean stale() {
        return built != (ComposeClient.project != null) || rebuild && !isDragging() && !dragging && pressedDoor == null;
    }

    // ---- Layout ----------------------------------------------------------------------------------

    private int leftW() {
        return Math.clamp(width / 4, 100, 150);
    }

    private int rightW() {
        return Math.clamp(width * 3 / 10, 128, 190);
    }

    private boolean inspecting() {
        return tool == Tool.DOORS ? picked() != null : piece != null || link != null;
    }

    private int panelBottom() {
        return height - FOOT - PAD;
    }

    @Override
    protected void init() {
        rebuild = false;
        built = ComposeClient.project != null;
        left.clear();
        right.clear();
        if (ComposeClient.ready && ComposeClient.project == null) {
            topBar();
            welcome();
            return;
        }
        load0();
        topBar();
        buildLeft();
        if (inspecting()) buildRight();
    }

    private void load0() {
        if (touchedAt == 0) load();
    }

    private void topBar() {
        boolean open = ComposeClient.project != null;
        int y = 2, h = 20, right = width - PAD;
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(right - 40, y, 40, h).build());
        if (!open) return;
        redo = addRenderableWidget(Button.builder(tr("redo.short"), b -> ComposeClient.op("redo")).bounds(right - 42 - UNDO, y, UNDO, h).tooltip(tip("redo")).build());
        undo = addRenderableWidget(Button.builder(tr("undo.short"), b -> ComposeClient.op("undo")).bounds(right - 43 - 2 * UNDO, y, UNDO, h).tooltip(tip("undo")).build());
        int nameW = Math.min(leftW(), 110);
        String name = ComposeClient.project.name;
        if (font.width(name) > nameW - 18) name = font.plainSubstrByWidth(name, nameW - 24) + "…";
        addRenderableWidget(Button.builder(Component.literal(name + " ▾"), b -> projects()).bounds(PAD, y, nameW, h).tooltip(tip("projects.tip")).build());
        int tw = toolW(nameW), x = PAD + nameW + 6;
        for (Tool t : Tool.values()) {
            Button b = Button.builder(tr("tool." + low(t)), w -> setTool(t)).bounds(x, y, tw, h).tooltip(tip("tool." + low(t) + ".tip")).build();
            b.setOverrideRenderHighlightedSprite(() -> tool == t);
            addRenderableWidget(b);
            x += tw + 1;
        }
    }

    private int toolW(int nameW) {
        return Math.clamp((width - nameW - 177) / Tool.values().length, 36, 62);
    }

    private void projects() {
        flush();
        Minecraft.getInstance().setScreenAndShow(new ComposeProjectsScreen(this));
    }

    private void welcome() {
        int w = 200, x = (width - w) / 2, y = height / 2 + 8;
        addRenderableWidget(Button.builder(tr("projects.new"), b -> ComposeClient.send(new JsonOut().put("op", "new").put("name", tr("projects.default").getString())))
                .bounds(x, y, w, 20).build());
        if (!ComposeClient.projects.isEmpty()) {
            addRenderableWidget(Button.builder(tr("projects.open"), b -> projects()).bounds(x, y + 24, w, 20).build());
        }
    }

    private void row(ScrollColumn c, AbstractWidget w, int h) {
        c.add(addRenderableWidget(w), h);
    }

    private void buildLeft() {
        left.bounds(PAD + 3, TOP + PAD + 3, leftW() - 5, panelBottom() - TOP - PAD - 5);
        int w = left.innerWidth();
        switch (tool) {
            case SELECT -> {
                if (ComposeClient.project == null) break;
                if (!ComposeClient.project.pieces.isEmpty()) left.header(tr("list.buildings"));
                for (Piece p : ComposeClient.project.pieces) {
                    Component label = p.locked ? Component.empty().append(nameOf(p)).append(" ⚿") : nameOf(p);
                    row(left, new ListRow(label, w, () -> selected == p.id, () -> select(p.id)), ListRow.HEIGHT);
                }
                if (!ComposeClient.project.links.isEmpty()) left.header(tr("list.links"));
                for (Link k : ComposeClient.project.links) {
                    ComposeClient.LinkInfo i = ComposeClient.links.get(k.id);
                    Component label = i != null && !i.problem().isEmpty() ? Component.literal("⚠ ").append(tr("kind." + low(k.kind))) : tr("kind." + low(k.kind));
                    row(left, new ListRow(label, w, () -> selected == k.id, () -> select(k.id)), ListRow.HEIGHT);
                }
            }
            case ADD -> {
                BuildingParams mine = GeneratorScreen.current();
                if (mine != null) {
                    ListRow own = new ListRow(tr("add.mine"), w, () -> held != null && held.preset.isEmpty(), () -> hold("", mine));
                    own.setTooltip(tip("add.mine.tip"));
                    row(left, own, ListRow.HEIGHT);
                }
                Map<Params.Group, List<Presets.Preset>> groups = new EnumMap<>(Params.Group.class);
                for (Presets.Preset p : Presets.all()) groups.computeIfAbsent(p.params(1).get(Params.TYPE).group, g -> new ArrayList<>()).add(p);
                groups.forEach((g, all) -> {
                    // Links do a bridge's job here, and fit themselves.
                    if (g == Params.Group.BRIDGES) return;
                    row(left, new GroupHeader(Component.translatable("capella.group." + low(g)), all.size(), w,
                            () -> !ClientPrefs.collapsed.contains(g), () -> fold(g)), GroupHeader.HEIGHT);
                    if (ClientPrefs.collapsed.contains(g)) return;
                    for (Presets.Preset p : all) {
                        ListRow r = new ListRow(Component.translatableWithFallback("capella.preset." + p.id(), p.name()), w,
                                () -> held != null && held.preset.equals(p.id()), () -> hold(p.id(), p.params(1 + (long) (Math.random() * 1_000_000))));
                        r.setTooltip(Tooltip.create(Component.translatableWithFallback("capella.preset." + p.id() + ".desc", p.description())));
                        row(left, r, ListRow.HEIGHT);
                    }
                });
            }
            case CONNECT -> {
                for (Link.Kind k : Link.Kind.values()) {
                    ListRow r = new ListRow(tr("kind." + low(k)), w, () -> kind == k, () -> kind = k);
                    r.setTooltip(tip("kind." + low(k) + ".tip"));
                    row(left, r, ListRow.HEIGHT);
                }
            }
            case DOORS -> {
                left.header(tr("doors.add"));
                for (Door.Kind k : Door.Kind.values()) {
                    ListRow r = new ListRow(tr("door.kind." + low(k)), w, () -> doorKind == k, () -> doorKind = k);
                    r.setTooltip(tip("door.kind." + low(k) + ".tip"));
                    row(left, r, ListRow.HEIGHT);
                }
                row(left, CycleButton.onOffBuilder(doorBalcony).withTooltip(v -> tip("door.balcony.tip"))
                        .create(0, 0, w, ROW - 2, tr("door.balcony"), (b, v) -> doorBalcony = v), ROW);
                ComposeClient.PieceInfo i = piece == null ? null : ComposeClient.pieces.get(piece.id);
                if (i == null) break;
                left.header(tr("doors.of", nameOf(piece)));
                for (Doors.Mark m : i.doors()) {
                    row(left, new ListRow(doorName(m), w, () -> m.equals(picked()), () -> pick(m)), ListRow.HEIGHT);
                }
                if (!piece.doors.isEmpty() && !piece.locked) {
                    row(left, button("doors.reset", () -> {
                        piece.doors.clear();
                        pick = null;
                        touched();
                        rebuild = true;
                    }), ROW);
                    fixWidths(w);
                }
            }
        }
        left.scroll(leftScroll);
        left.layout();
    }

    private void fold(Params.Group g) {
        if (!ClientPrefs.collapsed.remove(g)) ClientPrefs.collapsed.add(g);
        ClientPrefs.save();
        rebuild = true;
    }

    private void hold(String preset, BuildingParams p) {
        int turns = held == null ? facing() : held.turns;
        held = Piece.of(preset, p);
        held.turns = turns;
        selected = 0;
        load();
        rebuild = true;
    }

    /** Buildings start with their front toward the player. */
    private int facing() {
        var player = Minecraft.getInstance().player;
        return player == null ? 0 : io.github.tjhgibbs.capella.core.BuildingGenerator.turnsFacing(player.getDirection().get2DDataValue());
    }

    private <E extends Enum<E>> CycleButton<E> cycle(String key, E value, E[] values, int w, Consumer<E> set) {
        return CycleButton.builder((E v) -> tr(key + "." + low(v)), value).withValues(values)
                .withTooltip(v -> Language.getInstance().has("capella.compose." + key + "." + low(v) + ".tip") ? tip(key + "." + low(v) + ".tip") : null)
                .create(0, 0, w, ROW - 2, tr(key), (b, v) -> {
                    set.accept(v);
                    touched();
                    rebuild = true;
                });
    }

    private void buildRight() {
        int x = width - rightW() - PAD;
        right.bounds(x + 3, TOP + PAD + headH() + 3, rightW() - 5, panelBottom() - TOP - PAD - headH() - 5);
        int w = right.innerWidth();
        if (tool == Tool.DOORS) doorSettings(w);
        else if (piece != null) pieceSettings(w);
        else linkSettings(w);
        right.layout();
    }

    /** The inspector's heading: a name, a line of facts and any warning. */
    private int headH() {
        return 26 + warnings().size() * 10;
    }

    private List<FormattedCharSequence> warnings() {
        List<FormattedCharSequence> out = new ArrayList<>();
        int w = rightW() - 8;
        if (tool == Tool.DOORS) {
            Doors.Mark m = picked();
            if (m != null && !m.problem().isEmpty()) out.addAll(font.split(tr("door.problem." + m.problem()), w));
            return out;
        }
        if (link != null) {
            ComposeClient.LinkInfo i = ComposeClient.links.get(link.id);
            if (i != null && !i.problem().isEmpty()) out.addAll(font.split(tr("problem." + i.problem()), w));
        }
        if (piece != null) {
            ComposeClient.PieceInfo i = ComposeClient.pieces.get(piece.id);
            if (i != null && !i.notes().isEmpty()) out.addAll(font.split(tr("note.door"), w));
        }
        return out;
    }

    private void two(ScrollColumn c, int w, Button a, Button b) {
        c.add(addRenderableWidget(new Pair(w, a, b)), ROW);
    }

    private Button button(String key, Runnable run) {
        return Button.builder(tr(key), b -> run.run()).size(10, ROW - 2).tooltip(tip(key + ".tip")).build();
    }

    private void pieceSettings(int w) {
        if (piece.locked) {
            row(right, button("unlock", () -> lock(false)), ROW);
            right.header(tr("locked"));
            fixWidths(w);
            return;
        }
        two(right, w, button("rotate", () -> rotate(piece, true)), button("duplicate", this::duplicate));
        two(right, w, button("lock", () -> lock(true)), button("delete", this::delete));
        two(right, w, button("doors", () -> setTool(Tool.DOORS)), button("advanced", this::advanced));
        right.header(tr("ground"));
        boolean wall = piece.type().wall();
        Piece.Fit[] fits = Piece.drapes(piece.type()) ? Piece.Fit.values() : new Piece.Fit[]{Piece.Fit.TERRACE, Piece.Fit.FOUNDATION, Piece.Fit.FLOAT};
        row(right, cycle("fit", piece.fit, fits, w, v -> piece.fit = v), ROW);
        row(right, new Slide(w, -32, 64, piece.lift, v -> tr("lift", (v > 0 ? "+" : "") + v), v -> {
            if (!piece.autoY) piece.y += v - piece.lift;
            piece.lift = v;
        }, tip("lift.tip")), ROW);
        if (piece.fit == Piece.Fit.TERRACE) {
            row(right, new Slide(w, 0, 16, piece.margin, v -> tr("margin", v), v -> piece.margin = v, tip("margin.tip")), ROW);
            row(right, cycle("edge", piece.edge, Piece.Edge.values(), w, v -> piece.edge = v), ROW);
        }
        if (piece.fit != Piece.Fit.FLOAT) {
            row(right, cycle("base", piece.base, Piece.Base.values(), w, v -> piece.base = v), ROW);
            if (!wall) row(right, CycleButton.onOffBuilder(piece.steps).withTooltip(v -> tip("steps.tip")).create(0, 0, w, ROW - 2, tr("steps"), (b, v) -> {
                piece.steps = v;
                touched();
            }), ROW);
        }
        if (piece.fit == Piece.Fit.FLOAT && piece.type().group != Params.Group.SHIPS) {
            row(right, CycleButton.onOffBuilder(piece.stilts).withTooltip(v -> tip("stilts.tip")).create(0, 0, w, ROW - 2, tr("stilts"), (b, v) -> {
                piece.stilts = v;
                touched();
            }), ROW);
        }
        right.header(tr("building"));
        List<Param<?>> shown = new ArrayList<>(Params.basic(params.get(Params.TYPE)));
        for (Param<?> p : new Param<?>[]{Params.ROOFING, Params.FLOODLIGHTS}) if (!shown.contains(p) && Params.applies(p, params.get(Params.TYPE))) shown.add(p);
        for (Param<?> p : shown) {
            if (p == Params.TYPE || !ParamWidgets.shown(p, params)) continue;
            row(right, ParamWidgets.create(p, params, font, 0, 0, w, ROW - 2, () -> {
                touched();
                // Switching a gatehouse on brings its own settings with it, and another fountain its own sizes.
                if (p instanceof Param.Bool || p == Params.FOUNTAIN) rebuild = true;
            }), ROW);
        }
        row(right, button("reseed", () -> {
            params.seed(1 + (long) (Math.random() * 1_000_000_000));
            touched();
        }), ROW);
        fixWidths(w);
    }

    /** Opens the full editor, with every setting there is, on the selected building; and takes up what it is left as. */
    private void advanced() {
        flush();
        int id = piece.id;
        String was = piece.params;
        // A building that came from no preset is reset to, and named after, the first of its type.
        String preset = !piece.preset.isEmpty() && Presets.exists(piece.preset) ? piece.preset
                : Presets.all().stream().filter(p -> p.params(1).get(Params.TYPE) == piece.type()).map(Presets.Preset::id).findFirst().orElse("parish");
        Minecraft.getInstance().setScreenAndShow(new GeneratorScreen(this, preset, params, (chosen, b) -> {
            Piece now = ComposeClient.project == null ? null : ComposeClient.project.piece(id);
            if (now == null || b.encode().equals(was)) return;
            Piece p = now.copy();
            if (!chosen.equals(preset)) p.preset = chosen;
            p.become(b);
            // One that no longer looks for its own level stays at the one it has.
            ComposeClient.PieceInfo i = ComposeClient.pieces.get(id);
            if (now.autoY && !p.autoY && i != null) p.y = i.y();
            ComposeClient.put(p);
        }));
    }

    private void doorSettings(int w) {
        Doors.Mark m = picked();
        if (m == null) return;
        if (piece.locked) {
            row(right, button("unlock", () -> lock(false)), ROW);
            right.header(tr("locked"));
        } else if (m.gone()) {
            row(right, button("door.open", this::restoreDoor), ROW);
        } else {
            Door d = change(piece, m, false);
            row(right, button(m.was() != null ? "door.wall_up" : "door.remove", this::removeDoor), ROW);
            if (d != null && m.was() != null && !d.asBuilt()) row(right, button("door.back", this::restoreDoor), ROW);
            row(right, CycleButton.builder((Door.Kind k) -> tr("door.kind." + low(k)), d != null && d.kind != null ? d.kind : m.kind())
                    .withValues(Door.Kind.values()).withTooltip(k -> tip("door.kind." + low(k) + ".tip"))
                    .create(0, 0, w, ROW - 2, tr("door.kind"), (b, k) -> editDoor(o -> o.kind = k)), ROW);
            row(right, CycleButton.onOffBuilder(d != null && d.balcony).withTooltip(v -> tip("door.balcony.tip"))
                    .create(0, 0, w, ROW - 2, tr("door.balcony"), (b, v) -> editDoor(o -> o.balcony = v)), ROW);
        }
        fixWidths(w);
    }

    private void fixWidths(int w) {
        for (var c : children()) if (c instanceof Button b && b.getWidth() == 10) b.setWidth(w);
    }

    private void linkSettings(int w) {
        row(right, button("delete", this::delete), ROW);
        fixWidths(w);
        row(right, cycle("kind", link.kind, Link.Kind.values(), w, v -> {
            link.width = v.defaultWidth();
            link.kind = v;
        }), ROW);
        row(right, new Slide(w, 1, 6, link.width / 2, v -> tr("width", v * 2 + 1), v -> link.width = v * 2 + 1, null), ROW);
        if (link.kind == Link.Kind.WALL) row(right, new Slide(w, 4, 30, link.height, v -> tr("height", v), v -> link.height = v, tip("height.tip")), ROW);
        if (!link.kind.timber() || link.kind == Link.Kind.TRESTLE) {
            row(right, CycleButton.builder((Params.Stone v) -> Component.translatableWithFallback("capella.value.stone." + low(v), ParamWidgets.pretty(v.name())), link.stone)
                    .withValues(Params.Stone.values()).create(0, 0, w, ROW - 2, Component.translatable("capella.param.stone"), (b, v) -> {
                        link.stone = v;
                        touched();
                    }), ROW);
        }
        if (link.kind == Link.Kind.ARCADE || link.kind == Link.Kind.FLYING) {
            row(right, CycleButton.onOffBuilder(link.crenellated).create(0, 0, w, ROW - 2, tr("crenellated"), (b, v) -> {
                link.crenellated = v;
                touched();
            }), ROW);
        }
        if (link.kind == Link.Kind.GALLERY) row(right, choice(Params.ROOFING, Params.Roofing.values(), link.roofing, w, v -> link.roofing = v), ROW);
        if (link.kind != Link.Kind.ROPE && link.kind != Link.Kind.STEPS && link.kind != Link.Kind.FLYING) {
            row(right, choice(Params.FLOODLIGHTS, Params.Floodlights.values(), link.lights, w, v -> link.lights = v), ROW);
        }
        if (link.a.piece != 0 && link.b.piece != 0) row(right, button("repick", this::repick), ROW);
        fixWidths(w);
    }

    /** A link's own copy of a building setting, under the same names. */
    private <E extends Enum<E>> CycleButton<E> choice(Param.Choice<E> p, E[] values, E now, int w, java.util.function.Consumer<E> set) {
        return CycleButton.builder((E v) -> (Component) Component.translatableWithFallback("capella.value." + p.key() + "." + low(v), ParamWidgets.pretty(v.name())), now)
                .withValues(values).withTooltip(v -> Tooltip.create(Component.translatable("capella.param." + p.key() + ".desc")))
                .create(0, 0, w, ROW - 2, Component.translatable("capella.param." + p.key()), (b, v) -> {
                    set.accept(v);
                    touched();
                });
    }

    /** Two buttons side by side in one row of a column. */
    private final class Pair extends AbstractWidget {
        private final Button a, b;

        Pair(int w, Button a, Button b) {
            super(0, 0, w, ROW - 2, Component.empty());
            this.a = addRenderableWidget(a);
            this.b = addRenderableWidget(b);
            active = false;
        }

        private void place() {
            int half = (getWidth() - 2) / 2;
            a.setRectangle(half, getHeight(), getX(), getY());
            b.setRectangle(getWidth() - half - 2, getHeight(), getX() + half + 2, getY());
            a.setVisible(isVisible());
            b.setVisible(isVisible());
        }

        @Override
        public void setY(int y) {
            super.setY(y);
            place();
        }

        @Override
        public void setVisible(boolean v) {
            super.setVisible(v);
            place();
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput out) {
        }
    }

    private final class Slide extends AbstractSliderButton {
        private final int min, max;
        private final java.util.function.IntFunction<Component> text;
        private final java.util.function.IntConsumer set;

        Slide(int w, int min, int max, int value, java.util.function.IntFunction<Component> text, java.util.function.IntConsumer set, Tooltip tip) {
            super(0, 0, w, ROW - 2, Component.empty(), Math.clamp((value - min) / (double) (max - min), 0, 1));
            this.min = min;
            this.max = max;
            this.text = text;
            this.set = set;
            if (tip != null) setTooltip(tip);
            updateMessage();
        }

        private int current() {
            return (int) Math.round(min + value * (max - min));
        }

        @Override
        protected void updateMessage() {
            setMessage(text.apply(current()));
        }

        @Override
        protected void applyValue() {
            set.accept(current());
            touched();
        }
    }

    // ---- Doing things ----------------------------------------------------------------------------

    private void lock(boolean on) {
        flush();
        piece.locked = on;
        ComposeClient.put(piece);
    }

    private void delete() {
        touchedAt = 0;
        if (selected != 0) ComposeClient.remove(selected);
        select(0);
    }

    private void duplicate() {
        if (piece == null) return;
        flush();
        held = piece.copy();
        held.id = 0;
        held.locked = false;
        tool = Tool.ADD;
        select(0);
    }

    // ---- Doors -----------------------------------------------------------------------------------

    private static Component doorName(Doors.Mark m) {
        Component c = tr("door.row", m.gone() ? tr("door.gone") : tr("door.kind." + low(m.kind())), side(m), m.y());
        return m.problem().isEmpty() ? c : Component.literal("⚠ ").append(c);
    }

    private static Component side(Doors.Mark m) {
        return tr("side." + (m.dx() > 0 ? "east" : m.dx() < 0 ? "west" : m.dz() > 0 ? "south" : "north"));
    }

    private void pick(Doors.Mark m) {
        pick = new Pick(m.id(), m.was());
        rebuild = true;
    }

    /** The picked door as the server last had it; null if none is picked, or it is not built yet. */
    private Doors.Mark picked() {
        ComposeClient.PieceInfo i = pick == null || piece == null ? null : ComposeClient.pieces.get(piece.id);
        if (i == null) return null;
        for (Doors.Mark m : i.doors()) if (m.id() == pick.change && m.id() != 0) return m;
        for (Doors.Mark m : i.doors()) if (m.was() != null && m.was().equals(pick.was)) return m;
        return null;
    }

    /** What has been changed about a door of a piece, or with {@code make} a new change that changes nothing yet. */
    private static Door change(Piece p, Doors.Mark m, boolean make) {
        for (Door d : p.doors) if (d.id == m.id() || d.was != null && d.was.equals(m.was())) return d;
        if (!make) return null;
        Door d = new Door();
        d.was = d.at = m.was();
        d.kind = null;
        return p.add(d);
    }

    private void editDoor(Consumer<Door> with) {
        Doors.Mark m = picked();
        if (m == null) return;
        if (piece.locked) {
            toast(tr("error.locked"), RED);
            return;
        }
        Door d = change(piece, m, true);
        with.accept(d);
        pick = new Pick(d.id, d.was);
        // Nothing left to say about it.
        if (d.was == null && d.at == null || d.asBuilt() && !d.balcony) piece.doors.remove(d);
        touched();
    }

    private void removeDoor() {
        editDoor(d -> d.at = null);
        rebuild = true;
    }

    private void restoreDoor() {
        editDoor(d -> {
            d.at = d.was;
            d.kind = null;
            d.balcony = false;
        });
        rebuild = true;
    }

    private void addDoor(DoorFitter.Place at) {
        select(at.piece());
        if (piece == null) return;
        if (piece.doors.size() >= Piece.MAX_DOORS) {
            toast(tr("door.problem.many"), RED);
            return;
        }
        Door d = new Door();
        d.at = at.spot();
        d.kind = at.kind();
        d.balcony = doorBalcony;
        piece.add(d);
        pick = new Pick(d.id, null);
        touched();
    }

    /** The building without one of its doors, which is what that door is moved about on. */
    private static Piece without(Piece p, Doors.Mark m) {
        Piece q = p.copy();
        Door d = change(q, m, true);
        d.at = null;
        if (d.was == null) q.doors.remove(d);
        return q;
    }

    /** Where a door goes for a point on the screen. {@code moving} is one being dragged, which stays on its building. */
    private DoorFitter.Place placeAt(double mx, double my, Doors.Mark moving) {
        if (!overWorld(mx, my)) return null;
        BlockHitResult r = look(mx, my, null, false);
        if (r == null) return null;
        int id = pieceAt(r.getBlockPos());
        if (id == 0 || moving != null && id != selected) return null;
        Piece p = id == selected && piece != null ? piece : ComposeClient.project.piece(id);
        ComposeClient.PieceInfo i = ComposeClient.pieces.get(id);
        if (p == null || p.locked) return null;
        Piece bare = moving == null ? p : without(p, moving);
        DoorFitter f = DoorFitter.of(bare, i);
        if (f == null) return null;
        return f.aim(bare, i, camera().position(), r, moving == null ? doorKind : kindOf(moving));
    }

    private Door.Kind kindOf(Doors.Mark m) {
        Door d = change(piece, m, false);
        return d != null && d.kind != null ? d.kind : m.kind();
    }

    private void moveDoor(DoorFitter.Place to) {
        Door.Kind k = to.kind();
        editDoor(d -> {
            d.at = to.spot();
            if (d.kind == null) d.kind = k;
        });
    }

    /** Whether the server may not have built the last change to the selected building yet. */
    private boolean ahead() {
        Piece there = ComposeClient.project == null ? null : ComposeClient.project.piece(piece.id);
        return there != null && (ComposeClient.busy || !there.look().equals(piece.look()));
    }

    /** Where a door of the selected building is, or will be once the server has built the last change to it. */
    private BlockPos spot(Doors.Mark m, DoorFitter f, ComposeClient.PieceInfo i) {
        Door d = f != null && ahead() ? change(piece, m, false) : null;
        return d == null || d.at == null ? new BlockPos(m.x(), m.y(), m.z()) : f.world(piece, i, d.at);
    }

    /** Moves the picked door along its wall, or to the next floor up or down. */
    private void nudgeDoor(int dx, int dz, int up, int by) {
        Doors.Mark m = picked();
        if (m == null || m.gone()) return;
        if (piece.locked) {
            toast(tr("error.locked"), RED);
            return;
        }
        ComposeClient.PieceInfo i = ComposeClient.pieces.get(piece.id);
        Piece bare = without(piece, m);
        DoorFitter f = DoorFitter.now(bare, i);
        if (f == null) return;
        // From where the last key put it, which the server may not have built yet.
        BlockPos at = spot(m, f, i);
        int x = at.getX(), y = at.getY(), z = at.getZ();
        Direction side = Direction.getApproximateNearest(m.dx(), 0, m.dz());
        for (int k = up == 0 ? by : 3; k <= (up == 0 ? by + 12 : 18); k++) {
            DoorFitter.Place to = f.at(bare, i, new BlockPos(x + dx * k, y + (up == 0 ? 1 : up * k), z + dz * k), side, kindOf(m));
            if (to.spot() == null || to.dx() != m.dx() || to.dz() != m.dz()) continue;
            if (up == 0 ? to.y() != y || (to.x() - x) * dx + (to.z() - z) * dz <= 0 : (to.y() - y) * up <= 0) continue;
            moveDoor(to);
            return;
        }
        toast(tr("door.problem.end"), AMBER);
    }

    /** Turns a building about the middle of its footprint, so it stays where it is. */
    private void rotate(Piece p, boolean send) {
        Ghost now = Ghost.of(p.params, p.turns);
        int turns = p.turns + 1 & 3;
        if (now != null) {
            // The middle, turned a quarter clockwise with the building.
            int cx = -now.cz, cz = now.cx;
            p.x += now.cx - cx;
            p.z += now.cz - cz;
        }
        p.turns = turns;
        if (send) {
            touchedAt = 1;
            flush();
        }
    }

    private void nudge(int dx, int dz, int up) {
        if (piece == null || piece.locked) return;
        piece.x += dx;
        piece.z += dz;
        piece.lift = Math.clamp(piece.lift + up, -64, 128);
        if (!piece.autoY) piece.y += up;
        touched();
        if (up != 0) rebuild = true;
    }

    private void repick() {
        Socket[] s = pair(link.a.piece, link.b.piece, link.kind);
        if (s == null) {
            toast(tr("error.nopair"), RED);
            return;
        }
        link.a = Link.End.socket(link.a.piece, s[0].id());
        link.b = Link.End.socket(link.b.piece, s[1].id());
        touched();
    }

    private static Socket[] pair(int a, int b, Link.Kind kind) {
        ComposeClient.PieceInfo p = ComposeClient.pieces.get(a), q = ComposeClient.pieces.get(b);
        return p == null || q == null ? null : Composer.pair(p.sockets(), q.sockets(), kind);
    }

    /** What the mouse offers as an end for a link: a socket, a building (which picks its own), or the ground. */
    private Link.End endAt(Hover h) {
        if (h.socket != null) return Link.End.socket(h.piece, h.socket.id());
        if (h.piece != 0) return Link.End.socket(h.piece, "");
        return h.ground == null ? null : Link.End.ground(h.ground.getX(), h.ground.getY() + 1, h.ground.getZ());
    }

    private record Ends(Link.End a, Link.End b, Socket sa, Socket sb, String problem) {
    }

    /** Fills in whichever ends were left to be picked, with the best that fits the other. */
    private Ends settle(Link.End a, Link.End b) {
        if (a.piece != 0 && a.piece == b.piece) return new Ends(a, b, null, null, "same");
        List<Socket> as = options(a), bs = options(b);
        if (as != null && bs != null) {
            Socket[] best = Composer.pair(as, bs, kind);
            if (best == null) {
                String why = as.size() == 1 && bs.size() == 1 ? Composer.problem(kind, as.get(0), null, bs.get(0), null) : "nopair";
                return new Ends(a, b, as.isEmpty() ? null : as.get(0), bs.isEmpty() ? null : bs.get(0), why);
            }
            return new Ends(Link.End.socket(a.piece, best[0].id()), Link.End.socket(b.piece, best[1].id()), best[0], best[1], "");
        }
        if (as == null && bs == null) {
            return new Ends(a, b, null, null, Composer.problem(kind, null, new int[]{a.x, a.y, a.z}, null, new int[]{b.x, b.y, b.z}));
        }
        boolean first = as != null;
        Link.End ground = first ? b : a, on = first ? a : b;
        int[] g = {ground.x, ground.y, ground.z};
        Socket best = null;
        String why = "nopair";
        double cost = Double.MAX_VALUE;
        for (Socket s : first ? as : bs) {
            String bad = Composer.problem(kind, s, null, null, g);
            double d = Math.hypot(s.x() - g[0], s.z() - g[2]) + Math.abs(s.y() - g[1]) * 1.5 + (s.kind() == Socket.Kind.DOOR ? 0 : 6) + (bad.isEmpty() ? 0 : 10_000);
            if (d < cost) {
                cost = d;
                best = s;
                why = bad;
            }
        }
        if (best == null) return new Ends(a, b, null, null, why);
        Link.End e = Link.End.socket(on.piece, best.id());
        return first ? new Ends(e, b, best, null, why) : new Ends(a, e, null, best, why);
    }

    private static List<Socket> options(Link.End e) {
        if (e.piece == 0) return null;
        ComposeClient.PieceInfo i = ComposeClient.pieces.get(e.piece);
        if (i == null) return List.of();
        if (e.socket.isEmpty()) return i.sockets();
        Socket s = Sockets.resolve(i.sockets(), e.socket);
        return s == null ? List.of() : List.of(s);
    }

    private void join(Link.End end) {
        if (from == null) {
            from = end;
            return;
        }
        Ends e = settle(from, end);
        if (!e.problem.isEmpty()) {
            toast(tr("problem." + e.problem), RED);
            return;
        }
        Link k = new Link();
        k.kind = kind;
        k.width = kind.defaultWidth();
        k.a = e.a;
        k.b = e.b;
        k.seed = 1 + (long) (Math.random() * 1_000_000);
        for (Link.End q : new Link.End[]{e.a, e.b}) {
            Piece p = q.piece == 0 ? null : ComposeClient.project.piece(q.piece);
            if (p != null) {
                BuildingParams b = p.building();
                k.stone = b.get(Params.STONE);
                k.roofing = b.get(Params.ROOFING);
                k.lights = b.get(Params.FLOODLIGHTS);
                break;
            }
        }
        ComposeClient.put(k);
        from = null;
    }

    // ---- Mouse and world -------------------------------------------------------------------------

    private static Camera camera() {
        return Minecraft.getInstance().gameRenderer.mainCamera();
    }

    /** The direction into the world under a point on the screen. */
    private Vec3 ray(double mx, double my) {
        Camera c = camera();
        Matrix4f inv = c.getViewRotationProjectionMatrix(new Matrix4f()).invert();
        float nx = (float) (mx / width * 2 - 1), ny = (float) (1 - my / height * 2);
        Vector4f p = inv.transform(new Vector4f(nx, ny, 0.5f, 1));
        Vec3 d = new Vec3(p.x / p.w, p.y / p.w, p.z / p.w).normalize();
        return d.dot(new Vec3(c.forwardVector())) < 0 ? d.scale(-1) : d;
    }

    /** Where a world point falls on the screen, or null behind the camera. */
    private double[] project(double x, double y, double z) {
        Camera c = camera();
        Vec3 e = c.position();
        Vector4f p = c.getViewRotationProjectionMatrix(new Matrix4f()).transform(new Vector4f((float) (x - e.x), (float) (y - e.y), (float) (z - e.z), 1));
        if (p.w <= 0.05) return null;
        return new double[]{(p.x / p.w + 1) / 2 * width, (1 - p.y / p.w) / 2 * height, p.w};
    }

    private boolean overWorld(double mx, double my) {
        if (my < TOP || my >= height - FOOT) return false;
        if (mx < PAD + leftW() && my < panelBottom()) return false;
        return !(inspecting() && mx >= width - PAD - rightW());
    }

    private static boolean inside(int[] lo, int[] hi, BlockPos p, int grow) {
        return p.getX() >= lo[0] - grow && p.getX() <= hi[0] + grow && p.getZ() >= lo[2] - grow && p.getZ() <= hi[2] + grow
                && p.getY() >= lo[1] - 40 && p.getY() <= hi[1] + grow;
    }

    /** The first block face under a point on the screen, looking through the box of a piece if given one. */
    private BlockHitResult look(double mx, double my, ComposeClient.PieceInfo skip, boolean water) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        Vec3 eye = camera().position(), d = ray(mx, my), at = eye;
        for (int i = 0; i < 400; i++) {
            BlockHitResult r = mc.level.clip(new ClipContext(at, eye.add(d.scale(REACH)), ClipContext.Block.OUTLINE, water ? ClipContext.Fluid.SOURCE_ONLY : ClipContext.Fluid.NONE, mc.player));
            if (r.getType() == HitResult.Type.MISS) return null;
            if (skip == null || !inside(skip.min(), skip.max(), r.getBlockPos(), 0)) return r;
            at = r.getLocation().add(d.scale(1.01));
        }
        return null;
    }

    /** The first block under the mouse, looking through the piece being moved. */
    private BlockPos hit(double mx, double my, int through) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return null;
        Vec3 eye = camera().position(), d = ray(mx, my);
        // What stands in water is put on its surface.
        Piece moving = through != 0 ? ComposeClient.project.piece(through) : tool == Tool.ADD ? held : null;
        boolean water = moving != null && moving.type().harbour();
        ComposeClient.PieceInfo skip = through == 0 ? null : ComposeClient.pieces.get(through);
        if (water && skip != null && d.y < 0) {
            // Within its own berth the ship hides the surface: use the level it floats at.
            double t = (moving.y - moving.lift - eye.y) / d.y;
            BlockPos p = BlockPos.containing(eye.x + d.x * t, moving.y - moving.lift - 0.5, eye.z + d.z * t);
            if (t > 0 && t < REACH && inside(skip.min(), skip.max(), p, 0)) return p;
        }
        BlockHitResult r = look(mx, my, skip, water);
        return r == null ? null : r.getBlockPos();
    }

    /** The smallest building whose box has this block in it, or 0. */
    private static int pieceAt(BlockPos p) {
        int found = 0;
        long size = Long.MAX_VALUE;
        for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) {
            int[] lo = e.getValue().min(), hi = e.getValue().max();
            long v = (long) (hi[0] - lo[0] + 1) * (hi[1] - lo[1] + 1) * (hi[2] - lo[2] + 1);
            boolean in = p.getX() >= lo[0] && p.getX() <= hi[0] && p.getY() >= lo[1] && p.getY() <= hi[1] && p.getZ() >= lo[2] && p.getZ() <= hi[2];
            if (in && v < size) {
                found = e.getKey();
                size = v;
            }
        }
        return found;
    }

    private Hover hoverAt(double mx, double my) {
        if (!overWorld(mx, my) || ComposeClient.project == null) return Hover.NONE;
        BlockPos hit = hit(mx, my, 0);
        if (tool == Tool.CONNECT) {
            Socket best = null;
            int of = 0;
            double near = 8;
            for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) for (Socket s : e.getValue().sockets()) {
                double[] q = dot(s);
                if (q == null) continue;
                double d = Math.hypot(q[0] - mx, q[1] - my);
                if (d < near) {
                    near = d;
                    best = s;
                    of = e.getKey();
                }
            }
            if (best != null) return new Hover(of, 0, best, null, hit);
        }
        if (tool == Tool.DOORS) {
            Doors.Mark best = null;
            int of = 0;
            double near = 8;
            for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) for (Doors.Mark m : e.getValue().doors()) {
                double[] q = dot(m);
                if (q == null) continue;
                double d = Math.hypot(q[0] - mx, q[1] - my);
                if (d < near) {
                    near = d;
                    best = m;
                    of = e.getKey();
                }
            }
            if (best == null) {
                // Anywhere in the doorway is that door too, unless something stands in front of it.
                BlockHitResult r = look(mx, my, null, false);
                Vec3 eye = camera().position(), far = eye.add(ray(mx, my).scale(320));
                double reach = r == null ? 320 : r.getLocation().distanceTo(eye) + 0.1;
                for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) for (Doors.Mark m : e.getValue().doors()) {
                    if (m.gone() || dot(m) == null) continue;
                    Vec3 at = opening(m.x(), m.y(), m.z(), m.dx(), m.dz(), m.width(), m.height(), 0).clip(eye, far).orElse(null);
                    if (at == null || at.distanceTo(eye) > reach) continue;
                    reach = at.distanceTo(eye);
                    best = m;
                    of = e.getKey();
                }
            }
            if (best != null) return new Hover(of, 0, null, best, hit);
        }
        int found = hit == null ? 0 : pieceAt(hit);
        int link = 0;
        if (found == 0 && hit != null && tool == Tool.SELECT) {
            for (Map.Entry<Integer, ComposeClient.LinkInfo> e : ComposeClient.links.entrySet()) {
                Link k = ComposeClient.project.link(e.getKey());
                if (k != null && onLink(e.getValue(), hit, k.width / 2.0 + 1.5)) link = e.getKey();
            }
        }
        return new Hover(found, link, null, null, hit);
    }

    private static boolean onLink(ComposeClient.LinkInfo i, BlockPos p, double half) {
        double dx = i.b()[0] - i.a()[0], dz = i.b()[2] - i.a()[2], l2 = dx * dx + dz * dz;
        if (l2 == 0) return false;
        double t = ((p.getX() - i.a()[0]) * dx + (p.getZ() - i.a()[2]) * dz) / l2;
        if (t < 0 || t > 1) return false;
        double off = Math.abs((p.getX() - i.a()[0]) * dz - (p.getZ() - i.a()[2]) * dx) / Math.sqrt(l2);
        // Piers and parapets count: anything between the ground and the roof on the line.
        double deck = i.a()[1] + (i.b()[1] - i.a()[1]) * t;
        return off <= half && p.getY() < deck + 10 && p.getY() > deck - 60;
    }

    private double[] dot(Socket s) {
        return dot(s.x(), s.y(), s.z(), s.dx(), s.dz());
    }

    /** In the middle of the doorway, which for an even width is between two blocks. */
    private double[] dot(Doors.Mark m) {
        double middle = Doors.first(m.dx(), m.dz(), m.dx() != 0 ? m.z() : m.x(), m.width()) + m.width() / 2.0;
        return dot(m.dx() != 0 ? m.x() : middle - 0.5, m.y(), m.dx() != 0 ? middle - 0.5 : m.z(), m.dx(), m.dz());
    }

    /** The dot on the screen of an opening in a wall; null if it faces away or is out of sight. */
    private double[] dot(double bx, double by, double bz, int dx, int dz) {
        double x = bx + 0.5 + dx * 0.6, y = by + 1, z = bz + 0.5 + dz * 0.6;
        Vec3 e = camera().position();
        if ((e.x - x) * dx + (e.z - z) * dz < 0) return null;
        double[] q = project(x, y, z);
        return q == null || q[2] > 320 || !overWorld(q[0], q[1]) ? null : q;
    }

    /** Puts a building's middle under the mouse, and works out the level it would take. */
    private void aim(Piece p, double mx, double my) {
        BlockPos at = hit(mx, my, p.id);
        // Aimed from under the water, or through it: up to the surface.
        if (at != null && p.type().harbour()) at = io.github.tjhgibbs.capella.mod.CapellaMod.surface(Minecraft.getInstance().level, at.above()).below();
        Ghost g = Ghost.of(p.params, p.turns);
        landed = at != null;
        if (at == null || g == null) return;
        p.x = at.getX() - (p.id == 0 ? g.cx : grabX);
        p.z = at.getZ() - (p.id == 0 ? g.cz : grabZ);
        if (p.autoY) p.y = level(p, g, at.getY()) + 1 + p.lift;
        else p.y = at.getY() + 1 + p.lift;
    }

    /** The same choice the server makes, from what can be seen here. */
    private static int level(Piece p, Ghost g, int or) {
        var level = Minecraft.getInstance().level;
        ComposeClient.PieceInfo own = ComposeClient.pieces.get(p.id);
        int[] h = new int[g.feet.length / 2];
        int n = 0;
        for (int i = 0; i < g.feet.length; i += 2) {
            int x = p.x + g.feet[i], z = p.z + g.feet[i + 1];
            if (own != null && x >= own.min()[0] - 8 && x <= own.max()[0] + 8 && z >= own.min()[2] - 8 && z <= own.max()[2] + 8) continue;
            h[n++] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        }
        if (n < 4) return or;
        Arrays.sort(h, 0, n);
        double q = p.fit == Piece.Fit.FOUNDATION ? 0.85 : p.fit == Piece.Fit.TERRACE ? 0.6 : 0.5;
        return h[(int) ((n - 1) * q)];
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.isRightMouse()) {
            looking = true;
            return true;
        }
        if (super.mouseClicked(e, twice)) return true;
        if (!e.isLeftMouse() || !overWorld(e.x(), e.y()) || ComposeClient.project == null) return false;
        Hover h = hoverAt(e.x(), e.y());
        switch (tool) {
            case SELECT -> {
                select(h.piece != 0 ? h.piece : h.link);
                if (piece != null && !piece.locked && h.ground != null) {
                    pressed = piece;
                    pressX = e.x();
                    pressY = e.y();
                    // A ship is dragged by the water under the mouse, not by the masthead it is over.
                    BlockPos held = piece.type().harbour() ? hit(e.x(), e.y(), piece.id) : null;
                    if (held == null) held = h.ground;
                    grabX = held.getX() - piece.x;
                    grabZ = held.getZ() - piece.z;
                }
            }
            case ADD -> {
                if (held != null && Ghost.of(held.params, held.turns) != null && h.ground != null) {
                    aim(held, e.x(), e.y());
                    ComposeClient.put(held);
                    if (!e.hasShiftDown()) {
                        held = null;
                        setTool(Tool.SELECT);
                    } else {
                        // The next one is a sibling, not a twin.
                        held = held.copy();
                        held.params = held.building().seed(1 + (long) (Math.random() * 1_000_000)).encode();
                    }
                }
            }
            case CONNECT -> {
                Link.End end = endAt(h);
                if (end != null) join(end);
            }
            case DOORS -> {
                Piece over = h.piece == 0 ? null : ComposeClient.project.piece(h.piece);
                if (h.door != null) {
                    select(h.piece);
                    pick(h.door);
                    if (piece != null && !piece.locked && !h.door.gone()) {
                        pressedDoor = h.door;
                        pressX = e.x();
                        pressY = e.y();
                    }
                    break;
                }
                DoorFitter.Place at = placeAt(e.x(), e.y(), null);
                if (at != null && at.spot() != null) addDoor(at);
                else if (at != null) toast(tr("door.problem." + at.problem()), RED);
                else if (over != null && over.locked) toast(tr("error.locked"), RED);
                else {
                    pick = null;
                    rebuild = true;
                }
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (looking) {
            Minecraft mc = Minecraft.getInstance();
            // Drag the world by the pointer: the same feel at any window size and field of view.
            double k = 1.1 * mc.gui.screen().height / 480.0 * Math.max(1, 480.0 / height);
            if (mc.player != null) mc.player.turn(dx * 2.4 * k, dy * 2.4 * k);
            return true;
        }
        if (pressedDoor != null) {
            if (Math.hypot(e.x() - pressX, e.y() - pressY) > 4) draggingDoor = true;
            return true;
        }
        if (pressed != null) {
            if (!dragging && Math.hypot(e.x() - pressX, e.y() - pressY) > 4) {
                dragging = true;
                held = pressed.copy();
            }
            if (dragging) aim(held, e.x(), e.y());
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (e.isRightMouse()) {
            looking = false;
            return true;
        }
        if (pressedDoor != null) {
            DoorFitter.Place to = draggingDoor ? placeAt(e.x(), e.y(), pressedDoor) : null;
            pressedDoor = null;
            draggingDoor = false;
            if (to != null && to.spot() != null) moveDoor(to);
            else if (to != null) toast(tr("door.problem." + to.problem()), RED);
            return true;
        }
        if (pressed != null) {
            if (dragging && held != null && (held.x != pressed.x || held.z != pressed.z || held.lift != pressed.lift)) {
                piece = held.copy();
                touchedAt = 1;
                flush();
            }
            pressed = null;
            dragging = false;
            if (tool != Tool.ADD) held = null;
            return true;
        }
        boolean r = super.mouseReleased(e);
        // Or Space, meant for flying up, would press whatever was clicked last.
        setFocused(null);
        if (rebuild && !dragging) rebuildWidgets();
        return r;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (left.contains(mx, my) && left.mouseScrolled(sy)) {
            leftScroll = left.scroll();
            return true;
        }
        if (inspecting() && right.contains(mx, my)) return right.mouseScrolled(sy);
        if (!overWorld(mx, my)) return false;
        if (held != null) {
            held.lift = Math.clamp(held.lift + (int) Math.signum(sy), -64, 128);
            return true;
        }
        // Otherwise the wheel moves the player toward or away from what the mouse is on.
        var player = Minecraft.getInstance().player;
        if (player != null) player.setDeltaMovement(player.getDeltaMovement().add(ray(mx, my).scale(sy * 1.1)));
        return true;
    }

    // ---- Keys ------------------------------------------------------------------------------------

    @Override
    public boolean keyPressed(KeyEvent e) {
        int k = e.key();
        if (k == InputConstants.KEY_ESCAPE) {
            if (dragging) {
                dragging = false;
                pressed = null;
                held = null;
            } else if (pressedDoor != null) {
                pressedDoor = null;
                draggingDoor = false;
            } else if (from != null) from = null;
            else if (pick != null) {
                pick = null;
                rebuild = true;
            }
            else if (held != null || tool != Tool.SELECT) setTool(Tool.SELECT);
            else if (selected != 0) select(0);
            else onClose();
            return true;
        }
        if (e.hasControlDownWithQuirk()) {
            if (k == InputConstants.KEY_Z) ComposeClient.op(e.hasShiftDown() ? "redo" : "undo");
            else if (k == InputConstants.KEY_Y) ComposeClient.op("redo");
            else if (k == InputConstants.KEY_D) duplicate();
            else return super.keyPressed(e);
            return true;
        }
        if (ComposeClient.project != null) {
            int number = List.of(InputConstants.KEY_1, InputConstants.KEY_2, InputConstants.KEY_3, InputConstants.KEY_4).indexOf(k);
            if (number >= 0) {
                setTool(Tool.values()[number]);
                return true;
            }
            if (tool == Tool.DOORS) {
                // Here these are about the door, never the building.
                if (k == InputConstants.KEY_DELETE || k == InputConstants.KEY_BACKSPACE) {
                    Doors.Mark m = picked();
                    if (m != null && !m.gone()) removeDoor();
                    return true;
                }
                if (k == InputConstants.KEY_R || doorArrow(k, e.hasShiftDown() ? 8 : 1)) return true;
            }
            if (k == InputConstants.KEY_R) {
                if (held != null) {
                    Ghost g = Ghost.of(held.params, held.turns);
                    if (dragging && g != null) {
                        int x = held.x, z = held.z;
                        rotate(held, false);
                        grabX += x - held.x;
                        grabZ += z - held.z;
                    } else held.turns = held.turns + 1 & 3;
                } else if (piece != null && !piece.locked) rotate(piece, true);
                return true;
            }
            if (k == InputConstants.KEY_DELETE || k == InputConstants.KEY_BACKSPACE) {
                delete();
                return true;
            }
            if (piece != null && tool != Tool.DOORS && arrow(k, e.hasShiftDown() ? 8 : 1)) return true;
        }
        if (CapellaClient.composeKey.matches(e)) {
            onClose();
            return true;
        }
        var o = Minecraft.getInstance().options;
        for (KeyMapping m : List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift, o.keySprint)) {
            if (!m.matches(e)) continue;
            if (!e.repeat()) {
                m.setDown(true);
                flying.add(m);
            }
            return true;
        }
        return super.keyPressed(e);
    }

    @Override
    public boolean keyReleased(KeyEvent e) {
        for (KeyMapping m : List.copyOf(flying)) if (m.matches(e)) {
            m.setDown(false);
            flying.removeIf(x -> x == m);
        }
        return super.keyReleased(e);
    }

    /** Left and right move the picked door along its wall as seen from here; up and down, or Page Up and Down, a floor. */
    private boolean doorArrow(int k, int by) {
        Doors.Mark m = picked();
        int up = k == InputConstants.KEY_UP || k == InputConstants.KEY_PAGEUP ? 1 : k == InputConstants.KEY_DOWN || k == InputConstants.KEY_PAGEDOWN ? -1 : 0;
        int across = k == InputConstants.KEY_RIGHT ? 1 : k == InputConstants.KEY_LEFT ? -1 : 0;
        if (up == 0 && across == 0) return false;
        // Facing the wall, right is a quarter turn clockwise from the way in.
        if (m != null) nudgeDoor(across * m.dz(), across * -m.dx(), up, by);
        return true;
    }

    /** Arrow keys move the selection as seen from here; Page Up and Down raise and lower it. */
    private boolean arrow(int k, int by) {
        if (k == InputConstants.KEY_PAGEUP || k == InputConstants.KEY_PAGEDOWN) {
            nudge(0, 0, k == InputConstants.KEY_PAGEUP ? by : -by);
            return true;
        }
        int way = k == InputConstants.KEY_UP ? 0 : k == InputConstants.KEY_RIGHT ? 1 : k == InputConstants.KEY_DOWN ? 2 : k == InputConstants.KEY_LEFT ? 3 : -1;
        var player = Minecraft.getInstance().player;
        if (way < 0 || player == null) return false;
        var d = player.getDirection();
        for (int i = 0; i < way; i++) d = d.getClockWise();
        nudge(d.getStepX() * by, d.getStepZ() * by, 0);
        return true;
    }

    // ---- Drawing: the screen -----------------------------------------------------------------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        if (stale()) rebuildWidgets();
        double mx = mouseX(), my = mouseY();
        hover = looking || dragging || draggingDoor ? Hover.NONE : hoverAt(mx, my);
        place = tool != Tool.DOORS || looking || ComposeClient.project == null || hover.door != null ? null : placeAt(mx, my, draggingDoor ? pressedDoor : null);
        if (held != null && !dragging && overWorld(mx, my)) aim(held, mx, my);
        boolean open = ComposeClient.project != null;
        if (open && tool == Tool.CONNECT) sockets(g);
        if (open && tool == Tool.DOORS) doors(g);

        g.fill(0, 0, width, TOP, PANEL);
        g.fill(0, height - FOOT, width, height, PANEL);
        if (open) {
            g.fill(PAD, TOP + PAD, PAD + leftW(), panelBottom(), PANEL);
            left.extract(g, font);
            if (tool == Tool.SELECT && ComposeClient.project.pieces.isEmpty()) {
                g.textWithWordWrap(font, tr("list.empty"), PAD + 5, TOP + PAD + 6, leftW() - 10, GREY);
            }
            if (inspecting()) head(g);
            undo.active = ComposeClient.canUndo;
            redo.active = ComposeClient.canRedo;
            status(g);
        } else if (ComposeClient.ready) {
            int w = 260, x = (width - w) / 2, y = height / 2 - 52;
            g.fill(x, y, x + w, y + 60 + (ComposeClient.projects.isEmpty() ? 28 : 52), PANEL);
            g.centeredText(font, tr("title"), width / 2, y + 10, GOLD);
            int ly = y + 25;
            for (FormattedCharSequence l : font.split(tr("welcome"), w - 20)) {
                g.centeredText(font, l, width / 2, ly, 0xFFE0E0E0);
                ly += 10;
            }
        } else if (!ComposeClient.available()) {
            g.centeredText(font, tr("error.server"), width / 2, height / 2, RED);
        }
        Component hint = open ? hint() : Component.empty();
        g.text(font, hint, PAD + 2, height - FOOT + 4, 0xFFE0E0E0);
        super.extractRenderState(g);
        if (System.currentTimeMillis() < toastUntil) {
            int w = font.width(toast) + 12, x = (width - w) / 2, y = height - FOOT - 22;
            g.fill(x, y, x + w, y + 16, 0xE0101418);
            g.outline(x, y, w, 16, toastColour);
            g.centeredText(font, toast, width / 2, y + 4, toastColour);
        }
    }

    private double mouseX() {
        Minecraft mc = Minecraft.getInstance();
        return mc.mouseHandler.getScaledXPos(mc.getWindow());
    }

    private double mouseY() {
        Minecraft mc = Minecraft.getInstance();
        return mc.mouseHandler.getScaledYPos(mc.getWindow());
    }

    private void head(GuiGraphicsExtractor g) {
        int x = width - PAD - rightW(), y = TOP + PAD;
        g.fill(x, y, x + rightW(), panelBottom(), PANEL);
        Doors.Mark door = tool == Tool.DOORS ? picked() : null;
        Component name = door != null ? door.gone() ? tr("door.gone") : tr("door.kind." + low(kindOf(door)))
                : piece != null ? nameOf(piece) : tr("kind." + low(link.kind));
        g.text(font, name, x + 5, y + 5, GOLD);
        Component facts = Component.empty();
        if (door != null) facts = tr("facts.door", side(door), door.y());
        else if (piece != null) {
            ComposeClient.PieceInfo i = ComposeClient.pieces.get(piece.id);
            if (i != null) facts = tr("facts.piece", i.max()[0] - i.min()[0] + 1, i.max()[2] - i.min()[2] + 1, i.max()[1] - i.min()[1] + 1, i.y());
        } else {
            ComposeClient.LinkInfo i = ComposeClient.links.get(link.id);
            if (i != null) facts = tr("facts.link", i.length(), (i.rise() > 0 ? "+" : "") + i.rise());
        }
        g.text(font, facts, x + 5, y + 15, GREY);
        int wy = y + 26;
        for (FormattedCharSequence l : warnings()) {
            g.text(font, l, x + 5, wy, AMBER);
            wy += 10;
        }
        right.extract(g, font);
    }

    private void status(GuiGraphicsExtractor g) {
        int end = width - PAD - 48 - 2 * UNDO;
        if (!ComposeClient.busy) return;
        boolean placing = ComposeClient.progress > 0;
        Component c = placing ? tr("status.building", Math.round(ComposeClient.progress * 100)) : tr("status.working");
        int w = font.width(c), x = end - w;
        int nameW = Math.min(leftW(), 110);
        int tools = PAD + nameW + 6 + Tool.values().length * (toolW(nameW) + 1);
        if (x < tools) x = -1000;
        if (x > 0) g.text(font, c, x, 6, GREY);
        int bar = Math.clamp(end - tools - 2, 20, 60), bx = end - bar;
        g.fill(bx, 17, bx + bar, 19, 0x60FFFFFF);
        double p = placing ? ComposeClient.progress : 0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 250.0);
        if (placing) g.fill(bx, 17, bx + (int) (bar * p), 19, GREEN);
        else g.fill(bx + (int) (p * (bar - 14)), 17, bx + (int) (p * (bar - 14)) + 14, 19, BLUE);
    }

    private Component hint() {
        if (dragging) return tr("hint.dragging");
        return switch (tool) {
            case SELECT -> piece != null && !piece.locked ? tr("hint.selected") : tr("hint.select");
            case ADD -> held == null ? tr("hint.add") : Ghost.of(held.params, held.turns) == null ? tr("hint.wait") : landed ? tr("hint.place") : tr("hint.sky");
            case CONNECT -> from == null ? tr("hint.connect") : tr("hint.connect2");
            case DOORS -> draggingDoor ? tr("hint.door_drag") : picked() != null && !picked().gone() ? tr("hint.door") : tr("hint.doors");
        };
    }

    private void doors(GuiGraphicsExtractor g) {
        Doors.Mark chosen = picked();
        for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) {
            boolean near = hover.piece == e.getKey() || selected == e.getKey();
            for (Doors.Mark m : e.getValue().doors()) {
                double[] q = draggingDoor && m.equals(pressedDoor) ? null : dot(m);
                if (q == null) continue;
                boolean hot = hover.door == m, mine = selected == e.getKey() && m.equals(chosen);
                int x = (int) q[0], y = (int) q[1], r = hot || mine ? 4 : near ? 3 : 2;
                g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xC0000000);
                g.fill(x - r, y - r, x + r, y + r, !m.problem().isEmpty() ? RED : m.gone() ? GREY : GOLD);
                // Walled up: a ring, not a dot.
                if (m.gone()) g.fill(x - r + 1, y - r + 1, x + r - 1, y + r - 1, 0xFF20262C);
                if (hot || mine) g.outline(x - r - 2, y - r - 2, 2 * r + 4, 2 * r + 4, 0xFFFFFFFF);
            }
        }
        if (hover.door != null) g.setTooltipForNextFrame(doorName(hover.door), (int) mouseX(), (int) mouseY());
        else if (place != null && place.spot() == null) g.setTooltipForNextFrame(tr("door.problem." + place.problem()), (int) mouseX(), (int) mouseY());
    }

    private void sockets(GuiGraphicsExtractor g) {
        // Once one end is chosen, only the buildings it could reach matter.
        for (Map.Entry<Integer, ComposeClient.PieceInfo> e : ComposeClient.pieces.entrySet()) {
            if (from != null && from.piece == e.getKey()) continue;
            boolean near = hover.piece == e.getKey();
            for (Socket s : e.getValue().sockets()) {
                double[] q = dot(s);
                if (q == null) continue;
                boolean hot = hover.socket == s;
                int x = (int) q[0], y = (int) q[1], r = hot ? 4 : near ? 3 : 2;
                int colour = switch (s.kind()) {
                    case DOOR -> GOLD;
                    case DECK -> GREEN;
                    case FLOOR -> BLUE;
                };
                g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xC0000000);
                g.fill(x - r, y - r, x + r, y + r, near || hot || hover.piece == 0 ? colour : colour & 0xFFFFFF | 0x90000000);
                if (hot) g.outline(x - r - 2, y - r - 2, 2 * r + 4, 2 * r + 4, 0xFFFFFFFF);
            }
        }
        if (hover.socket != null) {
            Socket s = hover.socket;
            g.setTooltipForNextFrame(tr("socket." + low(s.kind()), s.y()), (int) mouseX(), (int) mouseY());
        }
        if (from != null && hover.socket == null) {
            Link.End end = endAt(hover);
            if (end != null) {
                Ends e = settle(from, end);
                if (!e.problem.isEmpty()) g.setTooltipForNextFrame(tr("problem." + e.problem), (int) mouseX(), (int) mouseY());
            }
        }
    }

    // ---- Drawing: the world ------------------------------------------------------------------------

    private static AABB box(int[] lo, int[] hi) {
        return new AABB(lo[0], lo[1], lo[2], hi[0] + 1, hi[1] + 1, hi[2] + 1).inflate(0.05);
    }

    /** The box of an opening in a wall; with {@code out}, of what stands that far out in front of it instead. */
    private static AABB opening(int x, int y, int z, int dx, int dz, int width, int height, int out) {
        int first = Doors.first(dx, dz, dx != 0 ? z : x, width);
        int near = out == 0 ? 0 : 1, far = Math.max(out, near);
        int x0 = dx != 0 ? Math.min(x + dx * near, x + dx * far) : first, z0 = dz != 0 ? Math.min(z + dz * near, z + dz * far) : first;
        int x1 = dx != 0 ? Math.max(x + dx * near, x + dx * far) + 1 : first + width, z1 = dz != 0 ? Math.max(z + dz * near, z + dz * far) + 1 : first + width;
        return new AABB(x0, y, z0, x1, y + height, z1).inflate(0.06);
    }

    /** Called while a frame is gathered; what it draws shows in the next. */
    void drawWorld() {
        if (ComposeClient.project == null) return;
        Vec3 eye = camera().position();
        ComposeClient.PieceInfo sel = piece == null ? null : ComposeClient.pieces.get(piece.id);
        if (sel != null && !dragging) Gizmos.cuboid(box(sel.min(), sel.max()), GizmoStyle.stroke(piece.locked ? GREY : GOLD, 3));
        ComposeClient.PieceInfo over = hover.piece == 0 || hover.piece == selected ? null : ComposeClient.pieces.get(hover.piece);
        if (over != null) Gizmos.cuboid(box(over.min(), over.max()), GizmoStyle.stroke(0xC0FFFFFF, 1.5f));
        if (link != null) line(ComposeClient.links.get(link.id), GOLD, 5);
        if (hover.link != 0 && hover.link != selected) line(ComposeClient.links.get(hover.link), 0xC0FFFFFF, 3);
        if (held != null && (landed || dragging)) {
            Ghost g = Ghost.of(held);
            if (g != null) {
                g.draw(held.x, held.y, held.z, eye, 0x59B7FF);
                AABB b = new AABB(held.x + g.x0, held.y - 1, held.z + g.z0, held.x + g.x1, held.y, held.z + g.z1);
                Gizmos.cuboid(b, GizmoStyle.stroke(BLUE, 2.5f));
                // The front door, and which way it opens.
                Vec3 door = new Vec3(held.x + 0.5, held.y + 0.5, held.z + 0.5);
                double[][] out = {{-1, 0}, {0, -1}, {1, 0}, {0, 1}};
                Gizmos.arrow(door, door.add(out[held.turns & 3][0] * 8, 0, out[held.turns & 3][1] * 8), GOLD, 4).setAlwaysOnTop();
            }
        }
        if (tool == Tool.DOORS) {
            Doors.Mark m = picked();
            if (m != null && !draggingDoor) {
                ComposeClient.PieceInfo i = ComposeClient.pieces.get(piece.id);
                BlockPos at = spot(m, ahead() ? DoorFitter.of(without(piece, m), i) : null, i);
                Gizmos.cuboid(opening(at.getX(), at.getY(), at.getZ(), m.dx(), m.dz(), m.width(), m.height(), 0), GizmoStyle.stroke(m.gone() ? GREY : GOLD, 3)).setAlwaysOnTop();
            }
            if (place != null) {
                boolean fits = place.spot() != null;
                int c = fits ? GREEN : RED, w = place.kind().width;
                Gizmos.cuboid(opening(place.x(), place.y(), place.z(), place.dx(), place.dz(), w, place.height(), 0), GizmoStyle.strokeAndFill(c, 3, c & 0xFFFFFF | 0x50000000)).setAlwaysOnTop();
                Door moving = draggingDoor && piece != null ? change(piece, pressedDoor, false) : null;
                boolean balcony = fits && (draggingDoor ? moving != null && moving.balcony : doorBalcony);
                // Not where the land comes up to it: PieceBuilder hangs none there.
                for (int k = 2; k <= Doors.BALCONY_OUT && balcony; k++) {
                    balcony = Minecraft.getInstance().level.getBlockState(new BlockPos(place.x() + place.dx() * k, place.y() - 3, place.z() + place.dz() * k)).isAir();
                }
                if (balcony) {
                    Gizmos.cuboid(opening(place.x(), place.y() - 1, place.z(), place.dx(), place.dz(), w + 2 * Doors.BALCONY_SIDE, 2, Doors.BALCONY_OUT), GizmoStyle.stroke(GOLD, 2));
                }
            }
        }
        if (tool == Tool.CONNECT && from != null) {
            Link.End end = endAt(hover);
            Ends e = end == null ? null : settle(from, end);
            Vec3 a = at(from, e == null ? null : e.sa);
            if (a != null) Gizmos.point(a, BLUE, 12).setAlwaysOnTop();
            Vec3 b = e == null ? null : at(end, e.sb);
            if (a != null && b != null) {
                int c = e.problem.isEmpty() ? GREEN : RED;
                Gizmos.line(a, b, c, 5).setAlwaysOnTop();
                Gizmos.point(b, c, 12).setAlwaysOnTop();
            }
        }
    }

    private static void line(ComposeClient.LinkInfo i, int colour, float w) {
        if (i == null) return;
        Gizmos.line(new Vec3(i.a()[0] + 0.5, i.a()[1] + 1, i.a()[2] + 0.5), new Vec3(i.b()[0] + 0.5, i.b()[1] + 1, i.b()[2] + 0.5), colour, w).setAlwaysOnTop();
    }

    private static Vec3 at(Link.End e, Socket s) {
        if (e.piece == 0) return new Vec3(e.x + 0.5, e.y + 0.5, e.z + 0.5);
        if (s == null) {
            List<Socket> own = options(e);
            if (!e.socket.isEmpty() && !own.isEmpty()) s = own.get(0);
        }
        if (s != null) return new Vec3(s.x() + 0.5 + s.dx(), s.y() + 1, s.z() + 0.5 + s.dz());
        ComposeClient.PieceInfo i = ComposeClient.pieces.get(e.piece);
        return i == null ? null : box(i.min(), i.max()).getCenter();
    }
}
