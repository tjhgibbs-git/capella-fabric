package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.detail.Kits;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.kit.WallStair;
import io.github.tjhgibbs.capella.core.params.Params.Stone;
import io.github.tjhgibbs.capella.core.raster.Normalize;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A great free-standing tower, cathedral-scale: the English west tower and the French belfry
 * tower set up as one generator. Walls three thick (two on the smallest), so every face has the
 * three depths a big face needs: buttress, wall, and windows and recesses set back in it.
 *
 * <ul>
 *   <li>Angle buttresses at every corner, stepping back a block at each stage and running up
 *       through the parapet as pinnacles.</li>
 *   <li>Stages spaced to the tower width: a portal stage with a deep, stepped doorway; lancet stages; a tall
 *       belfry of two or three louvred lights per face with shafted mullions; the bells hung in
 *       a timber frame.</li>
 *   <li>A battlemented parapet with corner and mid-face pinnacles, a needle spire inside it, or a
 *       saddleback.</li>
 * </ul>
 * The {@link Detailer} then dresses it: plinth, courses at every stage line, blind arcading on
 * the blank faces, shafts in the buttress angles, a corbel table under the parapet.
 *
 * <p>Frame: x 0..W-1 west to east, z -h..h, y up; the floor at y = -1 and the west door's
 * threshold at the origin.
 */
public final class GreatTower {
    public record Spec(int width, int height, TowerCap cap, Stone stone, long seed, boolean furnished) {
        public Spec(int width, int height, TowerCap cap, Stone stone, long seed) {
            this(width, height, cap, stone, seed, true);
        }
    }

    /** {min, max} side and height. */
    public static final int[][] RANGE = {{13, 31}, {40, 160}};

    /** Blocks of the wall stair's tread. */
    static final int STAIR = 2;

    final Spec spec;
    final Style st;
    /** The wall stone without its odd light and mossy blocks, which read as spots on faces this large. */
    private final Style.Mix masonry;
    final Mason m;
    final double seed;
    /** Side, half side and wall thickness; the middle of the plan is (cx, 0). */
    final int w, h, t, x0, x1, cx;
    /** From the middle to the inside of the walls, and to the edge of the square inside the stair. */
    final int a, q;
    /** Where the stair and the heads of those on it pass: nothing else may stand here. */
    final Set<Long> way = new HashSet<>();
    private GreatTowerRooms rooms;
    /** Stage lines, bottom to top; the last is the wall top under the parapet. */
    private final List<Integer> lines = new ArrayList<>();

    private GreatTower(Spec spec) {
        this.spec = spec;
        this.st = Style.of(spec.stone());
        this.seed = spec.seed();
        this.m = new Mason(spec.seed());
        int side = Math.max(RANGE[0][0], Math.min(RANGE[0][1], spec.width()));
        this.w = side % 2 == 0 ? side - 1 : side;
        this.h = (w - 1) / 2;
        this.t = w >= 19 ? 3 : 2;
        this.x0 = 0;
        this.x1 = w - 1;
        this.cx = h;
        this.a = h - t;
        this.q = a - STAIR;
        this.masonry = st.wall.without("stone", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate");
    }

    /** Built, dressed, normalised and turned; the volume's (0, 0, 0) is the door threshold. */
    public static Volume build(Spec spec, int turns) {
        GreatTower g = new GreatTower(spec);
        g.build();
        Volume plain = g.m.toVolume(0);
        List<Detailer.Course> courses = new ArrayList<>();
        for (int i = 0; i < g.lines.size() - 1; i++) courses.add(new Detailer.Course(g.lines.get(i), false));
        // Dressed as a solid block and hollowed again: hoods and shafts inside would stand in the stair.
        Volume v = g.m.toVolume(0);
        int fill = v.intern(Blockstates.makeState("minecraft:bedrock"));
        g.forInside((x, y, z) -> v.setId(x, y, z, fill, RasterPass.STRUCTURE));
        Detailer.Kit kit = Kits.small(spec.stone());
        // No moss in the shadows of the arcades: on this scale it reads as green paint.
        List<String> shadow = kit.shadow().stream().filter(n -> !n.contains("mossy")).toList();
        if (!shadow.isEmpty()) kit = new Detailer.Kit(kit.body(), kit.trim(), kit.courseBlock(), kit.courseStairs(), kit.plinthBlock(), kit.plinthStairs(), kit.shaftWall(), kit.quoin(), shadow);
        Volume dressed = Detailer.detail(v, 0, kit, spec.seed(), 0, courses, Detailer.Options.GRAND);
        Cell restore = (x, y, z) -> {
            if (plain.isAirAt(x, y, z)) dressed.setId(x, y, z, 0, RasterPass.NONE);
            else dressed.set(x, y, z, plain.at(x, y, z), plain.passAt(x, y, z));
        };
        g.forInside(restore);
        // Nor over the walk, at head height.
        for (int x = g.x0; x <= g.x1; x++) for (int z = -g.h; z <= g.h; z++) for (int y = 0; y < 3; y++) restore.at(x, g.lines.getLast() + y, z);
        // The ring of a clock face is its own moulding, and wants no hoods stacked over it.
        int r = g.dialRadius() + 2, y0 = g.dialMiddle();
        for (Face f : g.faces()) for (int b = -r; b <= r; b++) for (int k = -r; k <= r; k++) restore.at(f.x(b, -1), y0 + k, f.z(b, -1));
        Volume out = Detailer.rotate(dressed, Math.floorMod(turns, 4));
        Normalize.normalizeVolume(out);
        return out;
    }

    private interface Cell {
        void at(int x, int y, int z);
    }

    private void forInside(Cell c) {
        for (int x = cx - a; x <= cx + a; x++) for (int z = -a; z <= a; z++) for (int y = 0; y < lines.getLast() - 1; y++) c.at(x, y, z);
    }

    // ---- materials ----------------------------------------------------------------------------

    private static double grad(int y) {
        return y <= 1 ? 0.2 : y <= 4 ? 0.1 : y <= 8 ? 0.04 : 0;
    }

    void wall(int x, int y, int z) {
        m.set(x, y, z, masonry.block(seed, x, y, z, grad(y)));
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, st.trim.block(seed, x, y, z, 0));
    }

    void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    /** A stair hung upside down as a bracket. */
    void bracket(String stairs, int x, int y, int z, String facing) {
        m.stairs(x, y, z, stairs, facing, true);
    }

    void trimWall(int x, int y, int z) {
        m.set(x, y, z, st.trim.wall(seed, x, y, z, 0));
    }

    // ---- faces --------------------------------------------------------------------------------

    /**
     * One face of the tower: {@code (cx, cz)} the middle of its outer layer, {@code (ax, az)} along
     * it (to the right seen from outside), {@code (nx, nz)} outward.
     */
    record Face(int cx, int cz, int ax, int az, int nx, int nz) {
        int x(int a, int depth) {
            return cx + a * ax - depth * nx;
        }

        int z(int a, int depth) {
            return cz + a * az - depth * nz;
        }

        String out() {
            return Mason.dir(nx, nz);
        }

        String in() {
            return Mason.dir(-nx, -nz);
        }

        String along(int s) {
            return Mason.dir(ax * s, az * s);
        }
    }

    List<Face> faces() {
        return List.of(
                new Face(x0, 0, 0, -1, -1, 0),     // west, the door
                new Face(x0 + h, -h, 1, 0, 0, -1), // north
                new Face(x1, 0, 0, 1, 1, 0),       // east
                new Face(x0 + h, h, -1, 0, 0, 1)); // south
    }

    // ---- build --------------------------------------------------------------------------------

    private void build() {
        int ht = Math.max(RANGE[1][0], Math.min(RANGE[1][1], spec.height()));
        stages(ht);
        shell(ht);
        buttresses(ht);
        List<Face> faces = faces();
        for (int i = 0; i < faces.size(); i++) {
            Face f = faces.get(i);
            int lo = 0;
            for (int s = 0; s < lines.size(); s++) {
                int hi = lines.get(s);
                if (s == 0) {
                    // A west window over the door, and lights to match round the other sides.
                    if (i == 0) lancets(f, Math.max(3, portal(f, hi) - 1), hi, 1);
                    else lancets(f, Math.max(3, hi - 12), hi, 1);
                } else if (s == lines.size() - 1) {
                    belfry(f, lo, hi);
                } else if (s == lines.size() - 2) {
                    dial(f);
                } else if (s % 2 == 1) {
                    lancets(f, lo, hi, w >= 19 ? 2 : 1);
                } else if (hi - lo >= 9) {
                    lancets(f, lo, hi, 1);
                }
                lo = hi;
            }
        }
        inside(ht);
        new GreatTowerCrown(this, rooms, ht).build();
    }

    /**
     * Stage lines: the belfry about a quarter of the height, the lower stages each roughly as
     * tall as the tower is wide, the first a little taller than the rest.
     */
    private void stages(int ht) {
        int belfry = Math.max(12, Math.min(34, (int) Math.round(ht * 0.24)));
        int rest = ht - belfry;
        int n = Math.max(2, (int) Math.ceil(rest / (w * 0.8)));
        double[] weight = new double[n];
        double sum = 0;
        for (int i = 0; i < n; i++) {
            weight[i] = i == 0 ? 1.35 : 1.0;
            sum += weight[i];
        }
        double y = 0;
        for (int i = 0; i < n; i++) {
            y += rest * weight[i] / sum;
            lines.add((int) Math.round(y));
        }
        lines.add(ht);
    }

    private void shell(int ht) {
        for (int x = x0; x <= x1; x++) {
            for (int z = -h; z <= h; z++) {
                m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                boolean shell = x < x0 + t || x > x1 - t || Math.abs(z) > h - t;
                for (int y = 0; y < ht; y++) {
                    if (shell) wall(x, y, z);
                }
                if (!shell) {
                    m.set(x, ht - 1, z, st.roof.block(seed, x, ht - 1, z, 0));
                    m.set(x, -1, z, st.floorField.block(seed, x, -1, z, 0));
                }
            }
        }
    }

    // ---- inside -------------------------------------------------------------------------------

    /** Where feet go in the belfry. */
    int belfry() {
        return lines.get(lines.size() - 2) + 1;
    }

    /** Whether there is room for a gallery about an open middle. */
    boolean galleries() {
        return q >= 3;
    }

    /** Standing heights: the ground, every stage line, floors about eight apart between, a gallery among the bells and the roof. */
    private List<Integer> levels(int ht) {
        List<Integer> fixed = new ArrayList<>(List.of(0));
        for (int i = 0; i < lines.size() - 1; i++) fixed.add(lines.get(i) + 1);
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i + 1 < fixed.size(); i++) {
            int from = fixed.get(i), rise = fixed.get(i + 1) - from, parts = Math.max(1, (int) Math.round(rise / 8.0));
            for (int n = 0; n < parts; n++) out.add(from + rise * n / parts);
        }
        out.add(fixed.getLast());
        if (galleries() && ht - belfry() >= 15) out.add((belfry() + ht) / 2);
        out.add(ht);
        return out;
    }

    /**
     * One broad stair round the walls from the door to the roof. Whole floors take turns with galleries about an open middle;
     * a floor and the gallery over it are one room, and no two rooms are for the same thing (see {@link GreatTowerRooms}).
     */
    private void inside(int ht) {
        List<Integer> levels = levels(ht);
        int lo = cx - a, top = levels.indexOf(belfry());
        boolean[] hollow = new boolean[levels.size()];
        for (int n = 1; n < levels.size() - 1; n++) hollow[n] = galleries() && (n > top || n < top && n % 2 == 1);
        List<int[]> units = new ArrayList<>();
        for (int n = 0; n < top; n++) {
            if (hollow[n]) units.getLast()[1] = n;
            else units.add(new int[]{n, n});
        }
        rooms = new GreatTowerRooms(this);
        int face = dialMiddle(), clock = units.size() - 1;
        for (int i = 0; i < units.size(); i++) if (levels.get(units.get(i)[0]) <= face) clock = i;
        List<GreatTowerRooms.Room> kinds = rooms.choose(units.size(), clock);
        for (int i = 0; i < units.size(); i++) for (int n = Math.max(1, units.get(i)[0]); n <= units.get(i)[1]; n++) deck(levels.get(n), hollow[n], kinds.get(i).boards);
        for (int n = top; n < levels.size() - 1; n++) deck(levels.get(n), hollow[n], false);

        WallStair stair = new WallStair(new Blocks(), lo, -a, cx + a + 1, a + 1, STAIR, 1);
        for (int n = 0; n + 1 < levels.size(); n++) {
            int y = levels.get(n + 1);
            boolean stone = n % 2 == 0;
            // Out on the roof the stair comes up clear of its corners.
            if (y == ht) stair.restToArriveMidway(y - levels.get(n), spec.cap() == TowerCap.SADDLEBACK ? Set.of(1, 3) : Set.of(0, 1, 2, 3));
            else if (n > 0) stair.rest(2);
            Set<Long> open = stair.climb(levels.get(n), y, stone ? st.trim.stairs(seed, 0, y, 0, 0) : st.timberStairs,
                    stone ? st.trim.block(seed, 0, y, 0, 0) : st.timber);
            stair.guard(open, y, st.trim.wall(seed, 0, y, 0, 0));
            if (y == ht) hatch = open;
        }
        for (int i = 0; i < units.size(); i++) {
            int[] u = units.get(i);
            rooms.furnish(kinds.get(i), levels.get(u[0]), levels.get(u[1]), levels.get(u[1] + 1), face);
        }
        new GreatTowerBells(this, rooms).build(belfry(), levels.size() - 2 > top ? levels.get(top + 1) : -1, ht);
    }

    /** The columns of the stair's way out through the roof. */
    Set<Long> hatch = Set.of();

    private void deck(int y, boolean hollow, boolean boards) {
        int in = STAIR + 1;
        for (int x = cx - a; x <= cx + a; x++) for (int z = -a; z <= a; z++) {
            int ex = a - Math.abs(x - cx), ez = a - Math.abs(z), edge = Math.min(ex, ez);
            if (hollow && edge > in) continue;
            m.set(x, y - 1, z, hollow || boards ? st.timber : edge < STAIR ? st.floorBorder.block(seed, x, y, z, 0) : st.floorField.block(seed, x, y, z, 0));
            if (hollow && edge == in) {
                trimWall(x, y, z);
                m.set(x, y - 2, z, st.timberLog, "axis", ex == in ? "z" : "x");
            } else if (!hollow && Math.floorMod(x - cx, 4) == 0) m.set(x, y - 2, z, st.timberLog, "axis", "z");
        }
        // Where a floor crosses a window, a stone transom hides its edge.
        for (Face f : faces()) for (int b = -a; b <= a; b++) {
            int x = f.x(b, t - 1), z = f.z(b, t - 1);
            BlockState s = m.get(x, y - 1, z);
            if (s != null && (s.name.contains("glass") || s.name.contains("trapdoor"))) trim(x, y - 1, z);
        }
    }

    private void keep(int x, int y, int z) {
        way.add(TowerRoom.voxel(x, y, z));
    }

    private final class Blocks implements WallStair.Blocks {
        @Override
        public void put(int x, int y, int z, String name, String... props) {
            m.set(x, y, z, name, props);
        }

        @Override
        public void putIfAir(int x, int y, int z, String name, String... props) {
            m.setIfAir(x, y, z, name, props);
        }

        @Override
        public void stairs(int x, int y, int z, String name, String facing, boolean top) {
            m.stairs(x, y, z, name, facing, top);
            keep(x, y, z);
        }

        @Override
        public void clear(int x, int y, int z) {
            keep(x, y, z);
            m.clear(x, y, z);
        }

        @Override
        public boolean air(int x, int y, int z) {
            return m.air(x, y, z);
        }

        @Override
        public boolean solid(int x, int y, int z) {
            return !m.air(x, y, z);
        }
    }

    // ---- buttresses ---------------------------------------------------------------------------

    /**
     * Two buttresses at every corner, one on each face, set back a block at each stage line
     * (the Detailer weathers the set-offs) and carried up through the parapet as pinnacles.
     */
    private void buttresses(int ht) {
        int bw = w >= 21 ? 3 : 2;
        int base = w >= 25 ? 5 : w >= 17 ? 4 : 3;
        for (int sx : new int[]{-1, 1}) {
            for (int sz : new int[]{-1, 1}) {
                int cx = sx < 0 ? x0 : x1, cz = sz * h;
                // Along x (out of the east or west face) and along z (out of the north or south).
                buttress(cx, cz, sx, 0, 0, -sz, bw, base, ht);
                buttress(cx, cz, 0, sz, -sx, 0, bw, base, ht);
            }
        }
    }

    /** From corner (cx, cz) outward (ox, oz), its width running inward along (ix, iz). */
    private void buttress(int cx, int cz, int ox, int oz, int ix, int iz, int bw, int base, int ht) {
        int depth = base;
        int lo = 0;
        for (int s = 0; s < lines.size(); s++) {
            int hi = lines.get(s);
            for (int y = lo; y < hi; y++) {
                for (int k = 1; k <= depth; k++) {
                    for (int j = 0; j < bw; j++) wall(cx + ox * k + ix * j, y, cz + oz * k + iz * j);
                }
            }
            for (int k = 1; k <= depth; k++) {
                for (int j = 0; j < bw; j++) m.set(cx + ox * k + ix * j, -1, cz + oz * k + iz * j, st.plinth.block(seed, cx, -1, cz, 0));
            }
            lo = hi;
            depth = Math.max(1, depth - 1);
        }
        // The pinnacle: the last stage's buttress runs on, weathered and capped, with one finial.
        int top = ht + 4;
        for (int y = ht; y < top; y++) {
            for (int k = 1; k <= depth; k++) for (int j = 0; j < bw; j++) wall(cx + ox * k + ix * j, y, cz + oz * k + iz * j);
        }
        int px = cx + ox, pz = cz + oz;
        for (int j = 0; j < bw; j++) {
            int x = px + ix * j, z = pz + iz * j;
            trimStairs(x + ox, top - 1, z + oz, Mason.dir(-ox, -oz), false);
            trim(x, top, z);
        }
        int mx = px + ix * (bw / 2), mz = pz + iz * (bw / 2);
        trimWall(mx, top + 1, mz);
    }

    // ---- openings -----------------------------------------------------------------------------

    /**
     * The great door: a pointed opening through the wall in stepped orders, each layer out from
     * the door a block wider and a block taller, so the doorway reads as a deep, moulded portal.
     */
    private int portal(Face f, int stageTop) {
        int half = w >= 21 ? 2 : 1;
        int dh = Math.min(stageTop - 4, half * 2 + 4);
        for (int d = 0; d < t; d++) {
            int extra = t - 1 - d; // outer layers wider
            int hw = half + extra, top = dh + extra;
            if (d == t - 1) {
                // The inner layer is the door and a tympanum over it.
                for (int a = -half + 1; a < half; a++) for (int y = 3; y < dh - 1; y++) {
                    m.set(f.x(a, d), y, f.z(a, d), st.glassPlain.block(seed, f.x(a, d), y, f.z(a, d), 0));
                }
                continue;
            }
            for (int a = -hw; a <= hw; a++) {
                int x = f.x(a, d), z = f.z(a, d);
                int clearTop = Math.abs(a) == hw ? top - 2 : top - 1;
                for (int y = 0; y <= clearTop; y++) m.clear(x, y, z);
                if (Math.abs(a) == hw) trimStairs(x, top - 1, z, f.along(a < 0 ? -1 : 1), true);
                if (hw >= 2 && Math.abs(a) == 1) trimStairs(x, top, z, f.along(a < 0 ? -1 : 1), true);
                if (hw >= 2 && a == 0) m.clear(x, top, z);
            }
            // A shaft in each reveal.
            for (int s : new int[]{-1, 1}) {
                for (int y = 0; y < top - 2; y++) trimWall(f.x(s * hw, d), y, f.z(s * hw, d));
            }
        }
        // The doors themselves, at the inner face: three leaves, however wide the portal.
        for (int a = -1; a <= 1; a++) {
            int x = f.x(a, t - 1), z = f.z(a, t - 1);
            m.set(x, 0, z, st.door, "facing", f.out(), "half", "lower", "hinge", a < 0 ? "left" : "right");
            m.set(x, 1, z, st.door, "facing", f.out(), "half", "upper", "hinge", a < 0 ? "left" : "right");
        }
        return dh + t;
    }

    /**
     * {@code lights} lancets centred on the face, glazed at the inner layer so the outer layers are
     * a reveal; two lights share a wall-shaft mullion and a hood.
     */
    private void lancets(Face f, int lo, int hi, int lights) {
        // A single light is an odd number wide, to stand in the middle of its face.
        int lw = w < 23 ? 1 : lights == 1 ? 3 : 2;
        int ys = lo + 3, yh = hi - 3;
        if (yh - ys < 4) return;
        int total = lights * lw + (lights - 1);
        int a0 = -total / 2;
        for (int l = 0; l < lights; l++) {
            int from = a0 + l * (lw + 1);
            for (int a = from; a < from + lw; a++) {
                for (int d = 0; d < t; d++) {
                    int x = f.x(a, d), z = f.z(a, d);
                    for (int y = ys; y <= yh; y++) {
                        if (d == t - 1) m.set(x, y, z, st.glassPlain.block(seed, x, y, z, 0));
                        else m.clear(x, y, z);
                    }
                    // A pointed head: the top course stepped in from each side.
                    if (lw >= 2 && d < t - 1 && (a == from || a == from + lw - 1)) trimStairs(x, yh, z, f.along(a == from ? -1 : 1), true);
                }
            }
            if (l + 1 < lights) {
                int a = from + lw;
                for (int d = 0; d < t - 1; d++) {
                    int x = f.x(a, d), z = f.z(a, d);
                    for (int y = ys; y <= yh; y++) trimWall(x, y, z);
                }
            }
        }
    }

    /**
     * The belfry: two or three tall lights per face, louvred, divided by shafted mullions, the
     * whole group set in a recessed frame one block deep under a pointed head.
     */
    private void belfry(Face f, int lo, int hi) {
        int[] widths = w < 17 ? new int[]{1, 1} : w < 21 ? new int[]{2, 2} : w < 27 ? new int[]{2, 3, 2} : new int[]{3, 3, 3};
        int total = widths.length - 1;
        for (int n : widths) total += n;
        int a0 = -total / 2;
        int ys = lo + 3, yh = hi - 4;
        if (yh - ys < 5) return;
        // The recessed frame round the group.
        for (int a = a0 - 1; a <= a0 + total; a++) {
            for (int y = ys - 1; y <= yh + 1; y++) m.clear(f.x(a, 0), y, f.z(a, 0));
        }
        trimStairs(f.x(a0 - 1, 0), yh + 1, f.z(a0 - 1, 0), f.along(-1), true);
        trimStairs(f.x(a0 + total, 0), yh + 1, f.z(a0 + total, 0), f.along(1), true);
        for (int a = a0; a < a0 + total; a++) trimStairs(f.x(a, 0), ys - 1, f.z(a, 0), f.in(), false);
        int from = a0;
        for (int l = 0; l < widths.length; l++) {
            int lw = widths[l];
            for (int a = from; a < from + lw; a++) {
                for (int d = 1; d < t; d++) {
                    int x = f.x(a, d), z = f.z(a, d);
                    for (int y = ys; y <= yh; y++) {
                        if (d == t - 1) m.set(x, y, z, st.timberTrapdoor, "facing", f.in(), "half", "top", "open", "false");
                        else m.clear(x, y, z);
                    }
                }
                if (lw >= 2 && (a == from || a == from + lw - 1)) {
                    for (int d = 1; d < t; d++) trimStairs(f.x(a, d), yh, f.z(a, d), f.along(a == from ? -1 : 1), true);
                }
            }
            if (l + 1 < widths.length) {
                int a = from + lw;
                for (int y = ys; y <= yh; y++) trimWall(f.x(a, 1), y, f.z(a, 1));
            }
            from += lw + 1;
        }
    }

    private int dialMiddle() {
        return ((lines.size() < 3 ? 0 : lines.get(lines.size() - 3)) + lines.get(lines.size() - 2)) / 2;
    }

    private int dialRadius() {
        int high = lines.get(lines.size() - 2) - (lines.size() < 3 ? 0 : lines.get(lines.size() - 3));
        return w >= 27 && high >= 15 ? 4 : w >= 19 && high >= 11 ? 3 : 2;
    }

    /**
     * A clock face in the middle of the stage under the bells: a dressed ring round a pale disc set back a block,
     * the same on all four sides, the hands at ten past ten.
     */
    private void dial(Face f) {
        int r = dialRadius(), y0 = dialMiddle();
        for (int b = -r - 1; b <= r + 1; b++) for (int k = -r - 1; k <= r + 1; k++) {
            double d = Math.hypot(b, k);
            if (d > r + 1.5) continue;
            if (d > r + 0.5) {
                trim(f.x(b, 0), y0 + k, f.z(b, 0));
                continue;
            }
            m.clear(f.x(b, 0), y0 + k, f.z(b, 0));
            boolean hour = d > r - 0.5 && (b == 0 || k == 0);
            boolean hand = b == 0 && k == 0 || k > 0 && Math.abs(b) == k && (b < 0 ? k <= r - 2 || r == 2 && k == 1 : d <= r);
            // A dial this small has room for the hands alone.
            if (r <= 2) {
                hour = false;
                hand = b == 0 && (k == 0 || k == 1) || b == 1 && k == 0;
            }
            m.set(f.x(b, 1), y0 + k, f.z(b, 1), hour || hand ? "minecraft:polished_blackstone" : "minecraft:calcite");
            for (int n = 2; n < t; n++) m.clear(f.x(b, n), y0 + k, f.z(b, n));
        }
    }
}
