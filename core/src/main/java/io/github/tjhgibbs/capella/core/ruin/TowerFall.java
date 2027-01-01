package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

/**
 * Keeps and towers, slighted the way a castle was: a charge under one corner. The corner is chosen away from the stair, so the way
 * up leads to the side that still stands. Spires and roofs go whole or stay whole: a spire cut off level is no ruin.
 *
 * @param annex whether a low house leans on the tower: the tower's height is then taken from the tower alone, and the house comes down in proportion to its own
 */
record TowerFall(Ruination state, double seed, boolean annex) implements RuinProfile.Fall {
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}, CORNERS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    @Override
    public int[] line(Scars s) {
        RuinGrid g = s.g;
        int n = g.sx * g.sz, count = 0, x0 = g.sx, x1 = 0, z0 = g.sz, z1 = 0;
        boolean[] wall = new boolean[n];
        int[] tops = new int[n];
        int low = 0;
        if (annex) for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) low = Math.max(low, top(g, x, z));
        low = g.ground + (low - g.ground) * 2 / 5;
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) if ((wall[z * g.sx + x] = s.wall(x, z)) && (!annex || top(g, x, z) > low)) {
            tops[count++] = top(g, x, z);
            x0 = Math.min(x0, x);
            x1 = Math.max(x1, x);
            z0 = Math.min(z0, z);
            z1 = Math.max(z1, z);
        }
        int[] line = new int[n];
        Arrays.fill(line, g.sy);
        if (count == 0) return line;
        Arrays.sort(tops, 0, count);
        // Under a spire or a steep roof the walls end lower than what stands on them.
        boolean[] cap = cap(g, (x0 + x1) / 2, (z0 + z1) / 2, tops[count / 4] + 1);
        int over = 0;
        for (int i = 0; i < n; i++) if (cap[i] && wall[i]) over++;
        int body = tops[over > count / 4 ? count / 4 : count / 2] - g.ground + 1;
        double cx = (x0 + x1) / 2.0, cz = (z0 + z1) / 2.0, ex = Math.max(1, (x1 - x0) / 2.0), ez = Math.max(1, (z1 - z0) / 2.0);
        int[] struck = struck(g, cx, cz, ex, ez, body);
        Shear shear = Shear.of(state, seed, "tower", cx, cz, ex, ez, struck[0], struck[1], 0);
        // The slant runs in steps two or three blocks deep, as courses part at the joints.
        double fray = 1 + 0.05 * body;
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int i = z * g.sx + x;
            if (s.mass[i] < 0) continue;
            int qx = (x + Hash.hashInt(0, 1, seed, "shear-step", z / 3)) / 2 * 2, qz = (z + Hash.hashInt(0, 1, seed, "shear-step", x / 3)) / 2 * 2;
            double t = shear.toward(qx, qz), share = shear.share(t), noise = Scars.spread(Hash.noise2(seed, "shear-fray", x, z, 5));
            s.scar[i] = Math.max(0, t);
            if (annex && top(g, x, z) <= low && state != Ruination.WEATHERED) {
                int own = s.mass[i] - g.ground + 1;
                line[i] = g.ground + Math.max(1, (int) Math.round(Math.min(1, share) * own * 0.7 + fray * noise * 0.5));
                continue;
            }
            boolean inner = inner(g, wall, x, z, x0, x1, z0, z1);
            if (state == Ruination.WEATHERED) {
                if (inner || cap[i]) continue;
                double bite = Math.max((1 - share) * body, 3.2 * Scars.spread(Hash.noise2(seed, "crest", x, z, 4.5)) - 0.6);
                if (bite >= 1) line[i] = s.mass[i] + 1 - (int) Math.min(6, bite);
                continue;
            }
            if (inner) line[i] = g.ground + (int) Math.round(Math.min(body - 1, share * body) - (state == Ruination.BREACHED ? 1 : 3) + 0.5 * fray * noise);
            else if (share < 1 || cap[i]) line[i] = g.ground + (int) Math.round(Math.min(1, share) * (cap[i] || state != Ruination.BREACHED ? body : Math.max(body, s.mass[i] - g.ground + 1)) + fray * noise * Math.min(1, (1 - share) * 8));
        }
        return line;
    }

    private static int top(RuinGrid g, int x, int z) {
        for (int y = g.sy - 1; y > 0; y--) if (g.stands(x, y, z)) return y;
        return 0;
    }

    /** The spire or steep roof: whatever rises above the walls in one piece with the middle. Corner turrets stand apart from it. */
    private static boolean[] cap(RuinGrid g, int x, int z, int walls) {
        boolean[] out = new boolean[g.sx * g.sz];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) q.add(new int[]{x + dx, z + dz});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (!g.in(c[0], 0, c[1]) || out[c[1] * g.sx + c[0]] || top(g, c[0], c[1]) <= walls) continue;
            out[c[1] * g.sx + c[0]] = true;
            for (int[] d : SIDES) q.add(new int[]{c[0] + d[0], c[1] + d[1]});
        }
        return out;
    }

    /** Which side is struck: a corner of a square tower, and any of them more likely the further it is from the upper stair. */
    private int[] struck(RuinGrid g, double cx, double cz, double ex, double ez, int body) {
        double sx = 0, sz = 0;
        int n = 0;
        List<int[]> way = Route.highest(g);
        for (int[] c : way) if (c[1] > g.ground + body * 0.3) {
            sx += (c[0] - cx) / ex;
            sz += (c[2] - cz) / ez;
            n++;
        }
        int[] best = CORNERS[0];
        double most = -9;
        for (int k = 0; k < 8; k++) {
            int[] d = k < 4 ? CORNERS[k] : SIDES[k - 4];
            double score = 0.7 * Hash.hash(seed, "struck", k) + (k < 4 ? 0.45 : 0) - (n == 0 ? 0 : 1.6 * (sx * d[0] + sz * d[1]) / n / (k < 4 ? 2 : 1));
            if (score > most) {
                most = score;
                best = d;
            }
        }
        return best;
    }

    /** Floors, roofs and stairs: what has a wall round it on three sides or more. */
    private static boolean inner(RuinGrid g, boolean[] wall, int x, int z, int x0, int x1, int z0, int z1) {
        if (wall[z * g.sx + x]) return false;
        int n = 0;
        for (int[] d : SIDES) for (int a = x, b = z; a >= x0 && a <= x1 && b >= z0 && b <= z1; a += d[0], b += d[1]) if (wall[b * g.sx + a]) {
            n++;
            break;
        }
        return n >= 3;
    }
}
