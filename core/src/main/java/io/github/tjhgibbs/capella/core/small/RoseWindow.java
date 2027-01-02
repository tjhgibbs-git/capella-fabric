package io.github.tjhgibbs.capella.core.small;

/**
 * A wheel window: an eye, petals round it, and twice as many lights in a ring round those. The bars are slim, so that it is glass
 * more than stone, and the rim stands out from the wall. The glass is set one block back from the face.
 */
record RoseWindow(Masses b, Masses.Mass a, int side, int mid, int cy, int r, int depth) {
    void draw() {
        int petals = r >= 11 ? 12 : r >= 7 ? 8 : r >= 5 ? 6 : 8;
        double hub = r >= 5 ? Math.max(1.1, r * 0.2) : 0.5, ring = r >= 5 ? r * 0.6 : 99;
        String in = Mason.dir(a.x(side, 0, 1) - a.x(side, 0, 0), a.z(side, 0, 1) - a.z(side, 0, 0));
        for (int c = -r - 2; c <= r + 2; c++) for (int v = -r - 2; v <= r + 2; v++) {
            double d = Math.hypot(c, v);
            int y = cy + v, x = x(c, 0), z = z(c, 0), ox = x(c, -1), oz = z(c, -1), gx = x(c, 1), gz = z(c, 1);
            if (d > r + 1.35) {
                // A hood over the upper half and a sill under the lower one.
                if (d <= r + 2.3 && Math.abs(c) <= r + 1 && b.m.air(ox, y, oz)) b.stairs(b.s.trim, ox, y, oz, in, v < 0);
                continue;
            }
            if (d > r + 0.35) {
                b.trim(x, y, z);
                if (b.m.air(ox, y, oz)) b.trim(ox, y, oz);
                continue;
            }
            b.m.clear(x, y, z);
            for (int k = 2; depth + k < a.thick; k++) b.m.clear(x(c, k), y, z(c, k));
            int spokes = d > ring ? 2 * petals : petals;
            double turn = Math.atan2(v, c) / (2 * Math.PI) * spokes, off = Math.abs(turn - Math.rint(turn)) / spokes * 2 * Math.PI * d;
            if (Math.abs(d - ring) < 0.45) b.trim(gx, y, gz);
            else if (d > hub && off < 0.45) b.trimWall(gx, y, gz);
            else glass(b.m, gx, y, gz, d <= hub ? "yellow" : d < ring ? "blue" : Math.floorMod((int) Math.floor(turn), 2) == 0 ? "red" : "blue");
        }
        for (int c = -1; c <= 1; c += 2) b.glow(x(c * (r - 1), -2), cy - r, z(c * (r - 1), -2));
    }

    private int x(int c, int d) {
        return a.x(side, mid + c, depth + d);
    }

    private int z(int c, int d) {
        return a.z(side, mid + c, depth + d);
    }

    static void glass(Mason m, int x, int y, int z, String colour) {
        m.set(x, y, z, "minecraft:" + colour + "_stained_glass_pane");
    }
}
