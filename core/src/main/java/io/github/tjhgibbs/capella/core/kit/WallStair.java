package io.github.tjhgibbs.capella.core.kit;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A stair that climbs round the inside walls of a square or oblong shaft: straight flights along
 * the walls, a flat quarter landing in every corner. It keeps its place between storeys, so a
 * flight always starts a few steps on from where the last one arrived, and the hole it needs in
 * each floor is only as long as its headroom.
 */
public final class WallStair {
    /** Whatever is being built in. */
    public interface Blocks {
        void put(int x, int y, int z, String name, String... props);

        void putIfAir(int x, int y, int z, String name, String... props);

        void stairs(int x, int y, int z, String name, String facing, boolean top);

        void clear(int x, int y, int z);

        boolean air(int x, int y, int z);

        boolean solid(int x, int y, int z);
    }

    private static final String[] FACING = {"east", "south", "west", "north"};
    /** Clear blocks over every tread. */
    private static final int HEADROOM = 3;

    private record Station(List<int[]> cells, int side, boolean corner) {
    }

    private final Blocks b;
    private final int x0, z0, nx, nz, width;
    private final List<Station> ring = new ArrayList<>();
    /** The station the next flight starts from. */
    private int next;

    public WallStair(Blocks b, int x0, int z0, int x1, int z1, int width, int startSide) {
        this.b = b;
        this.x0 = x0;
        this.z0 = z0;
        this.nx = x1 - x0;
        this.nz = z1 - z0;
        this.width = width;
        int w = width;
        int[] starts = new int[4];
        for (int side = 0; side < 4; side++) {
            starts[side] = ring.size();
            int length = (side % 2 == 0 ? nx : nz) - 2 * w;
            for (int k = 0; k < length; k++) {
                List<int[]> cells = new ArrayList<>();
                for (int a = 0; a < w; a++) cells.add(switch (side) {
                    case 0 -> new int[]{x0 + w + k, z0 + a};
                    case 1 -> new int[]{x1 - 1 - a, z0 + w + k};
                    case 2 -> new int[]{x1 - 1 - w - k, z1 - 1 - a};
                    default -> new int[]{x0 + a, z1 - 1 - w - k};
                });
                ring.add(new Station(cells, side, false));
            }
            List<int[]> corner = new ArrayList<>();
            for (int a = 0; a < w; a++) for (int c = 0; c < w; c++) corner.add(switch (side) {
                case 0 -> new int[]{x1 - 1 - a, z0 + c};
                case 1 -> new int[]{x1 - 1 - a, z1 - 1 - c};
                case 2 -> new int[]{x0 + a, z1 - 1 - c};
                default -> new int[]{x0 + a, z0 + c};
            });
            ring.add(new Station(corner, side, true));
        }
        next = starts[startSide];
    }

    /** A stair fits when it can climb a storey without running into its own underside. */
    public static boolean fits(int nx, int nz, int width) {
        return nx - 2 * width >= 2 && nz - 2 * width >= 2;
    }

    /**
     * Climbs from standing level {@code from} to {@code to}, cutting its own way through whatever
     * floor is there. Returns the columns left open in the upper floor.
     */
    public Set<Long> climb(int from, int to, String stairs, String landing) {
        Set<Long> open = new HashSet<>();
        int at = from;
        // The run-off beyond an arrival is floor, never the first tread of the next flight.
        while (at < to) {
            Station s = ring.get(next);
            next = (next + 1) % ring.size();
            if (s.corner) {
                if (at > from) for (int[] c : s.cells) {
                    b.put(c[0], at - 1, c[1], landing);
                    headroom(c, at, to, open);
                }
                continue;
            }
            for (int[] c : s.cells) {
                headroom(c, at + 1, to, open);
                b.stairs(c[0], at, c[1], stairs, FACING[s.side], false);
                // A tight stair passes under itself with no height to spare.
                if (ring.size() >= 12 && at > from && b.air(c[0], at - 1, c[1])) b.stairs(c[0], at - 1, c[1], stairs, FACING[(s.side + 2) % 4], true);
            }
            at++;
        }
        return open;
    }

    /** Leaves {@code stations} of level floor before the next flight. */
    public void rest(int stations) {
        next = (next + stations) % ring.size();
    }

    /**
     * As {@link #rest}, but as long as it takes for a flight of {@code rise} steps to come out in the middle of a wall,
     * counting only walls of the given {@code sides} (0 to 3, as they are numbered round the shaft).
     */
    public void restToArriveMidway(int rise, Set<Integer> sides) {
        int n = ring.size(), best = Integer.MAX_VALUE, rest = 2;
        for (int k = 2; k <= Math.max(2, n - 8); k++) {
            int at = next + k, treads = 0, last = at;
            while (treads < rise) {
                if (!ring.get(at % n).corner) {
                    treads++;
                    last = at % n;
                }
                at++;
            }
            Station s = ring.get(last);
            if (!sides.contains(s.side)) continue;
            int from = last, length = 0;
            while (from > 0 && ring.get(from - 1).side == s.side && !ring.get(from - 1).corner) from--;
            while (!ring.get(from + length).corner) length++;
            // The hole is three treads long and the landing lies beyond the last.
            int off = Math.abs(2 * (last - from) - Math.min(2 * length - 4, length + 2));
            if (off < best) {
                best = off;
                rest = k;
            }
        }
        rest(rest);
    }

    private void headroom(int[] c, int from, int to, Set<Long> open) {
        for (int y = from; y < from + HEADROOM; y++) {
            b.clear(c[0], y, c[1]);
            if (y == to - 1) open.add(column(c[0], c[1]));
        }
    }

    /** Posts on the floor beside the hole, leaving the arrival itself clear. */
    public void guard(Set<Long> open, int floor, String post) {
        for (long c : open) {
            int x = (int) (c >> 32), z = (int) c;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int px = x + d[0], pz = z + d[1];
                if (open.contains(column(px, pz)) || onRing(px, pz) || px < x0 || pz < z0 || px >= x0 + nx || pz >= z0 + nz) continue;
                if (b.solid(px, floor - 1, pz)) b.putIfAir(px, floor, pz, post);
            }
        }
    }

    private boolean onRing(int x, int z) {
        return x < x0 + width || z < z0 + width || x >= x0 + nx - width || z >= z0 + nz - width;
    }

    public static long column(int x, int z) {
        return ((long) x << 32) | (z & 0xffffffffL);
    }
}
