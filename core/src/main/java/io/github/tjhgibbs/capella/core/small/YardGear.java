package io.github.tjhgibbs.capella.core.small;

/** The gear of a dockyard that is too heavy to put away: wheels, capstans, scales, canvas on the floor, and boats. */
final class YardGear {
    private YardGear() {
    }

    /**
     * A treadwheel five blocks across, upright over (x, z) with its rim on the floor at y and its axle along x: two men walked in
     * it to turn the drum of a hoist, as in the great crane at Danzig. Only where there is room; says whether there was.
     */
    static boolean treadwheel(Mason m, Style s, int x, int y, int z) {
        for (int d = -2; d <= 2; d++) for (int v = 0; v < 5; v++) if (!m.air(x, y + v, z + d)) return false;
        for (int d = -1; d <= 1; d++) if (m.air(x, y - 1, z + d)) return false;
        for (int d = -1; d <= 1; d++) {
            m.set(x, y, z + d, s.timber);
            m.set(x, y + 4, z + d, s.timber);
            m.set(x, y + 2 + d, z - 2, s.timber);
            m.set(x, y + 2 + d, z + 2, s.timber);
            if (d == 0) continue;
            // Eased corners, so that it is a wheel and not a box.
            m.stairs(x, y, z + 2 * d, s.timberStairs, d < 0 ? "south" : "north", true);
            m.stairs(x, y + 4, z + 2 * d, s.timberStairs, d < 0 ? "south" : "north", false);
            m.set(x, y + 2, z + d, s.timberFence);
            m.set(x, y + 2 + d, z, s.timberFence);
        }
        m.set(x, y + 2, z, s.timberLog, "axis", "x");
        return true;
    }

    /** A capstan for hauling a hull up: a barrel on a step, and four bars at the height of a man's chest. */
    static boolean capstan(Mason m, Style s, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int v = 0; v < 3; v++) {
            if (!m.air(x + dx, y + v, z + dz) || m.air(x + dx, y - 1, z + dz)) return false;
        }
        m.set(x, y, z, s.timberLog, "axis", "y");
        m.set(x, y + 1, z, s.timberLog, "axis", "y");
        m.slab(x, y + 2, z, s.timberSlab, false);
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            m.stairs(x + d[0], y, z + d[1], s.timberStairs, Mason.dir(-d[0], -d[1]), false);
            m.set(x + d[0], y + 1, z + d[1], s.timberFence);
        }
        return true;
    }

    /** The great balance every cargo went over: a post, a beam along x and two boards on chains. */
    static boolean balance(Mason m, Style s, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++) for (int v = 0; v < 4; v++) if (!m.air(x + dx, y + v, z)) return false;
        for (int v = 0; v < 3; v++) m.set(x, y + v, z, s.timberLog, "axis", "y");
        for (int dx = -2; dx <= 2; dx++) m.set(x + dx, y + 3, z, s.timberLog, "axis", "x");
        for (int side : new int[]{-2, 2}) {
            m.set(x + side, y + 2, z, "minecraft:iron_chain", "axis", "y");
            m.set(x + side, y + 1, z, "minecraft:iron_chain", "axis", "y");
            m.slab(x + side, y, z, s.timberSlab, true);
        }
        return true;
    }

    /** A sail spread out to be sewn, a roll of canvas at its head. */
    static void sail(Mason m, int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (!m.air(x, y, z) || m.air(x, y - 1, z)) continue;
            // It tapers to one side, as half of a lateen does.
            if (x == x0) m.set(x, y, z, "minecraft:white_wool");
            else if ((z - z0) * (x1 - x0) <= (x1 - x) * (z1 - z0) + (x1 - x0)) m.set(x, y, z, "minecraft:white_carpet");
        }
    }

    /**
     * A rowing boat seven long and three broad, afloat at the waterline, her stern at x. Her sides stand a block high with
     * thwarts between, and draw in at both ends.
     */
    static void skiff(Mason m, int x, int z, String wood) {
        skiff(m, x, 0, z, wood);
    }

    /** The same with her waterline at y, as when she is laid up on the ground. */
    static void skiff(Mason m, int x, int y, int z, String wood) {
        String planks = wood + "_planks", stairs = wood + "_stairs", slab = wood + "_slab";
        for (int i = 1; i <= 5; i++) for (int d = -1; d <= 1; d++) if (d == 0 || i > 1 && i < 5) m.set(x + i, y - 1, z + d, planks);
        for (int i = 1; i <= 5; i++) for (int d : new int[]{-1, 1}) {
            if (i == 1 || i == 5) m.stairs(x + i, y, z + d, stairs, d < 0 ? "south" : "north", true);
            else m.set(x + i, y, z + d, planks);
        }
        m.set(x, y, z, planks);
        m.set(x + 6, y, z, planks);
        m.stairs(x + 6, y - 1, z, stairs, "west", true);
        m.stairs(x, y - 1, z, stairs, "east", true);
        m.slab(x + 6, y + 1, z, slab, false);
        for (int i : new int[]{2, 4}) m.slab(x + i, y, z, slab, false);
    }
}
