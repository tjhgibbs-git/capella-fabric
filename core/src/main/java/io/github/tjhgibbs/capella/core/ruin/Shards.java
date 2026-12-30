package io.github.tjhgibbs.capella.core.ruin;

import java.util.Arrays;

/** What a wrecker would knock down on the way out: rags of roof stuck to a wall, and bare broken shafts like needles. */
final class Shards {
    /** A shaft is this many blocks or fewer in one course. */
    private static final int THIN = 4;

    private Shards() {
    }

    /** Clears broken spans (roof, vault, floor) too small to be a place, or to look like part of one. */
    static void scraps(RuinGrid g, RuinProfile r) {
        if (r.scrap <= 0) return;
        int layer = g.sx * g.sz, from = g.ground * layer;
        boolean[] seen = new boolean[g.is.length];
        int[] q = new int[1024];
        for (int s = from; s < g.is.length; s++) {
            if (seen[s] || !spans(g, s)) continue;
            int n = 0;
            boolean broken = false;
            q[n++] = s;
            seen[s] = true;
            for (int h = 0; h < n; h++) {
                int i = q[h], x = i % g.sx, z = i % layer / g.sx, y = i / layer;
                for (int[] d : RuinGrid.SIDES) {
                    if (!g.in(x + d[0], y + d[1], z + d[2])) continue;
                    int o = g.at(x + d[0], y + d[1], z + d[2]);
                    broken |= RuinGrid.solid(g.was[o]) && !RuinGrid.solid(g.is[o]);
                    if (seen[o] || o < from || !spans(g, o)) continue;
                    seen[o] = true;
                    if (n == q.length) q = Arrays.copyOf(q, n * 2);
                    q[n++] = o;
                }
            }
            if (broken && n < r.scrap) for (int k = 0; k < n; k++) g.is[q[k]] = RuinGrid.AIR;
        }
    }

    private static boolean spans(RuinGrid g, int i) {
        return RuinGrid.solid(g.is[i]) && g.hang[i] >= 2 && g.hang[i] != RuinGrid.FAR;
    }

    /** Breaks bare shafts off short where they have lost what they carried. A pier with its capital still on stands. */
    static boolean shafts(RuinGrid g, RuinProfile r) {
        if (r.shaft <= 0) return false;
        int layer = g.sx * g.sz;
        boolean[] thin = new boolean[g.is.length];
        int[] q = new int[layer];
        boolean[] seen = new boolean[layer];
        for (int y = g.ground; y < g.sy; y++) {
            Arrays.fill(seen, false);
            for (int s = 0; s < layer; s++) {
                if (seen[s] || !RuinGrid.solid(g.is[y * layer + s])) continue;
                int n = 0;
                q[n++] = s;
                seen[s] = true;
                for (int h = 0; h < n; h++) {
                    int x = q[h] % g.sx, z = q[h] / g.sx;
                    for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                        int nx = x + dx, nz = z + dz, o = nz * g.sx + nx;
                        if (nx < 0 || nz < 0 || nx >= g.sx || nz >= g.sz || seen[o] || !RuinGrid.solid(g.is[y * layer + o])) continue;
                        seen[o] = true;
                        q[n++] = o;
                    }
                }
                if (n <= THIN) for (int k = 0; k < n; k++) thin[y * layer + q[k]] = true;
            }
        }
        boolean any = ledges(g);
        for (int s = 0; s < layer; s++) for (int y = g.sy - 2; y >= g.ground; y--) {
            int i = y * layer + s;
            if (!thin[i] || RuinGrid.solid(g.is[i + layer]) || !RuinGrid.solid(g.was[i + layer])) continue;
            int low = y;
            while (low > g.ground && thin[low * layer + s - layer]) low--;
            for (int k = low + r.shaft - 1; k <= y; k++) {
                g.is[k * layer + s] = RuinGrid.AIR;
                any = true;
            }
            y = low;
        }
        return any;
    }

    /** A cornice goes with the wall that stood on it: left on, it makes a mushroom of every broken top. */
    private static boolean ledges(RuinGrid g) {
        boolean any = false;
        int layer = g.sx * g.sz;
        for (int round = 0; round < 2; round++) for (int y = g.sy - 2; y > g.ground; y--) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = g.at(x, y, z);
            if (!RuinGrid.solid(g.is[i]) || RuinGrid.solid(g.is[i - layer]) || RuinGrid.solid(g.is[i + layer]) || g.hang[i] > 3) continue;
            for (int d = 0; d < 4; d++) {
                int nx = x + RuinGrid.SIDES[d][0], nz = z + RuinGrid.SIDES[d][2];
                if (!g.stands(nx, y, nz) || g.hang[g.at(nx, y, nz)] >= g.hang[i] || g.stands(nx, y + 1, nz) || !RuinGrid.solid(g.before(nx, y + 1, nz))) continue;
                g.is[i] = RuinGrid.AIR;
                any = true;
                break;
            }
        }
        return any;
    }
}
