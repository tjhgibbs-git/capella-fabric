package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.PartRoof;
import io.github.tjhgibbs.capella.core.params.Params.Turrets;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The parts big buildings are put together from, each able to stand alone: a hall, a front with a rose, a pair of
 * gate towers, a gabled keep, a spire in tiers, and any number of naves crossing any number of transepts.
 *
 * <p>All of them are {@link Mass}es: walled boxes divided into bays by shafts and into stages by courses, with a
 * window in every bay of every stage and a roof on top. Roofs are height fields, so hips, gables, spires and a
 * gable on every bay are the same few lines of code and meet each other cleanly.
 *
 * <p>Frame: +x runs east from the west door at the origin, +z south; the floor is at y = -1.
 */
public final class Masses {
    private static final int[][] OUT = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    private static final int NONE = Integer.MIN_VALUE;

    private final BuildingParams p;
    final Mason m;
    final Style s;
    final double seed;
    final boolean furnish;
    /** The stone without its weathered blocks, for walls seen from inside. */
    final Style.Mix calm;
    /** Whether caps and collars are lit. */
    private final boolean accents;

    private Masses(BuildingParams p) {
        this.p = p;
        seed = p.seed();
        m = new Mason(seed);
        s = Style.of(p.get(Params.STONE)).withRoof(p.get(Params.ROOFING));
        calm = s.wall.without("mossy_stone_bricks", "cracked_stone_bricks", "andesite", "cracked_deepslate_bricks", "cobbled_deepslate", "chiseled_sandstone", "mud_bricks",
                "cracked_polished_blackstone_bricks", "diorite", "packed_ice_bricks");
        furnish = p.bool(Params.FURNISHINGS);
        accents = p.get(Params.FLOODLIGHTS) == Params.Floodlights.ACCENTS;
    }

    /**
     * @param levels for a grid, the floor level of every crossing, west to east and then north to south; null for
     *               level ground. In the building's own frame, before it is turned.
     */
    public static Volume build(BuildingParams source, int turns, int[] levels) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        Masses b = new Masses(p);
        switch (p.get(Params.TYPE)) {
            case GREAT_HALL -> b.greatHall();
            case ROSE_FRONT -> b.roseFront();
            case GATE_FRONT -> b.gateFront();
            case GABLED_KEEP -> b.gabledKeep();
            case TIERED_SPIRE -> b.tieredSpire();
            case STATELY_TOWER -> b.statelyTower();
            case BUTTRESS_ROW -> b.buttressRow();
            case CROSSING_GRID -> new Grid(p).build(b, levels);
            default -> throw new IllegalArgumentException("not a part: " + p.get(Params.TYPE));
        }
        return b.m.toVolume(turns);
    }

    // ---- A mass ----------------------------------------------------------------------------------

    enum Window { TRACERY, LANCETS, SLITS, SPARSE, SLIT, PAIR, OCULUS, ROSE, BLIND, PANEL, NONE }

    /** A walled box. {@code y0} is the floor's feet level, {@code top} the first level above the walls. */
    final class Mass {
        final int x0, z0, x1, z1, y0, top;
        int thick = 2, bay = 8;
        /** Stage lines from {@code y0} to {@code top}; a window and a course for each. */
        int[] lines;
        PartRoof roof = PartRoof.HIP;
        double pitch = 1.5;
        /** For a gable roof, whether the ridge runs east to west. */
        boolean ridgeX = true;
        /** Sides with a wall (north, east, south, west); the others stand open to a neighbour. */
        boolean[] walls = {true, true, true, true};
        boolean shafts = true, floors, corners = true;
        /** Whether floors are joined by a stair of their own. */
        boolean stair = true;
        Turrets turrets = Turrets.NONE;
        Window[] windows = {Window.TRACERY};
        /** What fills the gables. */
        Window gable = Window.ROSE;
        /** Sides with a door in the middle bay. */
        boolean[] doors = new boolean[4];
        /** Largest radius of a rose in a stage. */
        int roseMax = 7;
        /** Lancets in the middle bay are lit from inside. */
        boolean litMiddle;
        /** Plain walls are panelled: blind arches beside the windows and a frieze under each course. */
        boolean rich;
        /** How far down solid masonry goes under the floor. */
        int foot = 1;
        /** Only the walls and roof are built here: {@link GabledKeepRooms} lays it out inside. */
        boolean shell;

        Mass(int x0, int z0, int x1, int z1, int y0, int top) {
            this.x0 = x0;
            this.z0 = z0;
            this.x1 = x1;
            this.z1 = z1;
            this.y0 = y0;
            this.top = top;
            stages(1);
        }

        Mass stages(int n) {
            n = Math.max(1, Math.min(n, (top - y0) / 6));
            lines = new int[n + 1];
            for (int i = 0; i <= n; i++) lines[i] = y0 + (int) Math.round(i * (top - y0) / (double) n);
            return this;
        }

        int length(int side) {
            return side % 2 == 0 ? x1 - x0 + 1 : z1 - z0 + 1;
        }

        int x(int side, int u, int depth) {
            return switch (side) {
                case 0 -> x0 + u;
                case 1 -> x1 - depth;
                case 2 -> x1 - u;
                default -> x0 + depth;
            };
        }

        int z(int side, int u, int depth) {
            return switch (side) {
                case 0 -> z0 + depth;
                case 1 -> z0 + u;
                case 2 -> z1 - depth;
                default -> z1 - u;
            };
        }

        /** Shaft positions along a side, ends included. An odd number of bays, so there is always a middle one. */
        int[] posts(int side) {
            int n = length(side), bays = Math.max(1, (int) Math.round((n - 1) / (double) bay));
            if (bays % 2 == 0) bays += (n - 1) / (double) (bays + 1) >= 5 ? 1 : -1;
            int[] out = new int[bays + 1];
            for (int i = 0; i <= bays; i++) {
                int half = (int) Math.round(i * (n - 1) / (double) bays);
                // Mirrored about the middle, so both halves of a front match.
                out[i] = i * 2 <= bays ? half : n - 1 - (int) Math.round((bays - i) * (n - 1) / (double) bays);
            }
            return out;
        }

        void build() {
            boxes();
            for (int side = 0; side < 4; side++) if (walls[side]) face(side);
            roofOver();
            if (turrets != Turrets.NONE) turrets();
            inside();
        }

        // ---- Walls -------------------------------------------------------------------------------

        private void boxes() {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                for (int y = y0 - foot; y < y0; y++) plinth(x, y, z);
                int edge = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                boolean wall = false;
                for (int side = 0; side < 4; side++) if (walls[side] && depth(side, x, z) < thick) wall = true;
                // A corner between a wall and an open side is still a pier.
                if (!wall && edge < thick && Math.min(x - x0, x1 - x) < thick && Math.min(z - z0, z1 - z) < thick) wall = true;
                for (int y = y0; y < top; y++) {
                    if (wall && shell && edge == thick - 1) set(calm, x, y, z);
                    else if (wall) wall(x, y, z);
                    else m.clear(x, y, z);
                }
                if (!wall) floorTile(x, y0 - 1, z, y0 - 1 == lines[0] - 1);
            }
        }

        private int depth(int side, int x, int z) {
            return switch (side) {
                case 0 -> z - z0;
                case 1 -> x1 - x;
                case 2 -> z1 - z;
                default -> x - x0;
            };
        }

        private void face(int side) {
            int n = length(side), dx = OUT[side][0], dz = OUT[side][1];
            String in = Mason.dir(-dx, -dz);
            // A battered plinth course, and a string course at every stage.
            for (int u = 0; u < n; u++) {
                int x = x(side, u, -1), z = z(side, u, -1);
                if (y0 == lines[0] && foot > 0) {
                    for (int y = y0 - foot; y < y0 + 1; y++) if (m.air(x, y, z)) plinth(x, y, z);
                    if (m.air(x, y0 + 1, z)) stairs(s.trim, x, y0 + 1, z, in, false);
                }
                for (int i = 1; i < lines.length; i++) {
                    if (!course(i)) continue;
                    if (m.air(x, lines[i] - 1, z)) stairs(s.trim, x, lines[i] - 1, z, in, true);
                }
                for (int i = 1; i < lines.length - 1; i++) if (course(i)) trim(x(side, u, 0), lines[i] - 1, z(side, u, 0));
            }
            int[] posts = posts(side);
            for (int k = 0; k + 1 < posts.length; k++) {
                int a = posts[k] + 1, b = posts[k + 1] - 1;
                if (k == 0) a = Math.max(a, thick);
                if (k == posts.length - 2) b = Math.min(b, n - 1 - thick);
                boolean middle = k == (posts.length - 2) / 2;
                for (int i = 0; i < lines.length - 1; i++) {
                    Window w = windows[Math.min(i, windows.length - 1)];
                    boolean door = middle && doors[side] && i == 0;
                    int from = lines[i] + (i == 0 ? 3 : 2), to = lines[i + 1] - 3;
                    if (door) {
                        int head = door(side, (a + b) / 2, Math.min(3, (b - a) / 2), Math.min(lines[1] - lines[0] - 3, 9));
                        from = head + 3;
                    }
                    if (w == Window.LANCETS && middle && litMiddle) lancets(side, a, b, from, to, true);
                    else window(side, a, b, from, to, w);
                    if (rich && !door) enrich(side, a, b, i, from, to, w);
                }
            }
            if (shafts) for (int k = corners ? 0 : 1; k < (corners ? posts.length : posts.length - 1); k++) shaft(side, posts[k]);
        }

        private void enrich(int side, int a, int b, int stage, int from, int to, Window w) {
            int wide = b - a + 1, high = to - from + 1, mid = (a + b) / 2;
            if (thick < 3 || high < 8 || wide < 7) return;
            // A frieze of little posts under the course.
            if (course(stage + 1) && high >= 11) for (int u = a; u <= b; u++) {
                for (int y = lines[stage + 1] - 4; y <= lines[stage + 1] - 2; y++) {
                    int x = x(side, u, 0), z = z(side, u, 0);
                    if (y == lines[stage + 1] - 4) trim(x, y, z);
                    else if (Math.floorMod(u - mid, 4) == 2) trim(x, y, z);
                    else if (Math.floorMod(u - mid, 2) == 0) trimWall(x, y, z);
                    else m.clear(x, y, z);
                }
            }
            // Tall blind arches in the wall to either side of the middle.
            int free = (w == Window.SLIT ? 3 : w == Window.PAIR ? 5 : w == Window.OCULUS ? 5 : 99);
            if (mid + free + 2 >= b && mid + free <= b) for (int sgn = -1; sgn <= 1; sgn += 2) {
                // Room for no more than a slot.
                int u = mid + sgn * free;
                for (int y = from; y <= to - 2; y++) m.clear(x(side, u, 0), y, z(side, u, 0));
                stairs(s.trim, x(side, u, 0), to - 1, z(side, u, 0), Mason.dir(-OUT[side][0], -OUT[side][1]), true);
            }
            for (int c = free + 1; mid + c + 1 < b; c += 4) for (int sgn = -1; sgn <= 1; sgn += 2) for (int k = -1; k <= 1; k++) {
                int u = mid + sgn * (c + k), head = to - 2 - (k == 0 ? 0 : 1);
                for (int y = from; y <= head; y++) m.clear(x(side, u, 0), y, z(side, u, 0));
                if (k != 0) stairs(s.trim, x(side, u, 0), head + 1, z(side, u, 0), along(side, sgn * k), true);
                else trim(x(side, u, 0), head + 1, z(side, u, 0));
                trim(x(side, u, 0), from - 1, z(side, u, 0));
            }
        }

        /** The compass direction of increasing (or, for -1, decreasing) {@code u} along a side. */
        private String along(int side, int way) {
            return Mason.dir(x(side, 1, 0) == x(side, 0, 0) ? 0 : way * (x(side, 1, 0) - x(side, 0, 0)), z(side, 1, 0) == z(side, 0, 0) ? 0 : way * (z(side, 1, 0) - z(side, 0, 0)));
        }

        /** Whether a string course marks line {@code i}: not where plain wall with single slits carries on through it. */
        private boolean course(int i) {
            return i >= lines.length - 1 || windows[Math.min(i, windows.length - 1)] != Window.SLIT || windows[Math.min(i - 1, windows.length - 1)] != Window.SLIT;
        }

        /** A buttress shaft up a face: broad at the foot, a block less at each stage, ending in a lit pinnacle. */
        private void shaft(int side, int u) {
            int dx = OUT[side][0], dz = OUT[side][1], n = length(side);
            String in = Mason.dir(-dx, -dz);
            boolean end = u == 0 || u == n - 1, big = top - y0 >= 36;
            for (int i = 0; i < lines.length - 1; i++) {
                int reach = big && i < Math.max(1, (lines.length - 1) / 2) ? 2 : 1;
                for (int r = 1; r <= reach; r++) {
                    int x = x(side, u, -r), z = z(side, u, -r);
                    for (int y = i == 0 ? y0 - foot : lines[i] - 1; y < lines[i + 1]; y++) wall(x, y, z);
                    trim(x, lines[i + 1] - 1, z);
                    if (big) for (int c = -1; c <= 1; c += 2) {
                        // Slim nook shafts in the angles catch the light.
                        int w = u + c;
                        if (w < 0 || w >= n) continue;
                        int nx = x(side, w, -1), nz = z(side, w, -1);
                        if (r == 1) for (int y = lines[i] + 1; y < lines[i + 1] - 1; y++) if (m.air(nx, y, nz)) trimWall(nx, y, nz);
                    }
                }
                if (reach == 2 && i + 1 >= Math.max(1, (lines.length - 1) / 2)) {
                    stairs(s.trim, x(side, u, -2), lines[i + 1], z(side, u, -2), in, false);
                }
                if (big && course(i + 1)) collar(side, u, reach, lines[i + 1] - 1, i >= (lines.length - 2) / 2);
            }
            if (!big) glow(x(side, u, -2), top - 3, z(side, u, -2));
            // Along the eaves of a hip or a spire there is nothing for one to stand between.
            boolean clear = roof == PartRoof.GABLES || roof == PartRoof.GABLE || end;
            if (roof == PartRoof.FLAT || clear && (!end || turrets == Turrets.NONE)) {
                if (end && side % 2 == 1) return;
                pinnacle(x(side, u, -1), top, z(side, u, -1), big ? 5 : 3);
            }
        }

        /** A moulded ring round a shaft where a course crosses it, lit from below at the upper ones. */
        private void collar(int side, int u, int reach, int y, boolean lit) {
            String in = Mason.dir(-OUT[side][0], -OUT[side][1]);
            for (int c = -1; c <= 1; c++) {
                int w = u + c;
                if (w < 0 || w >= length(side)) continue;
                for (int r = 1; r <= reach; r++) trim(x(side, w, -r), y, z(side, w, -r));
                int x = x(side, w, -reach - 1), z = z(side, w, -reach - 1);
                if (m.air(x, y, z)) stairs(s.trim, x, y, z, in, true);
            }
            if (lit) glow(x(side, u, -reach - 1), y - 2, z(side, u, -reach - 1));
        }

        private int door(int side, int mid, int half, int high) {
            int spring = Math.max(2, high - half - 1);
            for (int d = 0; d < thick + 1; d++) {
                int shrink = d >= thick - 1 ? 1 : 0, h = Math.max(1, half - shrink);
                for (int c = -h; c <= h; c++) for (int y = 0; y < high - shrink; y++) {
                    if (!arch(c, y, h, spring)) continue;
                    if (d < thick) m.clear(x(side, mid + c, d), y0 + y, z(side, mid + c, d));
                }
            }
            int dx = OUT[side][0], dz = OUT[side][1];
            // Two orders of moulding round it, the outer one proud of the wall.
            for (int c = -half - 1; c <= half + 1; c++) for (int y = 0; y <= high + 1; y++) {
                if (arch(c, y, half, spring) || !arch(c, y, half + 1, spring)) continue;
                trim(x(side, mid + c, 0), y0 + y, z(side, mid + c, 0));
                trim(x(side, mid + c, -1), y0 + y, z(side, mid + c, -1));
            }
            for (int c = -half; c <= half; c++) {
                m.clear(x(side, mid + c, -1), y0, z(side, mid + c, -1));
                m.clear(x(side, mid + c, -1), y0 + 1, z(side, mid + c, -1));
                for (int y = y0 - foot; y < y0; y++) plinth(x(side, mid + c, -1), y, z(side, mid + c, -1));
            }
            for (int c = -half - 2; c <= half + 2; c += 2 * half + 4) {
                int x = x(side, mid + c, -1), z = z(side, mid + c, -1);
                if (m.air(x, y0 + 4, z)) {
                    stairs(s.trim, x, y0 + 3, z, Mason.dir(-dx, -dz), true);
                    m.set(x, y0 + 4, z, "minecraft:lantern", "hanging", "false");
                }
            }
            return y0 + high;
        }

        // ---- Windows -----------------------------------------------------------------------------

        private void window(int side, int a, int b, int from, int to, Window kind) {
            int wide = b - a + 1, high = to - from + 1, mid = (a + b) / 2;
            if (wide < 3 || high < 3 || kind == Window.NONE) return;
            boolean even = wide % 2 == 0;
            switch (kind) {
                case TRACERY -> tracery(side, mid, Math.min(5, (wide - (even ? 2 : 1)) / 2 - (wide >= 7 ? 1 : 0)), from, to, true);
                case BLIND -> tracery(side, mid, Math.min(4, (wide - (even ? 2 : 1)) / 2 - (wide >= 7 ? 1 : 0)), from, to, false);
                case LANCETS -> lancets(side, a, b, from, to, false);
                case SLIT -> {
                    int tall = Math.clamp(high - 2, 3, 12), y = from + (high - tall) / 2;
                    for (int k = y; k < y + tall; k++) {
                        m.clear(x(side, mid, 0), k, z(side, mid, 0));
                        m.set(x(side, mid, 1), k, z(side, mid, 1), "minecraft:yellow_stained_glass_pane");
                    }
                    hood(side, mid - 1, mid + 1, y - 1);
                }
                case PAIR -> pair(side, mid, wide, from, to);
                case SLITS -> {
                    int tall = Math.min(5, high - 1), y = from + (high - tall) / 2, off = wide >= 5 ? 1 : 0;
                    for (int c = -off; c <= off; c += Math.max(1, 2 * off)) light(side, mid + c, y, y + tall - 1, true);
                    hood(side, mid - off - 1, mid + off + 1, y - 1);
                    hood(side, mid - off - 1, mid + off + 1, y + tall);
                }
                case OCULUS -> oculus(side, mid, (from + to) / 2, Math.min(wide >= 17 ? 3 : 2, Math.min(wide, high) / 2 - 1));
                case ROSE -> {
                    int r = Math.min(roseMax, Math.min(wide, high) / 2 - 1);
                    if (r >= 3) rose(side, mid, to - r, r);
                    else oculus(side, mid, (from + to) / 2, Math.max(1, r));
                    int left = to - 2 * r - 3 - from;
                    if (r >= 3 && left >= 6) window(side, a, b, from, to - 2 * r - 3, Window.LANCETS);
                }
                case PANEL -> {
                    for (int u = a + 1; u < b; u++) for (int y = from; y <= to; y++) {
                        boolean edge = u == a + 1 || u == b - 1 || y == from || y == to;
                        if (edge) trim(x(side, u, 0), y, z(side, u, 0));
                        else if (thick > 2) m.clear(x(side, u, 0), y, z(side, u, 0));
                    }
                }
                default -> {
                }
            }
        }

        private void lancets(int side, int a, int b, int from, int to, boolean lit) {
            int wide = b - a + 1, high = to - from + 1, mid = (a + b) / 2;
            int lights = wide >= 9 && !lit ? 3 : wide >= 6 ? 2 : 1, tall = Math.min(high, 26);
            for (int k = 0; k < lights; k++) {
                int c = lights == 1 ? mid : lights == 2 ? mid + (k == 0 ? -1 : 1) : mid + (k - 1) * 3;
                light(side, c, from, from + tall - (lights == 3 && k != 1 ? 3 : 1), lit);
            }
            hood(side, mid - (lights == 3 ? 4 : lights), mid + (lights == 3 ? 4 : lights), from - 1);
        }

        /** Two lit slits in a sunk panel, with a sill and a hood: one bright thing on a dark wall. */
        private void pair(int side, int mid, int wide, int from, int to) {
            int half = wide >= 9 ? 4 : wide >= 7 ? 3 : 2, high = Math.min(to - from + 1, 9), y0 = from + (to - from + 1 - high) / 2;
            for (int c = -half; c <= half; c++) for (int k = 0; k < high; k++) {
                int u = mid + c, x = x(side, u, 0), z = z(side, u, 0);
                if (k == 0 || k == high - 1 || Math.abs(c) == half) trim(x, y0 + k, z);
                else if (thick > 2) {
                    m.clear(x, y0 + k, z);
                    if (Math.abs(c) == half / 2 && k > 1 && k < high - 2) pane(side, u, y0 + k, 1, true);
                }
            }
            if (thick <= 2) for (int c = -half / 2; c <= half / 2; c += half / 2 * 2) light(side, mid + c, y0 + 2, y0 + high - 3, true);
            hood(side, mid - half, mid + half, y0);
            hood(side, mid - half, mid + half, y0 + high - 1);
        }

        /** A sill or a hood: a thin moulding just proud of the wall. */
        private void hood(int side, int a, int b, int y) {
            for (int u = a; u <= b; u++) {
                int x = x(side, u, -1), z = z(side, u, -1);
                if (m.air(x, y, z)) stairs(s.trim, x, y, z, Mason.dir(-OUT[side][0], -OUT[side][1]), true);
            }
        }

        /** One narrow light. {@code lit}: amber glass with a light set in the wall behind it. */
        private void light(int side, int u, int from, int to, boolean lit) {
            for (int y = from; y <= to; y++) {
                m.clear(x(side, u, 0), y, z(side, u, 0));
                pane(side, u, y, 1, lit);
                for (int d = 2; d < thick; d++) m.clear(x(side, u, d), y, z(side, u, d));
            }
            stairs(s.trim, x(side, u, 0), to + 1, z(side, u, 0), Mason.dir(-OUT[side][0], -OUT[side][1]), true);
        }

        private void pane(int side, int u, int y, int d, boolean lit) {
            int x = x(side, u, d), z = z(side, u, d);
            if (!lit) {
                m.set(x, y, z, (y % 5 == 0 ? s.glassRich : s.glassPlain).block(seed, x, y, z, 0));
                return;
            }
            m.set(x, y, z, "minecraft:yellow_stained_glass_pane");
            if (thick > 2) m.set(x(side, u, 2), y, z(side, u, 2), "minecraft:ochre_froglight", "axis", "y");
        }

        /** A pointed window of several lights with bars between them and a circle in the head; or the same, blind. */
        private void tracery(int side, int mid, int half, int from, int to, boolean glazed) {
            if (half < 1) {
                if (glazed) light(side, mid, from, Math.min(to, from + 9), false);
                return;
            }
            int high = to - from + 1, rise = arch(half), spring = Math.max(1, high - rise);
            if (high < rise + 2) {
                half = Math.max(1, high / 3);
                rise = arch(half);
                spring = Math.max(1, high - rise);
            }
            for (int c = -half - 1; c <= half + 1; c++) for (int v = -1; v <= high; v++) {
                boolean open = v >= 0 && arch(c, v, half, spring);
                int u = mid + c, y = from + v;
                if (!open) {
                    if (v < 0 || arch(c, v, half + 1, spring)) trim(x(side, u, 0), y, z(side, u, 0));
                    continue;
                }
                m.clear(x(side, u, 0), y, z(side, u, 0));
                int gx = x(side, u, 1), gz = z(side, u, 1);
                if (!glazed) {
                    // Blind: arched panels against the wall behind.
                    if (half >= 3 && c == 0 && v < spring + rise / 2) trimWall(x(side, u, 0), y, z(side, u, 0));
                    continue;
                }
                double r = Math.hypot(c, v - spring - rise * 0.32), ring = half * 0.55;
                boolean bar = half >= 2 && (v < spring - 1 ? half >= 4 ? c == -2 || c == 2 : c == 0 : v == spring - 1 || half >= 3 && Math.abs(r - ring) < 0.55);
                if (v > 2 && v < spring - 2 && v % 7 == 6) bar = true;
                if (bar) trimWall(gx, y, gz);
                else m.set(gx, y, gz, (v >= spring || c == 0 && half >= 4 ? s.glassRich : s.glassPlain).block(seed, gx, y, gz, 0));
                for (int d = 2; d < thick; d++) m.clear(x(side, u, d), y, z(side, u, d));
            }
            hood(side, mid - half - 1, mid + half + 1, from - 1);
        }

        private void oculus(int side, int mid, int cy, int r) {
            for (int c = -r - 1; c <= r + 1; c++) for (int v = -r - 1; v <= r + 1; v++) {
                double d = Math.hypot(c, v);
                if (d > r + 1.3) continue;
                int u = mid + c;
                if (d > r + 0.4) {
                    trim(x(side, u, 0), cy + v, z(side, u, 0));
                    continue;
                }
                m.clear(x(side, u, 0), cy + v, z(side, u, 0));
                m.set(x(side, u, 1), cy + v, z(side, u, 1), "minecraft:yellow_stained_glass_pane");
                m.set(x(side, u, 2), cy + v, z(side, u, 2), "minecraft:ochre_froglight", "axis", "y");
            }
        }

        /** A wheel window: a rim, a ring of petals between spokes, a hub. */
        private void rose(int side, int mid, int cy, int r) {
            int spokes = r >= 5 ? 12 : 8;
            for (int c = -r - 1; c <= r + 1; c++) for (int v = -r - 1; v <= r + 1; v++) {
                double d = Math.hypot(c, v);
                int u = mid + c, y = cy + v, x = x(side, u, 1), z = z(side, u, 1);
                if (d > r + 1.35) continue;
                if (d > r + 0.35) {
                    trim(x(side, u, 0), y, z(side, u, 0));
                    int ox = x(side, u, -1), oz = z(side, u, -1);
                    if (m.air(ox, y, oz) && v < 0) stairs(s.trim, ox, y, oz, Mason.dir(-OUT[side][0], -OUT[side][1]), true);
                    continue;
                }
                m.clear(x(side, u, 0), y, z(side, u, 0));
                double turn = Math.atan2(v, c) / (2 * Math.PI) * spokes, off = Math.abs(turn - Math.rint(turn)) / spokes * 2 * Math.PI * d;
                double hub = r * 0.3, ring = r * 0.68;
                boolean stone = d > hub + 0.2 && (off < 0.5 && (r < 5 || d < ring + 0.6 || r >= 6) || r >= 5 && Math.abs(d - ring) < 0.45);
                if (Math.abs(d - hub) < 0.35 && r >= 5) stone = true;
                if (stone) trim(x, y, z);
                else m.set(x, y, z, (d < hub ? "minecraft:blue_stained_glass_pane" : s.glassRich.block(seed, x, y, z, 0)));
                for (int k = 2; k < thick; k++) m.clear(x(side, u, k), y, z(side, u, k));
            }
            backlight(side, mid, cy, r);
        }

        /** Light behind a rose, so it reads from outside after dark. */
        private void backlight(int side, int mid, int cy, int r) {
            if (!accents) return;
            for (int[] d : new int[][]{{0, 0}, {r - 2, 0}, {2 - r, 0}, {0, r - 2}, {0, 2 - r}}) glow(x(side, mid + d[0], thick), cy + d[1], z(side, mid + d[0], thick));
        }

        // ---- Roof --------------------------------------------------------------------------------

        private int height(int x, int z) {
            int dx = Math.min(x - x0, x1 - x) + 1, dz = Math.min(z - z0, z1 - z) + 1;
            if (dx < 0 || dz < 0) return NONE;
            return switch (roof) {
                case FLAT -> NONE;
                case HIP -> top + (int) Math.floor(Math.min(dx, dz) * pitch);
                case GABLE -> {
                    if (ridgeX ? dx == 0 : dz == 0) yield NONE;
                    yield top + (int) Math.floor((ridgeX ? dz : dx) * pitch);
                }
                case SPIRE -> {
                    double hx = (x1 - x0) / 2.0, hz = (z1 - z0) / 2.0;
                    double rx = Math.abs(x - x0 - hx) / (hx + 1), rz = Math.abs(z - z0 - hz) / (hz + 1);
                    double r = Math.max(Math.max(rx, rz), (rx + rz) * 0.7071);
                    if (r > 1) yield NONE;
                    double t = 1 - r, tall = (Math.min(hx, hz) + 1) * pitch;
                    // A broached foot: the slope steepens over the first few courses.
                    yield top + (int) Math.floor(tall * (t < 0.15 ? t * 0.7 : t * 1.053 - 0.053));
                }
                case GABLES -> {
                    int hip = top + (int) Math.floor(Math.min(dx, dz) * pitch * 0.8);
                    if (dx == 0 || dz == 0) yield NONE;
                    int best = hip;
                    for (int side = 0; side < 4; side++) {
                        int into = depth(side, x, z);
                        if (into > (side % 2 == 0 ? z1 - z0 : x1 - x0) / 2) continue;
                        int u = side == 0 ? x - x0 : side == 1 ? z - z0 : side == 2 ? x1 - x : z1 - z;
                        best = Math.max(best, bayGable(side, u));
                    }
                    yield best;
                }
            };
        }

        /** The gable over one bay of a side, at {@code u} along it. */
        private int bayGable(int side, int u) {
            int[] posts = posts(side);
            for (int k = 0; k + 1 < posts.length; k++) {
                if (u < posts[k] || u > posts[k + 1]) continue;
                double mid = (posts[k] + posts[k + 1]) / 2.0, half = (posts[k + 1] - posts[k]) / 2.0;
                return top + (int) Math.floor((half - Math.abs(u - mid)) * Math.max(1.6, pitch));
            }
            return NONE;
        }

        private void roofOver() {
            if (roof == PartRoof.FLAT) {
                parapet();
                return;
            }
            int[][] h = new int[x1 - x0 + 3][z1 - z0 + 3];
            int peak = NONE;
            for (int i = 0; i < h.length; i++) for (int j = 0; j < h[0].length; j++) {
                h[i][j] = height(x0 - 1 + i, z0 - 1 + j);
                peak = Math.max(peak, h[i][j]);
            }
            for (int i = 0; i < h.length; i++) for (int j = 0; j < h[0].length; j++) {
                if (h[i][j] == NONE) continue;
                int x = x0 - 1 + i, z = z0 - 1 + j, low = h[i][j], up = -1, rise = 0;
                for (int d = 0; d < 4; d++) {
                    int ni = i + OUT[d][0], nj = j + OUT[d][1];
                    int o = ni < 0 || nj < 0 || ni >= h.length || nj >= h[0].length || h[ni][nj] == NONE ? top - 1 : h[ni][nj];
                    low = Math.min(low, o);
                    if (o - h[i][j] > rise) {
                        rise = o - h[i][j];
                        up = d;
                    }
                }
                // So steep that its courses would only meet at their edges.
                if (roof == PartRoof.SPIRE && shell) low--;
                boolean front = gableFront(x, z);
                for (int y = Math.max(top, front ? top : low); y <= h[i][j]; y++) {
                    if (front) {
                        wall(x, y, z);
                        continue;
                    }
                    if (y == h[i][j] && up >= 0) stairs(s.roof, x, y, z, Mason.dir(OUT[up][0], OUT[up][1]), false);
                    else if (y == h[i][j] && y > top && up < 0) m.set(x, y, z, s.ridge.block(seed, x, y, z, 0));
                    else m.set(x, y, z, s.roof.block(seed, x, y, z, 0));
                }
                if (!front && h[i][j] == top && (i == 0 || j == 0 || i == h.length - 1 || j == h[0].length - 1)) {
                    // The eaves: a course of corbels under the overhang.
                    int side = i == 0 ? 3 : i == h.length - 1 ? 1 : j == 0 ? 0 : 2;
                    stairs(s.trim, x, top - 1, z, Mason.dir(-OUT[side][0], -OUT[side][1]), true);
                }
                if (front) {
                    // Stone coping standing over the tiles.
                    if (up >= 0) stairs(s.trim, x, h[i][j] + 1, z, Mason.dir(OUT[up][0], OUT[up][1]), false);
                    else trim(x, h[i][j] + 1, z);
                }
            }
            for (int side = 0; side < 4; side++) gables(side);
            crest(h);
        }

        /** Cells of a wall that carries on up as a gable. */
        private boolean gableFront(int x, int z) {
            if (roof == PartRoof.GABLES) return x == x0 || x == x1 || z == z0 || z == z1;
            return roof == PartRoof.GABLE && (ridgeX ? x == x0 && walls[3] || x == x1 && walls[1] : z == z0 && walls[0] || z == z1 && walls[2]);
        }

        private void gables(int side) {
            if (!walls[side] || gable == Window.NONE) return;
            if (roof == PartRoof.GABLES) {
                int[] posts = posts(side);
                for (int k = 0; k + 1 < posts.length; k++) {
                    int half = (posts[k + 1] - posts[k]) / 2, mid = (posts[k] + posts[k + 1]) / 2;
                    int rise = (int) (half * Math.max(1.6, pitch));
                    if (rise >= 9) back(side, mid - half + 2, mid + half - 2);
                    if (rise >= 9) light(side, mid, top, top + rise / 2, false);
                    finial(x(side, mid, 0), top + rise + 2, z(side, mid, 0));
                }
            } else if (roof == PartRoof.GABLE && side % 2 == (ridgeX ? 1 : 0)) {
                int n = length(side), mid = (n - 1) / 2, rise = (int) ((n + 1) / 2 * pitch);
                back(side, 1, n - 2);
                int r = Math.min(7, Math.min(n / 2 - 3, rise / 3));
                if (gable == Window.ROSE && r >= 3) rose(side, mid, top + r, r);
                else if (rise >= 10) for (int c = -1; c <= 1; c++) light(side, mid + c * 2, top + 1, top + rise / 2 - Math.abs(c) * 3, false);
                finial(x(side, mid, 0), top + rise + 2, z(side, mid, 0));
            }
        }

        /** The inner skin of a gable, under the roof. */
        private void back(int side, int a, int b) {
            for (int u = a; u <= b; u++) {
                int x = x(side, u, 1), z = z(side, u, 1), h = height(x, z);
                for (int y = top; y < h - 1; y++) if (m.air(x, y, z)) wall(x, y, z);
            }
        }

        /** Finials along the tops: at the ends of a ridge, or on a point. */
        private void crest(int[][] h) {
            int peak = NONE;
            for (int[] row : h) for (int v : row) peak = Math.max(peak, v);
            List<int[]> tops = new ArrayList<>();
            for (int i = 0; i < h.length; i++) for (int j = 0; j < h[0].length; j++) if (h[i][j] == peak) tops.add(new int[]{x0 - 1 + i, z0 - 1 + j});
            if (tops.isEmpty()) return;
            int[] a = tops.get(0), b = tops.get(tops.size() - 1);
            int long_ = Math.max(b[0] - a[0], b[1] - a[1]);
            if (roof == PartRoof.SPIRE || long_ <= 2) {
                finial((a[0] + b[0]) / 2, peak + 1, (a[1] + b[1]) / 2);
            } else if (roof != PartRoof.GABLE) {
                finial(a[0], peak + 1, a[1]);
                finial(b[0], peak + 1, b[1]);
            }
        }

        private void parapet() {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                floorTile(x, top - 1, z, true);
                int edge = Math.min(Math.min(x - x0, x1 - x), Math.min(z - z0, z1 - z));
                if (edge != 0) continue;
                trim(x, top, z);
                int along = x == x0 || x == x1 ? z - z0 : x - x0;
                if (along % 4 < 2) trim(x, top + 1, z);
            }
            for (int side = 0; side < 4; side++) for (int u = 0; u < length(side); u++) {
                int x = x(side, u, -1), z = z(side, u, -1);
                if (m.air(x, top - 1, z)) stairs(s.trim, x, top - 1, z, Mason.dir(-OUT[side][0], -OUT[side][1]), true);
            }
        }

        // ---- Turrets -----------------------------------------------------------------------------

        /** {radius, foot, top of the wall} of the corner turrets. */
        int[] turret() {
            int r = Math.clamp(Math.min(x1 - x0, z1 - z0) / 9 + 1, 2, 4);
            return new int[]{r, turrets == Turrets.FULL ? y0 : Math.max(y0 + 4, top - 4 * r - 2), top + 2 * r + 1};
        }

        private void turrets() {
            int[] t = turret();
            for (int[] c : new int[][]{{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}}) {
                Masses.this.turret(c[0], c[1], t[0], t[1], t[2], turrets == Turrets.FULL);
            }
        }

        // ---- Inside ------------------------------------------------------------------------------

        private void inside() {
            if (shell) return;
            int ix0 = x0 + (walls[3] ? thick : 0), ix1 = x1 - (walls[1] ? thick : 0), iz0 = z0 + (walls[0] ? thick : 0), iz1 = z1 - (walls[2] ? thick : 0);
            int w = ix1 - ix0 + 1, l = iz1 - iz0 + 1;
            if (w < 3 || l < 3) return;
            if (floors && lines.length > 2) {
                for (int i = 1; i < lines.length - 1; i++) {
                    for (int x = ix0; x <= ix1; x++) for (int z = iz0; z <= iz1; z++) floorTile(x, lines[i] - 1, z, false);
                }
                if (w >= 25 && l >= 25) hall(ix0, iz0, ix1, iz1);
                if (stair && w >= 5 && l >= 5) climb(ix0, iz0, ix1, iz1, y0, lines[lines.length - 2]);
            }
            for (int i = 0; i < lines.length - 1; i++) {
                if (!floors && i > 0) break;
                int ceil = floors ? lines[i + 1] - 2 : top - 1, floor = lines[i];
                lamps(ix0, iz0, ix1, iz1, floor, ceil, floors && i < lines.length - 2);
            }
        }

        private void lamps(int ax, int az, int bx, int bz, int floor, int ceil, boolean ceiled) {
            // Close and low enough that no corner of the floor is left dark for monsters.
            int nx = Math.max(1, (int) Math.ceil((bx - ax + 1) / 8.0)), nz = Math.max(1, (int) Math.ceil((bz - az + 1) / 8.0));
            for (int i = 0; i < nx; i++) for (int j = 0; j < nz; j++) {
                int x = ax + (int) Math.round((i + 0.5) * (bx - ax) / nx), z = az + (int) Math.round((j + 0.5) * (bz - az) / nz);
                int at = Math.max(floor + 3, Math.min(ceil, floor + 5));
                if (!ceiled && !floors) {
                    // Under an open roof the chains hang from tie beams.
                    int beam = Math.min(top - 1, floor + 16);
                    for (int y = at + 1; y < beam; y++) m.setIfAir(x, y, z, "minecraft:iron_chain", "axis", "y");
                } else {
                    for (int y = at + 1; y <= ceil; y++) m.setIfAir(x, y, z, "minecraft:iron_chain", "axis", "y");
                }
                m.setIfAir(x, at, z, "minecraft:lantern", "hanging", "true");
            }
        }

        /** A stair from this block's top floor into the narrower one standing on it, hung inside that one's walls. */
        void climbInto(Mass next) {
            int in = next.thick + 1, ax = next.x0 + in, az = next.z0 + in, bx = next.x1 - in, bz = next.z1 - in;
            if (bx - ax < 3 || bz - az < 3) return;
            int from = floors ? lines[lines.length - 2] : y0;
            climb(ax, az, bx, bz, from, next.y0);
            // Posts at the turns carry it.
            for (int[] c : new int[][]{{ax, az}, {bx, az}, {bx, bz}, {ax, bz}}) {
                int y = from;
                while (y < next.y0 - 1 && m.air(c[0], y, c[1])) y++;
                if (y < next.y0 - 1) for (int k = from; k < y; k++) m.set(c[0], k, c[1], s.timberFence);
            }
        }

        /** Whether {@code y} is a step or two above a floor, where people get on and off. */
        private boolean landing(int y) {
            for (int line : lines) if (y >= line && y <= line + 3) return true;
            return false;
        }

        /** Breaks up a great floor: piers to carry the one above and to stand behind, and a railed deck half way up between them. */
        private void hall(int ax, int az, int bx, int bz) {
            int cx = (ax + bx) / 2, cz = (az + bz) / 2, reach = (Math.min(bx - ax, bz - az) / 2 - 5) / 10 * 10;
            for (int i = 0; i < lines.length - 1; i++) {
                int floor = lines[i], ceil = lines[i + 1] - 2, high = ceil - floor + 1;
                for (int gx = -reach + 5; gx <= reach; gx += 10) for (int gz = -reach + 5; gz <= reach; gz += 10) {
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        boolean core = dx == 0 || dz == 0;
                        int x = cx + gx + dx, z = cz + gz + dz;
                        for (int y = floor; y <= ceil; y++) {
                            if (y == floor || y == ceil) trim(x, y, z);
                            else if (core) wall(x, y, z);
                        }
                    }
                }
                int deck = floor + Math.max(5, high / 2);
                if (high < 12 || reach < 10) continue;
                // The deck, between the middle four piers, with a flight down to the floor.
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    m.set(cx + dx, deck - 1, cz + dz, s.timber);
                    boolean edge = Math.abs(dx) == 4 || Math.abs(dz) == 4, way = dx == 4 && Math.abs(dz) <= 1;
                    for (int k = 0; k < 3; k++) m.clear(cx + dx, deck + k, cz + dz);
                    if (edge && !way) m.set(cx + dx, deck, cz + dz, s.timberFence);
                }
                for (int k = 0; k < deck - floor; k++) for (int dz = -1; dz <= 1; dz++) {
                    int x = cx + 5 + k, y = deck - 1 - k;
                    if (x > bx - 3) continue;
                    m.stairs(x, y, cz + dz, s.timberStairs, "west", false);
                    for (int c = 1; c <= 3; c++) m.clear(x, y + c, cz + dz);
                }
                m.setIfAir(cx, deck - 2, cz, "minecraft:lantern", "hanging", "true");
                for (int side = -1; side <= 1; side += 2) m.set(cx - 4, deck + 1, cz + 4 * side, "minecraft:lantern", "hanging", "false");
            }
        }

        /** A stair round the walls from floor to floor, one block up for one along, level at the corners. */
        private void climb(int ax, int az, int bx, int bz, int from, int to) {
            List<int[]> ring = new ArrayList<>();
            for (int z = bz - 2; z > az; z--) ring.add(new int[]{ax, z, 0});
            for (int x = ax; x < bx; x++) ring.add(new int[]{x, az, 1});
            for (int z = az; z < bz; z++) ring.add(new int[]{bx, z, 2});
            for (int x = bx; x > ax; x--) ring.add(new int[]{x, bz, 3});
            ring.add(new int[]{ax, bz, 0});
            ring.add(new int[]{ax, bz - 1, 0});
            boolean broad = bx - ax >= 14 && bz - az >= 14;
            int at = 0, y = from;
            for (int guard = 0; y < to && guard < 4000; guard++) {
                int[] c = ring.get(at % ring.size()), before = ring.get((at + ring.size() - 1) % ring.size());
                boolean turn = c[2] != before[2] && at > 0;
                if (turn) {
                    slabTile(c[0], y - 1, c[1]);
                    for (int k = 0; k < 3; k++) m.clear(c[0], y + k, c[1]);
                } else {
                    // Two abreast where there is room, narrowing at the corners, with a rail over the drop.
                    int ix = c[2] == 0 ? 1 : c[2] == 2 ? -1 : 0, iz = c[2] == 1 ? 1 : c[2] == 3 ? -1 : 0;
                    int corner = c[2] % 2 == 0 ? Math.min(c[1] - az, bz - c[1]) : Math.min(c[0] - ax, bx - c[0]);
                    boolean wide = broad && corner >= 2;
                    for (int w = 0; w <= (wide ? 1 : 0); w++) {
                        m.stairs(c[0] + ix * w, y, c[1] + iz * w, s.timberStairs, Mason.dir(OUT[c[2]][0], OUT[c[2]][1]), false);
                        for (int k = 1; k <= 3; k++) m.clear(c[0] + ix * w, y + k, c[1] + iz * w);
                    }
                    int over = Integer.MAX_VALUE;
                    for (int line : lines) if (line >= y) over = Math.min(over, line - y);
                    if (broad && corner >= 3 && y >= from + 4 && over > 2 && !landing(y)) {
                        int rx = c[0] + ix * 2, rz = c[1] + iz * 2;
                        if (m.air(rx, y, rz) && m.air(rx, y + 1, rz)) {
                            m.set(rx, y, rz, s.timberFence);
                            m.set(rx, y + 1, rz, s.timberFence);
                        }
                    }
                    y++;
                }
                at++;
            }
        }
    }

    // ---- Shared details --------------------------------------------------------------------------

    /** How far a pointed arch rises over its springing, for a half width. */
    private static int arch(int half) {
        return (int) Math.round((half + 0.5) * 1.5);
    }

    /** Whether a cell is inside a pointed arch {@code 2 * half + 1} wide that springs at {@code spring}. */
    static boolean arch(int c, int v, int half, int spring) {
        if (v < 0 || Math.abs(c) > half) return false;
        if (v < spring) return true;
        // Two arcs, each struck from beyond the middle.
        double w = half + 0.5, r = w * 1.6, x = Math.abs(c) + (r - w), y = v - spring + 0.5;
        return x * x + y * y <= r * r + 0.2;
    }

    void set(Style.Mix mix, int x, int y, int z) {
        m.set(x, y, z, mix.block(seed, x, y, z, 0));
    }

    static long key(int x, int y, int z) {
        return ((long) (x + 4096) << 40) | ((long) (y + 4096) << 20) | (z + 4096);
    }

    void wall(int x, int y, int z) {
        m.set(x, y, z, s.wall.block(seed, x, y, z, 0.02));
    }

    void plinth(int x, int y, int z) {
        m.set(x, y, z, s.plinth.block(seed, x, y, z, 0));
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, s.trim.block(seed, x, y, z, 0));
    }

    void trimWall(int x, int y, int z) {
        m.set(x, y, z, s.trim.wall(seed, x, y, z, 0));
    }

    void stairs(Style.Mix mix, int x, int y, int z, String facing, boolean upside) {
        m.stairs(x, y, z, mix.stairs(seed, x, y, z, 0), facing, upside);
    }

    void slabTile(int x, int y, int z) {
        m.set(x, y, z, s.timber);
    }

    void floorTile(int x, int y, int z, boolean stone) {
        if (!stone) {
            m.set(x, y, z, s.timber);
            return;
        }
        boolean line = Math.floorMod(x, 4) == 0 && Math.floorMod(z, 4) == 0;
        m.set(x, y, z, (line ? s.floorAccent : s.floorField).block(seed, x, y, z, 0));
    }

    /** Crystals round the foot, a slim post and a light on the point. */
    void finial(int x, int y, int z) {
        m.set(x, y, z, s.roof.block(seed, x, y, z, 0));
        for (int[] d : OUT) if (m.air(x + d[0], y, z + d[1])) {
            m.set(x + d[0], y, z + d[1], "minecraft:amethyst_cluster", "facing", Mason.dir(d[0], d[1]));
        }
        point(x, y + 1, z);
        point(x, y + 2, z);
        m.set(x, y + 3, z, "minecraft:end_rod", "facing", "up");
    }

    /** A slim post in the roof's covering, where it comes as one. */
    private void point(int x, int y, int z) {
        if (s.roof.hasWall()) m.set(x, y, z, s.roof.wall(seed, x, y, z, 0));
        else trimWall(x, y, z);
    }

    /** Light with no lamp to be seen, if caps and collars are lit. */
    void glow(int x, int y, int z) {
        if (accents) m.setIfAir(x, y, z, "minecraft:light", "level", "12", "waterlogged", "false");
    }

    /** A square shaft with a cap: four blocks of wall, a little roof, a point. */
    void pinnacle(int x, int y, int z, int high) {
        for (int k = 0; k < high; k++) wall(x, y + k, z);
        trim(x, y + high, z);
        for (int[] d : OUT) if (m.air(x + d[0], y + high, z + d[1])) stairs(s.trim, x + d[0], y + high, z + d[1], Mason.dir(-d[0], -d[1]), true);
        m.set(x, y + high + 1, z, s.roof.block(seed, x, y + high + 1, z, 0));
        for (int[] d : OUT) if (m.air(x + d[0], y + high + 1, z + d[1])) stairs(s.roof, x + d[0], y + high + 1, z + d[1], Mason.dir(-d[0], -d[1]), false);
        m.set(x, y + high + 2, z, s.roof.block(seed, x, y + high + 2, z, 0));
        point(x, y + high + 3, z);
        m.set(x, y + high + 4, z, "minecraft:end_rod", "facing", "up");
    }

    /** A round turret with a cone on it; corbelled out of the corner unless it comes up from the ground. */
    void turret(int cx, int cz, int r, int from, int to, boolean ground) {
        double edge = r + 0.35;
        int cone = (int) Math.round((r + 1.5) * 2.6);
        for (int x = -r - 1; x <= r + 1; x++) for (int z = -r - 1; z <= r + 1; z++) {
            double d = Math.hypot(x, z);
            int wx = cx + x, wz = cz + z;
            if (d <= edge) {
                boolean shell = d > edge - 1.3;
                int start = from;
                if (!ground) start = from - (int) Math.round((edge - d) * 1.6);
                for (int y = start; y < to; y++) {
                    if (shell || y < from || r < 3) wall(wx, y, wz);
                    else m.clear(wx, y, wz);
                }
                trim(wx, to - 1, wz);
                if (!ground && m.air(wx, start - 1, wz)) stairs(s.trim, wx, start - 1, wz, facingIn(x, z), true);
                if (ground) plinth(wx, from - 1, wz);
            } else if (d <= edge + 1) {
                stairs(s.trim, wx, to - 1, wz, facingIn(x, z), true);
            }
            // The cone.
            double t = 1 - d / (r + 1.5);
            if (t <= 0) continue;
            int h = to + (int) Math.floor(t * cone);
            double under = 1 - Math.min(r + 1.5, d + 1) / (r + 1.5);
            for (int y = Math.max(to, to + (int) Math.floor(under * cone)); y <= h; y++) {
                if (y == h && d > 0.5) stairs(s.roof, wx, y, wz, facingIn(x, z), false);
                else m.set(wx, y, wz, s.roof.block(seed, wx, y, wz, 0));
            }
        }
        // Loops on the outer faces, lit from inside.
        for (int[] d : OUT) {
            int wx = cx + d[0] * r, wz = cz + d[1] * r;
            int y = to - Math.min(6, Math.max(4, (to - from) / 2));
            if (!m.air(wx + d[0], y, wz + d[1])) continue;
            for (int k = 0; k < 3; k++) {
                m.set(wx, y + k, wz, "minecraft:yellow_stained_glass_pane");
                m.set(wx - d[0], y + k, wz - d[1], "minecraft:ochre_froglight", "axis", "y");
            }
        }
        finial(cx, to + cone, cz);
        for (int[] d : OUT) glow(cx + d[0] * (r + 1), to - 3, cz + d[1] * (r + 1));
    }

    private static String facingIn(int x, int z) {
        return Math.abs(x) >= Math.abs(z) ? Mason.dir(-x, 0) : Mason.dir(0, -z);
    }

    void steps(int x, int y, int z, String facing) {
        stairs(s.trim, x, y, z, facing, false);
        for (int k = 1; k <= 3; k++) m.clear(x, y + k, z);
    }

    void open(int x, int y, int z) {
        m.clear(x, y, z);
    }

    /** Opens a crossing to all four arms with tall arches, up to {@code high}. */
    void lantern(Mass a, int high) {
        for (int side = 0; side < 4; side++) {
            int mid = a.length(side) / 2, half = mid - a.thick - 1, spring = Math.max(3, high - arch(half));
            for (int c = -half - 1; c <= half + 1; c++) for (int v = 0; v <= high + 1; v++) {
                boolean in = arch(c, v, half, spring);
                if (!in && !arch(c, v, half + 1, spring)) continue;
                for (int d = -1; d < a.thick; d++) {
                    int x = a.x(side, mid + c, d), z = a.z(side, mid + c, d);
                    if (in) m.clear(x, a.y0 + v, z);
                    else if (d >= 0) trim(x, a.y0 + v, z);
                }
            }
            for (int c = -half; c <= half; c++) for (int d = -1; d < a.thick; d++) floorTile(a.x(side, mid + c, d), a.y0 - 1, a.z(side, mid + c, d), true);
        }
    }

    Mass mass(int x0, int z0, int x1, int z1, int y0, int top) {
        return new Mass(x0, z0, x1, z1, y0, top);
    }

    private static int odd(int n) {
        return n % 2 == 0 ? n - 1 : n;
    }

    private Window window() {
        return Window.valueOf(p.get(Params.PART_WINDOWS).name());
    }

    /** The chosen window where there is only one kind to a wall. */
    private Window[] one() {
        Window w = window();
        return new Window[]{w == Window.SPARSE ? Window.SLIT : w};
    }

    // ---- The parts -------------------------------------------------------------------------------

    private void greatHall() {
        int l = p.integer(Params.LENGTH), half = odd(p.integer(Params.WIDTH)) / 2, h = p.integer(Params.HEIGHT);
        Mass a = mass(0, -half, l - 1, half, 0, h);
        a.thick = 3;
        a.bay = window() == Window.SPARSE ? 17 : 8;
        a.stages(p.integer(Params.PART_STAGES));
        a.floors = a.lines.length > 2 && p.bool(Params.PART_FLOORS);
        a.windows = stageWindows(a.lines.length - 1);
        a.rich = window() == Window.SPARSE;
        a.roof = p.get(Params.PART_ROOF);
        a.pitch = a.roof == PartRoof.SPIRE ? 2.4 : half > 12 ? 1.25 : 1.6;
        a.turrets = p.get(Params.TURRETS);
        a.gable = p.bool(Params.ROSE) ? Window.ROSE : Window.LANCETS;
        a.doors[3] = true;
        a.build();
        flyers(a, a.top);
        if (!a.floors) trusses(a);
        if (furnish) hallFurniture(a);
    }

    /** The chosen window in the tall stages; slits below them in a tall building, for weight at the foot. */
    private Window[] stageWindows(int stages) {
        Window w = window();
        if (w == Window.SPARSE) {
            Window[] out = new Window[stages];
            Arrays.fill(out, Window.SLIT);
            for (int i = 0; i < Math.max(1, stages / 2); i++) out[i] = Window.PAIR;
            if (stages > 2) out[stages - 1] = Window.OCULUS;
            return out;
        }
        if (stages < 3) return new Window[]{w};
        Window[] out = new Window[stages];
        Arrays.fill(out, w);
        if (w == Window.TRACERY || w == Window.LANCETS) out[0] = Window.BLIND;
        return out;
    }

    /** Tie beams and braces across a hall open to its roof. */
    private void trusses(Mass a) {
        int half = (a.z1 - a.z0) / 2 - a.thick;
        for (int u : a.posts(0)) {
            int x = a.x0 + u;
            if (x < a.x0 + a.thick || x > a.x1 - a.thick) continue;
            int y = a.top - 1;
            for (int z = -half; z <= half; z++) {
                int cz = (a.z0 + a.z1) / 2 + z;
                m.setIfAir(x, y, cz, s.timberLog, "axis", "z");
                int in = half - Math.abs(z);
                if (in < 4) for (int k = 1; k <= 4 - in; k++) m.setIfAir(x, y - k, cz, s.timberLog, "axis", in == 0 ? "y" : "z");
            }
        }
    }

    private void hallFurniture(Mass a) {
        int ax = a.x0 + a.thick, bx = a.x1 - a.thick, half = (a.z1 - a.z0) / 2 - a.thick;
        if (bx - ax < 12 || half < 3) return;
        // A dais and high table at the far end, long tables down the sides, a runner between.
        for (int z = -half; z <= half; z++) for (int x = bx - 4; x <= bx; x++) {
            m.set(x, 0, z, x == bx - 4 ? s.trim.block(seed, x, 0, z, 0) : s.timber);
        }
        for (int z = -half; z <= half; z++) stairs(s.trim, bx - 4, 0, z, "east", false);
        for (int z = -Math.min(half - 1, 4); z <= Math.min(half - 1, 4); z++) {
            m.set(bx - 2, 1, z, s.timberSlab, "type", "top");
            if (z % 2 == 0) m.stairs(bx, 1, z, s.timberStairs, "east", false);
        }
        for (int x = ax; x < bx - 5; x++) m.setIfAir(x, 0, 0, s.carpet);
        if (half < 5) return;
        for (int side = -1; side <= 1; side += 2) for (int x = ax + 4; x < bx - 8; x++) {
            if ((x - ax) % 8 == 3) continue;
            m.setIfAir(x, 0, side * (half - 2), s.timberSlab, "type", "top");
            if (x % 3 == 0) m.setIfAir(x, 1, side * (half - 2), "minecraft:candle", "candles", "3", "lit", "true");
            m.setIfAir(x, 0, side * (half - 1), s.timberStairs, "facing", Mason.dir(0, side), "half", "bottom");
        }
    }

    /** A front on its own: a tall gabled screen with a rose, to finish off anything. */
    private void roseFront() {
        int w = odd(p.integer(Params.WIDTH)), half = w / 2, h = p.integer(Params.HEIGHT);
        Mass a = mass(0, -half, 4, half, 0, h);
        a.thick = 2;
        a.bay = Math.max(8, w / 3);
        a.roof = PartRoof.GABLE;
        a.pitch = 1.8;
        a.gable = Window.LANCETS;
        a.stages(1);
        a.windows = one();
        a.doors[3] = a.doors[1] = true;
        a.corners = false;
        a.build();
        int r = Math.clamp(Math.min(half - 3, h / 4), 3, 9);
        for (int side = 1; side <= 3; side += 2) {
            int mid = half;
            clearFace(a, side, mid - r - 2, mid + r + 2, h - 2 * r - 5, h - 1);
            a.rose(side, mid, h - r - 3, r);
        }
        int tr = Math.clamp(w / 10 + 1, 2, 4);
        for (int z = -half; z <= half; z += 2 * half) turret(2, z, tr, 0, h + 3, true);
    }

    private void clearFace(Mass a, int side, int u0, int u1, int y0, int y1) {
        for (int u = Math.max(1, u0); u <= Math.min(a.length(side) - 2, u1); u++) for (int y = y0; y <= y1; y++) {
            m.clear(a.x(side, u, -1), y, a.z(side, u, -1));
            m.clear(a.x(side, u, -2), y, a.z(side, u, -2));
            wall(a.x(side, u, 0), y, a.z(side, u, 0));
            wall(a.x(side, u, 1), y, a.z(side, u, 1));
        }
    }

    /** Two square towers with lit eyes and a rose between them, over a passage that runs right through. */
    private void gateFront() {
        int w = odd(p.integer(Params.WIDTH)), l = p.integer(Params.LENGTH), h = p.integer(Params.HEIGHT);
        int t = odd(Math.clamp(Math.round(w * 0.32f), 9, 17)), half = w / 2;
        Mass mid = mass(2, -half + t - 2, l - 3, half - t + 2, 0, Math.round(h * 0.86f));
        mid.thick = 3;
        mid.bay = 200;
        mid.shafts = false;
        mid.stages(2);
        // The room over the passage is level with a floor of the towers, so they open into it.
        Mass plan = mass(0, 0, 1, 1, 0, h).stages(Math.max(3, p.integer(Params.PART_STAGES)));
        int want = Math.min(mid.top - 9, Math.max(13, mid.top / 2)), over = plan.lines[1];
        for (int i = 1; i < plan.lines.length - 1; i++) if (plan.lines[i] <= mid.top - 9 && Math.abs(plan.lines[i] - want) < Math.abs(over - want)) over = plan.lines[i];
        mid.lines[1] = over;
        mid.windows = new Window[]{Window.NONE, Window.ROSE};
        mid.roof = PartRoof.GABLE;
        mid.ridgeX = false;
        mid.pitch = 1.5;
        mid.walls[0] = mid.walls[2] = false;
        mid.gable = Window.NONE;
        mid.floors = true;
        mid.stair = false;
        mid.build();
        // The passage, wide enough to ride through.
        int hw = Math.clamp((half - t) - 1, 2, 4), high = mid.lines[1] - 4;
        for (int side = 1; side <= 3; side += 2) mid.door(side, half - t + 2, hw, high);
        for (int x = mid.x0 + 3; x <= mid.x1 - 3; x++) for (int c = -hw; c <= hw; c++) floorTile(x, -1, c, true);
        // Murder holes over it, and a grating drawn up in the head of each arch.
        for (int x = mid.x0 + 5; x <= mid.x1 - 5; x += 3) for (int c = -1; c <= 1; c++) m.set(x, over - 1, 2 * c, s.timberTrapdoor, "half", "top", "open", "false", "facing", "east");
        for (int x : new int[]{mid.x0 + 1, mid.x1 - 1}) for (int c = -hw; c <= hw; c++) for (int y = 6; y < high; y++) if (m.air(x, y, c)) m.set(x, y, c, "minecraft:iron_bars");
        for (int side = -1; side <= 1; side += 2) {
            int a = side < 0 ? -half : half - t + 1;
            Mass tower = mass(0, a, l - 1, a + t - 1, 0, h);
            tower.thick = 3;
            tower.bay = Math.max(l, t);
            tower.stages(Math.max(3, p.integer(Params.PART_STAGES)));
            tower.floors = true;
            tower.windows = new Window[tower.lines.length - 1];
            Arrays.fill(tower.windows, Window.SLIT);
            for (int i = 0; i < Math.max(1, tower.windows.length / 2); i++) tower.windows[i] = Window.PAIR;
            tower.windows[tower.windows.length - 1] = Window.OCULUS;
            tower.rich = true;
            tower.roof = PartRoof.HIP;
            tower.pitch = 2;
            tower.build();
            // Doors from the tower into the room over the passage, at both ends in case the stair is passing one of them.
            for (int x : new int[]{4, l - 5}) for (int z = -1; z <= 3; z++) {
                int at = side < 0 ? a + t - 1 - z + 1 : a + z - 1;
                for (int y = 0; y < 3; y++) m.clear(x, over + y, at);
                floorTile(x, over - 1, at, false);
            }
            // A door from the passage into each tower.
            int face = side < 0 ? a + t - 1 : a;
            for (int d = -1; d < 3; d++) for (int y = 0; y < 3; y++) m.clear(l / 2, y, face - side * -d);
        }
    }

    /** A tall block with a gable on every bay, and a narrower one rising through its roof. */
    private void gabledKeep() {
        int l = odd(p.integer(Params.LENGTH)), half = odd(p.integer(Params.WIDTH)) / 2, h = p.integer(Params.HEIGHT), stages = p.integer(Params.PART_STAGES);
        int tiers = p.integer(Params.PART_TIERS), low = tiers == 1 ? h : Math.round(h * 0.7f);
        Mass a = mass(0, -half, l - 1, half, 0, low);
        a.thick = 3;
        a.bay = Math.max(9, Math.min(l, 2 * half + 1) / 3);
        a.stages(tiers == 1 ? stages : Math.max(2, stages - 1));
        a.floors = true;
        a.windows = keepWindows(a.lines.length - 1);
        boolean slender = window() == Window.LANCETS;
        a.litMiddle = slender;
        if (slender) a.roseMax = 4;
        // A spire goes on the top of it all; cut short round the upper block it would leave no way out on to the roof.
        boolean spire = p.get(Params.PART_ROOF) == PartRoof.SPIRE;
        a.roof = spire && tiers > 1 ? PartRoof.HIP : p.get(Params.PART_ROOF);
        a.pitch = 1.7;
        a.turrets = p.get(Params.TURRETS);
        a.shell = true;
        a.build();
        flyers(a, a.lines[Math.max(1, a.lines.length * 2 / 3)]);
        List<Mass> all = new ArrayList<>(List.of(a));
        Mass below = a;
        for (int k = 1; k < tiers; k++) {
            int inset = Math.max(4, Math.min(below.x1 - below.x0, below.z1 - below.z0) / 5);
            int top = k == tiers - 1 ? h : (below.top + h) / 2;
            Mass b = mass(below.x0 + inset, below.z0 + inset, below.x1 - inset, below.z1 - inset, below.top, top);
            if (b.x1 - b.x0 < 10 || b.z1 - b.z0 < 10) break;
            b.thick = 3;
            b.bay = Math.max(7, (b.z1 - b.z0) / 2);
            b.stages(Math.max(1, (top - below.top) / 14));
            b.floors = true;
            b.windows = one();
            b.litMiddle = slender;
            b.roof = k < tiers - 1 ? PartRoof.GABLES : spire ? PartRoof.SPIRE : PartRoof.GABLE;
            b.pitch = spire && k == tiers - 1 ? 3 : 2;
            b.gable = Window.ROSE;
            b.foot = 0;
            b.shell = true;
            b.build();
            all.add(b);
            below = b;
        }
        GabledKeepFront front = new GabledKeepFront(this);
        new GabledKeepRooms(this, front).fit(all, GabledKeepRooms.KEEP, GabledKeepRooms.LORD);
        front.portal(a);
    }

    private Window[] keepWindows(int stages) {
        Window[] out = new Window[stages];
        for (int i = 0; i < stages; i++) out[i] = i == stages - 1 ? window() == Window.LANCETS ? Window.LANCETS : Window.TRACERY : i == 0 ? Window.BLIND : i % 2 == 1 && p.bool(Params.ROSE) ? Window.ROSE : one()[0];
        return out;
    }

    /** Flying buttresses against the posts between a mass's bays, the highest meeting the wall just under {@code top}. */
    private void flyers(Mass a, int top) {
        Params.Buttresses kind = p.get(Params.BUTTRESSES);
        if (kind == Params.Buttresses.NONE) return;
        for (int side = 0; side < 4; side++) {
            if (side % 2 == 1 && kind != Params.Buttresses.ALL) continue;
            int[] posts = a.posts(side);
            int reach = Math.clamp((top - a.y0) / 6 + 3, 6, 12);
            boolean broad = posts[1] - posts[0] >= 11;
            for (int k = 1; k < posts.length - 1; k++) {
                flyer(a.x(side, posts[k], -1), a.z(side, posts[k], -1), OUT[side][0], OUT[side][1], reach, a.y0, top - 3, broad ? 1 : 0);
            }
        }
    }

    /** The part on its own: piers to the west, their arches meeting whatever stands at the east edge. */
    private void buttressRow() {
        int l = Math.clamp(p.integer(Params.LENGTH), 8, 25), half = odd(p.integer(Params.WIDTH)) / 2, h = Math.max(12, p.integer(Params.HEIGHT));
        // A low wall cannot take an arch from far off: its pier stands closer in.
        int reach = Math.min(l - 4, 2 + (h - 5) * 3 / 4);
        int bays = Math.max(half >= 4 ? 1 : 0, (int) Math.round((2 * half - 2) / 9.0));
        for (int i = 0; i <= bays; i++) {
            int z = bays == 0 ? 0 : i * 2 <= bays ? 1 - half + (int) Math.round(i * (2 * half - 2) / (double) bays) : half - 1 - (int) Math.round((bays - i) * (2 * half - 2) / (double) bays);
            flyer(l - 1, z, -1, 0, reach, 0, h, 1);
        }
    }

    /**
     * One flying buttress. {@code x, z} is the first cell out from the wall and {@code dx, dz} the way out; the pier stands
     * {@code reach} out. Curved arches sweep up from it to the wall, one above another where the wall is tall.
     *
     * @param side how far the pier spreads to each side of its middle: 1, or 0 where they stand close together
     */
    private void flyer(int x, int z, int dx, int dz, int reach, int y0, int head, int side) {
        int ax = Math.abs(dz), az = Math.abs(dx), span = reach - 1;
        String in = Mason.dir(-dx, -dz), away = Mason.dir(dx, dz);
        // The back of the arch: level at the wall, falling ever faster towards the pier.
        int[] back = new int[span], deep = new int[span];
        for (int d = 0; d < span; d++) {
            double u = (d + 0.5) / span * 0.93, c = Math.sqrt(1 - u * u);
            back[d] = (int) Math.round(span * 2.1 * (1 - c));
            deep[d] = (int) Math.round(2.4 / c);
        }
        int drop = back[span - 1], tall = head - y0, tiers = tall >= 56 ? 3 : tall >= 26 ? 2 : 1, pierTop = head - drop + 1;
        if (pierTop < y0 + 6) return;
        int apart = Math.max(drop / 2 + 6, (pierTop - y0) / tiers);
        int[] ends = {y0 + (pierTop - y0) * 2 / 5, y0 + (pierTop - y0) * 3 / 4, pierTop};
        // The pier: panelled, stepping in at each course as it climbs.
        for (int stage = 0, y = y0 - 1; stage < 3; stage++) for (int from = y; y <= ends[stage]; y++) {
            int out = 3 - stage;
            boolean course = y == ends[stage], sunk = stage + side > 0 && y > Math.max(from, y0) + 2 && y < ends[stage] - 3;
            for (int d = -1; d <= out; d++) for (int c = -side; c <= side; c++) {
                int px = x + dx * (reach + d) + ax * c, pz = z + dz * (reach + d) + az * c;
                boolean face = side == 1 && (c == 0 && d == out || c != 0 && out > 1 && d == (out - 1) / 2);
                if (y <= y0) plinth(px, y, pz);
                else if (course && d == out && stage < 2) stairs(s.trim, px, y, pz, in, false);
                else if (course || d == out && side == 1 && c != 0 && y % 4 < 2) trim(px, y, pz);
                else if (sunk && face) {
                    if (y == ends[stage] - 4) stairs(s.trim, px, y, pz, c == 0 ? in : Mason.dir(-ax * c, -az * c), true);
                } else wall(px, y, pz);
            }
            if (!course) continue;
            // A moulding under each step.
            for (int d = -1; d <= out; d++) for (int c = -1; c <= 1; c += 2) {
                int px = x + dx * (reach + d) + ax * c * (side + 1), pz = z + dz * (reach + d) + az * c * (side + 1);
                stairs(s.trim, px, y - 1, pz, Mason.dir(-ax * c, -az * c), true);
            }
            for (int c = -side; c <= side; c++) {
                int px = x + dx * (reach + out + 1) + ax * c, pz = z + dz * (reach + out + 1) + az * c;
                stairs(s.trim, px, y - 1, pz, in, true);
            }
            glow(x + dx * (reach + out + 1), y - 3, z + dz * (reach + out + 1));
        }
        // Its head: a little gabled roof over a niche, and a pinnacle standing out of that.
        int cx = x + dx * reach, cz = z + dz * reach;
        for (int d = -1; d <= 1; d++) {
            for (int k = 1; k <= 3; k++) for (int c = -side; c <= side; c++) {
                if (c == 0 || d != 0) wall(cx + dx * d + ax * c, pierTop + k, cz + dz * d + az * c);
            }
            for (int c = -1; c <= 1; c += 2) stairs(s.roof, cx + dx * d + ax * c * Math.max(1, side), pierTop + 4, cz + dz * d + az * c * Math.max(1, side), Mason.dir(-ax * c, -az * c), false);
            m.set(cx + dx * d, pierTop + 4, cz + dz * d, s.roof.block(seed, cx + dx * d, pierTop + 4, cz + dz * d, 0));
        }
        pinnacle(cx, pierTop + 5, cz, 4);
        // The arches.
        for (int k = 0; k < tiers; k++) {
            int at = head - k * apart;
            if (k > 0 && at - drop - deep[span - 1] < y0 + 3) break;
            for (int d = 0; d < span; d++) {
                int px = x + dx * d, pz = z + dz * d, line = at - back[d], low = Math.max(y0, line - deep[d]);
                int above = d == 0 ? line : at - back[d - 1];
                for (int y = low; y < Math.max(line, above); y++) {
                    if (y == low || y == low + 1 && deep[d] > 4) trim(px, y, pz);
                    else wall(px, y, pz);
                }
                if (above > line) stairs(s.trim, px, above, pz, in, false);
                else m.set(px, line, pz, s.trim.slab(seed, px, line, pz, 0), "type", "bottom");
                // The underside is chamfered where it steps.
                int next = d + 1 < span ? at - back[d + 1] - deep[d + 1] : low;
                if (next < low && m.air(px, low - 1, pz)) stairs(s.trim, px, low - 1, pz, away, true);
            }
            // Where it bears on the wall, a shaft and a corbel under it.
            for (int y = at - deep[0] - 4; y < at - deep[0]; y++) trim(x, y, z);
            stairs(s.trim, x, at - deep[0] - 5, z, in, true);
        }
    }

    /**
     * A tower to look at from every side. Below, piers and deep niches with panelled friezes between the storeys; half way,
     * a gallery on corbels to walk round; above it a slimmer shaft drawn up by blind arches; and a room that oversails it all,
     * under a steep roof with a kick at the eaves.
     */
    private void statelyTower() {
        int w = odd(p.integer(Params.WIDTH)), half = w / 2, h = p.integer(Params.HEIGHT);
        Mass a = mass(2, 2 - half, w - 3, half - 2, 0, h);
        a.thick = 3;
        a.stages(Math.max(4, p.integer(Params.PART_STAGES)));
        a.shell = true;
        a.boxes();
        int n = a.length(0), mid = n / 2, stages = a.lines.length - 1, low = Math.max(2, stages / 2), pier = n >= 15 ? 3 : 2;
        int ledge = a.lines[low], crown = a.lines[stages - 1];
        for (int side = 0; side < 4; side++) {
            // The coat of masonry outside the walls, thinner as it goes up.
            for (int u = -3; u < n + 3; u++) {
                int end = Math.min(u, n - 1 - u);
                boolean isPier = end < pier;
                for (int y = -1; y < h; y++) {
                    int reach = y < ledge ? isPier ? 2 : 1 : y < crown ? isPier ? 1 : 0 : isPier ? 2 : 1;
                    if (y < 0) reach++;
                    for (int d = 1; d <= reach; d++) {
                        // Corners belong to both sides; the very edge is cut away.
                        if (end < -reach || end == -reach && d == reach && reach > 1) continue;
                        int x = a.x(side, u, -d), z = a.z(side, u, -d);
                        if (y < 1) plinth(x, y, z);
                        else if (isPier && Math.floorMod(y, 4) < 2 && (end == -reach || end == pier - 1)) trim(x, y, z);
                        else wall(x, y, z);
                    }
                }
            }
        }
        for (int side = 0; side < 4; side++) {
            String in = Mason.dir(-OUT[side][0], -OUT[side][1]);
            int bay = mid - pier;
            for (int u = -2; u < n + 2; u++) {
                int out = Math.min(u, n - 1 - u) < pier ? 3 : 2, x = a.x(side, u, -out), z = a.z(side, u, -out);
                if (m.air(x, 0, z)) stairs(s.plinth, x, 0, z, in, false);
            }
            // Below the gallery: a pointed niche to each storey with a pair of lit windows at the back.
            for (int i = 0; i < low; i++) {
                int from = a.lines[i] + (i == 0 ? 3 : 2), to = a.lines[i + 1] - 6, tall = to - from + 1;
                boolean door = side == 3 && i == 0;
                int nh = Math.min(4, bay - 1), spring = Math.max(2, tall - arch(nh));
                for (int c = -nh - 1; c <= nh + 1; c++) for (int v = 0; v <= tall + 1; v++) {
                    int x = a.x(side, mid + c, -1), z = a.z(side, mid + c, -1);
                    if (arch(c, v, nh, spring)) m.clear(x, from + v, z);
                    else if (arch(c, v, nh + 1, spring)) trim(x, from + v, z);
                }
                for (int c = -nh; c <= nh; c++) stairs(s.trim, a.x(side, mid + c, -1), from - 1, a.z(side, mid + c, -1), in, false);
                if (!door) {
                    int g = nh >= 3 ? 2 : 1, top = from + Math.max(3, Math.min(tall - 4, 8));
                    for (int c = -g; c <= g; c += 2 * g) a.light(side, mid + c, from + 1, top, true);
                    for (int y = from; y <= top; y++) trimWall(a.x(side, mid, -1), y, a.z(side, mid, -1));
                    trim(a.x(side, mid, -1), top + 1, a.z(side, mid, -1));
                    glow(a.x(side, mid + 1, -1), from + 3, a.z(side, mid + 1, -1));
                }
                if (i < low - 1) frieze(a, side, a.lines[i + 1] - 4, 1, 2, pier);
            }
            // The shaft: blind arches from the gallery to the corbels, the middle one with slits in it.
            int foot = ledge + 5, head = crown - 5;
            for (int c = -bay; c <= bay; c++) {
                int k = Math.abs(c), top = head - k / 2 * 2;
                if (k == 2 || bay > 5 && k == 5) {
                    for (int y = ledge + 1; y < crown - 2; y++) trimWall(a.x(side, mid + c, -1), y, a.z(side, mid + c, -1));
                    continue;
                }
                for (int y = foot; y <= top; y++) m.clear(a.x(side, mid + c, 0), y, a.z(side, mid + c, 0));
                stairs(s.trim, a.x(side, mid + c, 0), top + 1, a.z(side, mid + c, 0), k == 1 ? a.along(side, c) : in, true);
                trim(a.x(side, mid + c, 0), foot - 1, a.z(side, mid + c, 0));
            }
            for (int i = low; i < stages - 1; i++) {
                int from = Math.max(foot + 1, a.lines[i] + 3), to = Math.min(head - 2, a.lines[i + 1] - 4);
                for (int y = from; y <= to; y++) a.pane(side, mid, y, 1, true);
                if (i > low) for (int c = -1; c <= 1; c++) trim(a.x(side, mid + c, 0), a.lines[i] - 1, a.z(side, mid + c, 0));
            }
            // Slots up the piers, so they read as bundled shafts rather than plain corners.
            for (int sgn = -1; sgn <= 1; sgn += 2) {
                int u = sgn < 0 ? pier - 2 : n + 1 - pier;
                for (int i = 0; i < stages; i++) {
                    int out = i < low ? 2 : i < stages - 1 ? 1 : 2, from = a.lines[i] + (i == 0 ? 4 : i == low ? 6 : 3), to = a.lines[i + 1] - (i == low - 1 ? 6 : i == stages - 1 ? 7 : i >= low ? i == stages - 2 ? 5 : 2 : 6);
                    if (to - from < 3) continue;
                    for (int y = from; y <= to; y++) m.clear(a.x(side, u, -out), y, a.z(side, u, -out));
                    stairs(s.trim, a.x(side, u, -out), to + 1, a.z(side, u, -out), in, true);
                    stairs(s.trim, a.x(side, u, -out), from - 1, a.z(side, u, -out), in, false);
                }
            }
            // A way out on to the gallery.
            for (int d = 0; d < 3; d++) for (int c = -1; c <= 1; c++) for (int y = 0; y < 4; y++) {
                if (c == 0 && y < 3) m.clear(a.x(side, mid, d), ledge + y, a.z(side, mid, d));
                else if (d == 0) trim(a.x(side, mid + c, d), ledge + y, a.z(side, mid + c, d));
            }
            gallery(a, side, ledge);
            // The room at the top, carried out on corbels.
            for (int u = -1; u <= n; u++) {
                int x = a.x(side, u, -1), z = a.z(side, u, -1);
                if (Math.min(u, n - 1 - u) >= pier) {
                    stairs(s.trim, x, crown - 1, z, in, true);
                    if (Math.floorMod(u - mid, 2) == 0) stairs(s.trim, x, crown - 2, z, in, true);
                }
            }
            for (int u = -2; u < n + 2; u++) if (Math.min(u, n - 1 - u) < pier) {
                int x = a.x(side, u, -2), z = a.z(side, u, -2);
                if (m.air(x, crown - 1, z)) stairs(s.trim, x, crown - 1, z, in, true);
            }
            int eye = Math.clamp(Math.min(bay - 2, (h - crown) / 2 - 3), 2, 3), cy = (crown + h - 4) / 2 + 1;
            for (int c = -eye - 1; c <= eye + 1; c++) for (int v = -eye - 1; v <= eye + 1; v++) {
                double d = Math.hypot(c, v);
                int x = a.x(side, mid + c, -1), z = a.z(side, mid + c, -1);
                if (d <= eye + 0.4) m.clear(x, cy + v, z);
                else if (d <= eye + 1.3) trim(x, cy + v, z);
            }
            a.oculus(side, mid, cy, eye);
            for (int v = -eye; v <= eye; v++) {
                trimWall(a.x(side, mid, 1), cy + v, a.z(side, mid, 1));
                trimWall(a.x(side, mid + v, 1), cy, a.z(side, mid + v, 1));
            }
            glow(a.x(side, mid, -2), cy, a.z(side, mid, -2));
            frieze(a, side, h - 4, 1, 2, pier);
        }
        flaredRoof(a, 4, h);
        new GabledKeepRooms(this, new GabledKeepFront(this)).slender(ledge).fit(List.of(a), GabledKeepRooms.TOWER, GabledKeepRooms.LORD);
        // The door, through the full depth of the foot.
        int dh = Math.min(2, mid - pier - 2), high = Math.min(8, a.lines[1] - 7);
        a.door(3, mid, dh, high);
        for (int d = 1; d <= 3; d++) for (int c = -dh; c <= dh; c++) {
            for (int v = 0; v < high; v++) if (arch(c, v, dh, Math.max(2, high - dh - 1))) m.clear(a.x(3, mid + c, -d), v, a.z(3, mid + c, -d));
            plinth(a.x(3, mid + c, -d), -1, a.z(3, mid + c, -d));
        }
        for (int c = -dh - 2; c <= dh + 2; c += 2 * dh + 4) {
            for (int y = 3; y < 5; y++) m.clear(a.x(3, mid + c, -1), y, a.z(3, mid + c, -1));
            m.set(a.x(3, mid + c, -2), 3, a.z(3, mid + c, -2), "minecraft:lantern", "hanging", "false");
            trim(a.x(3, mid + c, -2), 2, a.z(3, mid + c, -2));
        }
        Turrets t = p.get(Params.TURRETS);
        if (t != Turrets.NONE) for (int[] c : new int[][]{{a.x0, a.z0}, {a.x1, a.z0}, {a.x1, a.z1}, {a.x0, a.z1}}) {
            turret(c[0], c[1], 2, t == Turrets.FULL ? 0 : crown - 4, h + 6, t == Turrets.FULL);
        }
    }

    /** Two courses with a row of little posts between them, wrapping the piers. {@code y} is the lower course. */
    private void frieze(Mass a, int side, int y, int field, int pierOut, int pier) {
        String in = Mason.dir(-OUT[side][0], -OUT[side][1]);
        int n = a.length(side), mid = n / 2;
        for (int u = -pierOut; u < n + pierOut; u++) {
            int end = Math.min(u, n - 1 - u), out = end < pier ? pierOut : field;
            int x = a.x(side, u, -out - 1), z = a.z(side, u, -out - 1);
            if (m.air(x, y, z)) stairs(s.trim, x, y, z, in, true);
            if (m.air(x, y + 3, z)) stairs(s.trim, x, y + 3, z, in, true);
            if (end < -out) continue;
            int fx = a.x(side, u, -out), fz = a.z(side, u, -out);
            if (m.air(fx, y, fz)) continue;
            trim(fx, y, fz);
            trim(fx, y + 3, fz);
            for (int k = 1; k <= 2; k++) {
                int c = Math.floorMod(u - mid, 4);
                if (end <= -out || end == pier - 1 || c == 2) trim(fx, y + k, fz);
                else if (c == 0) trimWall(fx, y + k, fz);
                else m.clear(fx, y + k, fz);
            }
        }
    }

    /** A walk round the outside on corbels, two wide, with a battlement and a pinnacle at each corner. */
    private void gallery(Mass a, int side, int y) {
        String in = Mason.dir(-OUT[side][0], -OUT[side][1]);
        int n = a.length(side), mid = n / 2;
        for (int u = -4; u < n + 4; u++) for (int d = 1; d <= 4; d++) {
            if (u < -d || u > n - 1 + d) continue;
            int x = a.x(side, u, -d), z = a.z(side, u, -d);
            boolean corner = u == -4 || u == n + 3;
            if (d < 4) floorTile(x, y - 1, z, true);
            else trim(x, y - 1, z);
            if (d >= 3 && m.air(x, y - 2, z)) {
                if (d == 3 || Math.floorMod(u - mid, 2) == 0) stairs(s.trim, x, y - 2, z, in, true);
            }
            if (d == 3 && Math.floorMod(u - mid, 2) == 0 && m.air(x, y - 3, z)) stairs(s.trim, x, y - 3, z, in, true);
            if (d < 4) {
                boolean inside = u >= 0 && u < n && Math.min(u, n - 1 - u) < (n >= 15 ? 3 : 2) && d == 1;
                if (!inside && !(u < 0 && u >= -1 && d == 1) && !(u >= n && u <= n && d == 1)) for (int k = 0; k < 4; k++) if (d > 1) m.clear(x, y + k, z);
                continue;
            }
            wall(x, y, z);
            if (corner) continue;
            if (Math.floorMod(u - mid, 4) >= 2) trim(x, y + 1, z);
            else if (Math.floorMod(u - mid, 8) == 0) m.set(x, y + 1, z, "minecraft:lantern", "hanging", "false");
        }
        // One at the start of each side makes four.
        pinnacle(a.x(side, -4, -4), y, a.z(side, -4, -4), 4);
    }

    /** A steep roof that kicks out over the eaves, coming to a short ridge between two points, with a lit dormer to each side. */
    private void flaredRoof(Mass a, int over, int y0) {
        int hx = (a.x1 - a.x0) / 2 + over, cx = (a.x0 + a.x1) / 2, cz = (a.z0 + a.z1) / 2, ridge = Math.max(2, hx / 5);
        int[][] h = new int[2 * hx + 3][2 * hx + 3];
        for (int i = 0; i < h.length; i++) for (int j = 0; j < h.length; j++) {
            int dx = Math.abs(i - hx - 1), dz = Math.abs(j - hx - 1);
            double t = Math.min(hx - dz, (hx - dx) * hx / (double) (hx - ridge));
            h[i][j] = dx > hx || dz > hx ? NONE : y0 + (int) Math.floor(t < 3 ? t * 0.8 : 2.4 + (t - 3) * 2.5);
        }
        int peak = NONE;
        for (int[] row : h) for (int v : row) peak = Math.max(peak, v);
        for (int i = 1; i < h.length - 1; i++) for (int j = 1; j < h.length - 1; j++) {
            int x = cx + i - hx - 1, z = cz + j - hx - 1, least = h[i][j], up = -1, rise = 0;
            for (int d = 0; d < 4; d++) {
                int o = h[i + OUT[d][0]][j + OUT[d][1]];
                least = Math.min(least, o == NONE ? y0 : o);
                if (o != NONE && o - h[i][j] > rise) {
                    rise = o - h[i][j];
                    up = d;
                }
            }
            for (int y = Math.max(y0, Math.min(least, h[i][j] - 1)); y <= h[i][j]; y++) {
                boolean band = (y - y0) % 11 == 9;
                if (y == h[i][j] && up >= 0) stairs(band ? s.ridge : s.roof, x, y, z, Mason.dir(OUT[up][0], OUT[up][1]), false);
                else m.set(x, y, z, (band || y == h[i][j] ? s.ridge : s.roof).block(seed, x, y, z, 0));
            }
            // Under the overhang: a moulded soffit, stepping back to the wall.
            int out = Math.max(Math.abs(x - cx), Math.abs(z - cz)) - (hx - over);
            if (out < 1) continue;
            if (m.air(x, y0 - 1, z) && out <= 3) {
                String in = Math.abs(x - cx) >= Math.abs(z - cz) ? Mason.dir(Integer.signum(cx - x), 0) : Mason.dir(0, Integer.signum(cz - z));
                stairs(s.trim, x, y0 - 1, z, in, true);
            }
        }
        for (int side = 0; side < 4; side++) dormer(a, side, y0, over);
        for (int x = cx - ridge + 1; x < cx + ridge; x++) point(x, peak + 1, cz);
        finial(cx - ridge, peak + 1, cz);
        finial(cx + ridge, peak + 1, cz);
    }

    /** Whether the great roof is over a place already, so that it is part of the room inside. */
    private boolean covered(int x, int y, int z) {
        for (int k = y + 1; k < y + 30; k++) if (!m.air(x, k, z)) return true;
        return false;
    }

    /** A little gabled window standing out of a roof. */
    private void dormer(Mass a, int side, int y0, int over) {
        int mid = a.length(side) / 2, sill = y0 + 3;
        for (int d = -1; d <= 7; d++) for (int c = -3; c <= 3; c++) {
            int x = a.x(side, mid + c, d), z = a.z(side, mid + c, d), k = Math.abs(c), gable = sill + 5 + (3 - k) * 2 - 1;
            if (k <= 2) for (int y = sill - 2; y < gable - 1; y++) {
                if (d == -1) wall(x, y, z);
                else if (m.air(x, y, z) && k == 2 && !covered(x, y, z)) wall(x, y, z);
            }
            if (d > 0 && (!m.air(x, gable, z) || covered(x, gable, z))) continue;
            if (k == 0) m.set(x, gable, z, s.ridge.block(seed, x, gable, z, 0));
            else {
                stairs(s.roof, x, gable, z, a.along(side, -c), false);
                m.set(x, gable - 1, z, s.roof.block(seed, x, gable - 1, z, 0));
            }
        }
        for (int y = sill; y < sill + 5; y++) for (int c = -1; c <= 1; c++) {
            if (y == sill + 4 && c != 0) continue;
            m.set(a.x(side, mid + c, -1), y, a.z(side, mid + c, -1), "minecraft:yellow_stained_glass_pane");
            m.set(a.x(side, mid + c, 0), y, a.z(side, mid + c, 0), "minecraft:ochre_froglight", "axis", "y");
        }
        finial(a.x(side, mid, -1), sill + 11, a.z(side, mid, -1));
    }

    /** Towers on towers: each tier narrower, ringed with turrets, under a skirt of roof; a spire last. */
    private void tieredSpire() {
        int w = odd(p.integer(Params.WIDTH)), h = p.integer(Params.HEIGHT), tiers = Math.max(2, p.integer(Params.PART_TIERS) + 1);
        double share = 0;
        for (int k = 0; k < tiers; k++) share += Math.pow(0.62, k);
        int x0 = 0, x1 = w - 1, half = w / 2, y = 0;
        List<Mass> all = new ArrayList<>();
        for (int k = 0; k < tiers; k++) {
            int side = x1 - x0 + 1;
            boolean last = k == tiers - 1 || side <= 11;
            boolean ringed = !last;
            int top = last ? Math.max(y + 9, h) : y + Math.max(9, (int) Math.round(h * Math.pow(0.62, k) / share));
            if (top <= y + 6) top = y + 9;
            Mass a = mass(x0, -half, x1, half, y, top);
            a.thick = side >= 15 ? 3 : 2;
            a.bay = side >= 21 ? Math.max(7, side / 3) : side;
            a.stages(Math.max(1, (top - y) / 13));
            a.floors = true;
            a.windows = k == 0 ? stageWindows(a.lines.length - 1) : one();
            a.roof = last ? PartRoof.SPIRE : side >= 21 ? PartRoof.GABLES : PartRoof.HIP;
            a.pitch = last ? 5 : 1.6;
            a.gable = Window.LANCETS;
            a.turrets = side >= 9 && ringed ? p.get(Params.TURRETS) == Turrets.NONE ? Turrets.NONE : k == 0 && p.get(Params.TURRETS) == Turrets.FULL ? Turrets.FULL : Turrets.CORNERS : Turrets.NONE;
            a.shafts = side >= 11;
            a.shell = true;
            a.foot = k == 0 ? 1 : 0;
            a.build();
            all.add(a);
            if (last) break;
            int inset = Math.max(2, side / 6);
            x0 += inset;
            x1 -= inset;
            half -= inset;
            y = top;
        }
        GabledKeepFront front = new GabledKeepFront(this);
        new GabledKeepRooms(this, front).fit(all, GabledKeepRooms.KEEP, GabledKeepRooms.LORD);
        front.portal(all.get(0));
    }
}
