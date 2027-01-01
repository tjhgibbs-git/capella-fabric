package io.github.tjhgibbs.capella.core.small;

/**
 * The bigger pieces a broad ship has room for: tables, racks of pikes, rolls of spare canvas, coils of cable, a hooded hearth.
 * Each takes a few cells down the middle of a deck or between a lane and the side, and is put down only where there is a way
 * round all of it, so the lanes stay open and every piece is cover to fight from.
 */
final class ShipFittings {
    enum Kind {
        TABLE(5), CHARTS(3), PIKES(5), ARMOURER(4), CANVAS(5), CABLE(3), HEARTH(3), CASKS(4), SICKBAY(4), CARPENTER(5), HELM(3);

        final int length;

        Kind(int length) {
            this.length = length;
        }
    }

    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;

    ShipFittings(Ship s) {
        this.s = s;
        m = s.m;
        t = s.t;
    }

    /** Sets the pieces out in turn along a strip of deck whose middle is at z, as many as there is room for. */
    void row(int y, int x0, int x1, int z, int gap, Kind... kinds) {
        int turn = 0;
        for (int x = x0; x <= x1; x++) for (int i = 0; i < kinds.length; i++) {
            Kind k = kinds[(turn + i) % kinds.length];
            if (x + k.length - 1 > x1 || !room(x, y, z, k.length)) continue;
            put(k, x, y, z);
            x += k.length + gap - 1;
            turn += i + 1;
            break;
        }
    }

    /** Both strips between the lanes and the sides, where she is broad enough to have them. */
    void sides(int y, int x0, int x1, int lane, int gap, Kind... kinds) {
        if (s.b < lane + 7) return;
        for (int side = -1; side <= 1; side += 2) row(y, x0, x1, side * (lane + 3), gap, kinds);
    }

    private boolean room(int x0, int y, int z, int length) {
        for (int x = x0 - 1; x <= x0 + length; x++) for (int q = z - 2; q <= z + 2; q++) {
            boolean on = x >= x0 && x < x0 + length && Math.abs(q - z) < 2;
            if (on ? !s.free(x, y, q) || !m.air(x, y + 2, q) || s.head.contains(Ship.key(x, y, q)) : !s.pass(x, y, q)) return false;
        }
        return true;
    }

    private void put(Kind k, int x0, int y, int z) {
        int x1 = x0 + k.length - 1;
        switch (k) {
            case TABLE -> {
                for (int x = x0; x <= x1; x++) {
                    m.slab(x, y, z, t.trimSlab(), true);
                    for (int q = -1; q <= 1; q += 2) m.stairs(x, y, z + q, t.trimStairs(), Mason.dir(0, q), false);
                }
                candle(x0 + 1 + (int) (3 * s.hash("board", x0, y, z)), y + 1, z, 2);
            }
            case CHARTS -> {
                // A broad table with a chart spread on it, and a stool.
                for (int x = x0; x <= x1; x++) for (int q = 0; q <= 1; q++) m.slab(x, y, z + q, t.frameSlab(), true);
                for (int x = x0; x < x1; x++) for (int q = 0; q <= 1; q++) m.set(x, y + 1, z + q, "minecraft:white_carpet");
                candle(x1, y + 1, z, 3);
                m.stairs(x0 + 1, y, z - 1, t.trimStairs(), "north", false);
            }
            case PIKES -> {
                // Pikes and bills upright in a rack one can just see through.
                for (int x = x0; x <= x1; x++) for (int q = y; q < y + 2; q++) {
                    if (x == x0 || x == x1) s.log(x, q, z, t.wale(), "y");
                    else m.set(x, q, z, "minecraft:iron_bars");
                }
                for (int x = x0; x <= x1; x++) m.slab(x, y + 2, z, t.trimSlab(), false);
                m.set(x0 + 1, y, z + 1, "minecraft:chest", "facing", "south");
                m.set(x1 - 1, y, z - 1, "minecraft:chest", "facing", "north");
            }
            case ARMOURER -> {
                m.set(x0, y, z, "minecraft:smithing_table");
                m.set(x0 + 1, y, z, "minecraft:anvil", "facing", "north");
                m.set(x0 + 2, y, z, "minecraft:grindstone", "face", "floor", "facing", "north");
                m.set(x1, y, z, "minecraft:fletching_table");
                m.set(x1, y + 1, z, "minecraft:target");
            }
            case CANVAS -> {
                // Rolled sails, two and one, with their gaskets round them.
                for (int x = x0; x <= x1; x++) {
                    String c = x == x0 + 1 || x == x1 - 1 ? "minecraft:brown_wool" : "minecraft:white_wool";
                    for (int q = 0; q <= 1; q++) m.set(x, y, z + q, c);
                    if (x > x0 && x < x1) m.slab(x, y + 1, z, c + "_slab", false);
                }
            }
            case CABLE -> {
                // The anchor cable, coiled down with a hole in the middle.
                for (int x = x0; x <= x1; x++) for (int q = -1; q <= 1; q++) if (x != x0 + 1 || q != 0) {
                    m.set(x, y, z + q, "minecraft:brown_wool");
                    if (x == x1 || q == 1) m.slab(x, y + 1, z + q, "minecraft:brown_wool_slab", false);
                }
                m.slab(x0 + 1, y, z, "minecraft:brown_wool_slab", false);
            }
            case HEARTH -> {
                // Fire aboard ship burns on brick, under a hood.
                int top = y;
                while (top < y + 5 && m.air(x0 + 1, top, z)) top++;
                for (int x = x0; x <= x1; x++) for (int q = -1; q <= 1; q++) {
                    boolean mid = x == x0 + 1, corner = !mid && q != 0;
                    m.set(x, y - 1, z + q, "minecraft:bricks");
                    if (corner) for (int h = y; h < top - 1; h++) m.set(x, h, z + q, "minecraft:brick_wall");
                    else if (q == 0 && !mid) m.set(x, y, z, "minecraft:bricks");
                    m.set(x, top - 1, z + q, "minecraft:bricks");
                }
                m.set(x0 + 1, y, z, "minecraft:campfire", "lit", "true", "facing", "south", "signal_fire", "false");
            }
            case CASKS -> {
                // Lying on their sides, three below and two on the chimes of those.
                for (int x = x0; x <= x1; x++) for (int q = -1; q <= 1; q++) {
                    m.set(x, y, z + q, "minecraft:barrel", "facing", x < x0 + 2 ? "west" : "east", "open", "false");
                    if (q < 1) m.set(x, y + 1, z + q, "minecraft:barrel", "facing", x < x0 + 2 ? "west" : "east", "open", "false");
                }
            }
            case SICKBAY -> {
                for (int q = -1; q <= 1; q += 2) {
                    m.set(x0, y, z + q, "minecraft:white_bed", "facing", "west", "part", "head");
                    m.set(x0 + 1, y, z + q, "minecraft:white_bed", "facing", "west", "part", "foot");
                }
                m.slab(x0, y, z, t.frameSlab(), true);
                candle(x0, y + 1, z, 2);
                m.set(x1, y, z, "minecraft:brewing_stand");
                m.set(x1, y, z + 1, "minecraft:cauldron");
            }
            case CARPENTER -> {
                // Plank stuff stacked to season, and the bench it is worked on.
                for (int x = x0; x < x1 - 1; x++) {
                    m.set(x, y, z, t.planks());
                    m.slab(x, y, z + 1, t.hullSlab(), false);
                    if (x > x0) m.slab(x, y + 1, z, t.hullSlab(), false);
                }
                m.set(x1, y, z, "minecraft:crafting_table");
                m.slab(x1, y, z + 1, t.frameSlab(), true);
            }
            case HELM -> {
                // The whipstaff that works the tiller from the deck above, in its frame.
                int top = y;
                while (top < y + 5 && m.air(x0 + 1, top, z)) top++;
                for (int q = y; q < top; q++) m.set(x0 + 1, q, z, t.trimFence());
                for (int q = -1; q <= 1; q += 2) for (int h = y; h < y + 2; h++) s.log(x0 + 1, h, z + q, t.wale(), "y");
            }
        }
    }

    private void candle(int x, int y, int z, int n) {
        m.set(x, y, z, "minecraft:candle", "candles", String.valueOf(n), "lit", "true");
    }
}
