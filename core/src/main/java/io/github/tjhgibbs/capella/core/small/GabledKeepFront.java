package io.github.tjhgibbs.capella.core.small;

/** What is let into or hung on the outside of a keep: the great door, balconies, and the way from a room out on to either. */
final class GabledKeepFront {
    private final Masses b;
    private final Mason m;

    GabledKeepFront(Masses b) {
        this.b = b;
        m = b.m;
    }

    /** The room between the two shafts of the middle bay: {least u, greatest u}. */
    private static int[] bay(Masses.Mass a, int side) {
        int[] posts = a.posts(side);
        int k = (posts.length - 2) / 2;
        return new int[]{posts[k] + 1, posts[k + 1] - 1};
    }

    private static String in(Masses.Mass a, int side) {
        return Mason.dir(a.x(side, 0, 1) - a.x(side, 0, 0), a.z(side, 0, 1) - a.z(side, 0, 0));
    }

    /**
     * The great door: a deep arch in receding orders filling the middle bay, a grating drawn up in its head, glass over that,
     * and a cornice that carries the balcony of the floor above.
     */
    void portal(Masses.Mass a) {
        int side = 3, mid = a.length(side) / 2;
        int[] bay = bay(a, side);
        int room = Math.min((bay[1] - bay[0]) / 2, 9), outer = Math.min(room, 6), inner;
        if (room >= 4) outer = Math.min(outer, room - 1);
        inner = Math.max(1, Math.min(3, outer < 4 ? outer - 1 : outer - 2));
        int top = a.lines[1] - 1, proud = room >= 4 ? 2 : 1, tall = Math.min(top - a.y0 - 2, outer * 2 + 5);
        String in = in(a, side);
        for (int c = -room; c <= room; c++) for (int d = -proud; d < a.thick; d++) {
            int x = a.x(side, mid + c, d), z = a.z(side, mid + c, d);
            b.plinth(x, a.y0 - 1, z);
            for (int y = a.y0; y < top; y++) {
                if (d >= 0 && Math.abs(c) > outer + 1) continue;
                if (y < a.y0 + 2 && d < 0) b.plinth(x, y, z);
                else if (d == a.thick - 1) b.set(b.calm, x, y, z);
                else b.wall(x, y, z);
            }
        }
        // The orders, each a block narrower and lower than the one outside it, edged in dressed stone.
        for (int d = -proud; d < a.thick; d++) {
            int half = Math.max(inner, outer - (d + proud)), high = Math.max(5, tall - (outer - half)), spring = spring(half, high);
            for (int c = -half - 1; c <= half + 1; c++) for (int v = 0; v <= high + 1; v++) {
                int x = a.x(side, mid + c, d), z = a.z(side, mid + c, d);
                if (Masses.arch(c, v, half, spring)) m.clear(x, a.y0 + v, z);
                else if (d < a.thick - 1 && Masses.arch(c, v, half + 1, spring)) b.trim(x, a.y0 + v, z);
            }
        }
        // The head of the innermost arch: glass in stone over a lintel, and the grating's teeth under it.
        int high = Math.max(5, tall - (outer - inner)), lintel = Math.max(4, Math.min(6, high - 3));
        if (high - lintel >= 3) for (int c = -inner; c <= inner; c++) for (int v = lintel - 1; v <= high; v++) {
            if (!Masses.arch(c, v, inner, spring(inner, high))) continue;
            int x = a.x(side, mid + c, 1), z = a.z(side, mid + c, 1);
            if (v == lintel - 1) m.set(x, a.y0 + v, z, "minecraft:iron_bars");
            else if (v == lintel) {
                for (int d = 0; d < a.thick; d++) b.trim(a.x(side, mid + c, d), a.y0 + v, a.z(side, mid + c, d));
            } else if (c == 0 && inner > 1) b.trimWall(x, a.y0 + v, z);
            else m.set(x, a.y0 + v, z, b.s.glassRich.block(b.seed, x, a.y0 + v, z, 0));
        }
        for (int c = -inner; c <= inner; c++) for (int d = -proud; d < a.thick; d++) b.floorTile(a.x(side, mid + c, d), a.y0 - 1, a.z(side, mid + c, d), true);
        // A row of niches between the arch and the cornice, if there is room for one.
        int crown = a.y0 + tall + 2;
        if (top - crown >= 5 && room >= 4) for (int c = -room + 1; c < room; c++) for (int y = top - 4; y < top - 1; y++) {
            int x = a.x(side, mid + c, -proud), z = a.z(side, mid + c, -proud);
            if (Math.floorMod(c, 2) == 0) {
                if (y == top - 2) b.stairs(b.s.trim, x, y, z, in, true);
                else m.clear(x, y, z);
            } else b.trimWall(x, y, z);
        }
        for (int c = -room; c <= room; c++) {
            b.trim(a.x(side, mid + c, -proud), top - 1, a.z(side, mid + c, -proud));
            b.stairs(b.s.trim, a.x(side, mid + c, -proud - 1), top - 1, a.z(side, mid + c, -proud - 1), in, true);
        }
        // Lamps on brackets to either side.
        int at = Math.min(room, outer + 1);
        for (int c = -at; c <= at; c += 2 * at) {
            int x = a.x(side, mid + c, -proud - 1), z = a.z(side, mid + c, -proud - 1);
            b.stairs(b.s.trim, x, a.y0 + 4, z, in, true);
            m.set(x, a.y0 + 5, z, "minecraft:lantern", "hanging", "false");
        }
    }

    private static int spring(int half, int high) {
        return Math.max(2, high - (int) Math.round((half + 0.5) * 1.3));
    }

    /** A balcony across the middle bay with the floor at {@code y}, on corbels, and the door out to it. */
    boolean balcony(Masses.Mass a, int side, int y) {
        int mid = a.length(side) / 2;
        int[] bay = bay(a, side);
        int half = Math.min((bay[1] - bay[0]) / 2, 9), out = half >= 4 ? 3 : 2;
        if (half < 2) return false;
        String in = in(a, side);
        for (int c = -half; c <= half; c++) for (int d = 1; d <= out; d++) {
            int x = a.x(side, mid + c, -d), z = a.z(side, mid + c, -d);
            boolean rim = d == out;
            if (rim) b.trim(x, y - 1, z);
            else b.floorTile(x, y - 1, z, true);
            for (int k = 0; k < 4; k++) m.clear(x, y + k, z);
            // Corbels stepping out under it.
            if (m.air(x, y - 2, z) && (d < out || Math.floorMod(c, 2) == 0)) b.stairs(b.s.trim, x, y - 2, z, in, true);
            if (d == 1 && m.air(x, y - 3, z) && Math.floorMod(c, 2) == 0) b.stairs(b.s.trim, x, y - 3, z, in, true);
            if (rim) {
                if (Math.abs(c) == half || c == 0) b.trim(x, y, z);
                else b.trimWall(x, y, z);
                if (Math.abs(c) == half) m.set(x, y + 1, z, "minecraft:lantern", "hanging", "false");
            } else if (Math.abs(c) == half && m.air(a.x(side, mid + c + Integer.signum(c), -d), y, a.z(side, mid + c + Integer.signum(c), -d))) b.trimWall(x, y, z);
        }
        door(a, side, y, 1, 4, 0);
        return true;
    }

    /** An arched way through the middle of a wall, and through whatever stands within {@code out} of it outside. */
    void door(Masses.Mass a, int side, int y, int half, int high, int out) {
        int mid = a.length(side) / 2, spring = high - 1;
        for (int c = -half - 1; c <= half + 1; c++) for (int v = 0; v <= high; v++) for (int d = -out; d < a.thick; d++) {
            int x = a.x(side, mid + c, d), z = a.z(side, mid + c, d);
            boolean open = Math.abs(c) <= half && v < (c == 0 || half == 0 ? high : spring);
            if (open) m.clear(x, y + v, z);
            else if (d == 0 || d == a.thick - 1) b.trim(x, y + v, z);
            else if (d > 0) b.set(b.calm, x, y + v, z);
        }
        for (int c = -half; c <= half; c++) for (int d = -out; d < a.thick; d++) b.floorTile(a.x(side, mid + c, d), y - 1, a.z(side, mid + c, d), true);
    }
}
