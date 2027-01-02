package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.List;

/**
 * A stone stair two blocks broad winding up the inside of a round wall, half a block to a tread, with a level landing at
 * every floor. Treads are sectors of a circle no narrower than one block at the inner edge, so neighbouring cells never
 * differ by more than one tread, in either lane: it is walked up without a jump.
 */
final class RoundStair {
    /** One surface over a cell: {@code half} is its height in half blocks; on a landing it is the floor itself. */
    record Tread(int half, int storey, boolean landing) {
        int clearFrom() {
            return Math.floorDiv(half + 1, 2);
        }
    }

    private static final int LANDING = 3;
    private final double cx, cz, start, tread;
    private final int way;
    private final List<Integer> floors;
    /** The tread at which each floor's landing begins. */
    private final int[] landings;

    /**
     * @param inner radius of the inner edge; cells of the stair have their centres outside it
     * @param start angle of the ground landing
     * @param way   1 or -1, the way round it climbs
     */
    RoundStair(double cx, double cz, double inner, double start, int way, List<Integer> floors) {
        this.cx = cx;
        this.cz = cz;
        this.start = start;
        this.way = way;
        this.floors = floors;
        tread = 2 * Math.asin(0.5 / inner) * 1.0001;
        landings = new int[floors.size()];
        for (int i = 1; i < landings.length; i++) landings[i] = landings[i - 1] + LANDING + 2 * (floors.get(i) - floors.get(i - 1)) - 1;
    }

    /** All surfaces over a cell of the stair's ring, lowest first. */
    List<Tread> over(int x, int z) {
        List<Tread> out = new ArrayList<>();
        double a = (Math.atan2(z - cz, x - cx) - start) * way;
        a -= Math.floor(a / (2 * Math.PI)) * 2 * Math.PI;
        for (; ; a += 2 * Math.PI) {
            int t = (int) Math.floor(a / tread);
            if (t >= landings[landings.length - 1] + LANDING) return out;
            int i = 0;
            while (i + 1 < landings.length && t >= landings[i + 1]) i++;
            int up = t - landings[i] - LANDING + 1;
            out.add(new Tread(2 * floors.get(i) + Math.max(0, up), i, up <= 0));
        }
    }
}
