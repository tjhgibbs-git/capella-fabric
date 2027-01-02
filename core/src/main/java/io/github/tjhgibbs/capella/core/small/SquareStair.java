package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A stair winding clockwise up the inside of a square shaft, flat at the corners, with a landing at every floor. */
final class SquareStair {
    interface Floor {
        void furnish(int index, int stand);
    }

    private record Step(int x, int z, int stand, String facing) {
    }

    private final Mason m;
    private final Style s;
    private final int cx, cz, in;
    private final int[] floors;
    private final List<Step> stair = new ArrayList<>();
    private final Set<Long> open = new HashSet<>();
    /** The level cell at the head of each flight, where the next one starts. */
    private final List<int[]> landings = new ArrayList<>();
    private String tread, corner;

    /**
     * @param in     half the clear shaft: it is 2 in + 1 wide, and the stair keeps to its outermost ring
     * @param floors standing levels, from the foot of the stair to its head
     */
    SquareStair(Mason m, Style s, int cx, int cz, int in, int[] floors) {
        this.m = m;
        this.s = s;
        this.cx = cx;
        this.cz = cz;
        this.in = in;
        this.floors = floors;
        tread = s.timberStairs;
        corner = s.timber;
        plan();
    }

    /** Makes it of something other than boards: a full block for the corners, and stairs. */
    SquareStair of(String corner, String tread) {
        this.corner = corner;
        this.tread = tread;
        return this;
    }

    /** The cell of the ring one comes out on at a floor. */
    int[] landing(int floor) {
        return landings.get(floor);
    }

    /** Standing level on the lowest tread over this cell at or above {@code y}, or -1. */
    int treadAt(int x, int z, int y) {
        for (Step t : stair) if (t.x == x && t.z == z && t.stand >= y) return t.stand;
        return -1;
    }

    /** Whether the stair, or the headroom over it, takes up this cell anywhere from {@code y0} to {@code y1}. */
    boolean crosses(int x, int z, int y0, int y1) {
        for (Step t : stair) if (t.x == x && t.z == z && t.stand - 2 <= y1 && t.stand + 2 >= y0) return true;
        return false;
    }

    /** Every voxel one passes through on the stair, as {@link TowerRoom} counts them. */
    Set<Long> headroom() {
        Set<Long> out = new HashSet<>();
        for (Step t : stair) for (int h = t.stand - 1; h <= t.stand + 2; h++) out.add(TowerRoom.voxel(t.x, h, t.z));
        return out;
    }

    /** Round the walls from the north-west: a rise to a cell, none at the corners, and two level cells at each floor. */
    private void plan() {
        List<int[]> ring = new ArrayList<>();
        for (int i = -in; i < in; i++) ring.add(new int[]{i, -in});
        for (int i = -in; i < in; i++) ring.add(new int[]{in, i});
        for (int i = in; i > -in; i--) ring.add(new int[]{i, in});
        for (int i = in; i > -in; i--) ring.add(new int[]{-in, i});
        int c = 1, stand = floors[0];
        landings.add(new int[]{cx + ring.get(0)[0], cz + ring.get(0)[1]});
        for (int i = 1; i < floors.length; i++) {
            while (stand < floors[i]) {
                int[] at = ring.get(c % ring.size()), before = ring.get((c - 1 + ring.size()) % ring.size());
                boolean corner = Math.abs(at[0]) == in && Math.abs(at[1]) == in;
                if (!corner) stand++;
                stair.add(new Step(cx + at[0], cz + at[1], stand, corner ? null : Mason.dir(at[0] - before[0], at[1] - before[1])));
                c++;
            }
            int[] level = ring.get(c % ring.size());
            landings.add(new int[]{cx + level[0], cz + level[1]});
            c++;
        }
    }

    private static long key(int x, int h, int z) {
        return (long) (x + 4096) << 32 | (long) (h + 512) << 16 | z + 4096;
    }

    /** Builds the stair through floors already laid, with a rail round each stairwell; {@code below} furnishes each floor but the last. */
    void climb(Floor below) {
        // Headroom is cut through every floor first, so that a flight never clears the one above it.
        for (Step t : stair) for (int h = t.stand; h <= t.stand + 2; h++) m.clear(t.x, h, t.z);
        for (Step t : stair) {
            if (t.facing == null) {
                m.set(t.x, t.stand - 1, t.z, corner);
                continue;
            }
            m.stairs(t.x, t.stand - 1, t.z, tread, t.facing, false);
            if (t.stand - 2 >= floors[0] && m.air(t.x, t.stand - 2, t.z)) m.stairs(t.x, t.stand - 2, t.z, tread, Houses.opposite(t.facing), true);
        }
        for (Step t : stair) for (int h = t.stand; h <= t.stand + 1; h++) open.add(key(t.x, h, t.z));
        for (int i = 0; i < floors.length; i++) {
            int stand = floors[i];
            // Rails round the stairwell, where one could step off the floor into it.
            for (Step t : stair) {
                if (t.stand > stand - 1 || t.stand < stand - 3) continue;
                int ix = Math.abs(t.x - cx) == in ? t.x - Integer.signum(t.x - cx) : t.x, iz = Math.abs(t.z - cz) == in ? t.z - Integer.signum(t.z - cz) : t.z;
                if (ix != t.x && iz != t.z || !m.air(ix, stand, iz) || m.air(ix, stand - 1, iz)) continue;
                m.set(ix, stand, iz, s.timberTrapdoor, "facing", ix != t.x ? Mason.dir(ix - t.x, 0) : Mason.dir(0, iz - t.z), "open", "true", "half", "bottom");
            }
            if (i < floors.length - 1) below.furnish(i, stand);
        }
    }

    /** Sets a block where there is room for it clear of the stair. */
    void put(int x, int h, int z, String name, String... props) {
        if (m.air(x, h, z) && !open.contains(key(x, h, z))) m.set(x, h, z, name, props);
    }
}
