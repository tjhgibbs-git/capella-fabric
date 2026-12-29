package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

/** What the halls of a {@link BoatHall} hold: hulls, spars and stores, skiffs, tackle, light. */
final class BoatHallFittings {
    private final BoatHall b;
    private final Mason m;
    private final Style s;
    private final Goods goods;
    private final int q;

    BoatHallFittings(BoatHall b) {
        this.b = b;
        m = b.m;
        s = b.s;
        q = b.q;
        goods = new Goods(b);
    }

    void fill() {
        for (int i = 0; i < b.n; i++) {
            switch (b.use(i)) {
                case HULL -> hull(i);
                case STORES -> {
                    if (b.furnish) stores(i);
                }
                case WATER -> {
                    footbridge(i);
                    if (b.furnish) skiffs(i);
                }
            }
            if (b.furnish) {
                quays(i);
                galleries(i);
            }
            if (b.crane) tackle(i);
            lights(i);
        }
        front();
    }

    private void hull(int i) {
        int zc = b.centre(i), beam = 2 * b.c - 1, room = b.b - 2 - (b.head + 2);
        boolean slip = b.slip(i);
        int length = Math.min(room, beam * 5), gallery = b.level[1];
        // On the slip the deck comes level with the gallery; afloat, as near the quay as she will float.
        int free = Math.max(2, Math.min(5, q)), draught = b.c >= 4 ? 3 : 2;
        if (slip) {
            int deep = gallery - q - 1;
            draught = deep * 2 / 5;
            free = deep - draught;
        }
        HullLines lines = new HullLines(length, beam, draught, free);
        int stern = b.head + 2 + (room - length) / 2;
        Stocks ship = new Stocks(b, lines, stern, 1, zc, slip ? q + 1 : -draught, !slip);
        ship.ceiling = b.base - 2;
        ship.build(b.p.get(Params.HULL_STAGE));
        int mid = stern + length / 2;
        if (slip) {
            blocks(ship, zc);
            if (b.p.get(Params.HULL_STAGE) != Params.HullStage.KEEL) for (int side : new int[]{-1, 1}) {
                int x = mid + side * length / 6 - 1;
                open(x, 2, zc + side * b.edge, gallery);
                ship.brow(x, 2, side, b.edge, gallery);
            }
            return;
        }
        for (int side : new int[]{-1, 1}) gangway(ship, mid + side * length / 6 - 1, zc, side, free);
        if (b.furnish) benches(ship, zc, free);
    }

    /** Takes the rail away where a plank goes over. */
    private void open(int x, int width, int z, int y) {
        for (int k = 0; k < width; k++) m.clear(x + k, y, z);
    }

    /** A brow from the quay to a hull afloat; if the quay is much higher, steps go down to it in the quay's edge. */
    private void gangway(Stocks ship, int x, int zc, int side, int deck) {
        int z = zc + side * (b.c + 1), drop = q - deck;
        if (drop == 0) {
            ship.brow(x, 2, side, b.c + 1, q);
            return;
        }
        if (drop < 0) {
            // She floats a block over a low quay: a step up on to the plank.
            if (drop == -1) for (int k = 0; k < 2; k++) m.stairs(x + k, q, z, s.timberStairs, side < 0 ? "south" : "north", false);
            ship.brow(x, 2, side, b.c + 1, deck);
            return;
        }
        for (int k = 0; k <= drop + 1; k++) {
            int cx = x + 1 - k, level = Math.max(deck, q - 1 - k + 1);
            for (int y = deck; y < q + 2; y++) if (y >= level) m.clear(cx, y, z);
            b.trim(cx, level - 1, z);
        }
        for (int k = 0; k < drop; k++) {
            int cx = x + 2 + drop - 1 - k;
            for (int y = q - 1 - k; y < q; y++) m.clear(cx, y, z);
            m.stairs(cx, q - 1 - k, z, s.plinth.stairs(b.seed, cx, q, z, 0), "east", false);
        }
        for (int cx = x - drop; cx < x; cx++) {
            // The rest of the edge stays as it was.
            for (int y = deck - 1; y < q; y++) b.trim(cx, y, z);
        }
        for (int y = deck; y < q; y++) for (int cx = x; cx <= x + 1; cx++) m.clear(cx, y, z);
        ship.brow(x, 2, side, b.c + 1, deck);
    }

    /** Rowing benches either side of a gangway, for a hull that is wide enough to have one. */
    private void benches(Stocks ship, int zc, int deck) {
        HullLines h = ship.lines;
        for (int st = h.length / 5; st < h.length * 3 / 4; st += 2) for (int side : new int[]{-1, 1}) for (int o = 2; o < h.half(st, deck - 1); o++) {
            int x = ship.x(st), z = zc + side * o;
            if (m.air(x, deck, z) && !m.air(x, deck - 1, z) && m.air(x, deck + 1, z) && h.sheer(st) == 0 && m.air(x - 1, deck, z)) m.slab(x, deck, z, b.hullSlab, false);
        }
    }

    /** Keel blocks and bilge shores under a hull on the slip. */
    private void blocks(Stocks ship, int zc) {
        for (int st = 1; st < ship.lines.length; st += 3) {
            int x = ship.x(st);
            int[] at = ship.half(st, 1) >= 3 ? new int[]{0, -ship.half(st, 1) + 1, ship.half(st, 1) - 1} : new int[]{0};
            for (int o : at) {
                int top = q + 1;
                while (top < q + 6 && m.air(x, top, zc + o)) top++;
                if (m.air(x, top, zc + o)) continue;
                for (int y = top - 1; y >= -8 && m.air(x, y, zc + o); y--) b.log(x, y, zc + o, o == 0 ? "z" : "y");
            }
        }
    }

    // ---- Stores and small craft ---------------------------------------------------------------

    /** Masts and spars in long stacks down the middle, the rest in bays either side: lanes that cross and cover to use. */
    private void stores(int i) {
        int zc = b.centre(i), x0 = b.head, x1 = b.b - 6;
        for (int x = x0; x + 9 <= x1; x += 13) {
            int len = Math.min(11, x1 - x);
            double draw = b.chance("spars", x, i, 0);
            goods.timber(x, x + len - 1, zc - 2, zc, q, draw < 0.5 ? 3 : 2, b.hullLog, "x");
            if (b.c >= 4) goods.timber(x + 2, x + len, zc + 2, zc + 3, q, draw < 0.5 ? 1 : 2, s.timberLog, "x");
        }
        if (b.hw >= 8) for (int k = 1; k + 1 < b.bays; k++) for (int side : new int[]{-1, 1}) {
            double draw = b.chance("stores", k, i, side);
            if (draw < 0.25) continue;
            int o0 = b.c + 2, o1 = Math.min(o0 + 1, b.wallLane - b.flightWidth - 1), x = b.line(k) + 2;
            if (o1 < o0) continue;
            goods.any((draw * 7) % 1, x, x + 2 + (int) (draw * 10) % 2, zc + Math.min(side * o0, side * o1), zc + Math.max(side * o0, side * o1), q, draw > 0.6 ? 2 : 1);
        }
    }

    /** A crossing at gallery height where there is no hull to walk over, half way down the hall. */
    private void footbridge(int i) {
        if (b.b - b.head < 14) return;
        int zc = b.centre(i), x = b.line(b.bays / 2 + 1) - 1, y = b.level[1];
        for (int dx = -1; dx <= 3; dx++) for (int o = -b.edge; o <= b.edge; o++) {
            boolean rail = dx == -1 || dx == 3, end = Math.abs(o) == b.edge;
            if (end) {
                if (!rail) m.clear(x + dx, y, zc + o);
                continue;
            }
            if (rail) b.log(x + dx, y - 1, zc + o, "z");
            else b.plank(x + dx, y - 1, zc + o);
            if (rail) b.fence(x + dx, y, zc + o);
        }
        for (int side : new int[]{-1, 1}) m.set(x + (side < 0 ? -1 : 3), y + 1, zc + side * (b.edge - 1), "minecraft:lantern", "hanging", "false");
        // Struts to the gallery posts keep so long a span honest.
        for (int side : new int[]{-1, 1}) for (int dx : new int[]{-1, 3}) {
            m.stairs(x + dx, y - 2, zc + side * (b.edge - 1), s.timberStairs, side < 0 ? "north" : "south", true);
        }
    }

    private void skiffs(int i) {
        int zc = b.centre(i);
        for (int k = 0; k < (b.b - b.head) / 12; k++) {
            int x = b.head + 3 + k * 12, z = zc + (k % 2 == 0 ? -1 : 1) * Math.max(0, b.c - 2);
            if (b.chance("skiff", k, i, 0) < 0.25) continue;
            skiff(x, z);
        }
    }

    /** A pulling boat, seven blocks by three. */
    private void skiff(int x, int z) {
        for (int dx = 0; dx <= 6; dx++) for (int dz = -1; dz <= 1; dz++) {
            boolean end = dx == 0 || dx == 6;
            if (end && dz != 0) continue;
            m.set(x + dx, -1, z + dz, b.hull);
            if (end) m.slab(x + dx, 0, z, b.hullSlab, false);
            else if (dz != 0) m.set(x + dx, 0, z + dz, b.hullSlab.replace("_slab", "_trapdoor"), "facing", dz < 0 ? "south" : "north", "open", "true", "half", "bottom");
        }
        for (int dx : new int[]{2, 4}) m.slab(x + dx, 0, z, b.hullSlab, false);
    }

    /** Benches, racks and coils against the outer walls and round the head of the berth. */
    private void quays(int i) {
        int zc = b.centre(i);
        for (int side : new int[]{-1, 1}) {
            boolean outer = side < 0 ? i == 0 : i == b.n - 1;
            if (!outer) continue;
            for (int k = 0; k < b.bays; k++) {
                int x = b.line(k) + 2, z = zc + side * b.hw;
                double draw = b.chance("bench", k, i, side);
                if (flightAt(x, side) || flightAt(x + b.bay - 4, side) || draw < 0.2) continue;
                for (int dx = 0; dx <= b.bay - 4; dx++) {
                    if (draw < 0.45) {
                        // Oars stood in a rack.
                        b.fence(x + dx, q, z);
                        b.fence(x + dx, q + 1, z);
                    } else if (draw < 0.7) {
                        if (dx == 0) m.set(x, q, z, "minecraft:fletching_table");
                        else if (dx == b.bay - 4) m.set(x + dx, q, z, "minecraft:crafting_table");
                        else m.slab(x + dx, q, z, s.timberSlab, true);
                    } else if (dx % 2 == 0) goods.coil(x + dx, z, q);
                    else m.set(x + dx, q, z, "minecraft:barrel", "facing", "up");
                }
            }
        }
    }

    /**
     * What a yard keeps out of the wet: cordage, canvas and small timber along the outer walls of the galleries, and in
     * the arches between halls now and then. Always one lane at the least is left clear.
     */
    private void galleries(int i) {
        int zc = b.centre(i), deep = b.wallLane - b.edge >= 4 ? 2 : 1;
        for (int t = 1; t + 1 < b.level.length; t++) for (int side : new int[]{-1, 1}) for (int k = 0; k < b.bays; k++) {
            int y = b.level[t], x0 = b.line(k) + 2, x1 = b.line(k + 1) - 2;
            double draw = b.chance("gallery", k + 31 * t, i, side);
            if (draw < 0.3) continue;
            int za = zc + side * (b.wallLane - deep + 1), zb = zc + side * b.wallLane, z0 = Math.min(za, zb), z1 = Math.max(za, zb), rail = zc + side * b.edge;
            while (x0 <= x1 && !free(x0, z0, z1, y, rail)) x0++;
            while (x1 >= x0 && !free(x1, z0, z1, y, rail)) x1--;
            // An arch through to the next hall stays open.
            if (side < 0 ? i > 0 : i < b.n - 1) x1 = Math.min(x1, x0 + 2);
            if (x1 - x0 < 1) continue;
            boolean all = true;
            for (int x = x0; x <= x1; x++) all &= free(x, z0, z1, y, rail);
            if (!all) continue;
            if (draw < 0.45) goods.timber(x0, x1, z0, z1, y, 1, b.hullLog, "x");
            else if (draw < 0.6) for (int x = x0; x <= x1; x += 2) goods.coil(x, zb, y);
            else if (draw < 0.75) for (int x = x0; x <= x1; x++) m.set(x, y, zb, x % 3 == 0 ? "minecraft:loom" : "minecraft:white_wool");
            else goods.any((draw * 13) % 1, x0, Math.min(x1, x0 + 2), z0, z1, y, 1);
        }
    }

    /** Boards underfoot, nothing on them, no stair within a step, and a clear lane from there to the rail. */
    private boolean free(int x, int z0, int z1, int y, int rail) {
        for (int dx = -1; dx <= 1; dx++) for (int z = z0 - 1; z <= z1 + 1; z++) for (int v = y; v < y + 2; v++) if (m.is(x + dx, v, z, s.timberStairs)) return false;
        for (int z = rail < z0 ? rail + 1 : z0; z <= (rail < z0 ? z1 : rail - 1); z++) {
            if (!m.air(x, y, z) || !m.air(x, y + 1, z)) return false;
            for (int dx = -1; dx <= 1; dx++) if (m.air(x + dx, y - 1, z)) return false;
        }
        return true;
    }

    private boolean flightAt(int x, int side) {
        int rise = b.level[1] - q;
        return side < 0 ? x >= b.a + 4 && x <= b.a + 6 + rise : x <= b.b - 2 && x >= b.b - 4 - rise;
    }

    /** A runner slung under the ties the length of the berth, and a fall from it with a load on the hook. */
    private void tackle(int i) {
        int z = b.centre(i) + (b.c >= 3 ? 2 : 1), y = b.base - 2, x0 = b.line(1), x1 = b.line(b.bays - 1);
        for (int x = x0; x <= x1; x++) if (m.air(x, y, z)) b.log(x, y, z, "x");
        int mid = (x0 + x1) / 2 + 1, low = b.level[1] + (b.h >= 14 ? 4 : 2);
        if (low >= y) return;
        for (int k = 0; k < x1 - x0; k++) {
            int x = mid + (k % 2 == 0 ? k / 2 : -k / 2 - 1);
            boolean clear = x > x0 && x < x1;
            for (int v = low - 1; v < y; v++) clear &= m.air(x, v, z);
            if (!clear) continue;
            for (int v = low + 1; v < y; v++) b.chain(x, v, z);
            m.set(x, low, z, "minecraft:polished_deepslate_wall");
            return;
        }
    }

    private void lights(int i) {
        int zc = b.centre(i);
        for (int k = 0; k < b.bays; k++) for (int side : new int[]{-1, 1}) {
            if ((k + (side > 0 ? 1 : 0)) % 2 == 0) continue;
            for (int t = 1; t + 1 < b.level.length; t++) {
                int x = b.line(k) + b.bay / 2, z = zc + side * (b.edge + 1), y = b.level[t] - 1;
                b.lantern(x, y - 1, z);
            }
        }
        for (int k = 1; k < b.bays; k += 3) for (int side : new int[]{-1, 1}) {
            int x = b.line(k), z = zc + side * Math.max(1, b.hw / 2);
            if (m.air(x, b.base - 2, z) && Yard.carries(m, x, b.base - 1, z) && b.h >= 12) b.hang(x, b.base - 1, z, 2);
        }
        // The ways are lit where one has to find them: at the foot of every flight, inside both doors, and by the gate.
        for (int t = 1; t + 1 < b.level.length; t++) for (int side : new int[]{-1, 1}) {
            boolean landward = (t % 2 == 1) == (side < 0);
            int y = b.level[t] - 2;
            b.lantern(landward ? b.a + 3 : b.b - 2, y, zc + side * (b.wallLane - b.flightWidth));
            if (t == 1) {
                b.lantern(b.a + 2, y, zc + side * Math.max(1, b.c - 1));
                b.lantern(b.b - 2, y, zc + side * (b.edge + 1));
            }
        }
    }

    // ---- The quay in front --------------------------------------------------------------------

    private void front() {
        int apron = b.l - 1 - b.b, x = b.b + apron - 1;
        for (int i = 0; i < b.n; i++) for (int side : new int[]{-1, 1}) {
            if (b.use(i) == BoatHall.Use.STORES) continue;
            if (b.hw >= 7) HarbourKit.bollard(m, s, x, q, b.centre(i) + side * (b.c + 2));
            else if (side < 0) HarbourKit.bollard(m, s, x, q, b.centre(i) - b.c - 1);
        }
        for (int i = 0; i <= b.n; i++) b.lamp(x, q, b.wallLine(i));
        if (!b.crane || apron < 7 || b.hw < 7) return;
        int line = b.n / 2, z = b.wallLine(line) + (line == 0 ? -1 : 0), cx = x - 4;
        // The jib swings over the nearer berth.
        HarbourKit.crane(m, s, cx, q, z, "south", Math.min(b.h - 2, 10), Math.min(b.hw, 9));
    }
}
