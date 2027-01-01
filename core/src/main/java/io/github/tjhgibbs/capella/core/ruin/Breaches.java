package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Ways in through the outer wall, wide enough to run through: a fallen arch of masonry from the floor up, by choice beside a
 * scar and never next to a door that already does the job.
 */
final class Breaches {
    private static final int THICKEST = 7, APART = 9;

    private Breaches() {
    }

    static void open(RuinGrid g, RuinProfile r, Scars scars, double seed) {
        if (r.breaches == 0) return;
        int y = g.foot + 1;
        boolean[] outside = outside(g, y);
        List<double[]> found = new ArrayList<>();
        List<int[]> ways = new ArrayList<>();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) for (int d = 0; d < 4; d++) {
            int dx = RuinGrid.SIDES[d][0], dz = RuinGrid.SIDES[d][2];
            if (!outside[z * g.sx + x] || !g.stands(x + dx, y, z + dz)) continue;
            int n = 1;
            while (n <= THICKEST && RuinGrid.blocks(g.now(x + dx * (n + 1), y, z + dz * (n + 1)))) n++;
            int ix = x + dx * (n + 1), iz = z + dz * (n + 1);
            if (n > THICKEST || !g.in(ix, y, iz) || outside[iz * g.sx + ix] || !g.floor(ix, g.foot, iz)) continue;
            int i = (z + dz) * g.sx + x + dx;
            found.add(new double[]{Hash.hash(seed, "ruin-breach", x, z, d) + 0.6 * scars.scar[i] - (stair(g, x, z, dx, dz, n) ? 9 : 0), x, z, d, n});
        }
        found.sort((a, b) -> Double.compare(b[0], a[0]));
        for (double[] f : found) {
            if (ways.size() >= r.breaches) break;
            int x = (int) f[1], z = (int) f[2], d = (int) f[3];
            boolean clear = true;
            for (int[] w : ways) clear &= Math.hypot(w[0] - x, w[1] - z) >= APART * 1.5;
            if (!clear) continue;
            ways.add(new int[]{x, z});
            carve(g, x, z, RuinGrid.SIDES[d][0], RuinGrid.SIDES[d][2], (int) f[4], seed);
        }
    }

    /** Whether a hole here would take the foot of the way up with it. Such a place is the last to be chosen. */
    private static boolean stair(RuinGrid g, int x, int z, int dx, int dz, int deep) {
        for (int n = 1; n <= deep + 1; n++) for (int s = -3; s <= 3; s++) for (int y = g.foot; y < g.foot + 5; y++) {
            int cx = x + dx * n + dz * s, cz = z + dz * n + dx * s;
            if (g.in(cx, y, cz) && g.kept[g.at(cx, y, cz)] && g.stands(cx, y, cz)) return true;
        }
        return false;
    }

    private static void carve(RuinGrid g, int x, int z, int dx, int dz, int deep, double seed) {
        double half = 1.6 + 1.4 * Hash.hash(seed, "ruin-breach-wide", x, z), high = 3.6 + 2.6 * Hash.hash(seed, "ruin-breach-high", x, z);
        for (int n = 1; n <= deep; n++) for (int s = -4; s <= 4; s++) {
            int cx = x + dx * n + dz * s, cz = z + dz * n + dx * s;
            if (!g.in(cx, 0, cz)) continue;
            double e = Math.abs(s + 0.5 * Scars.spread(Hash.noise2(seed, "ruin-breach-edge", cx, cz, 2.5))) / half;
            if (e > 1.25) continue;
            int top = (int) Math.round(high * Math.sqrt(Math.max(0, 1.25 * 1.25 - e * e)) / 1.25), sill = e > 0.95 ? 1 : 0;
            for (int y = g.foot + sill; y < g.foot + top; y++) g.clear(cx, y, cz);
        }
    }

    /** Open air at this level that joins up with the edge of the plan. */
    static boolean[] outside(RuinGrid g, int y) {
        boolean[] out = new boolean[g.sx * g.sz];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++)
            if ((x == 0 || z == 0 || x == g.sx - 1 || z == g.sz - 1) && !RuinGrid.blocks(g.before(x, y, z))) {
                out[z * g.sx + x] = true;
                q.add(z * g.sx + x);
            }
        while (!q.isEmpty()) {
            int i = q.poll(), x = i % g.sx, z = i / g.sx;
            for (int d = 0; d < 4; d++) {
                int nx = x + RuinGrid.SIDES[d][0], nz = z + RuinGrid.SIDES[d][2];
                if (!g.in(nx, y, nz) || out[nz * g.sx + nx] || RuinGrid.blocks(g.before(nx, y, nz)) || g.before(nx, y, nz) == RuinGrid.FITTING) continue;
                // Under a roof is not outside: an open doorway does not let the outdoors in.
                if (covered(g, nx, y, nz)) continue;
                out[nz * g.sx + nx] = true;
                q.add(nz * g.sx + nx);
            }
        }
        return out;
    }

    private static boolean covered(RuinGrid g, int x, int y, int z) {
        for (int h = y + 1; h < g.sy; h++) if (RuinGrid.solid(g.before(x, h, z))) return true;
        return false;
    }
}
