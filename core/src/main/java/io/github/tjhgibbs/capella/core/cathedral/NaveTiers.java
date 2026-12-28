package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.List;

/**
 * A church floor at more than one height. The processional way up the middle, the walks along the
 * arcades and a cross walk at every pier stay at the church's datum; between them the floor is
 * sunk, bay by bay, with a flight of steps the length of the arcade side and a drop everywhere
 * else. Transept arms are sunk the same way either side of the way to their door, and the crossing
 * is raised on steps.
 *
 * <p>Sunk cells are cave air, so a paste into ground still carves them.
 */
public final class NaveTiers {
    /** Layers the sunk floors need below the church's own paving. */
    public static final int DEEPEST = 4;

    private final PlanBrush b;
    private final PlanLayout l;
    private final Detailer.Kit k;
    private final int floor, axis;
    private final List<int[]> sunk;

    private NaveTiers(PlanBrush b, List<int[]> sunk) {
        this.sunk = sunk;
        this.b = b;
        this.l = b.layout;
        this.k = b.kit;
        this.floor = (int) l.levels.floorY;
        this.axis = (int) l.axisZ;
    }

    /** Returns the cells taken out, for {@link #carve} once everything that stands in them is placed. */
    static List<int[]> build(Volume v, PlanLayout layout, Detailer.Kit kit) {
        List<int[]> sunk = new ArrayList<>();
        PlanBrush b = new PlanBrush(v, layout, kit);
        for (PlanBrush side : List.of(b, b.mirrored())) {
            NaveTiers t = new NaveTiers(side, sunk);
            t.nave();
            for (Crossing c : layout.crossings) t.arm(c);
        }
        NaveTiers t = new NaveTiers(b, sunk);
        for (Crossing c : layout.crossings) t.dais(c);
        return sunk;
    }

    static void carve(Volume v, List<int[]> sunk) {
        for (int[] p : sunk) if (v.isAirAt(p[0], p[1], p[2])) v.set(p[0], p[1], p[2], Blockstates.makeState("minecraft:cave_air"), RasterPass.DECORATION);
    }

    /** Half the width of the way up the middle. */
    static int way(PlanLayout l) {
        return l.plan.naveWidth >= 20 ? 3 : l.plan.naveWidth >= 16 ? 2 : 1;
    }

    /** The nave bay whose west cross walk is wide enough to stand a pulpit on. */
    static Bay pulpitBay(PlanLayout l) {
        List<Bay> bays = naveBays(l);
        return bays.size() < 2 ? null : bays.get(bays.size() / 2);
    }

    static List<Bay> naveBays(PlanLayout l) {
        return l.bays.stream().filter(q -> q.kind == Bay.Kind.NAVE && !q.raised).toList();
    }

    private void nave() {
        int z0 = (int) l.naveZ0 + Math.min(2, way(l)), z1 = axis - way(l);
        Bay pulpit = pulpitBay(l);
        List<Bay> bays = naveBays(l);
        for (Bay q : bays) {
            boolean before = pulpit != null && q.index == pulpit.index - 1;
            int x0 = (int) q.x0 + (q == pulpit ? 2 : 1), x1 = (int) q.x1 - (before ? 3 : 1);
            // Bays run in pairs of depths, so the length of the church is not one trench.
            sink(x0, z0, x1, z1, z1 - z0 >= 6 && bays.indexOf(q) % 2 == 1 ? 3 : 2);
        }
    }

    /** The north arm; its door, if it has one, is at its far end on the middle line. */
    private void arm(Crossing c) {
        if (c.bay.raised) return;
        int near = (int) l.north.outerZ - 1;
        int far = (int) Math.round(l.axisZ - c.reach + l.wallThickness) + 6;
        int mid = (int) ((c.bay.x0 + c.bay.x1) / 2);
        if (near - far < 5) return;
        for (int side : new int[]{-1, 1}) {
            int inner = mid + side * 2, outer = side < 0 ? (int) c.bay.x0 + 3 : (int) c.bay.x1 - 3;
            int x0 = Math.min(inner, outer), x1 = Math.max(inner, outer);
            if (x1 - x0 < 4) continue;
            sinkX(x0, far, x1, near, 2, side < 0);
        }
    }

    /** Steps down along the low-z side, over the length of the pit. */
    private void sink(int x0, int z0, int x1, int z1, int depth) {
        if (z1 - z0 < depth + 2 || x1 - x0 < 4 || !paved(x0, z0, x1, z1)) return;
        for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) {
            int down = Math.min(depth, z - z0 + 1);
            tread(x, z, down, z - z0 < depth ? "north" : null);
        }
        lining(x0, z0, x1, z1, depth);
    }

    /** The same across a transept arm: steps down from its outer wall. */
    private void sinkX(int x0, int z0, int x1, int z1, int depth, boolean fromWest) {
        if (!paved(x0, z0, x1, z1)) return;
        for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++) {
            int in = fromWest ? x - x0 : x1 - 1 - x;
            tread(x, z, Math.min(depth, in + 1), in < depth ? fromWest ? "west" : "east" : null);
        }
        lining(x0, z0, x1, z1, depth);
    }

    /** One column: {@code down} blocks of floor taken out, a stair rising toward {@code up} where there is one. */
    private void tread(int x, int z, int down, String up) {
        for (int d = 1; d <= down; d++) {
            b.clear(x, floor - d, z);
            sunk.add(b.at(x, floor - d, z));
        }
        if (up != null) b.stairs(x, floor - down, z, k.courseStairs(), up, false);
        b.put(x, floor - down - 1, z, up != null || Math.floorMod(x + z, 4) != 0 ? k.courseBlock() : k.plinthBlock());
    }

    /** Masonry behind the sides, and a kerb round the top so the edge reads before the drop. */
    private void lining(int x0, int z0, int x1, int z1, int depth) {
        for (int x = x0 - 1; x <= x1; x++) for (int z = z0 - 1; z <= z1; z++) {
            if (x >= x0 && x < x1 && z >= z0 && z < z1) continue;
            for (int d = 2; d <= depth + 1; d++) b.put(x, floor - d, z, d == depth + 1 ? k.plinthBlock() : k.courseBlock());
            b.put(x, floor - 1, z, k.quoin());
        }
    }

    /** Only where the whole patch is clear paving: never under a pier, a stair or a step. */
    private boolean paved(int x0, int z0, int x1, int z1) {
        for (int x = x0; x < x1; x++) for (int z = z0; z < z1; z++)
            if (!b.solid(x, floor - 1, z) || !b.air(x, floor, z) || !b.air(x, floor + 1, z)) return false;
        return true;
    }

    /** Two steps up to a platform under the crossing. */
    private void dais(Crossing c) {
        if (c.bay.raised) return;
        int cx = (int) ((c.bay.x0 + c.bay.x1) / 2);
        int half = (int) Math.min(l.plan.naveWidth, c.bay.span) / 2 - 5;
        // The choir steps run back over the last blocks of the bay before it.
        if (half < 3 || !paved(cx - half, axis - half, cx + half, axis + half)) return;
        for (int step = 0; step < 2; step++) {
            int h = half - step * 2;
            if (h < 2) break;
            for (int x = cx - h; x < cx + h; x++) for (int z = axis - h; z < axis + h; z++) {
                boolean w = x == cx - h, e = x == cx + h - 1, n = z == axis - h, s = z == axis + h - 1;
                if (w || e || n || s) b.stairs(x, floor + step, z, k.courseStairs(), n ? "south" : s ? "north" : w ? "east" : "west", false);
                else b.put(x, floor + step, z, Math.floorMod(x - cx + (x < cx ? 1 : 0) + z - axis + (z < axis ? 1 : 0), 2) == 0 ? k.quoin() : k.courseBlock());
            }
        }
    }
}
