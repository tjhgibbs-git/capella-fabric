package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.small.KeepPlan.Bay;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Room;
import io.github.tjhgibbs.capella.core.small.KeepPlan.Storey;

/**
 * The guarded way up to the hall, as at Rochester and Dover: a flight along the keep's north flank to a landing, a drawbridge over
 * a pit, and a gabled porch before the hall door, with a cell under it that opens from the undercroft.
 */
final class KeepForebuilding {
    private final KeepKit b;
    private final KeepPlan k;
    private final Mason m;
    private final Style s;

    KeepForebuilding(KeepKit b) {
        this.b = b;
        k = b.k;
        m = b.m;
        s = b.s;
    }

    private static int level(KeepPlan k) {
        for (Storey q : k.storeys) if (q.room() == Room.HALL) return q.floor();
        return 0;
    }

    private static Bay bay(KeepPlan k) {
        return k.bays.getLast();
    }

    /** Whether it stands before this bay's window. */
    static boolean covers(KeepPlan k, int face, Bay bay, Storey q) {
        int l = level(k);
        int ridge = l + 5 + (bay.b() - bay.a() + 8) / 2;
        return face == 2 && l > 0 && (q.floor() < l || q.floor() < ridge && bay.equals(bay(k)));
    }

    void build() {
        int l = level(k);
        if (l == 0) return;
        Bay bay = bay(k);
        // Clear of the corner turret, which stands out from the face.
        int lane = k.z0 - k.r, outer = lane - 4, a = bay.a() - 3, c = bay.b() + 3, foot = a - 5 - l;
        // The flight, solid to the ground; the last cell is the landing.
        for (int i = 0; i <= l; i++) {
            int x = foot + i, tread = Math.min(i, l - 1);
            for (int z = outer; z < k.z0; z++) {
                boolean way = z < lane && z > outer, wall = z == outer;
                if (!way && !wall && x < 2 + k.r) continue;
                int top = way ? i == l ? l - 1 : i - 1 : wall ? tread + 1 : tread;
                for (int y = -1; y <= top; y++) fill(x, y, z, y < 1);
                if (way) {
                    if (i < l) b.trimStair(x, i, z, "east", false);
                    for (int y = tread + 1; y <= tread + 4; y++) if (y > i || i == l) b.way(x, y, z);
                } else if (wall) b.trimSlab(x, tread + 2, z, false);
                else b.trimSlab(x, tread + 1, z, false);
            }
        }
        // Posts at the foot, with a lamp on each that stands free.
        for (int z : new int[]{outer, lane}) {
            for (int y = -1; y <= 2; y++) b.trim(foot - 1, y, z);
            m.set(foot - 1, 3, z, "minecraft:lantern", "hanging", "false");
        }
        porch(l, a, c, lane, outer);
        // The bridge over the pit, with its chains.
        for (int x = a - 4; x < a; x++) for (int z = outer; z < k.z0; z++) b.trim(x, -1, z);
        for (int x = a - 4; x < a; x++) for (int z = outer + 1; z < lane; z++) {
            m.set(x, l - 1, z, s.timber);
            for (int y = l; y < l + 3; y++) b.way(x, y, z);
        }
        for (int z : new int[]{outer + 1, lane - 1}) for (int i = 1; i <= 2; i++) m.set(a - i, l + 3 - i, z, "minecraft:iron_chain", "axis", "y");
        for (int z : new int[]{outer + 1, lane - 1}) for (int i = 1; i <= 2; i++) b.keep(a - i, l + 3 - i, z);
        hallDoor(l, bay);
        cell(l, bay, a, c, outer);
    }

    private void fill(int x, int y, int z, boolean foot) {
        if (foot) m.set(x, y, z, s.plinth.block(b.seed, x, y, z, 0.1)); else b.stone(x, y, z);
    }

    /** A stone porch with a slated gable to the north. */
    private void porch(int l, int a, int c, int lane, int outer) {
        int eave = l + 5;
        for (int x = a; x <= c; x++) for (int z = outer; z < k.z0; z++) {
            boolean wall = x == a || x == c || z == outer;
            for (int y = -1; y < eave; y++) {
                if (wall || y == l - 1 || y < 0) {
                    boolean quoin = z == outer && (x == a || x == c);
                    if (y == l - 1 || quoin) b.trim(x, y, z); else fill(x, y, z, y < 1);
                } else m.clear(x, y, z);
            }
        }
        // The batter goes round it.
        for (int x = a - 1; x <= c + 1; x++) for (int z = outer - 1; z < k.z0 - 2; z++) {
            if (x >= a && x <= c && z >= outer || x < a && z >= outer) continue;
            m.set(x, -1, z, s.plinth.block(b.seed, x, -1, z, 0.1));
            m.set(x, 0, z, s.plinth.block(b.seed, x, 0, z, 0.1));
            m.stairs(x, 1, z, s.plinth.stairs(b.seed, x, 1, z, 0.1), z < outer ? "south" : x < a ? "east" : "west", false);
        }
        // The roof, its ridge running back to the keep.
        for (int i = 0; ; i++) {
            int lo = a - 1 + i, hi = c + 1 - i, y = eave - 1 + i;
            if (lo > hi) break;
            for (int z = outer - 1; z < k.z0; z++) {
                if (hi - lo <= 1) {
                    for (int x = lo; x <= hi; x++) m.slab(x, y, z, s.ridge.slab(b.seed, x, y, z, 0), false);
                } else for (int x : new int[]{lo, hi}) {
                    boolean verge = z == outer - 1;
                    m.stairs(x, y, z, (verge ? s.trim : s.roof).stairs(b.seed, x, y, z, 0), x == lo ? "east" : "west", false);
                    if (!verge && i > 1) m.stairs(x, y - 1, z, s.timberStairs, x == lo ? "west" : "east", true);
                }
                if (z == outer) for (int x = lo + 1; x < hi; x++) b.stone(x, y, z);
            }
            if (hi - lo <= 1) break;
        }
        // In from the bridge, and a pair of lights to the north.
        for (int z = outer + 1; z < lane; z++) for (int y = l; y < l + 4; y++) {
            if (y == l + 3 && (z == outer + 1 || z == lane - 1)) b.trimStair(a, y, z, z == outer + 1 ? "north" : "south", true);
            else b.way(a, y, z);
        }
        int mid = (a + c) / 2;
        for (int x : (a + c) % 2 == 0 ? new int[]{mid - 1, mid + 1} : new int[]{mid - 1, mid, mid + 1, mid + 2}) {
            if ((a + c) % 2 != 0 && (x == mid || x == mid + 1)) continue;
            for (int y = l + 1; y < l + 3; y++) m.clear(x, y, outer);
            b.trim(x, l, outer);
            b.trim(x, l + 3, outer);
        }
        if (l > 5) for (int y = l / 2; y < l / 2 + 2; y++) m.clear(mid, y, outer);
        for (int z = outer + 1; z < k.z0 - 1; z++) if (b.p.bool(io.github.tjhgibbs.capella.core.params.Params.FURNISHINGS)) {
            b.put(c - 1, l, z, s.timberStairs, "facing", "east", "half", "bottom");
        }
        b.log(mid, eave, outer + 1, "z");
        for (int z = outer + 1; z < k.z0; z++) b.log(mid, eave, z, "z");
        m.set(mid, eave - 1, outer + 3, "minecraft:lantern", "hanging", "true");
    }

    /** Through the wall into the hall, under a round arch of its own. */
    private void hallDoor(int l, Bay bay) {
        // No wider than leaves the turret's door alone.
        int side = bay.a() - 2 > 4 ? 2 : 1;
        for (int u = bay.a() - side; u <= bay.b() + side; u++) for (int d = -2; d < k.t; d++) {
            int z = k.z0 + d;
            boolean jamb = u == bay.a() - side || u == bay.b() + side;
            for (int y = l; y <= l + 4; y++) {
                if (d < 0) {
                    if (!jamb || d == -1) if (y < l + 4) b.way(u, y, z);
                } else if (jamb || y == l + 4) b.trim(u, y, z);
                else if (side > 1 && y == l + 3 && (u == bay.a() - 1 || u == bay.b() + 1)) b.trimStair(u, y, z, u < bay.a() ? "west" : "east", true);
                else b.way(u, y, z);
            }
            if (!jamb) b.trim(u, l - 1, z);
        }
    }

    /** The cell under the porch: in from the undercroft by a low passage with a grille beside it. */
    private void cell(int l, Bay bay, int a, int c, int outer) {
        int x = bay.a();
        // On past the respond of the vault, where one stands in front of it.
        for (int z = k.z0 - 3; z < k.z0 + k.t + 2; z++) for (int y = 0; y < 3; y++) if (y < 2 || z < k.z0) b.way(x, y, z);
        for (int z = k.z0 - 3; z < k.z0 + k.t; z++) b.trim(x, -1, z);
        for (int z = outer + 1; z < k.z0; z++) for (int q = a + 1; q < c; q++) for (int y = 0; y < l - 1; y++) m.clear(q, y, z);
        for (int q = a + 1; q < c; q++) if (q != x) for (int y = 0; y < Math.min(3, l - 1); y++) m.set(q, y, k.z0 - 3, "minecraft:iron_bars");
        if (!b.p.bool(io.github.tjhgibbs.capella.core.params.Params.FURNISHINGS)) return;
        b.put(a + 1, 0, outer + 1, "minecraft:hay_block", "axis", "y");
        b.put(a + 2, 0, outer + 1, "minecraft:hay_block", "axis", "x");
        b.put(c - 1, 0, outer + 1, "minecraft:cauldron");
        b.put(c - 1, 0, k.z0 - 1, "minecraft:barrel", "facing", "up", "open", "false");
        b.lamp((a + c) / 2, 0, outer + 2, l, 0);
        for (int y = l - 2; y > 2; y--) b.put(a + 1, y, outer + 2, "minecraft:iron_chain", "axis", "y");
    }
}
