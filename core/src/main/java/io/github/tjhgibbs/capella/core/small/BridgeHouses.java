package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * A pair of timber-framed houses facing each other over the road, as they stood on old London Bridge and the Krämerbrücke:
 * a shop below, a chamber above, and a room across the street that joins the two. Their backs hang out over the river on
 * brackets either side of a pier. Each has its own stair, so the upper floor is a way round whatever holds the street.
 * Stairs climb by half blocks two wide, which can be walked at all sixteen headings. Built level in the bridge's frame.
 */
final class BridgeHouses {
    /** From the front wall to the back wall, and from the ground floor to the one above. */
    private static final int DEEP = 6, RISE = 4;
    private static final String[] PLASTER = {"minecraft:calcite", "minecraft:smooth_sandstone", "minecraft:white_terracotta", "minecraft:birch_planks"};

    private final GothicBridge b;
    private final Mason m;
    private final Style s;
    private final boolean square, furnished;
    /** Houses run from a for {@code len} blocks; {@code on} rows of each stand on the deck. */
    private final int a, len, on, n, jetty, ground, upper, lo, hi;
    private final int street;

    /** The side being built: -1 north of the road, 1 south of it, whose plan is the other's turned half round. */
    private int side;
    private String plaster;

    BridgeHouses(GothicBridge b, Mason level, int from, int to, int n, boolean square) {
        this.b = b;
        m = level;
        s = b.s;
        this.n = n;
        this.square = square;
        furnished = b.p.bool(Params.FURNISHINGS);
        int width = to - from + 1;
        len = (b.l < 33 ? 11 : 13) + (width + 1) % 2;
        a = from - (len - width) / 2;
        street = street(b.w);
        on = (b.w - street) / 2;
        jetty = street >= 5 ? 1 : 0;
        // Rather half a step up at the door than a low head under the room over the street.
        ground = Math.ceilDiv(b.halfRise((from + to) / 2), 2);
        upper = ground + RISE;
        lo = (len - 5) / 2;
        hi = len - 1 - lo;
    }

    private static int street(int w) {
        return Math.clamp(w - 8, w % 2 == 0 ? 4 : 3, w % 2 == 0 ? 6 : 7);
    }

    /** How many rows a house reaches out past the face of a bridge this wide. */
    static int overhang(int w) { return DEEP + 1 - (w - street(w)) / 2; }

    // ---- The house's own frame: i along it, u back from the street wall ------------------------

    private int x(int i) { return side > 0 ? a + i : a + len - 1 - i; }
    private int z(int u) { return side > 0 ? b.z1 - on + 1 + u : b.z0 + on - 1 - u; }
    private String back() { return side > 0 ? "south" : "north"; }
    private String front() { return side > 0 ? "north" : "south"; }
    private String along() { return side > 0 ? "east" : "west"; }
    private String against() { return side > 0 ? "west" : "east"; }

    private void set(int i, int y, int u, String block, String... props) { m.set(x(i), y, z(u), block, props); }
    private void log(int i, int y, int u, String axis) { set(i, y, u, s.timberLog, "axis", axis); }
    private boolean post(int i) { return i == 0 || i == lo || i == hi || i == len - 1; }

    /** The bridge columns it stands over, and its floors. */
    int[] plan() { return new int[]{a, a + len - 1, ground, upper}; }

    void raise() {
        for (int k : new int[]{-1, 1}) {
            side = k;
            plaster = PLASTER[(int) (Hash.hash(b.seed, "plaster", n, k) * PLASTER.length) % PLASTER.length];
            clear();
            under();
            groundFloor();
            upperFloor();
            stair();
        }
        for (int k : new int[]{-1, 1}) {
            side = k;
            roof();
        }
        link();
        for (int k : new int[]{-1, 1}) {
            side = k;
            if (len >= 13) hearth();
            lamps();
            if (furnished) furnish();
        }
    }

    private void clear() {
        for (int i = 0; i < len; i++) for (int u = 0; u <= DEEP; u++) for (int y = ground; y < upper + 12; y++) m.clear(x(i), y, z(u));
    }

    /** Brackets off the bridge's face, and the pier brought up to the floor where the road falls away from it. */
    private void under() {
        int out = DEEP - on + 1;
        for (int i = 0; i < len; i++) for (int u = on; u <= DEEP; u++) {
            int j = u - on + 1, drop = Math.min(3, out - j);
            if (post(i) || i == 2 || i == len - 3) for (int d = 0; d <= drop; d++) {
                int y = ground - 3 - d;
                if (!m.air(x(i), y, z(u)) && u > on) continue;
                if (d == drop) m.stairs(x(i), y, z(u), s.timberStairs, front(), true);
                else log(i, y, u, "z");
            }
            log(i, ground - 2, u, i == 0 || i == len - 1 || u < DEEP ? "z" : "x");
            for (int y = ground - 3; y > ground - 6 && m.air(x(i), y, z(u)) && pier(x(i)) && u < DEEP; y--) m.set(x(i), y, z(u), b.wall.block(b.seed, x(i), y, z(u), 0));
        }
    }

    private boolean pier(int x) { return b.onBroad(x); }

    private void groundFloor() {
        for (int i = 0; i < len; i++) for (int u = 0; u <= DEEP; u++) {
            set(i, ground - 1, u, s.timber);
            boolean end = i == 0 || i == len - 1, wall = end || u == 0 || u == DEEP;
            if (!wall) continue;
            // Down to the road where it falls away.
            if (u < on) for (int y = ground - 1; y >= b.deckBase(x(i)) - 1; y--) m.set(x(i), y, z(u), s.trim.block(b.seed, x(i), y, z(u), 0));
            for (int y = ground; y < ground + 3; y++) {
                boolean stud = (u == 0 || u == DEEP) && post(i) || end && u == 3;
                if (stud) log(i, y, u, "y");
                else if (y == ground) m.set(x(i), y, z(u), b.wall.block(b.seed, x(i), y, z(u), 0));
                else set(i, y, u, plaster);
            }
        }
        // The door, and a shop window either side. Turned off the grid a doorway has to be wider, and a door would not fit it.
        for (int i = lo + 1; i < hi; i++) for (int y = ground; y < ground + 3; y++) {
            boolean middle = Math.abs(2 * i - len + 1) <= 1;
            if (!square) m.clear(x(i), y, z(0));
            else if (!middle) log(i, y, 0, "y");
            else if (y < ground + 2) set(i, y, 0, s.door, "facing", back(), "half", y == ground ? "lower" : "upper", "hinge", i > (len - 1) / 2 == side > 0 ? "right" : "left", "open", "false");
            else log(i, y, 0, "x");
        }
        for (int i = 1; i < len - 1; i++) {
            if (i >= lo && i <= hi) continue;
            log(i, ground, 0, "x");
            for (int y = ground + 1; y < ground + 3; y++) set(i, y, 0, "minecraft:glass_pane");
        }
        for (int i : new int[]{2, len - 3}) set(i, ground + 1, DEEP, "minecraft:glass_pane");
    }

    private void upperFloor() {
        for (int i = 0; i < len; i++) for (int u = -jetty; u <= DEEP; u++) {
            boolean end = i == 0 || i == len - 1, face = u == -jetty || u == DEEP;
            if (face) log(i, upper - 1, u, "x");
            else if (end) log(i, upper - 1, u, "z");
            else set(i, upper - 1, u, s.timber);
            if (!end && !face) continue;
            for (int y = upper; y < upper + 4; y++) {
                boolean stud = face && post(i) || end && u == 3 || end && face;
                if (y == upper + 3) log(i, y, u, face ? "x" : "z");
                else if (stud) log(i, y, u, "y");
                else set(i, y, u, plaster);
            }
        }
        for (int i = 2; i < len - 2; i++) {
            if (i >= lo - 1 && i <= hi + 1 && i != (len - 1) / 2) continue;
            for (int y = upper + 1; y < upper + 3; y++) {
                if (i < lo || i > hi) set(i, y, -jetty, "minecraft:glass_pane");
                set(i, y, DEEP, "minecraft:glass_pane");
            }
        }
        for (int i : new int[]{0, len - 1}) for (int y = upper + 1; y < upper + 3; y++) set(i, y, 1, "minecraft:glass_pane");
        // The overhang stands on brackets at the posts, where the street is wide enough to spare them.
        if (jetty > 0) for (int i = 0; i < len; i++) if (post(i)) m.stairs(x(i), upper - 2, z(-1), s.timberStairs, back(), true);
    }

    /** Seven half steps along the back wall; the eighth is the floor. */
    private void stair() {
        for (int t = 0; t < 7; t++) for (int u = DEEP - 2; u < DEEP; u++) {
            int i = 2 + t, y = ground + t / 2;
            if (t > 0) for (int yy = y + 1; yy < upper; yy++) m.clear(x(i), yy, z(u));
            if (t % 2 == 0) m.slab(x(i), y, z(u), s.timberSlab, false);
            else set(i, y, u, s.timber);
            if (t < 4) for (int yy = ground; yy < y; yy++) set(i, yy, u, s.timber);
        }
        for (int i = 3; i <= 6; i++) set(i, upper, DEEP - 3, s.timberFence);
    }

    // ---- Roofs ---------------------------------------------------------------------------------

    /** Height of the house's own roof over row u, and of the cross roof over column i. */
    private int main(int u) { return upper + 4 + Math.min(u + jetty, DEEP - u); }
    private int cross(int i) { return upper + 4 + Math.min(i - lo, hi - i); }

    private void tile(int x, int y, int z, String up, boolean ridge, boolean lined) {
        if (ridge) m.slab(x, y, z, s.roof.slab(b.seed, x, y, z, 0), false);
        else m.stairs(x, y, z, s.roof.stairs(b.seed, x, y, z, 0), up, false);
        if (lined) m.set(x, y - 1, z, s.roof.block(b.seed, x, y - 1, z, 0));
    }

    private void roof() {
        for (int i = -1; i <= len; i++) for (int u = -jetty - 1; u <= DEEP + 1; u++) {
            boolean eave = u < -jetty || u > DEEP, verge = i < 0 || i == len, end = i == 0 || i == len - 1;
            int y = main(u), two = 2 * u + jetty - DEEP;
            boolean joined = i >= lo && i <= hi;
            if (u < -jetty && joined) continue;
            if (!eave && joined && two < 0 && cross(i) > y) {
                tile(x(i), cross(i), z(u), i < (len - 1) / 2.0 ? along() : against(), 2 * i == len - 1, true);
                continue;
            }
            tile(x(i), y, z(u), two < 0 ? back() : front(), two == 0, !eave && !verge && u > -jetty && u < DEEP);
            if (end && !eave) for (int yy = upper + 4; yy < y; yy++) {
                if (u == 3) log(i, yy, u, "y");
                else set(i, yy, u, plaster);
            }
        }
        // A light in each gable, and the tie beams the lamps hang from.
        for (int i : new int[]{0, len - 1}) for (int u = 2; u <= 4; u += 2) set(i, upper + 4, u, "minecraft:glass_pane");
        for (int i : new int[]{2, len - 3}) for (int u = 1 - jetty; u < DEEP; u++) log(i, upper + 3, u, "z");
    }

    /** The room over the street, between the two front walls. */
    private void link() {
        side = 1;
        int from = b.z0 + on + jetty, to = b.z1 - on - jetty;
        for (int i = lo - 1; i <= hi + 1; i++) for (int z = from; z <= to; z++) {
            int x = x(i), y = cross(i);
            tile(x, y, z, i < (len - 1) / 2.0 ? along() : against(), 2 * i == len - 1, i > lo && i < hi);
            if (i < lo || i > hi) continue;
            boolean face = i == lo || i == hi;
            if (face) m.set(x, upper - 1, z, s.timberLog, "axis", "z");
            else m.set(x, upper - 1, z, s.timber);
            if (!face) continue;
            for (int yy = upper; yy < upper + 4; yy++) {
                boolean light = z > from && z < to && (yy == upper + 1 || yy == upper + 2);
                if (light) m.set(x, yy, z, "minecraft:glass_pane");
                else if (yy == upper + 3) m.set(x, yy, z, s.timberLog, "axis", "z");
                else m.set(x, yy, z, plaster);
            }
        }
        for (int k : new int[]{-1, 1}) {
            side = k;
            for (int i = lo + 1; i < hi; i++) for (int y = upper; y < upper + 4; y++) m.clear(x(i), y, z(-jetty));
            for (int i : new int[]{lo, hi}) for (int y = upper; y < upper + 4; y++) log(i, y, -jetty, "y");
        }
    }

    // ---- Inside --------------------------------------------------------------------------------

    /** A brick breast against the end wall, a fire below and one above, and the stack out through the roof. */
    private void hearth() {
        int i = len - 2;
        int peak = main(2) + 3;
        for (int y = ground; y <= peak; y++) for (int u = 1; u <= 3; u++) {
            if (y > upper + 3 && u != 2) continue;
            boolean fire = u == 2 && (y == ground || y == ground + 1);
            if (fire) continue;
            set(i, y, u, "minecraft:bricks");
        }
        set(len - 1, ground, 2, "minecraft:bricks");
        set(len - 1, ground + 1, 2, "minecraft:bricks");
        set(i, ground - 1, 2, "minecraft:bricks");
        set(i, ground, 2, "minecraft:campfire", "facing", against(), "lit", "true");
        set(i, peak + 1, 2, "minecraft:brick_wall");
    }

    private void lamps() {
        set(2, ground + 2, 2, "minecraft:lantern", "hanging", "true");
        set(len - 4, ground + 2, 2, "minecraft:lantern", "hanging", "true");
        for (int i : new int[]{2, len - 3}) set(i, upper + 2, 2, "minecraft:lantern", "hanging", "true");
        if (jetty > 0) for (int i : new int[]{1, len - 2}) set(i, upper - 2, -1, "minecraft:lantern", "hanging", "true");
    }

    private void furnish() {
        int trade = Math.floorMod((int) (Hash.hash(b.seed, "trade") * 4) + 2 * n + (side > 0 ? 1 : 0), 4);
        // Goods under the head of the stair, and a counter behind each shop window.
        String[] goods = switch (trade) {
            case 0 -> new String[]{"minecraft:white_wool", "minecraft:loom", "minecraft:red_wool"};
            case 1 -> new String[]{"minecraft:barrel", "minecraft:composter", "minecraft:hay_block"};
            case 2 -> new String[]{"minecraft:bookshelf", "minecraft:cartography_table", "minecraft:bookshelf"};
            default -> new String[]{"minecraft:smithing_table", "minecraft:anvil", "minecraft:iron_block"};
        };
        for (int i = 6; i <= 8; i++) for (int u = DEEP - 2; u < DEEP; u++) set(i, ground, u, goods[i == 7 && u == DEEP - 2 ? 0 : 2]);
        for (int i = 1; i < lo; i++) m.slab(x(i), ground, z(1), s.timberSlab, true);
        set(1, ground, 2, goods[1]);
        set(2, ground + 1, 1, "minecraft:candle", "candles", "2", "lit", "true");
        for (int i = hi + 1; i < len - 2; i++) set(i, ground, 1, i == hi + 1 ? goods[0] : "minecraft:barrel");

        // Upstairs: bed and chest at the quiet end, a table by the window at the other.
        if (square) {
            set(1, upper, 1, "minecraft:" + (trade % 2 == 0 ? "green" : "blue") + "_bed", "part", "head", "facing", against());
            set(2, upper, 1, "minecraft:" + (trade % 2 == 0 ? "green" : "blue") + "_bed", "part", "foot", "facing", against());
        } else for (int i = 1; i <= 2; i++) m.slab(x(i), upper, z(1), s.timberSlab, false);
        set(1, upper, 2, "minecraft:chest", "facing", along());
        set(1, upper, DEEP - 1, "minecraft:bookshelf");
        int t = len - (len >= 13 ? 4 : 2);
        set(t, upper, 1 - jetty, s.timberFence);
        set(t, upper + 1, 1 - jetty, s.carpet);
        m.stairs(x(t - 1), upper, z(1 - jetty), s.timberStairs, against(), false);
        set(len - 2, upper, DEEP - 1, "minecraft:barrel", "facing", "up");
        for (int i = lo + 1; i < hi; i++) set(i, upper, 1, s.carpet);
    }
}
