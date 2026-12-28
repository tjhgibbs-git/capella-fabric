package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.kit.Band;
import io.github.tjhgibbs.capella.core.kit.Geometries;
import io.github.tjhgibbs.capella.core.kit.Tower;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.layout.Portal;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.Style;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The big shapes of the outside, put on over the dressed walls: portals in ranks of arches under a
 * gable, a rose over a band of niches, crested and coped roofs, ribs and crockets on the spires.
 *
 * <p>All of it is depth rather than trim. A doorway is built outward, one arch wider for each
 * block it comes forward; the rose is set two deep behind a moulded ring; every motif is counted
 * out from its own centre line, so it is symmetrical whatever the width.
 */
public final class Facade {
    /** Arches a great portal steps out through; the buttresses either side come forward as far. */
    private static final int GREAT_ORDERS = 3;
    /** The band of niches between the portal gable and the rose. */
    static final int NICHES = 7;

    private final PlanBrush b;
    private final PlanLayout l;
    private final Levels L;
    private final Detailer.Kit k;
    private final Style.Mix glass;
    private final long seed;
    private final int floor, axis;

    private Facade(Volume v, PlanLayout layout, Detailer.Kit kit, Params.Stone stone, long seed) {
        this.b = new PlanBrush(v, layout, kit);
        this.l = layout;
        this.L = layout.levels;
        this.k = kit;
        this.glass = Style.of(stone).glassRich;
        this.seed = seed;
        this.floor = (int) L.floorY;
        this.axis = (int) l.axisZ;
    }

    public static void build(Volume v, PlanLayout layout, Detailer.Kit kit, Params.Stone stone, long seed) {
        Facade f = new Facade(v, layout, kit, stone, seed);
        f.slates();
        f.west();
        for (Crossing c : layout.crossings) f.transept(c);
        f.ridges();
        f.spires();
    }

    // ---- a wall seen from outside ------------------------------------------------------------------

    /**
     * A wall face with a centre line. {@code off} counts cells out from the centre on either side
     * ({@code s} is -1 or 1), {@code out} counts forward from the wall's outer course, which is 0.
     */
    private final class Face {
        final boolean alongX;
        /** Twice the centre, so a centre on a cell and one on a joint are both exact. */
        final int centre2;
        final int plane, dir;

        Face(boolean alongX, int centre2, int plane, int dir) {
            this.alongX = alongX;
            this.centre2 = centre2;
            this.plane = plane;
            this.dir = dir;
        }

        /** Whether the centre line runs down the middle of a cell. */
        boolean odd() {
            return Math.floorMod(centre2, 2) == 1;
        }

        int along(int s, int off) {
            int c = Math.floorDiv(centre2, 2);
            return odd() ? c + s * off : s > 0 ? c + off : c - 1 - off;
        }

        /** Distance of a cell's middle from the centre line. */
        double mid(int off) {
            return odd() ? off : off + 0.5;
        }

        int x(int s, int off, int out) {
            return alongX ? along(s, off) : plane + dir * out;
        }

        int z(int s, int off, int out) {
            return alongX ? plane + dir * out : along(s, off);
        }

        String in() {
            return alongX ? dir > 0 ? "north" : "south" : dir > 0 ? "west" : "east";
        }

        String away(int s) {
            return alongX ? s > 0 ? "east" : "west" : s > 0 ? "south" : "north";
        }

        void put(int off, int y, int out, String name, String... props) {
            for (int s = -1; s <= 1; s += 2) b.put(x(s, off, out), y, z(s, off, out), name, props);
        }

        void clear(int off, int y, int out) {
            for (int s = -1; s <= 1; s += 2) b.clear(x(s, off, out), y, z(s, off, out));
        }

        void clearFitting(int off, int y, int out) {
            for (int s = -1; s <= 1; s += 2) {
                int x = x(s, off, out), z = z(s, off, out);
                if (b.solid(x, y, z) && !full(x, y, z)) b.clear(x, y, z);
            }
        }

        /** Stairs with their tall side away from ({@code +1}) or toward ({@code -1}) the centre. */
        void rake(int off, int y, int out, String stairs, int toward, boolean top) {
            for (int s = -1; s <= 1; s += 2) b.stairs(x(s, off, out), y, z(s, off, out), stairs, away(s * toward), top);
        }

        boolean solid(int off, int y, int out) {
            return b.solid(x(1, off, out), y, z(1, off, out));
        }

        /** A blind panel's cell: carved out of the face, or trimmed, with solid wall behind. */
        private boolean recess(int off, int y) {
            return recess(1, off, y) || recess(-1, off, y);
        }

        private boolean recess(int s, int off, int y) {
            int x = x(s, off, 0), z = z(s, off, 0);
            if (!full(x, y, z)) return full(x(s, off, -1), y, z(s, off, -1));
            int[] p = b.at(x, y, z);
            String n = b.v.at(p[0], p[1], p[2]).name;
            return k.shadow().contains(n) && !k.body().contains(n);
        }

        /**
         * Makes good every blind panel that reaches into the given stretch of wall, to its far edge:
         * a portal or a rose laid over half a panel would leave the other half showing.
         */
        void plain(int half, int y0, int y1) {
            int span = half + 14;
            Set<List<Integer>> seen = new HashSet<>();
            Deque<List<Integer>> todo = new ArrayDeque<>();
            for (int off = 0; off < half; off++) for (int y = y0; y < y1; y++) todo.add(List.of(off, y));
            Map<List<Integer>, BlockState> fill = new HashMap<>();
            while (!todo.isEmpty()) {
                List<Integer> c = todo.removeFirst();
                int off = c.get(0), y = c.get(1);
                if (off < 0 || off >= span || y < y0 || !seen.add(c) || !recess(off, y)) continue;
                BlockState body = null;
                for (int d = 1; d < 9 && body == null; d++) for (int o : new int[]{off + d, off - d}) {
                    if (body != null || o < 0 || !full(x(1, o, 0), y, z(1, o, 0))) continue;
                    int[] p = b.at(x(1, o, 0), y, z(1, o, 0));
                    BlockState st = b.v.at(p[0], p[1], p[2]);
                    if (k.body().contains(st.name)) body = st;
                }
                if (body != null) fill.put(c, body);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) todo.add(List.of(off + d[0], y + d[1]));
            }
            fill.forEach((c, st) -> {
                for (int s = -1; s <= 1; s += 2) {
                    int[] p = b.at(x(s, c.get(0), 0), c.get(1), z(s, c.get(0), 0));
                    b.v.set(p[0], p[1], p[2], st, RasterPass.DECORATION);
                }
            });
        }

        /** The wall's own stone carried forward, weathering and all. */
        void stone(int off, int y, int out) {
            for (int s = -1; s <= 1; s += 2) {
                int x = x(s, off, 0), z = z(s, off, 0);
                int[] from = b.at(x, y, z), to = b.at(x(s, off, out), y, z(s, off, out));
                BlockState st = full(x, y, z) ? b.v.at(from[0], from[1], from[2]) : null;
                if (st == null || !k.body().contains(st.name)) b.put(x(s, off, out), y, z(s, off, out), k.courseBlock());
                else if (b.v.contains(to[0], to[1], to[2])) b.v.set(to[0], to[1], to[2], st, RasterPass.DECORATION);
            }
        }
    }

    private boolean full(int x, int y, int z) {
        int[] p = b.at(x, y, z);
        return b.v.contains(p[0], p[1], p[2]) && Blockstates.isFullCube(b.v.at(p[0], p[1], p[2]));
    }

    // ---- portals -------------------------------------------------------------------------------------

    /** Top of the gable over a portal, for windows that have to clear it. */
    static int portalTip(double floorY, double height, double width, int orders) {
        int rise = (int) (height - Math.round(height * 0.6));
        return (int) (floorY + Math.round(height * 0.6)) + rise + orders + 5;
    }

    static int greatTip(Portal p) {
        return portalTip(p.threshold, p.height, p.width, GREAT_ORDERS);
    }

    /**
     * {@code half} cells of doorway each side of the centre, arches springing at {@code spring} and
     * rising {@code rise}, stepping out through {@code orders} ranks, a shaft in every angle, under
     * a steep coped gable.
     */
    private void portal(Face f, int sill, int half, int spring, int rise, int orders, boolean through) {
        int widest = half + orders + 2;
        double slope = (rise + orders + 4.0) / widest;
        f.plain(widest, sill, spring + rise + orders + 6);
        for (int out = 1; out <= orders; out++) {
            int open = half + out;
            int below = spring - 1;
            for (int off = widest - 1; off >= 0; off--) {
                int arch = off < open ? spring + archTop(f, off, open, rise + out) : Integer.MIN_VALUE;
                int top = Math.max(arch + 1, spring + (int) Math.floor(slope * (widest - f.mid(off))));
                if (off >= open) top = Math.max(top, spring);
                // The coping runs on from its neighbour without a break, however steep the gable.
                int coped = Math.max(arch + 1, Math.min(top, below + 1));
                below = top;
                boolean jamb = off == open - 1;
                for (int y = sill - 1; y <= top; y++) {
                    if (off < open && y >= sill && y < arch) {
                        if (jamb && y < spring) f.put(off, y, out, y == sill ? k.plinthBlock() : k.shaftWall());
                        else f.clear(off, y, out);
                    } else if (y >= coped) f.put(off, y, out, k.quoin());
                    else if (y <= sill) f.put(off, y, out, y < sill ? k.courseBlock() : k.plinthBlock());
                    // Every other rank is dressed, so the depth reads from the square.
                    else if (off < open && y <= arch + 1 && out % 2 == 1) f.put(off, y, out, k.courseBlock());
                    else if (off == open && y == spring) f.put(off, y, out, k.courseBlock());
                    else f.stone(off, y, out);
                }
            }
        }
        // Whatever the wall's own trim left standing in the way.
        for (int off = 0; off < half + orders; off++) for (int y = sill; y < sill + 4; y++) f.clearFitting(off, y, orders + 1);
        int tip = spring + (int) Math.floor(slope * (widest - f.mid(0)));
        f.put(0, tip + 1, orders, k.shaftWall());
        if (!through) return;
        for (int off = 0; off < half; off++) for (int y = sill; y < spring + archTop(f, off, half, rise); y++)
            for (int out = -1; out <= 0; out++) f.clear(off, y, out);
    }

    /** Clear height over the springing at {@code off} in an arch {@code half} cells each side of centre. */
    private static int archTop(Face f, int off, int half, int rise) {
        double span = f.odd() ? 2 * half - 1 : 2 * half;
        double h = Geometries.archHeight(f.mid(off), span, rise);
        return Double.isNaN(h) ? 0 : (int) Math.max(0, Math.round(h));
    }

    /** Twin doors under a carved head: a post in the middle, a lintel, figures above. */
    private void trumeau(Face f, int half, int spring, int rise) {
        int lintel = floor + 5;
        if (half < 4 || lintel >= spring + rise - 3) return;
        for (int y = floor; y < lintel; y++) for (int out = -1; out <= 0; out++) f.put(0, y, out, y == floor ? k.plinthBlock() : k.quoin());
        for (int off = 0; off < half; off++) {
            int head = spring + archTop(f, off, half, rise);
            for (int y = lintel; y < head; y++) {
                f.put(off, y, -1, k.plinthBlock());
                if (y == lintel) f.put(off, y, 0, k.courseBlock());
                else if (off == 0 && y < lintel + 4 && y < head - 1) f.put(off, y, 0, k.shaftWall());
                else if (off == 2 && y < lintel + 3 && y < head - 1) f.put(off, y, 0, k.shaftWall());
                else f.clear(off, y, 0);
            }
        }
    }

    // ---- the west front ----------------------------------------------------------------------------------

    private void west() {
        int plane = (int) (l.westX - l.wallThickness);
        Face front = new Face(false, 2 * axis, plane, -1);
        for (Portal p : l.portals) {
            if (p.kind != Portal.Kind.WEST_GREAT) continue;
            int half = (int) p.width / 2, spring = floor + (int) Math.round(p.height * 0.6), rise = (int) (floor + p.height - spring);
            Rose r = rose(l);
            if (r != null) front.plain((int) l.naveHalf, floor, (int) L.naveWallTopY - 1);
            portal(front, floor, half, spring, rise, GREAT_ORDERS, false);
            trumeau(front, half, spring, rise);
            if (r != null) {
                niches(front, greatTip(p) + 1, (int) l.naveHalf);
                rose(front, r);
                int upper = (int) L.naveWallTopY - 1 - NICHES;
                if (upper > r.y + r.radius + 2) niches(front, upper, (int) l.naveHalf);
            }
        }
        if (l.plan.aisles > 0) for (String side : new String[]{"north", "south"}) {
            SideBands bands = side.equals("north") ? l.north : l.south;
            Band at = l.plan.westTowers > 1 ? CathedralPlan.towerSpan(l, side) : bands.aisles.getLast();
            Face f = new Face(false, (int) (at.z0() + at.z1()), plane, -1);
            boolean broad = at.z1() - at.z0() >= 14;
            portal(f, floor, 2, floor + 5, 3, broad ? 2 : 1, true);
        }
        int upper = (int) L.naveWallTopY - 1 - NICHES;
        if (rose(l) == null && l.plan.westTowers != 1 && upper > L.clerestoryCrownY) niches(front, upper, (int) l.naveHalf);
        coping(front, (int) L.naveWallTopY, (int) l.naveHalf + (int) l.arcadeDepth);
    }

    /** A rose window: centre height and radius. */
    record Rose(int y, int radius) {
    }

    /** The west rose, or null where the front is too small for one that reads. */
    static Rose rose(PlanLayout l) {
        Portal door = l.portals.stream().filter(p -> p.kind == Portal.Kind.WEST_GREAT).findFirst().orElse(null);
        if (door == null || l.plan.traceryStyle == PlanParams.TraceryStyle.LANCET) return null;
        int from = greatTip(door) + NICHES + 2, to = (int) l.levels.clerestoryCrownY + 2;
        int r = (int) Math.min(l.naveHalf - 2, (to - from) / 2);
        return r < 6 ? null : new Rose((from + to) / 2, r);
    }

    /** Spokes and rings two deep in the wall, glass behind them, a moulded ring standing forward. */
    private void rose(Face f, Rose r) {
        int spokes = r.radius >= 8 ? 12 : 8;
        for (int off = 0; off <= r.radius + 1; off++) for (int y = r.y - r.radius - 2; y <= r.y + r.radius + 1; y++) {
            double a = off + 0.5, h = y + 0.5 - r.y, d = Math.hypot(a, h);
            if (d > r.radius + 1.6) continue;
            if (d > r.radius) {
                f.put(off, y, 1, d > r.radius + 0.8 ? k.courseBlock() : k.quoin());
                continue;
            }
            f.clear(off, y, 1);
            // Lights, not spokes, stand on the upright and level lines: a spoke there would be two blocks wide.
            double turn = Math.atan2(a, h) / (2 * Math.PI) * spokes + 0.5;
            boolean spoke = Math.abs(turn - Math.round(turn)) / spokes * 2 * Math.PI * d < 0.5 && d > r.radius * 0.36;
            boolean ring = Math.abs(d - r.radius * 0.33) < 0.45 || d > r.radius - 0.7;
            if (spoke || ring) f.put(off, y, 0, k.quoin());
            else f.clear(off, y, 0);
            // One colour to a light: a window, not confetti.
            int zone = d < r.radius * 0.33 ? 0 : d < r.radius * 0.7 ? 1 : 2;
            String pane = glass.block(seed, 40 * zone, 0, 40 * (int) Math.floor(zone == 0 ? 0 : turn % 2), 0);
            f.put(off, y, -1, pane.endsWith("_pane") ? pane.substring(0, pane.length() - 5) : pane);
        }
    }

    /** A row of tall niches between two courses, straight across the front behind the portal gable. */
    private void niches(Face f, int y0, int half) {
        for (int off = 0; off < half; off++) {
            boolean pier = off % 3 == 1;
            f.put(off, y0, 0, k.courseBlock());
            f.put(off, y0 + NICHES - 1, 0, k.courseBlock());
            for (int s = -1; s <= 1; s += 2) {
                b.stairs(f.x(s, off, 1), y0, f.z(s, off, 1), k.courseStairs(), f.in(), false);
                b.stairs(f.x(s, off, 1), y0 + NICHES - 1, f.z(s, off, 1), k.courseStairs(), f.in(), true);
            }
            for (int y = y0 + 1; y < y0 + NICHES - 1; y++) {
                f.clear(off, y, 1);
                f.put(off, y, -1, k.plinthBlock());
                if (pier) f.put(off, y, 0, k.quoin());
                else if (y == y0 + NICHES - 2) f.rake(off, y, 0, k.courseStairs(), off % 3 == 0 && off > 0 ? 1 : off == 0 ? 1 : -1, true);
                else f.clear(off, y, 0);
            }
        }
    }

    // ---- the transept fronts ---------------------------------------------------------------------------------

    private void transept(Crossing c) {
        int centre2 = (int) (c.bay.x0 + c.bay.x1);
        for (int dir = -1; dir <= 1; dir += 2) {
            int far = (int) (l.axisZ + dir * c.reach);
            Face f = new Face(true, centre2, dir > 0 ? far - 1 : far, dir);
            for (Portal p : l.portals) {
                if (p.kind != Portal.Kind.TRANSEPT || p.at == null || p.at != c.at) continue;
                int sill = (int) p.threshold, spring = sill + (int) Math.round(p.height * 0.6);
                portal(f, sill, (int) p.width / 2, spring, (int) (sill + p.height - spring), 2, false);
                break;
            }
            coping(f, (int) L.naveWallTopY, (int) (c.bay.span / 2 + l.wallThickness));
        }
    }

    // ---- roofs ------------------------------------------------------------------------------------------------

    /** A raised coping up a gable, following whatever the roof does, with a finial on the point. */
    private void coping(Face f, int wallTop, int half) {
        int apex = 0;
        for (int off = 0; off < half; off++) {
            int y = (int) L.roofRidgeY + 4;
            if (f.solid(off, y, 0)) continue;
            while (y > wallTop && !f.solid(off, y, 0)) y--;
            if (y <= wallTop) continue;
            f.put(off, y + 1, 0, k.quoin());
            f.put(off, y, 0, k.courseBlock());
            if (off == 0) apex = y + 1;
        }
        if (apex == 0) return;
        f.put(0, apex + 1, 0, k.quoin());
        f.put(0, apex + 2, 0, k.shaftWall());
        f.put(0, apex + 3, 0, k.shaftWall());
    }

    /** A crest along every high ridge: a low coped line with a knop every fifth block. */
    private void ridges() {
        int top = (int) L.roofRidgeY + 3;
        int eaves = (int) (l.naveHalf + l.arcadeDepth);
        for (int x = (int) l.westX; x < (int) l.eastX; x++) for (int off = 1; off < eaves + 3; off++) {
            beamEnds(x, axis - 1 - off, 0, -1);
            beamEnds(x, axis + off, 0, 1);
        }
        for (Crossing c : l.crossings) {
            int mid = (int) ((c.bay.x0 + c.bay.x1) / 2), half = (int) (c.bay.span / 2 + l.wallThickness) + 3;
            for (int off = eaves; off < c.reach; off++) for (int dx = 1; dx < half; dx++) for (int z : new int[]{axis - 1 - off, axis + off}) {
                beamEnds(mid - 1 - dx, z, -1, 0);
                beamEnds(mid + dx, z, 1, 0);
            }
        }
        for (int x = (int) l.westX; x < (int) l.eastX; x++) crest(x, axis - 1, x, axis, "south", "north", top, Math.floorMod(x - (int) l.westX, 5) == 2);
        for (Crossing c : l.crossings) {
            int mid = (int) ((c.bay.x0 + c.bay.x1) / 2);
            for (int off = 0; off < c.reach - 1; off++) {
                boolean knop = Math.floorMod((int) c.reach - off, 5) == 3;
                crest(mid - 1, axis + off, mid, axis + off, "east", "west", top, knop);
                crest(mid - 1, axis - 1 - off, mid, axis - 1 - off, "east", "west", top, knop);
            }
        }
    }

    /** Roof timbers stop inside the wall head: any with a clear view out this way is faced in stone. */
    private void beamEnds(int x, int z, int ox, int oz) {
        for (int y = (int) L.naveWallTopY - 3; y < L.naveWallTopY + 8; y++) {
            if (!b.solid(x, y, z)) continue;
            int[] p = b.at(x, y, z);
            String n = b.v.at(p[0], p[1], p[2]).name;
            if (!n.endsWith("_log") && !n.endsWith("_planks")) continue;
            boolean seen = true;
            for (int step = 1; seen && step < 16; step++) seen = !b.solid(x + step * ox, y, z + step * oz);
            if (seen) b.put(x, y, z, k.courseBlock());
        }
    }

    private void crest(int xa, int za, int xb, int zb, String fa, String fb, int top, boolean knop) {
        if (b.solid(xa, top, za) || b.solid(xb, top, zb)) return;
        int y = top;
        while (y > top - 6 && !b.solid(xa, y, za)) y--;
        if (y <= top - 6 || !b.solid(xb, y, zb) || b.solid(xb, y + 1, zb) || !full(xa, y, za) || !full(xb, y, zb)) return;
        b.stairs(xa, y + 1, za, k.courseStairs(), fa, false);
        b.stairs(xb, y + 1, zb, k.courseStairs(), fb, false);
        if (!knop) return;
        b.put(xa, y + 1, za, k.quoin());
        b.put(xb, y + 1, zb, k.quoin());
        b.put(xa, y + 2, za, k.shaftWall());
        b.put(xb, y + 2, zb, k.shaftWall());
    }

    /** Two courses of a second slate every nine up the steep roofs: a pattern, not a speckle. */
    private void slates() {
        Volume v = b.v;
        int from = v.internKey("minecraft:deepslate_tiles"), to = v.internKey("minecraft:polished_deepslate");
        int base = (int) L.naveWallTopY;
        for (int y = base + 3; y < v.minY + v.sizeY; y++) {
            if (Math.floorMod(y - base, 9) > 1) continue;
            for (int z = v.minZ; z < v.minZ + v.sizeZ; z++) for (int x = v.minX; x < v.minX + v.sizeX; x++)
                if (v.idAt(x, y, z) == from) v.setId(x, y, z, to, v.passAt(x, y, z));
        }
    }

    // ---- spires ---------------------------------------------------------------------------------------------------

    private void spires() {
        if (l.towerSize > 0 && l.plan.towerCap == TowerCap.SPIRE) for (String side : l.plan.westTowers == 1 ? new String[]{"centre"} : new String[]{"north", "south"}) {
            Band z = CathedralPlan.towerSpan(l, side);
            spire(l.westX - l.wallThickness, CathedralPlan.towerEastX(l), z.z0(), z.z1(), CathedralShell.westTowerTop(l), CathedralShell.WEST_SPIRE_PITCH);
        }
        if (l.plan.crossingTower.cap == TowerCap.SPIRE) for (CathedralShell.TowerSite s : CathedralShell.crossingTowerSites(l))
            spire(s.x0(), s.x1(), s.z0(), s.z1(), s.topY(), CathedralShell.CROSSING_SPIRE_PITCH);
    }

    /** Ribs up the eight angles with a crocket every fifth course, two bands round, a gabled light on each face, a finial. */
    private void spire(double x0, double x1, double z0, double z1, double topY, double pitch) {
        double hx = (x1 - x0) / 2, hz = (z1 - z0) / 2, half = Math.min(hx, hz), cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
        int base = (int) topY, height = (int) Math.round(half * pitch), apex = base;
        for (int y = base + 1; y < base + height + 2; y++) {
            int up = y - base;
            boolean band = up == height / 3 || up == 2 * height / 3;
            for (int x = (int) x0; x < x1; x++) for (int z = (int) z0; z < z1; z++) {
                if (!b.solid(x, y, z) || !full(x, y, z)) continue;
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz, a = Math.abs(dx) * half / hx, c = Math.abs(dz) * half / hz;
                // Pinnacles share the platform's corners.
                if (Tower.octagon(a, c) > half - (up - 1.5) / pitch + 1.2) continue;
                apex = Math.max(apex, y);
                double lo = Math.min(a, c), hi = Math.max(a, c);
                boolean rib = hi > 2 && Math.abs(lo - hi * (Math.sqrt(2) - 1)) < 0.55;
                if (rib) {
                    b.put(x, y, z, k.quoin());
                    if (up % 5 == 3) {
                        boolean alongX = a > c;
                        int ox = x + (alongX ? dx > 0 ? 1 : -1 : 0), oz = z + (alongX ? 0 : dz > 0 ? 1 : -1);
                        String in = alongX ? dx > 0 ? "west" : "east" : dz > 0 ? "north" : "south";
                        if (b.air(ox, y, oz)) b.stairs(ox, y, oz, k.courseStairs(), in, false);
                    }
                } else if (band) b.put(x, y, z, k.courseBlock());
            }
        }
        for (int x = (int) x0; x < x1; x++) for (int z = (int) z0; z < z1; z++)
            if (Math.abs(x + 0.5 - cx) < 1 && Math.abs(z + 0.5 - cz) < 1) {
                b.put(x, apex + 1, z, k.quoin());
                b.put(x, apex + 2, z, k.shaftWall());
                b.put(x, apex + 3, z, k.shaftWall());
            }
        if (half < 6) return;
        light(new Face(false, (int) (z0 + z1), (int) x0, -1), base);
        light(new Face(false, (int) (z0 + z1), (int) x1 - 1, 1), base);
        light(new Face(true, (int) (x0 + x1), (int) z0, -1), base);
        light(new Face(true, (int) (x0 + x1), (int) z1 - 1, 1), base);
    }

    /** A lucarne: a small gabled opening standing at the foot of a spire's face. */
    private void light(Face f, int base) {
        for (int off = 0; off < 2; off++) for (int y = base + 1; y <= base + 6 - off; y++) for (int out = 0; out >= -2; out--) {
            boolean hole = off == 0 && y < base + 5;
            if (hole && out == 0) f.clear(off, y, out);
            else f.put(off, y, out, hole ? k.plinthBlock() : k.quoin());
        }
    }
}
