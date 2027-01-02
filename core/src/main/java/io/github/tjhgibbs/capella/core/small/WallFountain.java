package io.github.tjhgibbs.capella.core.small;

/**
 * A street fountain to set against a wall: a trough in front, and over it a shallow niche between two pilasters with the spout in
 * its back, under a cornice and a small gable. A broad one has three spouts. The front is to the west, the plain back to the east.
 */
final class WallFountain {
    /** Along x, after three blocks of paving to stand on: the front of the trough, the niche, the wall the spouts are in, and its back. */
    private static final int FRONT = 3, NICHE = 5, FACE = 6, BACK = 7;

    private final Fountains f;
    private final Style s;
    private final Mason m;
    /** The stone's own wall without its odd bricks, which would spoil so small a front. */
    private final Style.Mix wall;
    private final int half, cornice, gable, spout;

    WallFountain(Fountains f) {
        this.f = f;
        s = f.s;
        m = f.m;
        wall = s.wall.without("mud_bricks", "chiseled_sandstone", "mossy_stone_bricks", "mossy_cobblestone", "cobblestone");
        half = f.half;
        gable = Math.min(half, f.height - 6);
        cornice = f.height - 1 - gable;
        spout = Math.min(4, cornice - 2);
    }

    private void stone(Style.Mix mix, int x, int y, int z) {
        m.set(x, y, z, mix.block(f.seed, x, y, z, 0));
    }

    private void stairs(Style.Mix mix, int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, mix.stairs(f.seed, x, y, z, 0), facing, top);
    }

    void build() {
        for (int z = -half; z <= half; z++) {
            int a = Math.abs(z);
            for (int x = 0; x <= BACK; x++) stone(x == 0 ? s.floorBorder : s.plinth, x, -1, z);
            for (int x = FACE; x <= BACK; x++) for (int y = 0; y <= cornice; y++) stone(y == 0 ? s.plinth : y == cornice ? s.trim : wall, x, y, z);
            // The pilasters, two broad.
            if (a >= half - 1) for (int y = 0; y < cornice; y++) stone(y == 0 ? s.plinth : y == cornice - 1 ? s.trim : wall, NICHE, y, z);
            stairs(s.trim, NICHE, cornice, z, "east", true);
            if (a == half - 2) stairs(s.trim, NICHE, cornice - 1, z, Mason.dir(0, z), true);
            trough(z, a);
        }
        for (int i = half >= 5 ? -2 : 0; i <= 2; i += 2) if (half >= 5 || i == 0) mouth(i);
        gable();
        for (int side : new int[]{-1, 1}) {
            f.m.set(FRONT, 1, side * (half - 1), s.trim.wall(f.seed, FRONT, 1, side * (half - 1), 0));
            m.set(FRONT, 2, side * (half - 1), "lantern", "hanging", "false");
        }
    }

    private void trough(int z, int a) {
        if (a > half - 1) return;
        stone(s.trim, FRONT, 0, z);
        if (a == half - 1) {
            stone(s.trim, FRONT + 1, 0, z);
            return;
        }
        for (int x = FRONT + 1; x <= NICHE; x++) {
            m.set(x, -2, z, f.lit && a == 1 && x == NICHE ? "sea_lantern" : "dark_prismarine");
            m.set(x, -1, z, "water", "level", "0");
            if (f.running) m.set(x, 0, z, "water", "level", "0");
        }
        // Closed in below the paving.
        stone(s.plinth, FRONT, -2, z);
        stone(s.plinth, FACE, -2, z);
    }

    /** A spring in the wall, in a carved surround with a brow over it. */
    private void mouth(int z) {
        for (int y = spout - 1; y <= spout + 1; y++) for (int side : new int[]{-1, 0, 1}) if (half >= 5 ? side == 0 : true) stone(s.trim, FACE, y, z + side);
        if (f.running) m.set(FACE, spout, z, "water", "level", "0");
        else m.clear(FACE, spout, z);
        if (spout + 1 < cornice) stairs(s.trim, NICHE, spout + 1, z, "east", true);
    }

    private void gable() {
        for (int i = 1; i <= gable; i++) {
            int w = gable - i, y = cornice + i;
            for (int z = -w; z <= w; z++) for (int x = FACE; x <= BACK; x++) {
                if (w > 0 && Math.abs(z) == w) stairs(s.trim, x, y, z, Mason.dir(0, -z), false);
                else stone(s.trim, x, y, z);
            }
        }
        // A knob at each end, where the gable leaves room for it.
        if (gable > 1 && gable <= half) for (int side : new int[]{-1, 1}) {
            m.set(FACE, cornice + 1, side * half, s.trim.wall(f.seed, FACE, cornice + 1, side * half, 0));
            m.slab(FACE, cornice + 2, side * half, s.trim.slab(f.seed, FACE, cornice + 2, side * half, 0), false);
        }
    }
}
