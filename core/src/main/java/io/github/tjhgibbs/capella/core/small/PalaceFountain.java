package io.github.tjhgibbs.capella.core.small;

/**
 * The fountain before a palace, after Latona's at Herrenchiemsee and the jet at Linderhof: a broad basin with a round bay on each
 * side and its corners drawn in, and in the middle three terraces of water under one tall jet. Gilded sea horses rear on the first
 * terrace and winged figures stand on the second; swans, the king's own bird, swim in the bays and throw arcs of water inwards.
 * What falls is the game's water. What rises or flies is too fine for it, and is drawn in panes of pale glass over gilded nozzles.
 */
final class PalaceFountain {
    private static final String GILT = "gold_block", GILT_STAIRS = "yellow_concrete_stairs", GILT_SLAB = "yellow_concrete_slab";
    private static final String WHITE = "polished_calcite";
    private static final String JET = "white_stained_glass_pane", ARC = "light_blue_stained_glass_pane";

    private final Fountains f;
    private final Style s;
    private final int half;
    /** Half the square of the basin, the radius of its bays, and how far the corners are drawn in. */
    private final int square, bay, notch = 3;
    /** The terraces from the lowest: how far out they reach, and the level of the water in them. */
    private final int[] reach, level;

    PalaceFountain(Fountains f) {
        this.f = f;
        s = f.s;
        half = f.half;
        square = (int) Math.round(half * 0.7);
        bay = (int) Math.round(half * 0.5);
        int first = (int) Math.round(half * 0.42), step = Math.max(2, Math.min(4, Math.round(f.height / 7f)));
        reach = new int[]{first, first - 3, 3};
        level = new int[]{step, 2 * step, 3 * step};
    }

    private boolean basin(int dx, int dz, int k) {
        int a = Math.abs(dx), b = Math.abs(dz), far = Math.max(a, b), near = Math.min(a, b);
        return far <= square - k && near <= square - notch - k || Fountains.disc(far - (half - bay), near, bay - k);
    }

    void build() {
        pool();
        for (int i = 0; i < 3; i++) terrace(i);
        jet();
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            urn(sx * (square - 2), sz * (square - 2));
            horse(sx, sz);
            figure(sx, sz);
        }
        for (int side = 0; side < 4; side++) bay(side);
    }

    /** The paving, the moulded rim two blocks thick, and the water inside it over a lit floor. */
    private void pool() {
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            boolean corner = Math.max(Math.abs(dx), Math.abs(dz)) <= square;
            if (!corner && !basin(dx, dz, 0)) continue;
            boolean edge = corner ? Math.max(Math.abs(dx), Math.abs(dz)) == square && !basin(dx, dz, 1) : !basin(dx, dz, 1);
            f.stone(edge ? s.floorBorder : s.floorField, dx, -1, dz);
        }
        int ring = reach[0] + 2;
        f.basin(this::basin, 3, 0, (x, z, k) -> Fountains.disc(x, z, ring) && !Fountains.disc(x, z, ring - 1) && (x + z & 1) == 0
                || Math.max(Math.abs(x), Math.abs(z)) == half - 6 && Math.min(Math.abs(x), Math.abs(z)) == 3);
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            if (basin(dx, dz, 2) && !basin(dx, dz, 3)) f.stairs(s.trim, dx, 0, dz, true, Fountains.against(this::basin, dx, dz, 3));
        }
    }

    /** A round terrace full of water. It brims over all round but at its corners, where its figures stand. */
    private void terrace(int i) {
        int r = reach[i], y = level[i], foot = i == 0 ? Fountains.FLOOR : level[i - 1] - 1;
        Fountains.Plan round = (x, z, k) -> Fountains.disc(x, z, r - k);
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (!round.has(dx, dz, 0)) continue;
            int a = Math.abs(dx), b = Math.abs(dz);
            if (round.has(dx, dz, 1)) {
                boolean face = !round.has(dx, dz, 2);
                for (int at = foot; at < y; at++) {
                    // Lamps in the wall behind the falling water.
                    boolean lamp = f.lit && face && at > (i == 0 ? 0 : level[i - 1]) && at < y - (i == 0 ? 1 : 0) && Math.min(a, b) == (i == 0 ? 2 : 0);
                    // And under the jet.
                    lamp |= f.lit && i == 2 && at == y - 1 && a + b == 2;
                    if (lamp) f.m.set(f.cx + dx, at, dz, "sea_lantern");
                    else f.stone(at == y - 1 ? s.trim : s.wall, dx, at, dz);
                }
                f.spring(dx, y, dz);
                continue;
            }
            f.stairs(s.trim, dx, y - 1, dz, true, Fountains.against(round, dx, dz, 1));
            boolean lip = i == 0 ? Math.abs(a - b) > 2 : i == 1 ? Math.min(a, b) < 2 : a * b == 0;
            if (!lip || !f.running) f.stone(s.trim, dx, y, dz);
        }
    }

    /** Springs in the open air, one at the top and four round it lower down; the game rounds their shoulders and lets them down on all sides. */
    private void jet() {
        if (!f.running) return;
        int top = f.height - 3;
        f.spring(0, top, 0);
        int lower = level[2] + (top - level[2]) / 2;
        for (int d : new int[]{-1, 1}) {
            f.spring(d, lower, 0);
            f.spring(0, lower, d);
        }
        for (int y = top + 1; y < f.height; y++) f.m.set(f.cx, y, 0, JET);
    }

    /** A vase with a gilded lid and a lamp, on a pedestal where the corner of the basin is drawn in. */
    private void urn(int dx, int dz) {
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            f.stairs(s.trim, dx + x, 0, dz + z, false, x != 0 && z != 0 ? Fountains.inward(x, z) : Mason.dir(-x, -z));
        }
        f.stone(s.plinth, dx, 0, dz);
        f.stone(s.trim, dx, 1, dz);
        f.post(dx, 2, dz);
        f.m.set(f.cx + dx, 3, dz, GILT);
        f.lamp(dx, 4, dz);
    }

    private void gilt(int dx, int y, int dz) {
        f.m.set(f.cx + dx, y, dz, GILT);
    }

    private void gilt(int dx, int y, int dz, String facing, boolean top) {
        f.m.stairs(f.cx + dx, y, dz, GILT_STAIRS, facing, top);
    }

    /** A sea horse rearing over the corner of the first terrace: forelegs out, tail curled up behind. */
    private void horse(int sx, int sz) {
        int y = level[0], at = 0;
        while (Fountains.disc(at + 1, at + 1, reach[0])) at++;
        int z = sz * at;
        String out = Mason.dir(sx, 0), in = Mason.dir(-sx, 0);
        gilt(sx * at, y + 1, z);
        gilt(sx * at, y + 2, z);
        gilt(sx * at, y + 3, z, in, false);
        gilt(sx * (at + 1), y + 1, z, in, true);
        f.m.slab(f.cx + sx * (at + 1), y + 2, z, GILT_SLAB, true);
        f.stone(s.trim, sx * (at - 1), y, z);
        gilt(sx * (at - 1), y + 1, z, out, false);
    }

    /** A winged figure on the second terrace: a marble robe under a gilded breast and wings. */
    private void figure(int sx, int sz) {
        int y = level[1], at = 0;
        while (Fountains.disc(at + 1, at + 1, reach[1])) at++;
        int x = sx * at, z = sz * at;
        f.post(x, y + 1, z);
        gilt(x, y + 2, z);
        f.post(x, y + 3, z);
        gilt(x, y + 2, z + 1, "north", true);
        gilt(x, y + 2, z - 1, "south", true);
        gilt(x, y + 3, z + 1, "south", false);
        gilt(x, y + 3, z - 1, "north", false);
    }

    /** What is in a bay: a swan, a fan of jets and two arcs, in the bay's own frame with {@code u} outwards and {@code v} across. */
    private void bay(int side) {
        int middle = Math.max(half - 9, reach[0] + 2);
        swan(side, middle);
        for (int v : new int[]{-1, 1}) {
            nozzle(side, middle, v * 3, 3);
            nozzle(side, half - 6, v * 4, 2);
            // A gilded mask just inside the rim throws an arc over on to the first terrace.
            int at = v * (bay - 4), from = half, to = 0;
            while (!basin(from, at, 4)) from--;
            while (Fountains.disc(to + 1, at, reach[0] - 1)) to++;
            nozzle(side, from, at, 0);
            stair(side, from, 1, at, GILT_STAIRS, 1, 0, false);
            arc(side, from - 1, to, at, 2, level[0] + 1);
        }
    }

    private int x(int side, int u, int v) {
        return f.cx + (side == 0 ? u : side == 1 ? -u : v);
    }

    private int z(int side, int u, int v) {
        return side == 2 ? u : side == 3 ? -u : v;
    }

    private void put(int side, int u, int y, int v, String block, String... props) {
        f.m.set(x(side, u, v), y, z(side, u, v), block, props);
    }

    /** {@code du}, {@code dv}: where the back of the stair is, in the bay's frame. */
    private void stair(int side, int u, int y, int v, String block, int du, int dv, boolean top) {
        f.m.stairs(x(side, u, v), y, z(side, u, v), block, Mason.dir(x(side, du, dv) - f.cx, z(side, du, dv)), top);
    }

    private void nozzle(int side, int u, int v, int tall) {
        if (!f.m.is(x(side, u, v), 0, z(side, u, v), "minecraft:water") && f.running) return;
        for (int y = Fountains.FLOOR + 1; y < 0; y++) f.stone(s.plinth, x(side, u, v) - f.cx, y, z(side, u, v));
        put(side, u, 0, v, GILT);
        if (f.running) for (int y = 1; y <= tall; y++) put(side, u, y, v, JET);
    }

    /** Water thrown inwards from {@code from} to {@code to}, rising two over the level {@code y} it leaves at, and coming down to {@code end}. */
    private void arc(int side, int from, int to, int v, int y, int end) {
        if (!f.running) return;
        int n = from - to, last = y;
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n;
            int at = (int) Math.round(y + (end - y) * t + 10 * t * (1 - t));
            for (int h = Math.min(at, last); h <= Math.max(at, last); h++) put(side, from - i, h, v, ARC);
            last = at;
        }
    }

    /** A swan on the water looking out over the rim, its tail at {@code u}. */
    private void swan(int side, int u) {
        String stairs = WHITE + "_stairs", slab = WHITE + "_slab", neck = WHITE + "_wall";
        for (int i = 0; i < 3; i++) for (int v = -1; v <= 1; v++) {
            if (i == 2 && v != 0) continue;
            // It rides on a block that stands on the floor of the basin.
            for (int y = Fountains.FLOOR + 1; y <= 0; y++) f.stone(s.plinth, x(side, u + i, v) - f.cx, y, z(side, u + i, v));
        }
        stair(side, u, 1, 0, stairs, 1, 0, true);
        put(side, u + 1, 1, 0, WHITE);
        put(side, u + 2, 1, 0, WHITE);
        for (int v : new int[]{-1, 1}) {
            stair(side, u + 1, 1, v, stairs, 0, -v, false);
            stair(side, u, 1, v, stairs, 1, 0, true);
            put(side, u, 2, v, slab, "type", "bottom");
        }
        stair(side, u + 1, 2, 0, stairs, -1, 0, false);
        put(side, u + 2, 2, 0, neck);
        put(side, u + 2, 3, 0, neck);
        put(side, u + 2, 4, 0, slab, "type", "bottom");
        put(side, u + 3, 4, 0, GILT_SLAB, "type", "bottom");
    }
}
