package io.github.tjhgibbs.capella.core.ruin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The way up. Once the walls are down this finds how a player still climbs, by stair, ladder or a jump of one block, from the open
 * ground to the highest place left, and marks what that way stands on, so that floors open beside the stair and not under it.
 */
final class Route {
    private static final int DROP = 3;

    private Route() {
    }

    /** Marks the blocks of the way to the highest place that can still be reached, and of the floor just beside it. */
    static void keep(RuinGrid g) {
        for (int[] c : highest(g)) for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}})
            for (int y = c[1] - 1; y <= c[1]; y++) if (g.in(c[0] + d[0], y, c[2] + d[1]) && (y < c[1] || d[0] == 0 && d[1] == 0)) g.kept[g.at(c[0] + d[0], y, c[2] + d[1])] = true;
    }

    /** The feet places {x, y, z} of the shortest way from outside to the highest place there is, top first. */
    static List<int[]> highest(RuinGrid g) {
        int[] from = new int[g.is.length];
        Arrays.fill(from, -2);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) if ((x == 0 || z == 0 || x == g.sx - 1 || z == g.sz - 1) && stand(g, x, g.ground, z)) {
            from[g.at(x, g.ground, z)] = -1;
            q.add(g.at(x, g.ground, z));
        }
        int best = -1, layer = g.sx * g.sz;
        while (!q.isEmpty()) {
            int i = q.poll(), y = i / layer, z = i % layer / g.sx, x = i % g.sx;
            if (best < 0 || y > best / layer) best = i;
            for (int s = 0; s < 4; s++) {
                int nx = x + RuinGrid.SIDES[s][0], nz = z + RuinGrid.SIDES[s][2];
                for (int ny = y + 1; ny >= y - DROP; ny--) {
                    if (ny < g.ground || !stand(g, nx, ny, nz)) continue;
                    if (ny > y ? RuinGrid.blocks(g.now(x, y + 2, z)) : !open(g, nx, ny, y + 1, nz)) continue;
                    reach(g, from, q, i, nx, ny, nz);
                    break;
                }
            }
            for (int ny : new int[]{y + 1, y - 1}) if ((ladder(g, x, y, z) || ladder(g, x, ny, z)) && ny >= g.ground && open(g, x, ny, ny + 1, z)) reach(g, from, q, i, x, ny, z);
        }
        List<int[]> out = new ArrayList<>();
        for (int i = best; i >= 0; i = from[i]) out.add(new int[]{i % g.sx, i / layer, i % layer / g.sx});
        return out;
    }

    private static void reach(RuinGrid g, int[] from, ArrayDeque<Integer> q, int i, int x, int y, int z) {
        if (!g.in(x, y, z) || from[g.at(x, y, z)] != -2) return;
        from[g.at(x, y, z)] = i;
        q.add(g.at(x, y, z));
    }

    private static boolean ladder(RuinGrid g, int x, int y, int z) {
        return g.now(x, y, z) == RuinGrid.FITTING && g.state(x, y, z).name.endsWith("ladder");
    }

    private static boolean open(RuinGrid g, int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) if (RuinGrid.blocks(g.now(x, y, z))) return false;
        return true;
    }

    /** Level ground lies all round the building, and nobody stands on a rail. */
    private static boolean stand(RuinGrid g, int x, int y, int z) {
        if (x < 0 || z < 0 || x >= g.sx || z >= g.sz || !open(g, x, y, y + 1, z)) return false;
        if (y == g.ground) return true;
        if (!g.stands(x, y - 1, z)) return false;
        String under = g.state(x, y - 1, z).name;
        return !under.endsWith("_wall") && !under.endsWith("_fence") && !under.endsWith("_fence_gate");
    }
}
