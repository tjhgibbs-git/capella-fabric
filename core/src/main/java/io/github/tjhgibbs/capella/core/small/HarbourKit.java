package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params;

/** Pieces that docks and dockyards have in common. Coordinates are standing levels: y is the block a player's feet are in. */
final class HarbourKit {
    /** From this height a crane is a house on legs with a treadwheel and a floor to climb to; below it, a post and boom. */
    static final int GREAT_CRANE = 12;
    /** Standing level of a great crane's wheel floor above the ground. */
    static final int CRANE_FLOOR = 6;

    private HarbourKit() {
    }

    static String wood(Params.ShipTimber t) {
        return t.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The timber's log with its bark on: piles, posts and anything else that stands in the wet. */
    static String bark(Style s) {
        return s.timberLog.replace("stripped_", "");
    }

    /**
     * A piece's own frame: {@code u} runs the way it faces, {@code v} to the right of that, y from its standing level.
     */
    record Frame(Mason m, int x, int y, int z, int ux, int uz) {
        static Frame facing(Mason m, int x, int y, int z, String dir) {
            return new Frame(m, x, y, z, dir.equals("east") ? 1 : dir.equals("west") ? -1 : 0, dir.equals("south") ? 1 : dir.equals("north") ? -1 : 0);
        }

        int wx(int u, int v) {
            return x + ux * u - uz * v;
        }

        int wz(int u, int v) {
            return z + uz * u + ux * v;
        }

        String dir(int du, int dv) {
            return Mason.dir(ux * du - uz * dv, uz * du + ux * dv);
        }

        String axis(boolean alongU) {
            return alongU == (ux != 0) ? "x" : "z";
        }

        void set(int u, int h, int v, String name, String... props) {
            m.set(wx(u, v), y + h, wz(u, v), name, props);
        }

        void post(int u, int from, int to, int v, String log) {
            for (int h = from; h <= to; h++) set(u, h, v, log, "axis", "y");
        }

        void beam(int u, int h, int v, String log, boolean alongU) {
            set(u, h, v, log, "axis", axis(alongU));
        }

        void stairs(int u, int h, int v, String name, int du, int dv, boolean top) {
            m.stairs(wx(u, v), y + h, wz(u, v), name, dir(du, dv), top);
        }

        void slab(int u, int h, int v, String name, boolean top) {
            m.slab(wx(u, v), y + h, wz(u, v), name, top);
        }

        /** A boarded rail: a trapdoor stood on the edge of the cell that lies towards (du, dv). */
        void rail(int u, int h, int v, String trapdoor, int du, int dv) {
            set(u, h, v, trapdoor, "facing", dir(-du, -dv), "open", "true", "half", "bottom");
        }

        void clear(int u, int h, int v) {
            m.clear(wx(u, v), y + h, wz(u, v));
        }

        boolean air(int u, int h, int v) {
            return m.air(wx(u, v), y + h, wz(u, v));
        }
    }

    /** A post to make a rope fast to. */
    static void bollard(Mason m, Style s, int x, int y, int z) {
        m.set(x, y, z, s.timberLog, "axis", "y");
        m.slab(x, y + 1, z, s.timberSlab, false);
    }

    /** A post with a bracket and a lantern hung from it towards (dx, dz), clear of the heads of those who pass under. */
    static void lampPost(Mason m, Style s, int x, int y, int z, int dx, int dz) {
        for (int i = 0; i < 4; i++) m.set(x, y + i, z, bark(s), "axis", "y");
        m.slab(x, y + 4, z, s.timberSlab, false);
        m.set(x + dx, y + 3, z + dz, s.timberLog, "axis", dx != 0 ? "x" : "z");
        m.set(x + dx, y + 2, z + dz, "minecraft:lantern", "hanging", "true");
    }

    /** Goods waiting to be shipped, stacked over a rectangle: high at one corner, falling to the others. */
    static void cargo(Mason m, Style s, double seed, int x0, int x1, int y, int z0, int z1, int tall) {
        boolean east = Hash.hash(seed, "cargo-x", x0, y, z0) < .5, south = Hash.hash(seed, "cargo-z", x0, y, z0) < .5;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            int far = (east ? x1 - x : x - x0) + (south ? z1 - z : z - z0);
            int h = Math.max(1, tall - far);
            double kind = Hash.hash(seed, "cargo", x / 2, y, z / 2);
            for (int i = 0; i < h; i++) {
                if (kind < .45) m.set(x, y + i, z, "minecraft:barrel", "facing", (x + z + i) % 3 == 0 ? "south" : "up");
                else if (kind < .8) m.set(x, y + i, z, s.timber);
                else m.set(x, y + i, z, "minecraft:hay_block", "axis", i % 2 == 0 ? "x" : "z");
            }
            // Crates are lidded, and now and then a sack lies on top of a pile.
            if (kind >= .45 && kind < .8) m.slab(x, y + h, z, s.timberSlab, false);
            else if (Hash.hash(seed, "sack", x, y, z) < .3) m.slab(x, y + h, z, "minecraft:brown_wool_slab", false);
        }
    }

    /**
     * A slewing harbour crane standing on a square of {@code 5 x 5} centred on (x, z), its jib reaching {@code reach}
     * blocks from the centre towards {@code dir}. From {@link #GREAT_CRANE} up it carries a treadwheel in a roofed crane
     * house, with a stair winding up two sides from the corner ahead and to the right of the jib.
     */
    static void crane(Mason m, Style s, int x, int y, int z, String dir, int height, int reach) {
        Frame f = Frame.facing(m, x, y, z, dir);
        if (height >= GREAT_CRANE && reach >= 5) greatCrane(f, s, height, reach);
        else whip(f, s, height, reach);
    }

    /** A post on a cross of sills with one braced boom, worked by a windlass at its foot. */
    private static void whip(Frame f, Style s, int height, int reach) {
        f.post(0, 0, height, 0, s.timberLog);
        f.slab(0, height + 1, 0, s.timberSlab, false);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) f.stairs(d[0], 0, d[1], s.timberStairs, -d[0], -d[1], false);
        for (int u = -1; u <= reach; u++) if (u != 0) f.beam(u, height, 0, s.timberLog, true);
        int b = Math.min(Math.min(3, reach - 1), height - 3);
        for (int i = 1; i <= b; i++) f.stairs(i, height - 1 - b + i, 0, s.timberStairs, -1, 0, true);
        for (int v : new int[]{-1, 1}) f.set(-2, 0, v, s.timberFence);
        for (int v = -1; v <= 1; v++) f.beam(-2, 1, v, bark(s), false);
        int load = Math.min(3, height - 2);
        for (int h = height - 1; h > load; h--) f.set(reach, h, 0, "minecraft:iron_chain", "axis", "y");
        f.set(reach, load, 0, "minecraft:barrel", "facing", "up");
    }

    private static void greatCrane(Frame f, Style s, int height, int reach) {
        String log = s.timberLog, bark = bark(s);
        int floor = CRANE_FLOOR, eave = floor + 5;
        // The legs: four posts round the mast, tied at foot and head and braced under the floor.
        for (int u = -1; u <= 1; u += 2) for (int v = -1; v <= 1; v += 2) f.post(u, 0, floor - 2, v, bark);
        f.post(0, 0, eave + 2, 0, log);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            f.beam(d[0], 0, d[1], log, d[1] != 0);
            f.beam(d[0], floor - 2, d[1], log, d[1] != 0);
            f.stairs(d[0], floor - 3, d[1], s.timberStairs, -d[0], -d[1], true);
        }
        for (int u : new int[]{-2, 2}) f.post(u, 0, eave - 1, -2, bark);
        for (int u = -1; u <= 2; u++) for (int v = -2; v <= 0; v++) {
            if (u != 0 || v != 0) if (u != 2 || v != -2) f.set(u, floor - 1, v, s.timber);
        }
        flight(f, s, floor);
        // The wheel turns beside the walk, on an axle let into the mast.
        for (int v = 1; v <= 2; v++) {
            for (int u = -2; u <= 2; u++) for (int h = -2; h <= 2; h++) {
                int a = Math.abs(u), b = Math.abs(h);
                if (a == 2 && b == 2 || a < 2 && b < 2) continue;
                f.set(u, floor + 2 + h, v, a == 1 || b == 1 ? s.lining : s.timber);
            }
            f.beam(0, floor + 2, v, log, false);
            if (v == 2) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) f.set(d[0], floor + 2 + d[1], v, s.timberFence);
        }
        for (int u = -1; u <= 1; u++) f.rail(u, floor, -2, s.timberTrapdoor, 0, -1);
        f.rail(2, floor, -1, s.timberTrapdoor, 1, 0);
        // The crane house: a steep roof on two tie beams, open in front where the jib comes out.
        for (int u : new int[]{-2, 2}) {
            for (int v = -2; v <= 2; v++) f.beam(u, eave, v, log, false);
            f.stairs(u, eave - 1, 1, s.timberStairs, 0, 1, true);
            f.post(u, eave - 1, eave - 1, 2, bark);
        }
        for (int u = -3; u <= 3; u++) for (int v = -3; v <= 3; v++) {
            int h = eave + 3 - Math.abs(v);
            boolean verge = Math.abs(u) == 3;
            int wx = f.wx(u, v), wz = f.wz(u, v), wy = f.y + h;
            if (v == 0) {
                if (u != 3) f.set(u, h, v, s.roof.block(f.m.seed, wx, wy, wz, 0));
                f.slab(u, h + 1, v, s.ridge.slab(f.m.seed, wx, wy, wz, 0), false);
                if (u == 3) f.slab(u, h, v, s.timberSlab, true);
            } else f.stairs(u, h, v, verge ? s.timberStairs : s.roof.stairs(f.m.seed, wx, wy, wz, 0), 0, -Integer.signum(v), false);
        }
        for (int v = -1; v <= 1; v++) f.set(-2, eave + 1, v, s.lining);
        f.beam(-2, eave + 2, 0, log, true);
        f.set(2, eave + 1, -1, s.lining);
        f.set(2, eave + 1, 1, s.lining);
        jib(f, s, eave - 1, height, reach);
    }

    /** Up two sides of the legs, turning on a landing at the corner behind and to the right. */
    private static void flight(Frame f, Style s, int floor) {
        for (int i = 0; i < 3; i++) {
            f.stairs(1 - i, i, 2, s.timberStairs, -1, 0, false);
            if (i > 0) f.stairs(1 - i, i - 1, 2, s.timberStairs, 1, 0, true);
            f.stairs(-2, 3 + i, 1 - i, s.timberStairs, 0, -1, false);
            f.stairs(-2, 2 + i, 1 - i, s.timberStairs, 0, 1, true);
        }
        f.set(-2, 2, 2, s.timber);
        f.post(-2, 0, 1, 2, bark(s));
    }

    /** A boom sloping up from the mast, two timbers deep and tapering to the sheave, with the load on its chain. */
    private static void jib(Frame f, Style s, int heel, int height, int reach) {
        int[] at = new int[reach + 1];
        for (int u = 0; u <= reach; u++) at[u] = (int) Math.round(heel + (height - heel) * u / (double) reach);
        for (int u = 1; u <= reach; u++) {
            f.beam(u, at[u], 0, s.timberLog, true);
            for (int h = at[u - 1] + 1; h < at[u]; h++) f.beam(u, h, 0, s.timberLog, true);
            if (at[u] > at[u - 1]) {
                f.stairs(u, at[u - 1], 0, s.timberStairs, -1, 0, true);
                if (u > 1 && f.air(u - 1, at[u - 1] + 1, 0)) f.stairs(u - 1, at[u - 1] + 1, 0, s.timberStairs, 1, 0, false);
            }
        }
        f.slab(reach, height + 1, 0, s.timberSlab, false);
        for (int h = height - 1; h > 3; h--) f.set(reach, h, 0, "minecraft:iron_chain", "axis", "y");
        f.set(reach, 3, 0, "minecraft:barrel", "facing", "up");
    }
}
