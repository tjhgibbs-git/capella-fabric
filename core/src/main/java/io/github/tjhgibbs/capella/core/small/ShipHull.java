package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

/** The shell of a ship: planking and wales, bulwarks, stem, sternpost and rudder, and the decks laid across her. */
final class ShipHull {
    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;

    ShipHull(Ship s) {
        this.s = s;
        m = s.m;
        t = s.t;
    }

    void build() {
        skin();
        bulwarks();
        fair();
        posts();
        rudder();
        floors();
        ribs();
        if (s.type == BuildingType.COG) beams();
        ports();
    }

    /** Planking of any hull at (x, y): wales run with the sheer, flatter the nearer they are to the water. */
    static String plank(HullLines lines, ShipTimbers t, int x, int y) {
        if (y < 0) return t.bottom;
        int w = lines.freeboard;
        double lift = lines.lift(x);
        for (int k = w - 1; k >= 0; k -= 3) if (Math.round(k + lift * (k + 1) / (w + 1.0)) == y) return t.wale();
        // One strake between the wales shows its grain, so that the sides are boards and not a wall.
        for (int k = w - 3; k >= 0; k -= 3) if (Math.round(k + lift * (k + 1) / (w + 1.0)) == y) return t.strake();
        return t.planks();
    }

    /** Strakes are laid in wood that has no end grain: the ends of the ship and every step in her side would else be a row of sawn logs. */
    static void lay(Mason m, int x, int y, int z, String block) {
        if (block.endsWith("_log")) m.set(x, y, z, block.replace("_log", "_wood"), "axis", "x");
        else m.set(x, y, z, block);
    }

    private void skin() {
        for (int y = -s.d; y < s.weather; y++) for (int x = 0; x < s.l; x++) {
            int h = s.lines.half(x, y);
            for (int z = -h; z <= h; z++) {
                boolean in = s.within(x, y, z);
                if (!in) lay(m, x, y, z, plank(s.lines, t, x, y));
                else if (y < s.decks[0]) m.set(x, y, z, t.framePlanks());
            }
        }
    }

    /** On the edge of the deck, seen from above. */
    private boolean brink(int x, int z) {
        if (x < 0 || x >= s.l || Math.abs(z) > s.side(x)) return false;
        return x == 0 || x == s.l - 1 || Math.abs(z) + 1 > s.side(x) || Math.abs(z) > s.side(x - 1) || Math.abs(z) > s.side(x + 1);
    }

    private void bulwarks() {
        for (int x = 0; x < s.l; x++) for (int z = -s.side(x); z <= s.side(x); z++) {
            if (!brink(x, z)) continue;
            double rail = s.rail(x);
            int full = (int) Math.floor(rail + 0.25);
            for (int y = s.weather; y < full; y++) lay(m, x, y, z, plank(s.lines, t, x, y));
            if (rail + 0.25 - full >= 0.5) m.slab(x, full, z, t.frameSlab(), false);
            else lay(m, x, full - 1, z, t.wale());
        }
    }

    /** Shapes the turn of the bilge and the hollows of the ends: where a strake stands out over the one below, a stair fills the step. */
    private void fair() {
        for (int y = -s.d; y < s.weather; y++) for (int x = -1; x <= s.l; x++) for (int z = -s.b - 1; z <= s.b + 1; z++) {
            if (s.hull(x, y, z) || !s.hull(x, y + 1, z)) continue;
            int in = -Integer.signum(z);
            String f = in != 0 && s.hull(x, y, z + in) ? Mason.dir(0, in) : s.hull(x - 1, y, z) ? "west" : s.hull(x + 1, y, z) ? "east" : null;
            if (f == null) continue;
            String at = plank(s.lines, t, x, y);
            m.stairs(x, y, z, at.equals(t.wale()) ? t.frameStairs() : y < 0 ? t.bottom.startsWith("minecraft:spruce") ? "minecraft:spruce_stairs" : "minecraft:dark_oak_stairs" : t.hullStairs(), f, true);
        }
    }

    private void posts() {
        int head = (int) Math.floor(s.rail(s.l - 1)) + (s.type == BuildingType.COG ? 1 : 0);
        int from = (int) Math.round(s.lines.stem(-s.d));
        for (int y = -s.d; y <= head; y++) {
            int to = (int) Math.round(s.lines.stem(y)) + 1;
            for (int x = Math.min(from, to); x <= to; x++) s.log(x, y, 0, t.wale(), to - from > 1 ? "x" : "y");
            // Rounds off the forefoot where the stem runs forward.
            if (m.air(to + 1, y, 0) && Math.round(s.lines.stem(y + 1)) + 1 > to && y < s.weather - 1) m.stairs(to + 1, y, 0, t.frameStairs(), "west", true);
            from = to;
        }
        for (int x = (int) Math.round(s.lines.sternpost(-s.d)); x <= Math.round(s.lines.stem(-s.d)); x++) s.log(x, -s.d, 0, t.wale(), "x");
        for (int y = -s.d; y < s.weather; y++) s.log((int) Math.round(s.lines.sternpost(y)) - 1, y, 0, t.wale(), "y");
    }

    /** Hung on the sternpost by iron straps, broad below and narrow at the head. */
    private void rudder() {
        int wide = s.l < 30 ? 1 : s.l < 80 ? 2 : 3, head = Math.min(s.weather - 1, Math.max(1, s.weather - 2));
        for (int y = 1 - s.d; y <= head; y++) {
            int x = (int) Math.round(s.lines.sternpost(y)) - 2, n = y < 0 ? wide : Math.max(1, wide - 1 - y / 3);
            for (int i = 0; i < n; i++) m.set(x - i, y, 0, t.trimPlanks());
            if (y < 0 && n > 1 && y == 1 - s.d) m.stairs(x - n + 1, y, 0, t.trimStairs(), "east", true);
        }
    }

    private void floors() {
        for (int i = 1; i < s.decks.length; i++) {
            int y = s.decks[i] - 1;
            for (int x = 1; x < s.l - 1; x++) for (int z = -s.b; z <= s.b; z++) {
                if (!s.within(x, y, z)) continue;
                // A darker waterway along the side, and deck beams showing among the planks.
                boolean edge = !s.within(x, y, z + 1) || !s.within(x, y, z - 1);
                if (i == s.decks.length - 1 && edge) m.set(x, y, z, t.trimPlanks());
                else m.set(x, y, z, t.deck());
            }
        }
    }

    /** Frames standing against the planking below decks, with a beam across from one to the other where there is headroom for it. */
    private void ribs() {
        if (s.b < 5) return;
        for (int x = 4; x < s.l - 4; x += 5) for (int i = 0; i + 1 < s.decks.length; i++) {
            int lo = s.decks[i], hi = s.decks[i + 1] - 1;
            for (int y = lo; y < hi; y++) for (int side = -1; side <= 1; side += 2) {
                int z = side * s.lines.half(x, y);
                if (Math.abs(z) < 3) continue;
                while (z != 0 && !m.air(x, y, z)) z -= side;
                if (Math.abs(z) >= 3) s.log(x, y, z, t.wale(), "y");
                if (y == hi - 1 && hi - lo >= 4) for (int q = z; q != 0; q -= side) if (m.air(x, y, q)) s.log(x, y, q, t.wale(), "z");
            }
            if (hi - lo >= 4 && s.within(x, hi - 1, 0) && m.air(x, hi - 1, 0)) s.log(x, hi - 1, 0, t.wale(), "z");
        }
    }

    /** A cog's deck beams run right through her planking and show their heads outside, as the one raised at Bremen does. */
    private void beams() {
        int y = s.weather - 2;
        for (int x = s.l / 6; x < s.l * 5 / 6; x += 4) for (int side = -1; side <= 1; side += 2) {
            int z = side * (s.lines.half(x, y) + 1);
            if (m.air(x, y, z)) s.log(x, y, z, t.wale(), "z");
        }
    }

    /** Lights in the side for those who live on the berth deck, one between every two frames, under a lid hinged up out of the way. */
    private void ports() {
        int berth = s.decks[s.decks.length - 2], y = berth + 1;
        if (berth < 1) return;
        for (int x = 6; x < s.l - 6; x += 5) for (int side = -1; side <= 1; side += 2) {
            int w = s.lines.half(x, y);
            // Only where the side is one plank thick and runs straight for a little.
            if (!s.within(x, y, side * (w - 1)) || !m.air(x, y, side * (w - 1)) || s.lines.half(x - 1, y) != w || s.lines.half(x + 1, y) != w) continue;
            if (!m.air(x, y, side * (w + 1)) || !m.air(x, y + 1, side * (w + 1)) || !s.hull(x, y + 1, side * w)) continue;
            m.set(x, y, side * w, "minecraft:glass_pane");
            m.set(x, y + 1, side * (w + 1), t.trapdoor(), "facing", Mason.dir(0, side), "half", "bottom", "open", "false");
        }
    }
}
