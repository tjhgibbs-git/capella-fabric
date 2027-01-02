package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;

/**
 * A timber jetty loses its boards and keeps its piles. Boards go in patches, first where they lie farthest from a bearer, so that
 * what is left is in bays over the bents. From the shore to the far end of the deck, and of every finger, one line is
 * never broken by more than a player can clear: nothing in the milder states, a hop in a ruin, a running jump at the last.
 */
final class Planks implements RuinProfile.Special {
    /** Level of the boards themselves. */
    private final int level;
    private final Ruination state;
    private final double seed;

    Planks(int quay, Ruination state, double seed) {
        level = quay - 1;
        this.state = state;
        this.seed = seed;
    }

    @Override
    public void before(RuinGrid g, RuinProfile r) {
        double loss = switch (state) {
            case INTACT -> 0;
            case WEATHERED -> 0.05;
            case BREACHED -> 0.22;
            case RUINED -> 0.50;
            case REMNANTS -> 0.76;
        };
        int gap = state == Ruination.RUINED ? 2 : state == Ruination.REMNANTS ? 3 : 0, y = level - g.v.minY, n = g.sx * g.sz;
        boolean[] deck = new boolean[n];
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) deck[z * g.sx + x] = RuinGrid.solid(g.before(x, y, z));
        int[] far = bearers(g, deck, y);
        double[] weak = new double[n];
        List<Double> all = new ArrayList<>();
        for (int i = 0; i < n; i++) if (deck[i]) {
            int x = i % g.sx, z = i / g.sx;
            boolean loaded = RuinGrid.solid(g.before(x, y + 1, z)) && RuinGrid.solid(g.before(x, y + 2, z)), beam = g.state(x, y, z).name.matches(".*_(log|wood)");
            weak[i] = 0.75 * Hash.noise2(seed, "planks", x, z, 6) + 0.15 * Hash.noise2(seed, "planks-fray", x, z, 2) + 0.11 * Math.min(4, far[i]) - (loaded ? 0.35 : 0) - (beam ? 0.10 : 0);
            all.add(weak[i]);
        }
        if (all.isEmpty()) return;
        all.sort(null);
        double line = all.get(Math.min(all.size() - 1, (int) ((1 - loss) * all.size())));
        boolean[] gone = new boolean[n];
        // A pile's own head is never taken: it stands bare.
        for (int i = 0; i < n; i++) gone[i] = deck[i] && far[i] > 0 && weak[i] >= line;
        way(g, deck, gone, y, gap);
        for (int i = 0; i < n; i++) if (gone[i]) g.is[y * n + i] = RuinGrid.AIR;
    }

    /** Boards from each cell of the deck to the nearest with a pile, a bearer or the shore under it. */
    private static int[] bearers(RuinGrid g, boolean[] deck, int y) {
        int[] far = new int[deck.length];
        Arrays.fill(far, 99);
        java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
        for (int i = 0; i < deck.length; i++) if (deck[i] && (g.state(i % g.sx, y, i / g.sx).name.endsWith("_stairs") || y == 0 || RuinGrid.solid(g.before(i % g.sx, y - 1, i / g.sx)))) {
            far[i] = 0;
            q.add(i);
        }
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int d = 0; d < 4; d++) {
                int x = i % g.sx + RuinGrid.SIDES[d][0], z = i / g.sx + RuinGrid.SIDES[d][2], o = z * g.sx + x;
                if (x < 0 || z < 0 || x >= g.sx || z >= g.sz || !deck[o] || far[o] <= far[i] + 1) continue;
                far[o] = far[i] + 1;
                q.add(o);
            }
        }
        return far;
    }

    /** Puts back what one line to every far end needs, leaving gaps of up to {@code gap} where it runs straight. */
    private void way(RuinGrid g, boolean[] deck, boolean[] gone, int y, int gap) {
        int n = deck.length, start = -1;
        double[] cost = new double[n];
        int[] back = new int[n];
        Arrays.fill(cost, Double.MAX_VALUE);
        Arrays.fill(back, -1);
        PriorityQueue<double[]> q = new PriorityQueue<>((a, b) -> Double.compare(a[0], b[0]));
        for (int i = 0; i < n; i++) if (deck[i] && free(g, i, y) && (start < 0 || i % g.sx < start % g.sx || i % g.sx == start % g.sx && Math.abs(i / g.sx + g.atZ) < Math.abs(start / g.sx + g.atZ))) start = i;
        if (start < 0) return;
        cost[start] = 0;
        q.add(new double[]{0, start});
        while (!q.isEmpty()) {
            double[] c = q.poll();
            int i = (int) c[1];
            if (c[0] > cost[i]) continue;
            for (int d = 0; d < 4; d++) {
                int x = i % g.sx + RuinGrid.SIDES[d][0], z = i / g.sx + RuinGrid.SIDES[d][2], o = z * g.sx + x;
                if (x < 0 || z < 0 || x >= g.sx || z >= g.sz || !deck[o] || !free(g, o, y)) continue;
                boolean turn = back[i] >= 0 && back[i] + 2 * (i - back[i]) != o;
                double to = c[0] + (gone[o] ? 3 : 1) + (turn ? 1.5 : 0);
                if (to >= cost[o]) continue;
                cost[o] = to;
                back[o] = i;
                q.add(new double[]{to, o});
            }
        }
        for (int end : ends(g, deck, cost)) {
            List<Integer> path = new ArrayList<>();
            for (int i = end; i >= 0; i = back[i]) path.add(i);
            for (int a = 0; a < path.size(); a++) {
                if (!gone[path.get(a)]) continue;
                int b = a;
                while (b + 1 < path.size() && gone[path.get(b + 1)]) b++;
                boolean straight = a > 0 && b + 1 < path.size();
                for (int k = a; straight && k <= b; k++) straight = path.get(k + 1) - path.get(k) == path.get(k) - path.get(k - 1);
                // Under a lamp or a beam nobody can jump.
                for (int k = a - 1; straight && k <= b + 1; k++) straight = !RuinGrid.blocks(g.before(path.get(k) % g.sx, y + 3, path.get(k) / g.sx));
                // Boards are left at both sides of the gap, made fast to what still holds them.
                for (int lo = a, hi = b; lo <= hi && (!straight || hi - lo + 1 > gap); ) {
                    gone[path.get(lo++)] = false;
                    if (lo <= hi && (!straight || hi - lo + 1 > gap)) gone[path.get(hi--)] = false;
                }
                a = b;
            }
            // What the way stands on is not swept off afterwards as a stray board.
            for (int i : path) if (!gone[i]) g.kept[y * n + i] = true;
        }
    }

    private static boolean free(RuinGrid g, int i, int y) {
        int x = i % g.sx, z = i / g.sx;
        return !RuinGrid.blocks(g.before(x, y + 1, z)) && !RuinGrid.blocks(g.before(x, y + 2, z));
    }

    /** The seaward end, and the outermost board of whatever else sticks out. */
    private static List<Integer> ends(RuinGrid g, boolean[] deck, double[] cost) {
        List<Integer> out = new ArrayList<>();
        int sea = -1;
        for (int i = 0; i < deck.length; i++) if (cost[i] < Double.MAX_VALUE && (sea < 0 || i % g.sx > sea % g.sx)) sea = i;
        if (sea >= 0) out.add(sea);
        for (int side = -1; side <= 1; side += 2) {
            int[] reach = new int[g.sx];
            for (int x = 0; x < g.sx; x++) {
                reach[x] = -1;
                for (int z = 0; z < g.sz; z++) if (cost[z * g.sx + x] < Double.MAX_VALUE && (reach[x] < 0 || side * z > side * reach[x])) reach[x] = z;
            }
            for (int x = 1; x < g.sx - 1; x++) {
                if (reach[x] < 0 || reach[x - 1] >= 0 && side * reach[x - 1] >= side * reach[x]) continue;
                int b = x;
                while (b + 1 < g.sx && reach[b + 1] == reach[x]) b++;
                if (b + 1 >= g.sx || reach[b + 1] < 0 || side * reach[b + 1] < side * reach[x]) out.add(reach[(x + b) / 2] * g.sx + (x + b) / 2);
            }
        }
        return out;
    }
}
