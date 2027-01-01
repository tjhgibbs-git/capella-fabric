package io.github.tjhgibbs.capella.core.small;

import java.util.Set;

/**
 * A stone stair winding round a square newel in its own shaft, with a landing in the same corner at every level it serves,
 * so that its doors stand one above another.
 */
final class NewelStair {
    private final Masses b;
    private final Mason m;
    private final int x0, z0, wide, core, size, sx, sz;
    private int head;

    /**
     * @param x0   least x of the clear shaft, which is {@code 2 * wide + core} square
     * @param core how thick the newel is, and so how many steps there are to a side
     * @param sx   which way along x the landings lie from the middle, and {@code sz} along z
     */
    NewelStair(Masses b, int x0, int z0, int wide, int core, int sx, int sz) {
        this.b = b;
        m = b.m;
        this.x0 = x0;
        this.z0 = z0;
        this.wide = wide;
        this.core = core;
        this.sx = sx;
        this.sz = sz;
        size = 2 * wide + core;
    }

    /** The widest stair for a clear shaft of a size: {breadth, newel}. */
    static int[] fit(int clear) {
        return clear >= 7 ? new int[]{2, 3} : clear == 6 ? new int[]{2, 2} : clear == 5 ? new int[]{1, 3} : new int[]{1, 2};
    }

    /** The world x of a place in the shaft counted from the corner with the landings. */
    private int wx(int i) {
        return sx > 0 ? x0 + size - 1 - i : x0 + i;
    }

    private int wz(int k) {
        return sz > 0 ? z0 + size - 1 - k : z0 + k;
    }

    /**
     * @param levels where people stand, from the foot to the head
     * @param walls  whether the shaft is walled off from the room round it
     * @param keep   cells in front of the doors are added to this, to be left free
     */
    void build(int[] levels, boolean walls, Style.Mix stone, Set<Long> keep) {
        int from = levels[0], to = levels[levels.length - 1];
        for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) for (int y = from; y < to + 3; y++) {
            if (y < to || !m.air(wx(i), y, wz(k))) m.clear(wx(i), y, wz(k));
            keep.add(Masses.key(wx(i), y, wz(k)));
        }
        for (int i = 0; i < size; i++) for (int k = 0; k < size; k++) m.clear(wx(i), to - 1, wz(k));
        if (walls) enclose(levels, stone, keep);
        for (int i = wide; i < wide + core; i++) for (int k = wide; k < wide + core; k++) {
            for (int y = from; y < to; y++) b.set(stone, wx(i), y, wz(k));
            b.trim(wx(i), to, wz(k));
        }
        m.set(wx(wide + core / 2), to + 1, wz(wide + core / 2), "minecraft:lantern", "hanging", "false");
        // A landing at the foot, level with the floor.
        int quarter = 0;
        for (int l = 1; l < levels.length; l++) {
            int rise = levels[l] - levels[l - 1], sides = 4 * Math.max(1, (rise + 4 * core - 1) / (4 * core)), at = levels[l - 1];
            head = to;
            for (int i = 0; i < sides; i++, quarter++) {
                at = side(quarter % 4, at, (i + 1) * rise / sides - i * rise / sides, rise * 4 / sides);
            }
            // A rail where the next flight would go on, at the head.
            if (l == levels.length - 1) for (int w = 0; w < wide; w++) b.trimWall(wx(wide), to, wz(w));
        }
    }

    /** One flight and the landing after it. {@code turn} is how far a whole turn climbs. */
    private int side(int q, int at, int rises, int turn) {
        for (int j = 0; j < core; j++) {
            boolean step = j >= core - rises;
            for (int w = 0; w < wide; w++) {
                int[] c = cell(q, wide + j, w);
                if (step) {
                    int[] n = cell(q, wide + j + 1, w);
                    String way = Mason.dir(n[0] - c[0], n[1] - c[1]);
                    b.stairs(b.s.trim, c[0], at, c[1], way, false);
                    if (turn >= 7 && m.air(c[0], at - 1, c[1])) b.stairs(b.s.trim, c[0], at - 1, c[1], Mason.dir(c[0] - n[0], c[1] - n[1]), true);
                } else b.trim(c[0], at - 1, c[1]);
            }
            if (step) at++;
        }
        for (int i = 0; i < wide; i++) for (int w = 0; w < wide; w++) {
            int[] c = cell(q, wide + core + i, w);
            b.trim(c[0], at - 1, c[1]);
        }
        // A light in the newel, to see the turn by.
        if (q % 2 == 1 && at + 2 < head) {
            int[] c = cell(q, wide + core / 2, wide);
            m.set(c[0], at + 1, c[1], "minecraft:lantern", "hanging", "false");
        }
        return at;
    }

    /** Along side {@code q} of the walk, {@code w} in from the wall. */
    private int[] cell(int q, int along, int w) {
        int far = size - 1;
        return switch (q) {
            case 0 -> new int[]{wx(along), wz(w)};
            case 1 -> new int[]{wx(far - w), wz(along)};
            case 2 -> new int[]{wx(far - along), wz(far - w)};
            default -> new int[]{wx(w), wz(far - along)};
        };
    }

    private void enclose(int[] levels, Style.Mix stone, Set<Long> keep) {
        int from = levels[0], to = levels[levels.length - 1];
        for (int i = -1; i <= size; i++) for (int k = -1; k <= size; k++) {
            if (i >= 0 && k >= 0 && i < size && k < size) continue;
            for (int y = from; y < to; y++) if (m.air(wx(i), y, wz(k))) b.set(stone, wx(i), y, wz(k));
            if (m.air(wx(i), to, wz(k))) b.trimWall(wx(i), to, wz(k));
        }
        for (int l = 0; l < levels.length; l++) for (int way = 0; way < 2; way++) {
            int y = levels[l];
            for (int w = 0; w < wide; w++) for (int out = 1; out <= 3; out++) {
                int x = way == 0 ? wx(-out) : wx(w), z = way == 0 ? wz(w) : wz(-out);
                for (int h = 0; h < 3; h++) {
                    if (out == 1) m.clear(x, y + h, z);
                    keep.add(Masses.key(x, y + h, z));
                }
            }
            if (l == levels.length - 1) continue;
            // A lintel, moulded on the side seen from the room.
            for (int w = 0; w < wide; w++) b.trim(way == 0 ? wx(-1) : wx(w), y + 3, way == 0 ? wz(w) : wz(-1));
        }
    }
}
