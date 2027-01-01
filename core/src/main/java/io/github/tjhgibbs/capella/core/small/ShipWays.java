package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.HashSet;
import java.util.Set;

/** How one gets about in a ship: stairs from deck to deck, the hatches over the hold, a hidden ladder aft, and the gangplank. */
final class ShipWays {
    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;

    ShipWays(Ship s) {
        this.s = s;
        m = s.m;
        t = s.t;
    }

    void build() {
        for (Ship.Mast a : s.masts()) for (int x = a.x() - a.r() - 1; x <= a.x() + a.r() + 1; x++) for (int z = -a.r() - 1; z <= a.r() + 1; z++) {
            for (int y : s.decks) s.keep(x, y, z);
        }
        if (s.p.get(Params.MOORING) != Params.Mooring.NONE) gangplank(s.p.get(Params.MOORING) == Params.Mooring.PORT ? -1 : 1);
        // No sail hangs in the way of the castle stairs.
        for (int[] c : s.climbs) unfurl(c[0], c[1], c[2]);
        hatches();
        for (int i = s.decks.length - 2; i >= 0; i--) {
            int lo = s.decks[i], hi = s.decks[i + 1], turn = i % 2 == 0 ? 1 : -1;
            // One pair of stairs under the sterncastle, one forward of the main mast, on opposite sides of the ship.
            boolean one = flight(lo, hi, s.l * (s.l < 58 ? 64 : 68) / 100, turn);
            boolean two = flight(lo, hi, s.l * (30 + 6 * (i % 2)) / 100, -turn);
            if (!one && !two) ladder(lo, hi);
        }
    }

    // ---- Stairs -------------------------------------------------------------------------------

    /**
     * Cuts a stair between two decks as near as it will go to {@code want}, on the side asked for if there is room.
     * It needs a clear way on and off, and a hull wide enough for its whole length.
     */
    private boolean flight(int lo, int hi, int want, int side) {
        int n = hi - lo;
        // Railed if there is a way past the rails, else an open well; on ground
        // kept for something else if there is no other; and rather a corner of the hold cut off than no stair.
        for (int strict = 2; strict >= 0; strict--) for (int rails = 1; rails >= 0; rails--) for (int wide = s.b >= 10 ? 3 : s.b >= 5 ? 2 : 1; wide >= 1; wide--) {
            for (int off = 0; off < s.l / 3; off++) for (int sign = -1; sign <= 1; sign += 2) for (int turn = 0; turn < 2; turn++) for (int up = -1; up <= 1; up += 2) {
                int x = want + sign * off, sd = turn == 0 ? side : -side;
                for (int z0 = s.b; z0 >= (s.b >= 5 ? 1 + wide : 0); z0--) {
                    if (!fits(lo, hi, n, x, up, sd, z0, wide, strict == 1) || !roundabout(lo, hi, n, x, up, sd, z0, wide, rails > 0, strict > 0)) continue;
                    cut(lo, hi, n, x, up, sd, z0, wide, rails > 0);
                    return true;
                }
            }
        }
        return false;
    }

    /** Whether both decks can still be walked from end to end with the stair and its rails in place. */
    private boolean roundabout(int lo, int hi, int n, int x, int up, int side, int z0, int wide, boolean rails, boolean strict) {
        Set<Long> below = new HashSet<>(), above = new HashSet<>();
        for (int k = -1; k <= wide; k++) for (int i = n - 5; i < n; i++) {
            boolean rail = k < 0 || k == wide || i == n - 5;
            if (rail ? rails && i >= -2 : i >= -1 && i < n - 1) above.add(Ship.key(x + up * i, hi, side * (z0 - k)));
        }
        for (int k = 0; k < wide; k++) for (int i = 0; i < n; i++) below.add(Ship.key(x + up * i, lo, side * (z0 - k)));
        for (long k : above) if (s.feet.contains(k)) return false;
        return whole(x - up, lo, side * z0, below, strict ? 0 : 0.3) && whole(x + up * n, hi, side * z0, above, strict ? 0 : 0.08);
    }

    private boolean whole(int x, int y, int z, Set<Long> shut, double loss) {
        Set<Long> all = s.reach(x, y, z, Set.of());
        int lost = 0;
        for (long k : shut) if (all.contains(k)) lost++;
        return s.reach(x, y, z, shut).size() >= (all.size() - lost) * (1 - loss) - 2;
    }

    private boolean fits(int lo, int hi, int n, int x, int up, int side, int z0, int wide, boolean kept) {
        for (int k = 0; k < wide; k++) {
            int z = side * (z0 - k);
            for (int i = -2; i <= n + 1; i++) {
                int at = x + up * i;
                if (i < n && !free(at, lo, z, kept)) return false;
                if (i >= -1 && !free(at, hi, z, kept)) return false;
                for (int q = Math.max(lo, lo + i); i >= 0 && i < n && q < hi - 1; q++) if (!m.air(at, q, z) && !beam(at, q, z, hi)) return false;
            }
        }
        return true;
    }

    private boolean free(int x, int y, int z, boolean kept) {
        return kept ? m.air(x, y, z) && m.air(x, y + 1, z) && s.full(x, y - 1, z) : s.free(x, y, z);
    }

    /** Deck beams give way to a stair. */
    private boolean beam(int x, int y, int z, int hi) {
        return y == hi - 2 && m.is(x, y, z, t.wale()) && "z".equals(m.get(x, y, z).prop("axis"));
    }

    private void cut(int lo, int hi, int n, int x, int up, int side, int z0, int wide, boolean rails) {
        for (int i = -1; i <= n; i++) {
            int at = x + up * i;
            boolean open = i >= n - 4 && i < n - 1;
            for (int k = 0; k < wide; k++) {
                int z = side * (z0 - k);
                s.keep(at, lo, z);
                s.keep(at, hi, z);
                for (int q = i + 1; q < hi - lo; q++) s.head.add(Ship.key(at, lo + q, z));
                if (open) m.clear(at, hi - 1, z);
                if (beam(at, hi - 2, z, hi)) m.clear(at, hi - 2, z);
                if (i >= 0 && i < n) m.stairs(at, lo + i, z, t.deckStairs(), up > 0 ? "east" : "west", false);
                if (i > 0 && i < n && m.air(at, lo + i - 1, z)) m.stairs(at, lo + i - 1, z, t.frameStairs(), up > 0 ? "west" : "east", true);
            }
            // A rail along the well.
            for (int z : new int[]{side * (z0 + 1), side * (z0 - wide)}) if (rails && open && m.air(at, hi, z) && s.full(at, hi - 1, z)) {
                m.set(at, hi, z, t.trimFence());
                s.keep(at, hi, z);
            }
        }
        // Clear ground from both landings in to the nearest lane: see ShipRooms.
        for (int z = z0 - wide; z >= (s.b >= 9 ? 3 : 0); z--) for (int i = 1; i <= 2; i++) {
            s.keep(x - up * i, lo, side * z);
            s.keep(x + up * (n + i - 1), hi, side * z);
        }
        s.goals.add(new int[]{x - up, lo, side * z0});
        s.goals.add(new int[]{x + up * n, hi, side * z0});
        s.dark.add(new int[]{x - 2 * up, lo, side * z0});
        if (hi < s.weather) s.dark.add(new int[]{x + up * (n + 1), hi, side * z0});
        for (int k = 0; k < wide; k++) for (int i : new int[]{-2, n + 1}) s.keep(x + up * i, i < 0 ? lo : hi, side * (z0 - k));
        int end = Math.max(-1, n - 4) - 1;
        if (rails) for (int k = -1; k <= wide; k++) {
            int at = x + up * end, z = side * (z0 - k);
            if (m.air(at, hi, z) && s.full(at, hi - 1, z) && !(k == wide && n < 4)) {
                m.set(at, hi, z, t.trimFence());
                s.keep(at, hi, z);
            }
        }
    }

    /** Where a hull is too small for any stair. */
    private void ladder(int lo, int hi) {
        for (int k = 0; k < 2; k++) for (int x = s.l * 2 / 3; x > 2; x--) {
            // Not a hole just inside a door.
            if (Math.abs(x + 1 - s.aft[0]) < 2 || s.fore.length > 0 && Math.abs(x + 1 - s.fore[0]) < 2) continue;
            if (!open(x, lo, k) || !open(x, hi, k) || !open(x + 1, lo, k) || !open(x + 1, hi, k) || !open(x + 2, lo, k)) continue;
            for (int y = lo; y < hi - 1; y++) {
                s.log(x, y, 0, t.wale(), "y");
                m.set(x + 1, y, 0, "minecraft:ladder", "facing", "east");
            }
            m.set(x + 1, hi - 1, 0, "minecraft:ladder", "facing", "east");
            s.dark.add(new int[]{x + 2, lo, 0});
            s.goals.add(new int[]{x + 2, lo, 0});
            s.goals.add(new int[]{x + 2, hi, 0});
            for (int i = -1; i <= 2; i++) for (int z = -1; z <= 1; z++) {
                s.keep(x + i, lo, z);
                s.keep(x + i, hi, z);
            }
            return;
        }
    }

    private boolean open(int x, int y, int pass) {
        return pass == 0 ? s.free(x, y, 0) : m.air(x, y, 0) && m.air(x, y + 1, 0) && s.full(x, y - 1, 0);
    }

    // ---- Hatches ------------------------------------------------------------------------------

    /** A cargo hatch straight down through every deck abaft the main mast, with something soft at the bottom of it. */
    private void hatches() {
        int half = s.b >= 10 ? 2 : s.b >= 5 ? 1 : 0, len = s.b >= 10 ? 6 : s.b >= 5 ? 4 : 2;
        int x1 = s.main.x() - s.main.r() - 4, x0 = Math.max(s.aft[0] + s.storey + 2, x1 - len + 1);
        if (x1 - x0 < 1) return;
        for (int i = s.decks.length - 1; i >= 1; i--) for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = -half - 1; z <= half + 1; z++) {
            int y = s.decks[i];
            s.keep(x, y, z);
            if (!s.full(x, y - 1, z)) continue;
            if (x >= x0 && x <= x1 && Math.abs(z) <= half) {
                m.clear(x, y - 1, z);
                m.clear(x, y - 2, z);
            } else if (m.air(x, y, z)) {
                if (i == s.decks.length - 1) m.slab(x, y, z, t.frameSlab(), false);
                else m.set(x, y - 1, z, t.framePlanks());
            }
        }
        for (int x = x0; x <= x1; x++) for (int z = -half; z <= half; z++) {
            s.keep(x, s.decks[0], z);
            if (s.furnish && s.b >= 9 && m.air(x, s.decks[0], z)) m.set(x, s.decks[0], z, s.hash("bales", x, 0, z) < 0.6 ? "minecraft:hay_block" : "minecraft:white_wool");
        }
    }

    // ---- Gangplank ----------------------------------------------------------------------------

    /** Out through a gap in the bulwark, down (or up) to a foot that lies level with the quay and near the side. */
    private void gangplank(int side) {
        int y = s.weather, q = s.p.integer(Params.QUAY_HEIGHT), drop = y - q, edge = 0;
        for (int i = -1; i <= s.portWide; i++) edge = Math.max(edge, s.side(s.port + i));
        for (int x = s.port - 1; x <= s.port + s.portWide; x++) {
            boolean post = x < s.port || x == s.port + s.portWide;
            for (int z = s.side(x) - 1; z <= edge; z++) {
                if (post) {
                    if (z == s.side(x)) for (int k = 0; k < 3; k++) s.log(x, y + k, side * z, t.wale(), "y");
                    continue;
                }
                for (int k = 0; k < 4; k++) m.clear(x, y + k, side * z);
                if (z > s.side(x)) m.set(x, y - 1, side * z, t.deck());
                s.keep(x, y, side * z);
                s.feet.add(Ship.key(x, y, side * z));
                s.feet.add(Ship.key(x, y, side * (z - 1)));
            }
            if (!post) for (int z = 0; z < s.side(x); z++) s.keep(x, y, side * z);
        }
        if (Math.abs(drop) <= 4) straight(side, edge, drop, y, q);
        else brow(side, drop, y, q);
    }

    private void straight(int side, int edge, int drop, int y, int q) {
        // Half steps where they do not carry her too far from the quay, else stairs.
        int slope = Math.abs(drop) <= 2 ? 2 * Math.abs(drop) : Math.abs(drop), run = Math.max(4, slope + 2);
        for (int x = s.port; x < s.port + s.portWide; x++) {
            double feet = y;
            for (int i = 1; i <= run; i++) {
                int z = side * (edge + i);
                if (i <= slope) {
                    if (Math.abs(drop) <= 2) {
                        // Going up, the half step comes first; going down, last: either way every step is half a block.
                        feet += drop > 0 ? -0.5 : 0.5;
                        boolean half = feet != Math.floor(feet);
                        m.slab(x, half ? (int) Math.floor(feet) : (int) feet - 1, z, t.deckSlab(), !half);
                    } else {
                        feet += drop > 0 ? -1 : 1;
                        m.stairs(x, (int) feet - (drop > 0 ? 0 : 1), z, t.deckStairs(), Mason.dir(0, drop > 0 ? -side : side), false);
                    }
                } else m.slab(x, q - 1, z, t.deckSlab(), true);
                unfurl(x, (int) Math.floor(i <= slope ? feet : q), z);
            }
        }
        s.footX = s.port;
        s.footZ = side * (edge + run);
    }

    /**
     * Where the quay lies far above or below the deck: a landing outside the port, a stair along the ship's side, and a
     * second landing that reaches out to the quay. It runs forward, or aft if there is a sail in the way of that.
     */
    private void brow(int side, int drop, int y, int q) {
        int n = Math.abs(drop), dir = 1;
        for (int d = 1; d >= -1; d -= 2) if (clearRun(side, drop, y, d)) {
            dir = d;
            break;
        }
        int x0 = dir > 0 ? s.port + s.portWide : s.port - 1, z0 = 0;
        for (int x = Math.min(s.port, x0); x <= Math.max(s.port + s.portWide, x0 + n + 3); x++) z0 = Math.max(z0, bulge(x));
        for (int x = Math.min(s.port, x0 + dir * (n + 1)); x < s.port; x++) z0 = Math.max(z0, bulge(x));
        for (int x = s.port; x < s.port + s.portWide; x++) for (int z = s.side(x) + 1; z <= z0 + 2; z++) tread(x, y - 1, side * z);
        for (int i = 0; i < n; i++) for (int k = 1; k <= 2; k++) {
            int x = x0 + dir * i, at = drop > 0 ? y - 1 - i : y + i;
            boolean up = drop > 0 == dir < 0;
            m.stairs(x, at, side * (z0 + k), t.deckStairs(), up ? "east" : "west", false);
            for (int c = 1; c <= 3; c++) m.clear(x, at + c, side * (z0 + k));
            // A string under the treads, so that it is a stair and not a flight of loose steps.
            m.setIfAir(x, at - 1, side * (z0 + k), t.frameStairs(), "facing", up ? "west" : "east", "half", "top");
        }
        for (int i = n; i <= n + 1; i++) for (int k = 1; k <= 4; k++) tread(x0 + dir * i, q - 1, side * (z0 + k));
        s.footX = x0 + dir * n;
        s.footZ = side * (z0 + 4);
        // Handrails round the upper landing, clear of the way.
        for (int x = s.port; x < s.port + s.portWide; x++) m.set(x, y - 1, side * (z0 + 3), t.framePlanks());
        for (int x = s.port; x < s.port + s.portWide; x++) m.set(x, y, side * (z0 + 3), t.trimFence());
    }

    /** Half the breadth of the hull at its broadest over x, which is a little below the deck. */
    private int bulge(int x) {
        int w = s.side(x);
        for (int y = 0; y < s.weather; y++) w = Math.max(w, s.lines.half(x, y));
        return w;
    }

    private void tread(int x, int y, int z) {
        m.set(x, y, z, t.deck());
        for (int c = 1; c <= 3; c++) m.clear(x, y + c, z);
        unfurl(x, y + 1, z);
    }

    /** The corner of a sail that would hang over the plank is taken up. */
    private void unfurl(int x, int feet, int z) {
        for (int y = s.weather + 1; y <= feet + 3; y++) {
            BlockState c = m.get(x, y, z);
            if (c != null && (c.name.contains("wool") || c.name.contains("terracotta") || c.name.contains("granite"))) m.clear(x, y, z);
        }
    }

    private boolean clearRun(int side, int drop, int y, int dir) {
        for (int i = 0; i <= Math.abs(drop) + 2; i++) {
            int x = (dir > 0 ? s.port + s.portWide : s.port - 1) + dir * i;
            if (x < 1 || x >= s.l) return false;
            for (int k = 1; k <= 4; k++) for (int c = 0; c < 4; c++) {
                if (!m.air(x, (drop > 0 ? y - i : y + Math.min(i, -drop)) + c, side * (bulge(x) + k))) return false;
            }
        }
        return true;
    }
}
