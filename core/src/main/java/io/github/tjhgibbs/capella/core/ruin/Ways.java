package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;

/** Finds the ways up in a finished building, so that the milder states can leave them whole. */
final class Ways {
    private Ways() {
    }

    /**
     * Keeps every flight and ladder, the floor at both ends of it, and the block it stands on.
     *
     * @param open whether stairs under the open sky count; where roofs are laid in stairs they must not
     */
    static void keep(RuinGrid g, boolean open) {
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            boolean covered = false;
            for (int y = g.sy - 1; y >= 1; y--) {
                byte k = g.before(x, y, z);
                if (k == RuinGrid.AIR) continue;
                BlockState s = g.state(x, y, z);
                if (s.name.endsWith("ladder")) {
                    keep(g, x, y, z, 1);
                    keep(g, x, y - 1, z, 1);
                } else if ((covered || open) && climbs(g, s, x, y, z)) {
                    int[] f = g.facing(s);
                    keep(g, x, y, z, 0);
                    keep(g, x, y - 1, z, 0);
                    keep(g, x + f[0], y, z + f[1], 0);
                    keep(g, x - f[0], y - 1, z - f[1], 0);
                    // Two steps to turn round in at the head and the foot.
                    if (g.floor(x + f[0], y + 1, z + f[1])) keep(g, x + f[0], y, z + f[1], 1);
                    if (g.floor(x - f[0], y, z - f[1])) keep(g, x - f[0], y - 1, z - f[1], 1);
                }
                covered |= RuinGrid.solid(k);
            }
        }
    }

    /** Whether this is a step someone can come up: room over it, a floor or a step before it and another after. */
    private static boolean climbs(RuinGrid g, BlockState s, int x, int y, int z) {
        if (!s.name.endsWith("_stairs") || !"bottom".equals(s.prop("half")) || RuinGrid.blocks(g.before(x, y + 1, z)) || RuinGrid.blocks(g.before(x, y + 2, z))) return false;
        int[] f = g.facing(s);
        boolean up = g.floor(x + f[0], y + 1, z + f[1]), down = RuinGrid.solid(g.before(x - f[0], y - 1, z - f[1])) && !RuinGrid.blocks(g.before(x - f[0], y, z - f[1]));
        return up && down;
    }

    /** Keeps the solid blocks of one layer round a cell. */
    private static void keep(RuinGrid g, int x, int y, int z, int r) {
        for (int dz = -r; dz <= r; dz++) for (int dx = -r; dx <= r; dx++) {
            int nx = x + dx, nz = z + dz;
            byte k = g.before(nx, y, nz);
            if (RuinGrid.solid(k) || k == RuinGrid.FITTING && g.state(nx, y, nz).name.endsWith("ladder")) g.kept[g.at(nx, y, nz)] = true;
        }
    }
}
