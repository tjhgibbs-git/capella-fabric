package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.small.Courtyard.Spot;

/**
 * What stands along the outer wall of a {@link Courtyard}'s walks, a bay at a time. The ground floor follows the
 * monks' use: benches by the door, the washing trough on the south side by the refectory, desks on the north where
 * the light is, books by the chapter house on the east. Upstairs come beds, then workrooms, then stores, and the loft
 * keeps what nobody else has room for. The walk always stays clear past it.
 */
final class CourtyardFittings {
    private enum Use { BENCH, WASH, DESK, BOOKS, BED, WORK, STORE, CHEST }

    private final Courtyard c;
    private final Mason m;
    private final Style s;

    CourtyardFittings(Courtyard c) {
        this.c = c;
        m = c.m;
        s = c.s;
    }

    void furnish() {
        int last = c.terrace ? c.floors - 1 : c.floors;
        for (int f = 0; f <= last; f++) for (int x = 0; x <= 2 * c.hx; x++) for (int z = (int) -c.hz; z <= c.hz; z++) place(x, z, f, f == c.floors);
    }

    private void place(int x, int z, int floor, boolean loft) {
        Spot q = c.spot(x, z);
        if (q.d() < q.t() || q.d() >= q.t() + 1 || c.kept(x, z, floor)) return;
        int y = floor * c.h;
        String out = Courtyard.outward(q), in = Courtyard.inward(q);
        int[] o = step(out);
        Spot behind = c.spot(x + o[0], z + o[1]);
        if (behind.d() >= behind.t() || !free(x, y, z) || m.air(x, y - 1, z)) return;
        if (Math.abs(q.u()) > q.half() + 1) {
            corner(q, x, y, z, floor, loft);
            return;
        }
        // Downstairs things stand under the windows, between the ribs; in the loft between its slits instead.
        double[] ps = c.piers(q);
        double a = Math.abs(q.u());
        int bay = -1;
        double mid = 0;
        if (loft) {
            for (int k = 0; k < ps.length - 1; k++) if (Math.abs(a - ps[k]) < 1.5) {
                bay = k;
                mid = ps[k];
            }
        } else if (a < ps[0]) bay = 0;
        else for (int k = 0; k + 1 < ps.length; k++) if (a > ps[k] && a < ps[k + 1]) {
            bay = k + 1;
            mid = Math.rint((ps[k] + ps[k + 1]) / 2);
        }
        if (bay < 0) return;
        Use use = use(out, floor, bay, loft);
        int off = (int) Math.round(a - mid);
        // A slanting wall has room for two things a bay.
        if (q.t() > 1.05) {
            if (q.on(mid) || q.on(-mid)) single(use, x, y, z, in, out);
            else if (q.on(mid + 1) || q.on(-mid - 1)) beside(use, x, y, z, in, out);
            return;
        }
        if (Math.abs(off) <= 1) bay(use, off, q, x, y, z, in, out, bay);
    }

    private static Use use(String out, int floor, int bay, boolean loft) {
        if (loft) return switch (Math.floorMod(bay * 3 + out.charAt(0), 4)) {
            case 0 -> Use.BOOKS;
            case 1 -> Use.STORE;
            case 2 -> Use.CHEST;
            default -> Use.DESK;
        };
        boolean odd = bay % 2 == 1;
        return switch (floor) {
            case 0 -> switch (out) {
                case "south" -> odd || bay == 0 ? Use.WASH : Use.BENCH;
                case "north" -> bay % 3 == 2 ? Use.BOOKS : Use.DESK;
                case "east" -> odd ? Use.BOOKS : Use.BENCH;
                default -> Use.BENCH;
            };
            case 1 -> bay % 3 == 2 ? Use.CHEST : Use.BED;
            case 2 -> odd ? Use.WORK : Use.BOOKS;
            default -> odd ? Use.STORE : Use.WORK;
        };
    }

    private void bay(Use use, int off, Spot q, int x, int y, int z, String in, String out, int bay) {
        boolean middle = off == 0;
        switch (use) {
            case BENCH -> m.stairs(x, y, z, s.timberStairs, out, false);
            case WASH -> m.set(x, y, z, "minecraft:water_cauldron", "level", "3");
            case DESK -> {
                if (middle) m.set(x, y, z, "minecraft:lectern", "facing", in);
                else shelf(x, y, z, 1);
            }
            case BOOKS -> {
                if (!middle) shelf(x, y, z, 2);
                else m.set(x, y, z, "minecraft:chest", "facing", in);
            }
            case BED -> bed(off, x, y, z, in);
            case CHEST -> {
                if (middle) m.set(x, y, z, "minecraft:chest", "facing", in);
                else {
                    m.set(x, y, z, "minecraft:barrel", "facing", "up");
                    if (off > 0) candle(x, y + 1, z, 2);
                }
            }
            case WORK -> {
                String[] tools = bay % 4 < 2 ? new String[]{"loom", "crafting_table", "barrel"} : new String[]{"stonecutter", "smithing_table", "barrel"};
                String t = tools[off + 1];
                if (t.equals("barrel")) m.set(x, y, z, "minecraft:barrel", "facing", "up");
                else if (t.equals("loom") || t.equals("stonecutter")) m.set(x, y, z, "minecraft:" + t, "facing", in);
                else {
                    m.set(x, y, z, "minecraft:" + t);
                    candle(x, y + 1, z, 1);
                }
            }
            case STORE -> {
                m.set(x, y, z, "minecraft:barrel", "facing", middle ? "up" : in);
                if (off < 1 && m.air(x, y + 2, z)) m.set(x, y + 1, z, "minecraft:barrel", "facing", in);
            }
        }
    }

    /** One bed along the wall with its head at the middle of the bay, and a locker with a candle past it. */
    private void bed(int off, int x, int y, int z, String in) {
        if (off == 1) {
            m.set(x, y, z, "minecraft:barrel", "facing", "up");
            candle(x, y + 1, z, 1);
            return;
        }
        if (off != 0) return;
        boolean alongZ = in.equals("east") || in.equals("west");
        for (int e = -1; e <= 1; e += 2) {
            int fx = alongZ ? x : x + e, fz = alongZ ? z + e : z;
            Spot f = c.spot(fx, fz);
            // The foot goes on the side away from the locker; in the middle bay there is one on each side of nothing.
            if (Math.abs(f.u()) > Math.abs(c.spot(x, z).u()) && !c.spot(x, z).on(0) || !free(fx, y, fz) || c.kept(fx, fz, y / c.h)) continue;
            String facing = Mason.dir(x - fx, z - fz), bed = s.carpet.replace("_carpet", "_bed");
            m.set(fx, y, fz, bed, "part", "foot", "facing", facing);
            m.set(x, y, z, bed, "part", "head", "facing", facing);
            return;
        }
    }

    private void single(Use use, int x, int y, int z, String in, String out) {
        switch (use) {
            case BENCH -> m.stairs(x, y, z, s.timberStairs, out, false);
            case WASH -> m.set(x, y, z, "minecraft:water_cauldron", "level", "3");
            case DESK -> m.set(x, y, z, "minecraft:lectern", "facing", in);
            case BOOKS -> shelf(x, y, z, 2);
            case BED, CHEST -> m.set(x, y, z, "minecraft:chest", "facing", in);
            case WORK -> {
                m.set(x, y, z, "minecraft:crafting_table");
                candle(x, y + 1, z, 1);
            }
            case STORE -> m.set(x, y, z, "minecraft:barrel", "facing", "up");
        }
    }

    /** What goes with it. */
    private void beside(Use use, int x, int y, int z, String in, String out) {
        switch (use) {
            case BENCH, WASH -> single(use, x, y, z, in, out);
            case DESK -> shelf(x, y, z, 1);
            case WORK -> m.set(x, y, z, "minecraft:loom", "facing", in);
            default -> {
                m.set(x, y, z, "minecraft:barrel", "facing", "up");
                candle(x, y + 1, z, 2);
            }
        }
    }

    /** The far corners of a square court: a lamp on a pedestal below, stores above. */
    private void corner(Spot q, int x, int y, int z, int floor, boolean loft) {
        double side = Math.max(c.hx - Math.abs(x - c.cx), c.hz - Math.abs(z));
        if (q.t() > 1.05 || side > 1.5) return;
        if (floor == 0) {
            m.set(x, y, z, s.trim.block(c.seed, x, y, z, 0));
            m.set(x, y + 1, z, "minecraft:lantern", "hanging", "false");
        } else {
            m.set(x, y, z, "minecraft:barrel", "facing", "up");
            if (loft) m.set(x, y + 1, z, "minecraft:lantern", "hanging", "false");
            else candle(x, y + 1, z, 3);
        }
    }

    private void shelf(int x, int y, int z, int high) {
        for (int i = 0; i < high; i++) m.set(x, y + i, z, "minecraft:bookshelf");
        if (high == 1) candle(x, y + 1, z, 2);
    }

    private void candle(int x, int y, int z, int n) {
        if (m.air(x, y, z)) m.set(x, y, z, "minecraft:candle", "candles", Integer.toString(n), "lit", "true");
    }

    private boolean free(int x, int y, int z) {
        return m.air(x, y, z) && m.air(x, y + 1, z);
    }

    private static int[] step(String dir) {
        return switch (dir) {
            case "east" -> new int[]{1, 0};
            case "west" -> new int[]{-1, 0};
            case "south" -> new int[]{0, 1};
            default -> new int[]{0, -1};
        };
    }
}
