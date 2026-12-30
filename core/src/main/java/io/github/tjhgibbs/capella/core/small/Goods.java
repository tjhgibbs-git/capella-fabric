package io.github.tjhgibbs.capella.core.small;

/**
 * Cargo and shipwrights' stores, stacked the way people stack them: whole tiers, heavy things low, nothing hanging.
 * Heights are kept to what is useful in a fight: one block to shoot over, two or three to hide behind.
 */
final class Goods {
    private final Yard yard;
    private final Mason m;
    private final Style s;

    Goods(Yard yard) {
        this.yard = yard;
        m = yard.m;
        s = yard.s;
    }

    private boolean open(int x, int y, int z) {
        return m.air(x, y, z) && !m.air(x, y - 1, z);
    }

    /** Casks on their sides in tiers, ends towards the aisle, each tier a cask shorter at both ends. */
    void casks(int x0, int x1, int z0, int z1, int y, int high, boolean endsAlongX) {
        for (int t = 0; t < high; t++) {
            // The tiers step in along the run, not across it.
            int a = endsAlongX ? x0 : x0 + t, b = endsAlongX ? x1 : x1 - t, c = endsAlongX ? z0 + t : z0, d = endsAlongX ? z1 - t : z1;
            for (int x = a; x <= b; x++) for (int z = c; z <= d; z++) {
                if (open(x, y + t, z)) m.set(x, y + t, z, "minecraft:barrel", "facing", endsAlongX ? (x == x0 ? "west" : "east") : z == z0 ? "north" : "south");
            }
        }
    }

    /** Sacks in a heap: full courses with a slack top. */
    void sacks(int x0, int x1, int z0, int z1, int y, int high) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean rim = x == x0 || x == x1 || z == z0 || z == z1;
            int n = rim && high > 1 && yard.chance("sag", x, y, z) < 0.45 ? high - 1 : high;
            int t = 0;
            for (; t < n && open(x, y + t, z); t++) m.set(x, y + t, z, "minecraft:packed_mud");
            if (t == n && n < 3 && yard.chance("sack", x, y, z) < 0.6 && open(x, y + t, z)) m.slab(x, y + t, z, "minecraft:mud_brick_slab", false);
        }
    }

    /** Wool in square bales with a board under and over. */
    void bales(int x0, int x1, int z0, int z1, int y, int high) {
        boolean dark = yard.chance("bale", x0, y, z0) < 0.35;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int t = 0; t < high; t++) {
            if (open(x, y + t, z)) m.set(x, y + t, z, dark ? "minecraft:brown_wool" : "minecraft:white_wool");
        }
    }

    /** One great crate: boarded sides in a frame of battens. */
    void crate(int x0, int x1, int z0, int z1, int y, int high) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int t = 0; t < high; t++) {
            if (!open(x, y + t, z)) continue;
            boolean corner = (x == x0 || x == x1) && (z == z0 || z == z1);
            if (corner && x1 > x0 && z1 > z0) yard.log(x, y + t, z, "y");
            else m.set(x, y + t, z, s.lining);
        }
    }

    /** Squared logs along an axis, with bearers standing at the sides of tall stacks. */
    void timber(int x0, int x1, int z0, int z1, int y, int high, String log, String axis) {
        boolean x = axis.equals("x");
        for (int t = 0; t < high; t++) {
            int c = x ? z0 + t / 2 : z0, d = x ? z1 - t / 2 : z1, a = x ? x0 : x0 + t / 2, b = x ? x1 : x1 - t / 2;
            for (int i = a; i <= b; i++) for (int k = c; k <= d; k++) if (open(i, y + t, k)) m.set(i, y + t, k, log, "axis", axis);
        }
    }

    /** A coil of cable, a block round. */
    void coil(int x, int z, int y) {
        if (open(x, y, z)) m.slab(x, y, z, "minecraft:bamboo_mosaic_slab", false);
    }

    /** Loose grain in a bin, its surface uneven. */
    void grain(int x0, int x1, int z0, int z1, int y, int high) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) for (int t = 0; t < high; t++) {
            if (m.air(x, y + t, z)) m.set(x, y + t, z, "minecraft:hay_block", "axis", "y");
        }
    }

    /** Whatever the draw says, filling the given bay. */
    void any(double draw, int x0, int x1, int z0, int z1, int y, int high) {
        if (x1 < x0 || z1 < z0) return;
        if (draw < 0.3) casks(x0, x1, z0, z1, y, Math.min(high, 2), x1 - x0 < z1 - z0);
        else if (draw < 0.6) sacks(x0, x1, z0, z1, y, high);
        else if (draw < 0.75) bales(x0, x1, z0, z1, y, high);
        else crate(x0, x1, z0, z1, y, Math.min(high, 2));
    }
}
