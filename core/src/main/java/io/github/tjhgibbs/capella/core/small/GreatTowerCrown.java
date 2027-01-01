package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.kit.WallStair;

/**
 * The top of a {@link GreatTower}: battlements carried out a block on corbels, so there is a walk behind them whatever stands
 * inside, and the walk reached from the stair on foot.
 *
 * <ul>
 *   <li>Flat: a roof with a hood over the stair head and a beacon in the middle.</li>
 *   <li>Spire: an octagonal needle with a door to the walk in each face, and inside it the carpenters' mast with ladders
 *       to lookouts high up, as at Salisbury.</li>
 *   <li>Saddleback: a gabled watch loft between two walks.</li>
 * </ul>
 */
final class GreatTowerCrown {
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    /** Between one stage of boards in a spire and the next. */
    private static final int STAGE = 9;

    private final GreatTower g;
    private final GreatTowerRooms rooms;
    private final Mason m;
    private final Style st;
    private final double seed;
    private final int ht, cx, h, a;

    GreatTowerCrown(GreatTower g, GreatTowerRooms rooms, int ht) {
        this.g = g;
        this.rooms = rooms;
        this.ht = ht;
        m = g.m;
        st = g.st;
        seed = g.seed;
        cx = g.cx;
        h = g.h;
        a = g.a;
    }

    void build() {
        TowerCap cap = g.spec.cap() == null ? TowerCap.FLAT : g.spec.cap();
        parapet(cap == TowerCap.SADDLEBACK);
        // Under a roof of its own the top floor is boarded.
        if (cap != TowerCap.FLAT) for (int x = cx - a; x <= cx + a; x++) for (int z = -a; z <= a; z++) {
            if (!m.air(x, ht - 1, z) && !g.hatch.contains(WallStair.column(x, z))) m.set(x, ht - 1, z, st.timber);
        }
        switch (cap) {
            case SPIRE -> spire(a + 1, (int) Math.round(Math.max(ht * 0.8, g.w * 3.0)));
            case SADDLEBACK -> saddleback();
            default -> beacon();
        }
    }

    // ---- battlements --------------------------------------------------------------------------

    /** The ring a block outside the walls: merlons in threes and twos from the middle of each face, so both halves match. */
    private void parapet(boolean gabled) {
        for (GreatTower.Face f : g.faces()) {
            boolean gable = gabled && f.nx() != 0;
            for (int b = -h; b <= h; b++) {
                // A gable rises straight from the wall; only the ends of the side walks are closed here.
                if (gable && Math.abs(b) <= a + 1) continue;
                int x = f.x(b, -1), z = f.z(b, -1);
                if (!m.air(x, ht, z)) continue;
                g.trimStairs(x, ht - 1, z, f.in(), true);
                if (b % 2 == 0) g.trimStairs(x, ht - 2, z, f.in(), true);
                g.trim(x, ht, z);
                if (Math.abs(b) % 3 == 2) continue;
                g.wall(x, ht + 1, z);
                if (b == 0 && g.w >= 19) {
                    g.wall(x, ht + 2, z);
                    g.trim(x, ht + 3, z);
                    g.trimWall(x, ht + 4, z);
                } else m.slab(x, ht + 2, z, st.trim.slab(seed, x, ht + 2, z, 0), false);
            }
        }
    }

    // ---- flat ---------------------------------------------------------------------------------

    private void beacon() {
        // A hood on posts keeps the rain off the stair.
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
        for (long c : g.hatch) {
            int x = (int) (c >> 32), z = (int) c;
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
            z0 = Math.min(z0, z);
            z1 = Math.max(z1, z);
        }
        x0--;
        z0--;
        x1++;
        z1++;
        boolean along = x1 - x0 > z1 - z0;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
            if (corner) for (int y = ht; y < ht + 3; y++) m.set(x, y, z, st.timberLog, "axis", "y");
            int e = along ? Math.min(z - z0, z1 - z) : Math.min(x - x0, x1 - x);
            if (e == 0) m.stairs(x, ht + 3, z, st.roof.stairs(seed, x, ht + 3, z, 0), along ? z == z0 ? "south" : "north" : x == x0 ? "east" : "west", false);
            else {
                m.set(x, ht + 3, z, st.timber);
                m.slab(x, ht + 4, z, st.roof.slab(seed, x, ht + 4, z, 0), false);
            }
        }
        // A cresset on a stepped base.
        int r = a >= 7 ? 2 : 1;
        for (int u = -r; u <= r; u++) for (int z = -r; z <= r; z++) {
            int e = Math.max(Math.abs(u), Math.abs(z)), x = cx + u;
            if (!m.air(x, ht, z)) continue;
            if (e < r) g.trim(x, ht, z);
            else if (Math.abs(u) == Math.abs(z)) m.slab(x, ht, z, st.trim.slab(seed, x, ht, z, 0), false);
            else g.trimStairs(x, ht, z, Math.abs(u) == r ? Mason.dir(-u, 0) : Mason.dir(0, -z), false);
        }
        g.trim(cx, ht + 1, 0);
        m.set(cx, ht + 2, 0, "minecraft:campfire", "lit", "true");
        for (int[] d : SIDES) {
            if (r == 2) g.trim(cx + d[0], ht + 1, d[1]);
            if (r == 2) m.set(cx + d[0], ht + 2, d[1], "minecraft:iron_bars");
        }
    }

    // ---- saddleback ---------------------------------------------------------------------------

    private void saddleback() {
        int eave = a + 1, foot = ht + 3;
        for (int x = g.x0; x <= g.x1; x++) {
            boolean gable = x == g.x0 || x == g.x1;
            for (int z = -eave; z <= eave; z++) if (gable || Math.abs(z) == eave) {
                for (int y = ht; y < foot; y++) g.wall(x, y, z);
            }
            for (int k = 0; k <= eave; k++) {
                int y = foot + k, zs = eave - k;
                if (zs == 0) {
                    if (gable) g.trim(x, y, 0);
                    else m.slab(x, y, 0, st.ridge.slab(seed, x, y, 0, 0), false);
                    continue;
                }
                for (int z : new int[]{-zs, zs}) {
                    if (gable) g.trimStairs(x, y, z, z > 0 ? "north" : "south", false);
                    else m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), z > 0 ? "north" : "south", false);
                }
                if (gable) for (int z = -zs + 1; z <= zs - 1; z++) g.wall(x, y, z);
            }
        }
        for (int x : new int[]{g.x0, g.x1}) {
            g.trimWall(x, foot + eave + 1, 0);
            // Three stepped lights under the gable.
            for (int b = -2; b <= 2; b += 2) for (int y = ht + 2; y < foot + Math.min(eave - 3, 4) - Math.abs(b) / 2; y++) {
                m.set(x, y, b, st.glassPlain.block(seed, x, y, b, 0));
            }
        }
        // Ties across from wall to wall, each with a king post and two lamps.
        for (int x = g.x0 + 3; x <= g.x1 - 3; x++) {
            if ((x - cx) % 4 != 0) continue;
            for (int z = -a; z <= a; z++) m.set(x, foot, z, st.timberLog, "axis", "z");
            for (int y = foot + 1; y < foot + eave; y++) m.set(x, y, 0, st.timberLog, "axis", "y");
            for (int s : new int[]{-1, 1}) m.set(x, foot - 1, s * (a - 2), "minecraft:lantern", "hanging", "true");
        }
        // A door to the walk on each side.
        for (int s : new int[]{-1, 1}) {
            int z = s * eave;
            for (int b = -1; b <= 1; b++) for (int y = ht; y <= ht + 2; y++) if (b != 0 || y == ht + 2) g.trim(cx + b, y, z);
            m.set(cx, ht, z, st.door, "facing", Mason.dir(0, s), "half", "lower", "hinge", "left");
            m.set(cx, ht + 1, z, st.door, "facing", Mason.dir(0, s), "half", "upper", "hinge", "left");
        }
        if (!g.spec.furnished()) return;
        // The watchman's own things, at the end the stair does not come up by.
        int e = (int) (g.hatch.iterator().next() >> 32) > cx ? -1 : 1, x = cx + e * (h - 1);
        String bed = st.carpet.replace("_carpet", "_bed");
        for (int s : new int[]{-1, 1}) {
            m.set(x, ht, s * 3, bed, "part", "head", "facing", Mason.dir(0, s));
            m.set(x, ht, s * 2, bed, "part", "foot", "facing", Mason.dir(0, s));
            m.set(x, ht, s, "minecraft:chest", "facing", Mason.dir(-e, 0));
        }
        m.set(x, ht, 0, "minecraft:barrel", "facing", "up");
        m.set(x, ht + 1, 0, "minecraft:candle", "candles", "4", "lit", "true");
        rooms.fit(TowerRoom.Use.WATCH, ht, new int[]{cx, a}, new int[]{cx, -a}, new int[]{x - e, 2}, new int[]{x - e, -2});
    }

    // ---- spire --------------------------------------------------------------------------------

    private void spire(int r0, int height) {
        for (int k = 0; k < height; k++) {
            int y = ht + k;
            for (int dx = -r0; dx <= r0; dx++) for (int z = -r0; z <= r0; z++) {
                if (!in(dx, z, k, r0, height)) continue;
// Cells that only touch the outside by an edge or from above count too, or the facets let in the sky.
                boolean shell = !in(dx, z, k + 1, r0, height);
                for (int i = -1; i <= 1; i++) for (int n = -1; n <= 1; n++) shell |= !in(dx + i, z + n, k, r0, height);
                if (!shell) continue;
                int x = cx + dx;
                boolean band = k > 4 && k % 8 == 0;
                if (!in(dx, z, k + 1, r0, height)) {
                    String facing = Math.abs(dx) >= Math.abs(z) ? dx > 0 ? "west" : "east" : z > 0 ? "north" : "south";
                    if (dx == 0 && z == 0) m.set(x, y, z, st.roof.block(seed, x, y, z, 0));
                    else if (band) g.trimStairs(x, y, z, facing, false);
                    else m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), facing, false);
                } else if (band) g.trim(x, y, z);
                else m.set(x, y, z, st.roof.block(seed, x, y, z, 0));
            }
        }
        int last = mast(r0, height);
        for (GreatTower.Face f : g.faces()) {
            doorway(f, r0);
            // Lights to see out of from each stage of the mast.
            for (int y = ht + STAGE; y <= last; y += STAGE) {
                int d = h - radius(y - ht + 1, r0, height);
                m.set(f.x(0, d), y + 1, f.z(0, d), "minecraft:iron_bars");
            }
        }
        if (g.spec.furnished()) for (int y = ht; y <= last; y += STAGE) {
            int r = radius(y - ht, r0, height) - 1;
            rooms.fit(TowerRoom.Use.LOFT, y, new int[]{cx + 1, 0}, new int[]{cx + 2, 0}, new int[]{cx + r, 0}, new int[]{cx - r, 0}, new int[]{cx, r}, new int[]{cx, -r});
        }
        int top = ht + height;
        g.trimWall(cx, top, 0);
        g.trimWall(cx, top + 1, 0);
        m.set(cx, top + 2, 0, "minecraft:lightning_rod");
    }

    private static int radius(int k, int r0, int height) {
        return (int) Math.floor((r0 + 0.49) * (1 - k / (double) height));
    }

    /** A gableted doorway to the walk, in the middle of a face. */
    private void doorway(GreatTower.Face f, int r0) {
        int d = h - r0;
        for (int b = -1; b <= 1; b++) for (int y = ht; y <= ht + 2; y++) {
            if (b == 0 && y < ht + 2) m.clear(f.x(b, d), y, f.z(b, d));
            else g.trim(f.x(b, d), y, f.z(b, d));
        }
        for (int s : new int[]{-1, 1}) g.trimStairs(f.x(s, d), ht + 3, f.z(s, d), f.along(-s), false);
        g.trim(f.x(0, d), ht + 3, f.z(0, d));
        g.trimWall(f.x(0, d), ht + 4, f.z(0, d));
    }

    /**
     * The mast the spire was built round, with a ladder up it and a stage of boards every nine blocks for as long as there is
     * room to turn round. Returns the top stage.
     */
    private int mast(int r0, int height) {
        int last = ht;
        while (radius(last + STAGE - ht + 2, r0, height) >= 3) last += STAGE;
        for (int y = ht; y < last + 5; y++) m.set(cx, y, 0, st.timberLog, "axis", "y");
        for (int y = ht + STAGE; y <= last; y += STAGE) {
            for (int dx = -r0; dx <= r0; dx++) for (int z = -r0; z <= r0; z++) {
                if (in(dx, z, y - 1 - ht, r0, height) && m.air(cx + dx, y - 1, z)) m.set(cx + dx, y - 1, z, st.timber);
            }
            m.set(cx - 1, y + 2, 0, "minecraft:lantern", "hanging", "true");
            m.set(cx - 1, y + 3, 0, st.timberLog, "axis", "x");
        }
        for (int y = ht; y <= last && last > ht; y++) m.set(cx + 1, y, 0, "minecraft:ladder", "facing", "east");
        // Arms from the mast over the lowest room, for its lamps.
        for (int[] d : SIDES) {
            if (last > ht && d[0] == 1) continue;
            int n = Math.max(2, r0 / 2);
            for (int k = 1; k <= n; k++) m.set(cx + d[0] * k, ht + 4, d[1] * k, st.timberLog, "axis", d[0] != 0 ? "x" : "z");
            m.set(cx + d[0] * n, ht + 3, d[1] * n, "minecraft:lantern", "hanging", "true");
        }
        if (g.spec.furnished() && last > ht) m.set(cx, last, 1, "minecraft:chest", "facing", "south");
        return last;
    }

    private static boolean in(int dx, int dz, int k, int r0, int height) {
        if (k >= height) return false;
        double r = (r0 + 0.49) * (1 - k / (double) height);
        int a = Math.abs(dx), b = Math.abs(dz);
        if (a > r || b > r) return false;
        return a + b <= r * 1.42;
    }
}
