package io.github.tjhgibbs.capella.core.small;

/**
 * What fills a great gable: a row of little openings along its foot, a group of lights stepped up to the middle, and an eye over them.
 *
 * @param foot the level where the gable starts, {@code peak} that of its top, {@code half} its half width there
 */
record GableLights(Masses b, Masses.Mass a, int side, int mid, int foot, int peak, int half) {
    void draw() {
        String in = Mason.dir(a.x(side, 0, 1) - a.x(side, 0, 0), a.z(side, 0, 1) - a.z(side, 0, 0));
        for (int c = -half + 1; c < half; c++) {
            b.trim(x(c, 0), foot + 2, z(c, 0));
            if (b.m.air(x(c, -1), foot + 2, z(c, -1))) b.stairs(b.s.trim, x(c, -1), foot + 2, z(c, -1), in, true);
            if (Math.floorMod(c, 2) != 1) continue;
            b.m.clear(x(c, 0), foot, z(c, 0));
            b.stairs(b.s.trim, x(c, 0), foot + 1, z(c, 0), in, true);
        }
        int rise = peak - foot - 3, n = Math.max(1, half / 5), tall = rise * 2 / 5;
        for (int k = -n; k <= n; k++) {
            int from = foot + 4, to = from + tall - Math.abs(k) * 3;
            if (to < from + 2) continue;
            for (int y = from; y <= to; y++) {
                b.m.clear(x(2 * k, 0), y, z(2 * k, 0));
                RoseWindow.glass(b.m, x(2 * k, 1), y, z(2 * k, 1), y == from || y == to ? "red" : (y - from) % 5 == 2 ? "yellow" : "blue");
            }
            b.stairs(b.s.trim, x(2 * k, 0), to + 1, z(2 * k, 0), in, true);
            b.stairs(b.s.trim, x(2 * k, 0), from - 1, z(2 * k, 0), in, false);
        }
        int cy = foot + 9 + tall, r = rise >= 24 ? 2 : 1;
        if (cy + r + 3 > peak - 2) return;
        for (int c = -r - 1; c <= r + 1; c++) for (int v = -r - 1; v <= r + 1; v++) {
            double d = Math.hypot(c, v);
            if (d <= r + (r == 1 ? 0.1 : 0.45)) {
                b.m.clear(x(c, 0), cy + v, z(c, 0));
                RoseWindow.glass(b.m, x(c, 1), cy + v, z(c, 1), d < 0.5 ? "yellow" : "blue");
            } else if (d <= r + 1.45) b.trim(x(c, 0), cy + v, z(c, 0));
        }
    }

    private int x(int c, int d) {
        return a.x(side, mid + c, d);
    }

    private int z(int c, int d) {
        return a.z(side, mid + c, d);
    }
}
