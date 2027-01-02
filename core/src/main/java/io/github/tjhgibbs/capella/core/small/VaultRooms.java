package io.github.tjhgibbs.capella.core.small;

import java.util.function.BiPredicate;

/**
 * What the vaults under a quay are used for. Things stand against the walls of a bay, where no door or arch opens, and at most
 * one in its middle, so that there is always a way round; each use can be told from the door.
 */
final class VaultRooms {
    enum Use { WINE, GRAIN, COOPER, NETS, CUSTOMS, ARMS, SHRINE, DEN, CELL }

    private final Mason m;
    private final Style s;
    private final Wharf k;

    VaultRooms(Wharf k) {
        this.k = k;
        m = k.m;
        s = k.s;
    }

    /** Uses a bay between walls at standing level y; {@code way} says which cells have to stay free. */
    void fit(Use use, int xa, int xb, int za, int zb, int y, BiPredicate<Integer, Integer> way) {
        int xc = (xa + xb) / 2, zc = (za + zb) / 2;
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) {
            int dx = x == xa ? 1 : x == xb ? -1 : 0, dz = z == za ? 1 : z == zb ? -1 : 0;
            if (dx == 0 && dz == 0 || way.test(x, z) || !open(x, y, z)) continue;
            boolean corner = dx != 0 && dz != 0;
            if (corner) dx = 0;
            wall(use, x, y, z, Mason.dir(dx, dz), corner, dx != 0 ? z - za : x - xa, dx != 0 ? "z" : "x");
        }
        if (xb - xa >= 4 && zb - za >= 4 && open(xc, y, zc)) middle(use, xc, y, zc);
    }

    private boolean open(int x, int y, int z) {
        return m.air(x, y, z) && m.air(x, y + 1, z) && !m.air(x, y - 1, z);
    }

    /** One cell along a wall, {@code i} from its end, facing into the room. */
    private void wall(Use use, int x, int y, int z, String in, boolean corner, int i, String along) {
        double c = k.chance("vault-goods", x, z);
        switch (use) {
            case WINE -> {
                m.set(x, y, z, "minecraft:barrel", "facing", in);
                if (!corner && m.air(x, y + 2, z)) m.set(x, y + 1, z, "minecraft:barrel", "facing", in);
            }
            case GRAIN -> {
                if (corner || c < .45) m.set(x, y, z, "minecraft:hay_block", "axis", along);
                else m.set(x, y, z, "minecraft:packed_mud");
                if (corner) m.set(x, y + 1, z, "minecraft:hay_block", "axis", along);
                else if (c > .6) m.slab(x, y + 1, z, "minecraft:mud_brick_slab", false);
            }
            case COOPER -> {
                if (corner) m.set(x, y, z, "minecraft:barrel", "facing", "up");
                else if (i == 1) m.set(x, y, z, "minecraft:crafting_table");
                else if (i == 2) m.slab(x, y, z, s.timberSlab, true);
                else {
                    m.set(x, y, z, k.bark, "axis", along);
                    m.slab(x, y + 1, z, s.timberSlab, false);
                }
            }
            case NETS -> {
                if (corner) m.set(x, y, z, "minecraft:brown_wool");
                else if (i % 2 == 1) m.slab(x, y, z, "minecraft:brown_wool_slab", false);
                else m.set(x, y, z, "minecraft:white_wool");
            }
            case CUSTOMS -> {
                if (corner) m.set(x, y, z, "minecraft:chest", "facing", in);
                else if (i == 1) m.set(x, y, z, "minecraft:lectern", "facing", in);
                else {
                    m.set(x, y, z, "minecraft:bookshelf");
                    if (m.air(x, y + 2, z)) m.set(x, y + 1, z, "minecraft:bookshelf");
                }
            }
            case ARMS -> {
                if (corner) m.set(x, y, z, "minecraft:smithing_table");
                else if (i % 3 == 1) m.set(x, y, z, "minecraft:chest", "facing", in);
                else {
                    for (int h = 0; h < 2; h++) m.set(x, y + h, z, "minecraft:iron_bars");
                }
            }
            case SHRINE -> {
                if (corner) for (int h = 0; h < 2; h++) k.trim(x, y + h, z);
                else k.trimStairs(x, y, z, in.equals("north") ? "south" : in.equals("south") ? "north" : in.equals("east") ? "west" : "east", false);
                if (corner && m.air(x, y + 2, z)) m.set(x, y + 2, z, "minecraft:candle", "candles", "3", "lit", "true");
            }
            case DEN -> {
                if (corner) {
                    m.set(x, y, z, "minecraft:barrel", "facing", "up");
                    m.set(x, y + 1, z, "minecraft:candle", "candles", "2", "lit", "true");
                } else if (i == 1) m.slab(x, y, z, "minecraft:white_wool_slab", false);
                else if (i == 2) m.slab(x, y, z, "minecraft:brown_wool_slab", false);
                else m.set(x, y, z, "minecraft:chest", "facing", in);
            }
            case CELL -> {
                if (corner) m.set(x, y, z, "minecraft:cauldron");
                else if (i == 1 || i == 2) m.set(x, y, z, "minecraft:hay_block", "axis", along);
                if (!corner && i == 3) for (int h = 2; h >= 1; h--) if (m.air(x, y + h, z)) m.set(x, y + h, z, "minecraft:iron_chain", "axis", "y");
            }
        }
    }

    private void middle(Use use, int x, int y, int z) {
        switch (use) {
            case CUSTOMS, DEN, COOPER -> {
                m.slab(x, y, z, s.timberSlab, true);
                m.set(x, y + 1, z, "minecraft:candle", "candles", "3", "lit", "true");
                for (int d : new int[]{-1, 1}) if (open(x + d, y, z)) m.stairs(x + d, y, z, s.timberStairs, Mason.dir(d, 0), false);
            }
            case SHRINE -> {
                // St Nicholas looks after sailors: a light on a plain altar.
                k.trim(x, y, z);
                m.set(x, y + 1, z, "minecraft:candle", "candles", "4", "lit", "true");
            }
            case ARMS -> m.set(x, y, z, "minecraft:anvil", "facing", "north");
            case NETS -> {
                m.set(x, y, z, "minecraft:brown_wool");
                m.slab(x, y + 1, z, "minecraft:brown_wool_slab", false);
            }
            default -> {
            }
        }
    }
}
