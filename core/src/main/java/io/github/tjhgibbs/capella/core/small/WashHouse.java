package io.github.tjhgibbs.capella.core.small;

/**
 * A village wash house, after the lavoirs of Burgundy: a long sunk pool with sloping stones all round to scrub on, a pillar in
 * the middle that feeds it from two spouts, and a hipped roof on oak posts with a gable over the way in. Benches stand between the posts, the washing hangs
 * from the beams, and the coppers and casks are in the corners. Its long side is to the west, and one walks in from any side.
 */
final class WashHouse {
    private static final String POST = "dark_oak_log", BENCH = "spruce_stairs";
    /** The level of the water, one under the floor one walks on, and the bottom of the pool. */
    private static final int WATER = -1, BOTTOM = -3;

    private final Fountains f;
    private final Style s;
    private final Mason m;
    /** Half the length, the depth from front to back, the middle of it, and the level of the wall plate. */
    private final int half, depth, mid, plate;

    WashHouse(Fountains f) {
        this.f = f;
        s = f.s;
        m = f.m;
        half = f.half;
        depth = half >= 11 && f.height >= 13 ? 15 : 13;
        mid = depth / 2;
        plate = f.height - 1 - mid;
    }

    private void stone(Style.Mix mix, int x, int y, int z) {
        m.set(x, y, z, mix.block(f.seed, x, y, z, 0));
    }

    private void stairs(Style.Mix mix, int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, mix.stairs(f.seed, x, y, z, 0), facing, top);
    }

    /** How far in from the eaves, along the nearer side. */
    private int in(int x, int z) {
        return Math.min(Math.min(x, depth - 1 - x), half - Math.abs(z));
    }

    /** Whether a frame stands across the house here: one over each end wall, and the rest as evenly as may be. */
    private boolean frame(int z) {
        int a = Math.abs(z), end = half - 1, n = Math.max(1, Math.round((end - 2) / 4f));
        for (int i = 0; i <= n; i++) if (a == 2 + Math.round((end - 2) * i / (float) n)) return true;
        return false;
    }

    void build() {
        for (int x = 0; x < depth; x++) for (int z = -half; z <= half; z++) {
            int in = in(x, z);
            if (in < 5) stone(in == 0 || in == 4 ? s.floorBorder : s.floorField, x, -1, z);
            if (in == 4) {
                for (int y = BOTTOM; y < -1; y++) stone(s.plinth, x, y, z);
                // The washing stones slope down to the water.
                boolean corner = in(x + 1, z) != in(x - 1, z) && in(x, z + 1) != in(x, z - 1);
                stairs(s.trim, x, 0, z, out(x, z), false);
                if (corner) stone(s.trim, x, 0, z);
            } else if (in > 4) {
                boolean lamp = f.lit && x == mid && Math.floorMod(z, 3) == 2 - (z < 0 ? 1 : 0);
                m.set(x, BOTTOM, z, lamp ? "sea_lantern" : (x + z & 1) == 0 ? "prismarine_bricks" : "dark_prismarine");
                for (int y = BOTTOM + 1; y <= WATER; y++) m.set(x, y, z, "water", "level", "0");
            }
        }
        pillar();
        frames();
        roof();
        gables();
        fittings();
    }

    /** The side the eaves are nearest on. */
    private String out(int x, int z) {
        int a = half - Math.abs(z), b = Math.min(x, depth - 1 - x);
        return a < b ? Mason.dir(0, z) : Mason.dir(x - mid, 0);
    }

    /** Stands in the pool and lets water fall to both sides of it. */
    private void pillar() {
        for (int y = BOTTOM; y <= 3; y++) for (int dx = -1; dx <= 1; dx++) {
            if (y == 3 && dx != 0) stairs(s.trim, mid + dx, y, 0, Mason.dir(-dx, 0), false);
            else stone(y <= 0 ? s.plinth : s.trim, mid + dx, y, 0);
        }
        if (f.running) m.set(mid, 2, 0, "water", "level", "0");
        else m.clear(mid, 2, 0);
    }

    private void frames() {
        for (int z = 1 - half; z < half; z++) {
            boolean frame = frame(z), end = Math.abs(z) == half - 1;
            for (int x : new int[]{1, depth - 2}) {
                if (frame) post(x, z);
                m.set(x, plate, z, POST, "axis", "z");
                if (!frame && (frame(z - 1) || frame(z + 1))) m.stairs(x, plate - 1, z, "dark_oak_stairs", Mason.dir(0, frame(z - 1) ? -1 : 1), true);
            }
            if (!frame) continue;
            for (int x = 1; x < depth - 1; x++) m.set(x, plate, z, POST, "axis", "x");
            if (end) {
                // The ends stand on two posts more.
                for (int x : new int[]{mid - 2, mid + 2}) post(x, z);
                continue;
            }
            for (int y = plate + 1; y < plate + Math.min(mid, half - Math.abs(z)); y++) m.set(mid, y, z, POST, "axis", "y");
            if (f.lit) for (int x : new int[]{3, depth - 4}) m.set(x, plate - 1, z, "lantern", "hanging", "true");
        }
    }

    private void post(int x, int z) {
        stone(s.plinth, x, 0, z);
        for (int y = 1; y < plate; y++) m.set(x, y, z, POST, "axis", "y");
    }

    private void roof() {
        for (int x = 0; x < depth; x++) for (int z = -half; z <= half; z++) {
            int in = in(x, z), y = plate + in;
            if (in == mid) m.slab(x, y, z, s.ridge.slab(f.seed, x, y, z, 0), false);
            else {
                int a = half - Math.abs(z), b = Math.min(x, depth - 1 - x);
                stairs(s.roof, x, y, z, a < b ? Mason.dir(0, -z) : Mason.dir(mid - x, 0), false);
            }
        }
    }

    /** A gable over the way in, front and back, its little roof running into the big one. */
    private void gables() {
        int g = 2;
        for (boolean front : new boolean[]{true, false}) for (int i = 0; i <= g + 1; i++) for (int z = i - g - 1; z <= g + 1 - i; z++) for (int u = 0; u <= i; u++) {
            int x = front ? u : depth - 1 - u, y = plate + i;
            if (i == g + 1) m.slab(x, y, z, s.ridge.slab(f.seed, x, y, z, 0), false);
            else if (Math.abs(z) == g + 1 - i) stairs(s.roof, x, y, z, Mason.dir(0, -z), false);
            else if (u == 1 && i > 0) m.set(x, y, z, "spruce_planks");
            else if (u == 0) m.clear(x, y, z);
        }
    }

    private void fittings() {
        for (int z = 2 - half; z <= half - 2; z++) {
            // Benches between the posts, but not in the middle, where one comes in.
            if (Math.abs(z) < 3 || frame(z)) continue;
            m.stairs(1, 0, z, BENCH, "west", false);
            m.stairs(depth - 2, 0, z, BENCH, "east", false);
        }
        for (int side : new int[]{-1, 1}) {
            int z = side * (half - 2);
            String inwards = Mason.dir(0, -side);
            m.set(2, 0, z, side < 0 ? "cauldron" : "barrel", side < 0 ? new String[0] : new String[]{"facing", "up"});
            m.set(depth - 3, 0, z, "barrel", "facing", inwards);
            m.set(depth - 3, 1, z, "decorated_pot", "cracked", "false", "facing", inwards);
            // Sheets hung up to dry on the beams at the ends, clear of the way in.
            for (int x = mid - 1; x <= mid + 1; x += 2) m.set(x, plate, z, x < mid ? "white_wall_banner" : "light_blue_wall_banner", "facing", inwards);
        }
    }
}
