package io.github.tjhgibbs.capella.core.small;

/**
 * What waits on a deck to be shipped, and the gear that goes with it, each as one thing that can be told from afar: casks on
 * their sides, lidded crates, bales, timber, an anchor, a coil of cable, a handcart, a boat turned over for her seams.
 * Every piece is cover of a known height, one to two and a half blocks, and is put down only where the deck is free.
 */
final class Wares {
    enum Kind {
        CASKS(3, 2), CRATES(3, 2), BALES(3, 2), TIMBER(5, 2), SACKS(3, 2), STONES(3, 2), ANCHOR(3, 1), CABLE(3, 3), CART(4, 3), SCALES(5, 1), BOAT(6, 3);

        final int length, depth;

        Kind(int length, int depth) {
            this.length = length;
            this.depth = depth;
        }
    }

    /** What is landed on a working quay, and what lies about a fishermen's jetty: no two neighbours alike. */
    static final Kind[] TRADE = {Kind.CASKS, Kind.CRATES, Kind.TIMBER, Kind.BALES, Kind.CART, Kind.SACKS, Kind.STONES, Kind.SCALES, Kind.CASKS, Kind.CABLE, Kind.BALES, Kind.ANCHOR, Kind.CRATES, Kind.BOAT},
            FISHING = {Kind.CASKS, Kind.CRATES, Kind.ANCHOR, Kind.SACKS, Kind.CASKS, Kind.BALES};
    private final Wharf k;
    private final Mason m;
    private final Style s;
    /** Another wood than the dock's own, for what came from elsewhere. */
    private final String wood;

    Wares(Wharf k) {
        this.k = k;
        m = k.m;
        s = k.s;
        wood = s.timber.contains("spruce") ? "minecraft:oak" : "minecraft:spruce";
    }

    /** The kinds in turn from a place in the list, until one fits with its least corner at (x, z). @return the kind, or null */
    Kind any(Kind[] kinds, int turn, int x, int z, boolean alongX, int depth, int margin) {
        for (int i = 0; i < Math.min(4, kinds.length); i++) {
            Kind kind = kinds[(turn + i) % kinds.length];
            if (put(kind, x, z, alongX, depth, margin)) return kind;
        }
        return null;
    }

    /**
     * One piece, its length along x or z, no deeper than {@code depth} where it can be made shallower, with a lane
     * {@code margin} wide left free all round.
     */
    boolean put(Kind kind, int x, int z, boolean alongX, int depth, int margin) {
        if (!k.furnish) return false;
        int d = Math.min(depth, kind.depth), n = kind.length;
        if (d < kind.depth && (kind.depth > 2 || d < 1)) return false;
        int x1 = x + (alongX ? n : d) - 1, z1 = z + (alongX ? d : n) - 1;
        if (!k.free(x - margin, x1 + margin, z - margin, z1 + margin) || kind == Kind.SCALES && !alongX) return false;
        for (int a = x; a <= x1; a++) for (int b = z; b <= z1; b++) for (int y = 0; y < 4; y++) if (!m.air(a, k.q + y, b)) return false;
        lay(kind, alongX ? HarbourKit.Frame.facing(m, x, k.q, z, "east") : HarbourKit.Frame.facing(m, x1, k.q, z, "south"), n, d, k.chance("ware", x, z) < .5);
        k.take(x, x1, z, z1);
        return true;
    }

    private void lay(Kind kind, HarbourKit.Frame f, int n, int d, boolean other) {
        switch (kind) {
            case CASKS -> {
                for (int v = 0; v < d; v++) for (int u = 0; u < n; u++) for (int h = 0; h <= (u == 1 ? 1 : 0); h++)
                    f.set(u, h, v, "minecraft:barrel", "facing", f.dir(0, v == 0 ? -1 : 1));
            }
            case CRATES -> {
                for (int v = 0; v < d; v++) {
                    crate(f, other ? 0 : 2, v, v == 0 ? 2 : 1);
                    crate(f, 1, v, 1);
                }
                f.set(other ? 2 : 0, 0, 0, "minecraft:barrel", "facing", "up");
            }
            case BALES -> {
                for (int v = 0; v < d; v++) for (int u = 0; u < n; u++) {
                    String wool = (u + (other ? 1 : 0)) % 2 == 0 ? "minecraft:white_wool" : "minecraft:light_gray_wool";
                    f.set(u, 0, v, wool);
                    if (u == 1) f.slab(u, 1, v, wool + "_slab", false);
                    else if (u == (other ? 0 : 2)) f.set(u, 1, v, wool);
                }
            }
            case TIMBER -> {
                // Trunks in the bark with the squared baulks sawn from them on top.
                for (int u = 0; u < n; u++) for (int v = 0; v < d; v++) {
                    f.beam(u, 0, v, k.bark, true);
                    if (v == (other ? 0 : d - 1)) f.beam(u, 1, v, s.timberLog, true);
                }
            }
            case SACKS -> {
                for (int v = 0; v < d; v++) {
                    f.set(other ? 0 : 2, 0, v, "minecraft:packed_mud");
                    f.set(1, 0, v, "minecraft:packed_mud");
                    f.slab(1, 1, v, "minecraft:mud_brick_slab", false);
                    f.slab(other ? 2 : 0, 0, v, "minecraft:mud_brick_slab", false);
                }
            }
            case STONES -> {
                for (int v = 0; v < d; v++) for (int u = 0; u < n; u++) {
                    int x = f.wx(u, v), z = f.wz(u, v);
                    if (u == (other ? 0 : 2)) {
                        k.trim(x, k.q, z);
                        k.trim(x, k.q + 1, z);
                    } else if (u == 1) k.trim(x, k.q, z);
                    else k.trimSlab(x, k.q, z, false);
                }
            }
            case ANCHOR -> {
                // Stood on its crown, arms up, the ring at its head.
                f.set(1, 0, 0, "minecraft:polished_blackstone");
                f.stairs(0, 0, 0, "minecraft:polished_blackstone_stairs", -1, 0, false);
                f.stairs(2, 0, 0, "minecraft:polished_blackstone_stairs", 1, 0, false);
                f.set(1, 1, 0, "minecraft:polished_blackstone_wall");
                f.set(1, 2, 0, "minecraft:iron_chain", "axis", "y");
            }
            case CABLE -> {
                for (int u = 0; u < 3; u++) for (int v = 0; v < 3; v++) {
                    boolean eye = u == 1 && v == 1;
                    if (!eye) f.set(u, 0, v, "minecraft:brown_wool");
                    if (eye || v == 2 || u == 2) f.slab(u, eye ? 0 : 1, v, "minecraft:brown_wool_slab", false);
                }
            }
            case CART -> {
                for (int u = 0; u < 3; u++) f.slab(u, 0, 1, s.timberSlab, true);
                for (int v : new int[]{0, 2}) f.rail(1, 0, v, s.timberTrapdoor, 0, v == 0 ? 1 : -1);
                f.set(3, 0, 1, s.timberFence);
                f.set(0, 1, 1, "minecraft:hay_block", "axis", "y");
                f.slab(1, 1, 1, "minecraft:mud_brick_slab", false);
            }
            case SCALES -> YardGear.balance(m, s, f.wx(2, 0), k.q, f.wz(2, 0));
            case BOAT -> {
                String planks = wood + "_planks", stairs = wood + "_stairs";
                for (int u = 1; u < n - 1; u++) {
                    for (int v = 0; v < 3; v++) f.set(u, 0, v, planks);
                    f.stairs(u, 1, 0, stairs, 0, 1, false);
                    f.stairs(u, 1, 2, stairs, 0, -1, false);
                    f.set(u, 1, 1, planks);
                }
                for (int u : new int[]{0, n - 1}) {
                    f.set(u, 0, 1, planks);
                    f.stairs(u, 1, 1, stairs, u == 0 ? 1 : -1, 0, false);
                }
            }
        }
    }

    private void crate(HarbourKit.Frame f, int u, int v, int high) {
        for (int h = 0; h < high; h++) f.set(u, h, v, (u + v + h) % 2 == 0 ? wood + "_planks" : s.timber);
        f.set(u, high, v, s.timberTrapdoor, "facing", f.dir(1, 0), "open", "false", "half", "bottom");
    }

    /** An iron bollard with a broad head, as cast from old guns. */
    void bollard(int x, int z) {
        m.set(x, k.q, z, "minecraft:polished_blackstone_wall");
        m.slab(x, k.q + 1, z, "minecraft:polished_blackstone_slab", false);
    }

    /** A slender lamp post, its foot of stone or timber, with a lantern on a bracket towards (dx, dz). */
    void lamp(int x, int z, int dx, int dz, boolean stone) {
        int y = k.q;
        if (stone) k.trim(x, y, z);
        else k.pile(x, y, y, z);
        for (int h = 1; h <= 2; h++) m.set(x, y + h, z, s.timberFence);
        k.pile(x, y + 3, y + 3, z);
        m.slab(x, y + 4, z, s.timberSlab, false);
        k.log(x + dx, y + 3, z + dz, dx != 0 ? "x" : "z");
        m.set(x + dx, y + 2, z + dz, "minecraft:lantern", "hanging", "true");
    }

    /** A rowing boat made fast at the waterline along x, if there is open water for her. Her stern is at x. */
    boolean moor(int x, int z) {
        if (!k.furnish || k.d < 2) return false;
        for (int a = x - 1; a <= x + 7; a++) for (int b = z - 1; b <= z + 1; b++) {
            if (k.deck(a, b)) return false;
            for (int y = -2; y <= 2; y++) if (!m.air(a, y, b)) return false;
        }
        YardGear.skiff(m, x, z, s.timber.replace("_planks", ""));
        return true;
    }
}
