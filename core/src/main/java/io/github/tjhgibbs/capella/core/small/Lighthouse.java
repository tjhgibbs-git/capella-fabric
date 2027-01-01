package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

/**
 * A lighthouse: a round tower that sweeps in from a broad foot to a corbelled gallery, a glazed lantern under a dome, and
 * the keeper's house against its south side. The masonry is solid round a square stair shaft, so the walls are thick
 * below and thin above. A stair winds past a room on every floor to the watch room, and a ladder goes on to the lamp.
 * The west threshold is the origin, with the floor immediately below.
 */
public final class Lighthouse {
    private static final String IRON = "deepslate_tile";
    private static final Style.Mix WHITE = new Style.Mix("whitewash", plain("white_concrete"), 1);

    private final BuildingParams p;
    private final Mason m;
    private final Style s = Style.of(Params.Stone.LIMESTONE);
    private final double seed;
    private final Params.LighthousePaint paint;
    /** Half the clear shaft, and the tower's radius at its foot and under the gallery. */
    private final int in, foot, neck;
    /** The middle of the tower, and the standing level of the gallery. */
    private final int cx, deck;
    private final int[] floors;
    private final boolean furnish, house;
    private final SquareStair stair;

    private Lighthouse(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        seed = p.seed();
        m = new Mason(seed);
        paint = p.get(Params.LIGHTHOUSE_PAINT);
        furnish = p.bool(Params.FURNISHINGS);
        house = p.bool(Params.KEEPERS_HOUSE);
        foot = p.integer(Params.WIDTH) / 2;
        in = foot >= 7 ? 3 : 2;
        neck = Math.max(in + 2, (int) Math.round(foot * 0.58));
        cx = foot + 2;
        deck = p.integer(Params.HEIGHT);
        int top = deck - 5, n = Math.max(2, (int) Math.round(top / 6.0));
        floors = new int[n + 1];
        for (int i = 0; i <= n; i++) floors[i] = Math.round(i * top / (float) n);
        stair = new SquareStair(m, s, cx, 0, in, floors);
    }

    public static Volume build(BuildingParams params, int turns) {
        Lighthouse l = new Lighthouse(params);
        l.raise();
        return l.m.toVolume(turns);
    }

    private static Style.Suite plain(String block) {
        return new Style.Suite("minecraft:" + block, null, null, null);
    }

    private void raise() {
        if (house) m.putAll(SmallHouses.keepersHouse(p, cx, neck, foot + 11));
        tower();
        plinth();
        for (int i = 0; i < floors.length; i++) windows(i);
        gallery();
        lantern();
        climb();
        entrance();
        if (house) link();
    }

    private void climb() {
        stair.climb(this::room);
        int y = floors[floors.length - 1];
        // The lamp's pillar stands in the watch room, with the ladder up its side.
        for (int h = y; h < deck; h++) {
            m.set(cx, h, 0, "polished_andesite");
            m.set(cx - 1, h, 0, "ladder", "facing", "west");
        }
        if (!furnish) return;
        stair.put(cx + 1, y, 1, "barrel", "facing", "up");
        stair.put(cx + 1, y + 1, 1, "candle", "candles", "3", "lit", "true");
        stair.put(cx + 1, y, -1, "cartography_table");
    }

    private void room(int i, int y) {
        stair.put(cx, floors[i + 1] - 2, 0, "lantern", "hanging", "true");
        if (!furnish) return;
        if (in < 3) {
            // No more than a store in a corner of a narrow shaft, so as not to block the way round.
            stair.put(cx + 1, y, 1, "barrel", "facing", "up");
        } else if (i == 0) {
            stair.put(cx + 1, y, 1, "barrel", "facing", "up");
            stair.put(cx + 1, y + 1, 1, "barrel", "facing", "west");
            stair.put(cx + 1, y, 0, "barrel", "facing", "up");
        } else switch (i % 3) {
            case 1 -> {
                stair.put(cx, y, 1, "red_bed", "part", "foot", "facing", "east");
                stair.put(cx + 1, y, 1, "red_bed", "part", "head", "facing", "east");
                stair.put(cx + 1, y, 0, "barrel", "facing", "up");
            }
            case 2 -> {
                stair.put(cx, y, 0, "spruce_slab", "type", "top");
                stair.put(cx + 1, y, 0, "spruce_stairs", "facing", "east", "half", "bottom");
                stair.put(cx - 1, y, 0, "spruce_stairs", "facing", "west", "half", "bottom");
                stair.put(cx + 1, y, 1, "bookshelf");
            }
            default -> {
                stair.put(cx + 1, y, -1, "barrel", "facing", "up");
                stair.put(cx + 1, y, 0, "cauldron");
                stair.put(cx + 1, y, 1, "barrel", "facing", "up");
                stair.put(cx + 1, y + 1, 1, "barrel", "facing", "west");
            }
        }
    }

    // ---- shape ----------------------------------------------------------------------------------

    private static boolean disc(int dx, int dz, double r) {
        return dx * dx + dz * dz <= (r + 0.4) * (r + 0.4);
    }

    /** In the disc, with some of the four cells beside it outside. */
    private static boolean rim(int dx, int dz, double r) {
        return disc(dx, dz, r) && !(disc(dx + 1, dz, r) && disc(dx - 1, dz, r) && disc(dx, dz + 1, r) && disc(dx, dz - 1, r));
    }

    /** Sweeps in quickly from the foot, then climbs almost straight. */
    private double radius(int y) {
        double t = Math.max(0, Math.min(1, y / (double) (deck - 4)));
        return neck + (foot - neck) * Math.pow(1 - t, 1.7);
    }

    private boolean shaft(int dx, int dz) {
        return Math.abs(dx) <= in && Math.abs(dz) <= in;
    }

    private static String inward(int dx, int dz) {
        return Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
    }

    /** How far the masonry reaches along an axis from the middle, {@code a} to one side. */
    private int reach(int y, int a) {
        int k = 0;
        while (disc(k + 1, a, radius(y))) k++;
        return k;
    }

    // ---- tower ----------------------------------------------------------------------------------

    private void skin(int x, int y, int z) {
        int dx = x - cx;
        boolean mark = switch (paint) {
            case WHITE, STONE -> false;
            case RED_BANDS, BLACK_BANDS -> {
                int bands = Math.max(3, (int) Math.round(deck / 7.5)) | 1;
                yield (Math.min(bands - 1, y * bands / (deck - 3)) & 1) == 1;
            }
            case SPIRAL -> {
                double turn = Math.atan2(z, dx) / (2 * Math.PI) + y / 18.0;
                yield (turn * 2 % 1 + 1) % 1 < 0.5;
            }
        };
        if (paint == Params.LighthousePaint.STONE) m.set(x, y, z, s.wall.block(seed, x, y, z, 0));
        else if (mark) m.set(x, y, z, paint == Params.LighthousePaint.BLACK_BANDS ? "black_concrete" : "red_concrete");
        else m.set(x, y, z, WHITE.block(seed, x, y, z, 0));
    }

    private void tower() {
        for (int y = -1; y < deck - 1; y++) {
            double r = radius(Math.max(0, y));
            for (int dx = -foot; dx <= foot; dx++) for (int dz = -foot; dz <= foot; dz++) {
                if (!disc(dx, dz, r)) continue;
                int x = cx + dx;
                if (y < 0) m.set(x, y, dz, "polished_andesite");
                else if (shaft(dx, dz)) m.clear(x, y, dz);
                // Rough stone behind the painted face.
                else if (rim(dx, dz, r) || rim(dx, dz, r - 1)) skin(x, y, dz);
                else m.set(x, y, dz, "stone_bricks");
            }
        }
        for (int i = 1; i < floors.length; i++)
            for (int dx = -in; dx <= in; dx++) for (int dz = -in; dz <= in; dz++) m.set(cx + dx, floors[i] - 1, dz, s.timber);
    }

    private void plinth() {
        for (int dx = -foot - 1; dx <= foot + 1; dx++) for (int dz = -foot - 1; dz <= foot + 1; dz++) {
            if (!disc(dx, dz, foot + 1) || disc(dx, dz, radius(1))) continue;
            m.setIfAir(cx + dx, 0, dz, "stone_bricks");
            if (disc(dx, dz, foot)) m.setIfAir(cx + dx, 1, dz, "stone_brick_slab", "type", "bottom");
        }
    }

    /** Two small lights to a floor, by turns to the sea and land and to the sides; four in the watch room. */
    private void windows(int i) {
        boolean watch = i == floors.length - 1;
        for (int side = 0; side < 4; side++) {
            if (!watch && side % 2 != i % 2) continue;
            int ux = side == 0 ? -1 : side == 2 ? 1 : 0, uz = side == 1 ? 1 : side == 3 ? -1 : 0;
            int sill = floors[i] + (watch ? 1 : 2);
            // Not over the door, nor into the keeper's roof.
            if (i == 0 && side == 0 || house && side == 1 && sill < 14) continue;
            for (int y = sill - 1; y <= sill + 2; y++) for (int a = -1; a <= 1; a++) {
                int k = reach(y, a);
                boolean glass = a == 0 && (y == sill || y == sill + 1);
                int x = cx + ux * k + uz * a, z = uz * k + ux * a;
                if (glass) {
                    for (int j = in + 1; j < k; j++) m.clear(cx + ux * j, y, uz * j);
                    m.set(x, y, z, "glass_pane");
                } else if (y > sill - 1 && (a != 0 || y == sill + 2)) m.set(x, y, z, "stone_bricks");
            }
            int k = reach(sill + 2, 0) + 1;
            m.stairs(cx + ux * k, sill + 2, uz * k, "stone_brick_stairs", inward(ux, uz), true);
        }
    }

    private void gallery() {
        int out = neck + 2;
        for (int dx = -out; dx <= out; dx++) for (int dz = -out; dz <= out; dz++) {
            int x = cx + dx;
            if (!disc(dx, dz, out)) continue;
            m.set(x, deck - 1, dz, disc(dx, dz, out - 1) ? "polished_deepslate" : IRON + "s");
            if (rim(dx, dz, out)) m.set(x, deck, dz, "iron_bars");
            else if (!disc(dx, dz, neck)) m.stairs(x, deck - 2, dz, IRON + "_stairs", inward(dx, dz), true);
            if (!disc(dx, dz, neck) && disc(dx, dz, neck + 1)) {
                m.set(x, deck - 2, dz, IRON + "s");
                m.stairs(x, deck - 3, dz, IRON + "_stairs", inward(dx, dz), true);
            }
        }
    }

    /** Eight sides of glass on a low wall round the lamp, under a dome. */
    private void lantern() {
        boolean lit = p.get(Params.LIGHTING) != Params.Lighting.NONE;
        int head = deck + 5;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            if (!rim(dx, dz, 3)) continue;
            boolean mullion = Math.abs(dx) == Math.abs(dz);
            m.set(cx + dx, deck, dz, IRON + "s");
            for (int y = deck + 1; y < head; y++) m.set(cx + dx, y, dz, mullion ? IRON + "s" : "glass");
        }
        String dome = switch (paint) {
            case RED_BANDS, SPIRAL -> "red_concrete";
            case BLACK_BANDS -> IRON;
            case WHITE, STONE -> "waxed_oxidized_cut_copper";
        };
        String full = dome.equals(IRON) ? IRON + "s" : dome;
        int[] r = {4, 3, 3, 2, 1};
        for (int i = 0; i < r.length; i++) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            if (!disc(dx, dz, r[i])) continue;
            int x = cx + dx, y = head + i;
            if (!rim(dx, dz, r[i]) || i == 1) {
                if (i != 1 || rim(dx, dz, 3)) m.set(x, y, dz, full);
            } else m.stairs(x, y, dz, dome + "_stairs", inward(dx, dz), false);
        }
        int y = head + r.length;
        m.set(cx, y - 1, 0, full);
        m.set(cx, y, 0, IRON + "_wall");
        m.set(cx, y + 1, 0, "lightning_rod", "facing", "up");
        // The lamp, behind a cage of bars.
        m.set(cx, deck, 0, "polished_andesite");
        m.set(cx, deck + 1, 0, "polished_andesite");
        for (int k = 2; k <= 3; k++) m.set(cx, deck + k, 0, lit ? "ochre_froglight" : "coal_block");
        m.set(cx, deck + 4, 0, "iron_chain", "axis", "y");
        for (int[] d : new int[][]{{1, 0}, {0, 1}, {0, -1}}) for (int k = 2; k <= 3; k++) m.set(cx + d[0], deck + k, d[1], "iron_bars");
        // Out to the gallery.
        m.set(cx - 3, deck, 0, "spruce_door", "facing", "west", "half", "lower");
        m.set(cx - 3, deck + 1, 0, "spruce_door", "facing", "west", "half", "upper");
        m.clear(cx - 1, deck, 0);
        m.clear(cx - 1, deck + 1, 0);
    }

    // ---- ways in --------------------------------------------------------------------------------

    /** A gabled stone porch on the west, and a passage through the thickness of the wall. */
    private void entrance() {
        int back = cx - in - 1;
        for (int x = 0; x <= back; x++) for (int z = -2; z <= 2; z++) {
            int a = Math.abs(z), top = 5 - a;
            m.set(x, -1, z, "polished_andesite");
            boolean clear = a <= 1 && x > 0;
            for (int y = 0; y <= top; y++) {
                if (clear && y < 3) m.clear(x, y, z);
                else if (m.air(x, y, z) || x < 3) m.set(x, y, z, x == 0 && (a == 1 && y < 3 || a == 0 && y == 2) ? "polished_andesite" : "stone_bricks");
            }
            if (x > 3) continue;
            if (a == 0) m.setIfAir(x, top + 1, z, "deepslate_tile_slab", "type", "bottom");
            else m.setIfAir(x, top + 1, z, "deepslate_tile_stairs", "facing", z < 0 ? "south" : "north", "half", "bottom");
        }
        m.set(0, 0, 0, "spruce_door", "facing", "west", "half", "lower");
        m.set(0, 1, 0, "spruce_door", "facing", "west", "half", "upper");
        m.set(2, 2, 0, "lantern", "hanging", "true");
    }

    /** From the foot of the stair into the keeper's house. */
    private void link() {
        int end = reach(0, 0);
        for (int z = in + 1; z <= end; z++) for (int y = 0; y <= 2; y++) {
            m.clear(cx, y, z);
            m.set(cx, -1, z, "polished_andesite");
        }
        m.set(cx, 2, end, "stone_bricks");
        m.set(cx, 0, end, "spruce_door", "facing", "north", "half", "lower");
        m.set(cx, 1, end, "spruce_door", "facing", "north", "half", "upper");
    }
}
