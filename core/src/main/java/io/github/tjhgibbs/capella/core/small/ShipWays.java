package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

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
        hatches();
        for (int i = s.decks.length - 2; i >= 0; i--) {
            int lo = s.decks[i], hi = s.decks[i + 1], turn = i % 2 == 0 ? 1 : -1;
            // One pair of stairs under the sterncastle, one forward of the main mast, on opposite sides of the ship.
            boolean one = flight(lo, hi, s.l * (s.l < 58 ? 64 : 68) / 100, turn, 0);
            boolean two = flight(lo, hi, s.l * (30 + 6 * (i % 2)) / 100, -turn, 0);
            if (!one && !two) ladder(lo, hi);
        }
    }

    // ---- Stairs -------------------------------------------------------------------------------

    /**
     * Cuts a stair between two decks as near as it will go to {@code want}, on the side asked for if there is room.
     * It needs a clear way on and off, and a hull wide enough for its whole length.
     */
    private boolean flight(int lo, int hi, int want, int side, int tries) {
        int n = hi - lo;
        for (int wide = s.b >= 10 ? 3 : s.b >= 5 ? 2 : 1; wide >= 1; wide--) {
            for (int off = 0; off < s.l / 3; off++) for (int sign = -1; sign <= 1; sign += 2) for (int turn = 0; turn < 2; turn++) for (int up = -1; up <= 1; up += 2) {
                int x = want + sign * off, sd = turn == 0 ? side : -side;
                for (int z0 = s.b; z0 >= (s.b >= 5 ? 1 + wide : 0); z0--) {
                    if (!fits(lo, hi, n, x, up, sd, z0, wide)) continue;
                    cut(lo, hi, n, x, up, sd, z0, wide);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean fits(int lo, int hi, int n, int x, int up, int side, int z0, int wide) {
        for (int k = 0; k < wide; k++) {
            int z = side * (z0 - k);
            for (int i = -2; i <= n + 1; i++) {
                int at = x + up * i;
                if (i < n && !s.free(at, lo, z)) return false;
                if (i >= -1 && !s.free(at, hi, z)) return false;
                for (int q = Math.max(lo, lo + i); i >= 0 && i < n && q < hi - 1; q++) if (!m.air(at, q, z) && !beam(at, q, z, hi)) return false;
            }
        }
        return true;
    }

    /** Deck beams give way to a stair. */
    private boolean beam(int x, int y, int z, int hi) {
        return y == hi - 2 && m.is(x, y, z, t.wale()) && "z".equals(m.get(x, y, z).prop("axis"));
    }

    private void cut(int lo, int hi, int n, int x, int up, int side, int z0, int wide) {
        for (int i = -1; i <= n; i++) {
            int at = x + up * i;
            boolean open = i >= n - 4 && i < n - 1;
            for (int k = 0; k < wide; k++) {
                int z = side * (z0 - k);
                s.keep(at, lo, z);
                s.keep(at, hi, z);
                if (open) m.clear(at, hi - 1, z);
                if (beam(at, hi - 2, z, hi)) m.clear(at, hi - 2, z);
                if (i >= 0 && i < n) m.stairs(at, lo + i, z, t.deckStairs(), up > 0 ? "east" : "west", false);
            }
            // A rail along the well.
            for (int z : new int[]{side * (z0 + 1), side * (z0 - wide)}) if (open && m.air(at, hi, z) && s.full(at, hi - 1, z)) {
                m.set(at, hi, z, t.trimFence());
                s.keep(at, hi, z);
            }
        }
        // Clear ground from both landings in to the middle of the ship.
        for (int z = z0 - wide; z >= 0; z--) for (int i = 1; i <= 2; i++) {
            s.keep(x - up * i, lo, side * z);
            s.keep(x + up * (n + i - 1), hi, side * z);
        }
        for (int k = 0; k < wide; k++) for (int i : new int[]{-2, n + 1}) s.keep(x + up * i, i < 0 ? lo : hi, side * (z0 - k));
        int end = Math.max(-1, n - 4) - 1;
        for (int k = -1; k <= wide; k++) {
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
            for (int i = -1; i <= 2; i++) {
                s.keep(x + i, lo, 0);
                s.keep(x + i, hi, 0);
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

    /** Out through a gap in the bulwark, sloping to a foot that lies level with the quay. */
    private void gangplank(int side) {
        int y = s.weather, q = s.p.integer(Params.QUAY_HEIGHT), drop = y - q, edge = 0;
        for (int i = -1; i <= s.portWide; i++) edge = Math.max(edge, s.side(s.port + i));
        // Stairs only where half steps would carry her too far from the quay.
        int slope = Math.abs(drop) <= 2 ? 2 * Math.abs(drop) : Math.abs(drop), run = Math.max(4, slope + 2);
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
            }
            if (post) continue;
            for (int z = 0; z < s.side(x); z++) s.keep(x, y, side * z);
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
            }
        }
    }
}
