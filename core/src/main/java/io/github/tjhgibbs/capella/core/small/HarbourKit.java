package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

/** Pieces that docks and dockyards have in common. Coordinates are standing levels: y is the block a player's feet are in. */
final class HarbourKit {
    private HarbourKit() {
    }

    static String wood(Params.ShipTimber t) {
        return t.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** A post to make a rope fast to. */
    static void bollard(Mason m, Style s, int x, int y, int z) {
        m.set(x, y, z, s.timberLog, "axis", "y");
        m.slab(x, y + 1, z, s.timberSlab, false);
    }

    /**
     * A slewing harbour crane standing on a square of {@code 5 x 5} centred on (x, z), its jib reaching {@code reach}
     * blocks from the centre towards {@code dir}.
     */
    static void crane(Mason m, Style s, int x, int y, int z, String dir, int height, int reach) {
        int dx = dir.equals("east") ? 1 : dir.equals("west") ? -1 : 0, dz = dir.equals("south") ? 1 : dir.equals("north") ? -1 : 0;
        for (int i = 0; i < height; i++) m.set(x, y + i, z, s.timberLog, "axis", "y");
        for (int i = 0; i <= reach; i++) m.set(x + dx * i, y + height, z + dz * i, s.timberLog, "axis", dx != 0 ? "x" : "z");
        for (int i = 1; i < height - 1; i++) m.set(x + dx * reach, y + i, z + dz * reach, "minecraft:iron_chain", "axis", "y");
    }
}
