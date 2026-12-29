package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

import java.util.function.IntUnaryOperator;

/**
 * The castles at the two ends of a ship: framed and boarded storeys that step back as they rise, each jettied out a
 * little further over the rudder or the stem than the one below, with pointed lights, a moulded edge to every deck and
 * a crenellated breastwork to fight from. A pair of open stairs climbs from each deck to the next.
 */
final class ShipCastles {
    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;
    private final int h;

    ShipCastles(Ship s) {
        this.s = s;
        m = s.m;
        t = s.t;
        h = s.storey;
    }

    void build() {
        for (int i = 0; i < s.aft.length; i++) after(i);
        for (int i = 0; i < s.fore.length; i++) forward(i);
        if (s.type == BuildingType.CARRACK) beak();
        for (int i = 0; i < s.aft.length; i++) climb(i, s.aft[i], 1, afterSide(i));
        for (int i = 0; i < s.fore.length; i++) climb(i, s.fore[i], -1, foreSide());
        if (s.type == BuildingType.CARRACK && s.aft.length > 1) gallery();
    }

    // ---- Shapes -------------------------------------------------------------------------------

    /** Aftmost x of a storey: every one leans out further over the rudder. */
    int stern(int i) {
        if (s.type == BuildingType.COG) return 0;
        return i == 0 ? 0 : s.l < 58 ? -i : -1 - i;
    }

    IntUnaryOperator afterSide(int i) {
        if (s.type == BuildingType.COG) {
            // A square platform sits on the round stern and stands out over it.
            return x -> Math.max(s.side(x), Math.max(2, (int) Math.round(s.b * 0.66)));
        }
        int in = s.b >= 5 ? Math.min(i, 2) : 0;
        return x -> Math.max(2, s.side(x) - in);
    }

    /** Foremost x of the forecastle, out beyond the stem. */
    int stem() {
        return s.l - 1 + (s.type == BuildingType.COG ? 1 : Math.max(2, (int) Math.round(s.l * 0.062)));
    }

    /** The forecastle keeps the breadth of the bow and carries it forward to a blunt point. */
    IntUnaryOperator foreSide() {
        int end = stem();
        if (s.type == BuildingType.COG) return x -> x > end ? -1 : Math.max(2, (int) Math.round(s.b * 0.5) - Math.max(0, x - end + 1));
        int from = s.fore[0];
        while (from < s.l - 3 && s.side(from) > s.b * 0.8) from++;
        int x0 = from, wide = s.side(from);
        return x -> {
            if (x > end) return -1;
            if (x <= x0) return s.side(x);
            double e = (x - x0) / (end + 0.8 - x0);
            return Math.max(s.side(x) * (x < s.l ? 1 : 0), Math.max(1, (int) Math.round(wide * Math.pow(1 - Math.pow(e, 2.0), 0.72))));
        };
    }

    private static boolean brink(IntUnaryOperator side, int x0, int x1, int x, int z) {
        if (x < x0 || x > x1 || Math.abs(z) > side.applyAsInt(x)) return false;
        return x == x0 || x == x1 || Math.abs(z) == side.applyAsInt(x) || Math.abs(z) > side.applyAsInt(x - 1) || Math.abs(z) > side.applyAsInt(x + 1);
    }

    // ---- Storeys ------------------------------------------------------------------------------

    private void after(int i) {
        int y = s.weather + i * h, x0 = stern(i), x1 = s.aft[i];
        IntUnaryOperator side = afterSide(i);
        // Under a cog's square platform the walls keep to the hull.
        storey(y, x0, x1, s.type == BuildingType.COG ? s::side : side, true, i);
        int up = i + 1 < s.aft.length ? s.aft[i + 1] + 1 : x0;
        roof(y + h, x0, x1, up, x1, side, i + 1 < s.aft.length ? afterSide(i + 1) : null);
        if (x0 < 0) for (int z = -side.applyAsInt(0); z <= side.applyAsInt(0); z++) for (int x = x0; x < stern(i - 1); x++) {
            // Knees under the overhang.
            if (m.air(x, y - 2, z) && Math.floorMod(z, 3) == 0) m.stairs(x, y - 2, z, t.frameStairs(), "east", true);
        }
    }

    private void forward(int i) {
        int y = s.weather + i * h, x0 = s.fore[i], x1 = i == 0 ? s.l - 1 : stem();
        IntUnaryOperator side = i == 0 ? s::side : foreSide();
        storey(y, x0, x1, side, false, i);
        roof(y + h, x0, stem(), x0, i + 1 < s.fore.length ? s.fore[i + 1] - 1 : stem(), foreSide(), null);
    }

    /** Four walls: posts, a sill, boarding with pointed lights in it, and a doorway in the end that faces the waist. */
    private void storey(int y, int x0, int x1, IntUnaryOperator side, boolean aft, int i) {
        int front = aft ? x1 : x0, back = aft ? x0 : x1, bay = h >= 5 ? 5 : 4;
        for (int x = x0; x <= x1; x++) for (int z = -side.applyAsInt(x); z <= side.applyAsInt(x); z++) {
            if (i > 0) m.set(x, y - 1, z, t.deck());
            if (!brink(side, x0, x1, x, z)) {
                for (int q = y; q < y + h - 1; q++) m.clear(x, q, z);
                continue;
            }
            boolean end = x == front || x == back && Math.abs(z) < side.applyAsInt(x), corner = (x == x0 || x == x1) && Math.abs(z) == side.applyAsInt(x);
            int along = Math.abs(x - front);
            boolean post = corner || (end ? Math.floorMod(Math.abs(z), 3) == 1 && h >= 4 : along % bay == 0);
            if (i > 0) s.log(x, y - 1, z, t.wale(), end ? "z" : "x");
            for (int q = y; q < y + h - 1; q++) {
                // The hull's own sheer sweeps up through the lowest storey.
                if (i == 0 && x != front && !m.air(x, q, z) && s.full(x, q, z)) continue;
                if (post) s.log(x, q, z, t.wale(), "y");
                else m.set(x, q, z, t.boards());
            }
            if (post) continue;
            if (s.type == BuildingType.COG && x != front) {
                // Her castles stand on posts, open to the wind above the bulwark.
                for (int q = y; q < y + h - 1; q++) if (q >= s.rail(x)) m.clear(x, q, z);
                continue;
            }
            if (end) light(x, y, z, Math.floorMod(Math.abs(z), 3) == 2 ? -Integer.signum(z) : Integer.signum(z), false, z == 0);
            else if (h < 5) {
                if (along % bay == 2) light(x, y, z, 0, true, true);
            } else if (along % bay == 2 || along % bay == 3) light(x, y, z, (along % bay == 2 ? 1 : -1) * (aft ? -1 : 1), true, false);
        }
        doorway(front, y, aft);
    }

    /**
     * One column of a window. Pairs lean their heads together into a pointed arch; {@code toward} is the way from this
     * column to its fellow, along x or along z.
     */
    private void light(int x, int y, int z, int toward, boolean alongX, boolean single) {
        int head = Math.max(y + 2, y + h - 2), sill = y + 1;
        for (int q = sill; q < head; q++) {
            if (m.is(x, q, z, t.wale()) || s.weather == y && q < s.rail(x) && (alongX || x <= 0)) continue;
            m.set(x, q, z, "minecraft:glass_pane");
        }
        if (single || h < 4 || m.is(x, head, z, t.wale())) return;
        m.stairs(x, head, z, t.frameStairs(), alongX ? Mason.dir(-toward, 0) : Mason.dir(0, -toward), true);
    }

    private void doorway(int x, int y, boolean aft) {
        for (int q = y; q < y + 2; q++) m.clear(x, q, 0);
        if (h >= 5) {
            for (int z = -1; z <= 1; z++) for (int q = y; q < y + 3; q++) m.clear(x, q, z);
            for (int z = -2; z <= 2; z += 4) for (int q = y; q < y + 4; q++) s.log(x, q, z, t.wale(), "y");
            m.stairs(x, y + 2, -1, t.frameStairs(), "north", true);
            m.stairs(x, y + 2, 1, t.frameStairs(), "south", true);
            s.log(x, y + 3, 0, t.wale(), "z");
        } else {
            m.set(x, y, 0, t.door(), "facing", aft ? "west" : "east", "half", "lower", "hinge", "left", "open", "false");
            m.set(x, y + 1, 0, t.door(), "facing", aft ? "west" : "east", "half", "upper", "hinge", "left", "open", "false");
        }
    }

    /** The deck over a storey, a moulding under its edge, and a breastwork round what of it is open. */
    private void roof(int y, int x0, int x1, int open0, int open1, IntUnaryOperator side, IntUnaryOperator above) {
        for (int x = x0; x <= x1; x++) for (int z = -side.applyAsInt(x); z <= side.applyAsInt(x); z++) {
            boolean edge = brink(side, x0, x1, x, z);
            if (edge) s.log(x, y - 1, z, t.wale(), x == x0 || x == x1 ? "z" : "x");
            else m.set(x, y - 1, z, t.deck());
            if (edge && x >= open0 && x <= open1) {
                breast(x, y, z, x - Math.abs(z));
                if (h >= 4 && x != x0 && x != x1 && Math.abs(z) == side.applyAsInt(x)) pavise(x, y, z + Integer.signum(z), Integer.signum(z), x);
            }
            else if (edge && above != null && Math.abs(z) > above.applyAsInt(x)) m.stairs(x, y, z, t.frameStairs(), Mason.dir(0, -z), false);
        }
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = -s.b - 1; z <= s.b + 1; z++) {
            if (x >= x0 && x <= x1 && Math.abs(z) <= side.applyAsInt(x) || !m.air(x, y - 1, z)) continue;
            String f = z != 0 && brink(side, x0, x1, x, z - Integer.signum(z)) ? Mason.dir(0, -z) : brink(side, x0, x1, x - 1, z) ? "west" : brink(side, x0, x1, x + 1, z) ? "east" : null;
            if (f != null) m.stairs(x, y - 1, z, t.trimStairs(), f, true);
        }
    }

    private void breast(int x, int y, int z, int along) {
        m.set(x, y, z, t.boards());
        if (Math.floorMod(along, 3) != 0) m.set(x, y + 1, z, t.trimPlanks());
        else m.slab(x, y + 1, z, t.trimSlab(), false);
    }

    /** Painted shields hung along the outside of a breastwork. */
    private void pavise(int x, int y, int z, int out, int along) {
        int n = Math.floorMod(along, 6);
        if (n % 3 == 1) m.set(x, y, z, n == 1 ? "minecraft:mangrove_trapdoor" : "minecraft:birch_trapdoor", "facing", Mason.dir(0, out), "half", "bottom", "open", "true");
    }

    /** Fills in under the forecastle where it stands out beyond the bow, in courses that draw back to the stem. */
    private void beak() {
        IntUnaryOperator side = foreSide();
        int over = stem() - (s.l - 1);
        for (int j = 1; j <= h - 1; j++) {
            int y = s.weather + h - 1 - j;
            for (int x = s.fore[0]; x <= stem(); x++) {
                int w = side.applyAsInt(x + 2 * j) - j;
                for (int z = -w; z <= w; z++) if (m.air(x, y, z) && (x > s.l - 1 || Math.abs(z) > s.side(x))) m.set(x, y, z, j % 2 == 0 ? t.planks() : t.framePlanks());
            }
        }
        for (int y = s.weather; y < s.weather + h - 1; y++) for (int x = s.fore[0]; x <= s.l + over; x++) for (int z = -s.b; z <= s.b; z++) {
            if (!m.air(x, y, z) || !s.full(x, y + 1, z) || x < s.l && Math.abs(z) <= s.side(x)) continue;
            int in = -Integer.signum(z);
            String f = in != 0 && s.full(x, y, z + in) ? Mason.dir(0, in) : s.full(x - 1, y, z) ? "west" : null;
            if (f != null) m.stairs(x, y, z, t.frameStairs(), f, true);
        }
    }

    /** Open stairs up the two sides of the deck in front of a break, and rails along the drop between them. */
    private void climb(int i, int at, int out, IntUnaryOperator top) {
        int y = s.weather + i * h, wide = s.b >= 11 ? 3 : s.b >= 6 ? 2 : 1;
        int edge = Math.min(top.applyAsInt(at), top.applyAsInt(at - out));
        for (int n = 0; n < h; n++) edge = Math.min(edge, below(i, out > 0, at + out * (n + 1)));
        for (int side = -1; side <= 1; side += 2) {
            if (s.b < 4 && side > 0) continue;
            for (int k = 1; k <= wide; k++) {
                int z = side * (edge - k);
                for (int n = 0; n < h; n++) {
                    int x = at + out * (h - n);
                    m.stairs(x, y + n, z, t.deckStairs(), out > 0 ? "west" : "east", false);
                    s.keep(x, y, z);
                    for (int q = y + n + 1; q <= y + h + 2; q++) m.clear(x, q, z);
                }
                for (int q = y + h; q < y + h + 3; q++) m.clear(at, q, z);
                for (int q = Math.abs(z); q >= 0; q--) {
                    s.keep(at + out * (h + 1), y, side * q);
                    s.keep(at - out, y + h, side * q);
                }
            }
        }
    }

    /** The side of the open deck that a stair to storey i + 1 stands on. */
    private int below(int i, boolean aft, int x) {
        if (i == 0) return s.side(x);
        return aft ? afterSide(i - 1).applyAsInt(x) : foreSide().applyAsInt(x);
    }

    /** A balcony across the stern outside the cabin. */
    private void gallery() {
        int i = 1, y = s.weather + h, x0 = stern(1), w = afterSide(1).applyAsInt(0), deep = s.l >= 58 ? 2 : 1;
        if (s.l < 58) return;
        for (int z = -w; z <= w; z++) for (int k = 1; k <= deep; k++) {
            int x = x0 - k;
            boolean rail = k == deep || Math.abs(z) == w;
            m.set(x, y - 1, z, rail ? t.framePlanks() : t.deck());
            if (rail) m.set(x, y, z, t.trimFence());
            if (k == 1 && Math.floorMod(z, 3) == 1) m.stairs(x, y - 2, z, t.frameStairs(), "east", true);
        }
        for (int q = y; q < y + 2; q++) m.clear(x0, q, 0);
        m.set(x0, y, 0, t.door(), "facing", "east", "half", "lower", "hinge", "left", "open", "false");
        m.set(x0, y + 1, 0, t.door(), "facing", "east", "half", "upper", "hinge", "left", "open", "false");
    }
}
