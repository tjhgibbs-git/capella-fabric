package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * What is left lying: low heaps of the building's own stone against the walls it fell from. A heap never rises more than half a
 * block from one cell to the next, so it can always be walked over and never shuts a way.
 */
final class Rubble {
    private Rubble() {
    }

    static void lay(RuinGrid g, RuinProfile r, Scars scars, double seed) {
        if (r.rubble <= 0) return;
        int n = g.sx * g.sz;
        int[] floor = new int[n];
        double[] want = new double[n];
        List<Double> all = new ArrayList<>();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            floor[i] = landing(g, x, z);
            if (floor[i] < 0) continue;
            int fell = 0, walls = 0;
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                if (!g.in(x + dx, 0, z + dz)) continue;
                for (int y = floor[i]; y < g.sy; y += 2) if (RuinGrid.solid(g.before(x + dx, y, z + dz)) && !g.stands(x + dx, y, z + dz)) fell++;
                if (g.stands(x + dx, floor[i] + 1, z + dz)) walls++;
            }
            if (fell == 0) continue;
            want[i] = 0.55 * Hash.noise2(seed, "ruin-rubble", x, z, 5) + 0.25 * Math.min(1, fell / 60.0) + 0.3 * Math.min(1, walls / 8.0);
            all.add(want[i]);
        }
        if (all.isEmpty()) return;
        all.sort(null);
        double line = all.get(Math.min(all.size() - 1, (int) ((1 - r.rubble) * all.size()))), best = all.get(all.size() - 1);
        int[] h = new int[n];
        for (int i = 0; i < n; i++) if (want[i] > line) h[i] = 1 + (int) Math.floor((r.rubbleHeight - 0.01) * (want[i] - line) / Math.max(1e-6, best - line));
        for (int round = 0; round < r.rubbleHeight; round++) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            if (h[i] == 0) continue;
            for (int d = 0; d < 4; d++) {
                int nx = x + RuinGrid.SIDES[d][0], nz = z + RuinGrid.SIDES[d][2];
                if (!g.in(nx, 0, nz) || g.stands(nx, floor[i], nz)) continue;
                int o = nz * g.sx + nx;
                h[i] = Math.min(h[i], (floor[o] == floor[i] ? h[o] : 0) + 1);
            }
        }
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            for (int k = 0; k < h[i]; k += 2) {
                int y = floor[i] + k / 2;
                String stone = stone(g, x, y, z, seed);
                g.put(x, y, z, k + 1 == h[i] ? new BlockState(Wear.slab(stone), Map.of("type", "bottom", "waterlogged", "false")) : new BlockState(stone));
            }
        }
    }

    /** The feet level of the first floor under the sky, or -1 where none is left or there is no room. */
    private static int landing(RuinGrid g, int x, int z) {
        for (int y = g.sy - 1; y >= Math.max(1, g.ground); y--) {
            if (g.now(x, y, z) != RuinGrid.AIR) return -1;
            if (g.stands(x, y - 1, z)) return bed(g, g.state(x, y - 1, z), y) ? y : -1;
        }
        return -1;
    }

    /** Whether rubble would lie on this: a whole block, not a basin, nor a beam up in the air. */
    private static boolean bed(RuinGrid g, BlockState s, int y) {
        if (s.name.endsWith("cauldron") || y > g.foot + 1 && s.name.endsWith("_log")) return false;
        return !s.name.endsWith("_slab") && !s.name.endsWith("_stairs") && !s.name.endsWith("_wall") && !s.name.endsWith("_fence");
    }

    /** A block of what fell from hereabouts. */
    private static String stone(RuinGrid g, int x, int y, int z, double seed) {
        for (int n = 0; n < 24; n++) {
            int fx = x + Hash.hashInt(-3, 3, seed, "ruin-from-x", x, y, z, n), fz = z + Hash.hashInt(-3, 3, seed, "ruin-from-z", x, y, z, n);
            for (int fy = y; fy < g.sy; fy++) {
                if (!g.in(fx, fy, fz) || g.before(fx, fy, fz) != RuinGrid.STONE) continue;
                if (g.now(fx, fy, fz) != RuinGrid.STONE) continue;
                String name = g.state(fx, fy, fz).name;
                if (Wear.slab(name) != null) return name;
            }
        }
        return "minecraft:cobblestone";
    }
}
