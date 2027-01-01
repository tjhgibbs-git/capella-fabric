package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.List;

/**
 * A newel stair in a shaft three across: slabs winding round a post, half a block up for each of the eight places round it.
 * A turn so climbs four, which leaves room to stand under the turn above, and nobody has to jump.
 */
final class Newel {
    /** Places round the post, clockwise from the outer corner; the shaft's outer walls are at -x and -z. */
    private static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};

    /** A way off the stair: the cell in the shaft wall, and the way out through it. */
    record Exit(int x, int y, int z, int dx, int dz) {
    }

    interface Ways {
        /** Which way out of the shaft place {@code at} has at level {@code floor}: 1 along x, 2 along z, 0 none. */
        int of(int at, int floor);
    }

    private final Masses b;
    private final Mason m;
    private final Style s;
    private final int cx, cz, sx, sz;

    /** @param sx 1 if the outer wall is to the west, -1 if to the east; {@code sz} likewise for north and south */
    Newel(Masses b, int cx, int cz, int sx, int sz) {
        this.b = b;
        m = b.m;
        s = b.s;
        this.cx = cx;
        this.cz = cz;
        this.sx = sx;
        this.sz = sz;
    }

    /**
     * Builds the stair in a shaft whose walls stand already, and cuts a doorway at every floor.
     *
     * @param floors standing levels, the foot first
     * @param start  place of the doorway at the foot
     * @param head   first level above the shaft's own walls; above it there are no doorways to cut
     */
    List<Exit> climb(int[] floors, int start, int head, Ways ways) {
        List<Exit> out = new ArrayList<>();
        int last = floors[floors.length - 1];
        for (int y = floors[0]; y < last + 3; y++) for (int[] r : RING) m.clear(cx + sx * r[0], y, cz + sz * r[1]);
        for (int y = floors[0]; y < last; y++) b.trim(cx, y, cz);
        int at = start, twice = floors[0] * 2;
        out.add(door(at, floors[0], head, ways));
        for (int i = 1; i < floors.length; i++) {
            while (twice < floors[i] * 2) {
                at = (at + 1) % 8;
                tread(at, ++twice);
                // Solid under the first turn, so there is no pocket to cut a doorway into from outside.
                if (twice <= floors[0] * 2 + 7) for (int y = floors[0]; y < Math.floorDiv(twice - 1, 2); y++) b.wall(cx + sx * RING[at][0], y, cz + sz * RING[at][1]);
            }
            for (int guard = 0; ways.of(at, floors[i]) == 0 && guard < 8; guard++) {
                at = (at + 1) % 8;
                tread(at, twice);
            }
            out.add(door(at, floors[i], head, ways));
        }
        // A lamp on the post at the head, and others let into it on the way up.
        m.set(cx, last, cz, "minecraft:lantern", "hanging", "false");
        for (int y = floors[0] + 3; y < last - 2; y += 6) m.set(cx, y, cz, "minecraft:lantern", "hanging", "false");
        return out;
    }

    /** {@code twice}: the height of its top, in half blocks. */
    private void tread(int at, int twice) {
        int x = cx + sx * RING[at][0], z = cz + sz * RING[at][1], y = Math.floorDiv(twice - 1, 2);
        m.set(x, y, z, s.trim.slab(b.seed, x, y, z, 0), "type", twice % 2 == 0 ? "top" : "bottom");
    }

    private Exit door(int at, int floor, int head, Ways ways) {
        boolean alongX = ways.of(at, floor) == 1;
        int dx = alongX ? sx : 0, dz = alongX ? 0 : sz, x = cx + sx * RING[at][0] + dx, z = cz + sz * RING[at][1] + dz;
        if (floor < head) {
            for (int y = floor; y < floor + 3; y++) m.clear(x, y, z);
            if (floor + 3 < head) b.stairs(s.trim, x, floor + 2, z, Mason.dir(-dx, -dz), true);
            b.trim(x, floor - 1, z);
        }
        return new Exit(x, floor, z, dx, dz);
    }
}
