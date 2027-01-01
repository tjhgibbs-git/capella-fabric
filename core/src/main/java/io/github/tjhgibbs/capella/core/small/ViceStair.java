package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.List;

/**
 * A newel stair in the corner of a tower: eight treads of half a block to a turn, one to each eighth of the circle, so it
 * is walked without a jump. It lets out at each floor through whichever side of the corner needs the fewest level treads
 * to come out right; there are never so many that a turn leaves too little headroom.
 * Local frame: a and b run from the newel into the tower, away from the two outer walls.
 */
final class ViceStair {
    private static final int[] DOORS = {7, 0, 1, 2, 3};
    final int cx, cz, half;
    private final int sx, sz;
    private final List<Integer> floors;
    /** The eighth each floor's door is in, counted on from the first, turn upon turn. */
    private final int[] stop;

    /** @param half 1 for treads one block broad, 2 for two */
    ViceStair(int cx, int cz, int sx, int sz, int half, List<Integer> floors) {
        this.cx = cx;
        this.cz = cz;
        this.sx = sx;
        this.sz = sz;
        this.half = half;
        this.floors = floors;
        stop = plan();
    }

    /** Fewest level treads in all, and never more than a third as many as rise in any one flight if it can be helped. */
    private int[] plan() {
        int n = floors.size(), k = DOORS.length;
        int[][] cost = new int[n][k], from = new int[n][k];
        for (int i = 1; i < n; i++) for (int to = 0; to < k; to++) {
            cost[i][to] = Integer.MAX_VALUE;
            int rise = 2 * (floors.get(i) - floors.get(i - 1));
            for (int f = 0; f < k; f++) {
                int level = Math.floorMod(DOORS[to] - DOORS[f] - rise, 8), c = cost[i - 1][f] + level + (level * 3 > rise ? 1000 : 0);
                if (c < cost[i][to]) {
                    cost[i][to] = c;
                    from[i][to] = f;
                }
            }
        }
        int at = 0;
        for (int j = 1; j < k; j++) if (cost[n - 1][j] < cost[n - 1][at]) at = j;
        int[] door = new int[n], out = new int[n];
        for (int i = n - 1; i >= 0; at = from[i][at], i--) door[i] = DOORS[at];
        out[0] = door[0];
        for (int i = 1; i < n; i++) {
            int rise = 2 * (floors.get(i) - floors.get(i - 1));
            out[i] = out[i - 1] + rise + Math.floorMod(door[i] - door[i - 1] - rise, 8);
        }
        return out;
    }

    int[] world(int a, int b) {
        return new int[]{cx + sx * a, cz + sz * b};
    }

    /** Whether a cell belongs to the stair or the wall round it. */
    boolean covers(int x, int z) {
        int a = (x - cx) * sx, b = (z - cz) * sz;
        return a <= half + 1 && b <= half + 1 && a + b <= 2 * half + 1;
    }

    /** {a, b} of the doorway in the wall at a floor. */
    int[] door(int floor) {
        return switch (Math.floorMod(stop[floor], 8)) {
            case 7 -> new int[]{half + 1, -1};
            case 0 -> new int[]{half + 1, 0};
            case 1 -> new int[]{half + 1, 1};
            case 2 -> new int[]{0, half + 1};
            default -> new int[]{-1, half + 1};
        };
    }

    /** Heights in half blocks of the treads over a cell of the shaft, lowest first. */
    List<Integer> over(int a, int b) {
        int eighth = Math.floorMod((int) Math.round(Math.atan2(b, a) * 4 / Math.PI), 8);
        List<Integer> out = new ArrayList<>();
        int last = stop[stop.length - 1];
        for (int t = stop[0] + Math.floorMod(eighth - stop[0], 8), i = 0; t <= last + 1; t += 8) {
            while (i + 1 < stop.length && t >= stop[i + 1]) i++;
            if (t >= last) {
                out.add(2 * floors.get(floors.size() - 1));
                continue;
            }
            int rise = 2 * (floors.get(i + 1) - floors.get(i)), level = stop[i + 1] - stop[i] - rise;
            out.add(2 * floors.get(i) + Math.max(0, t - stop[i] - level));
        }
        return out;
    }
}
