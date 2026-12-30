package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.Sailcloth;
import io.github.tjhgibbs.capella.core.params.Params.Sails;

/**
 * Sails with wind in them. A sail is one skin of cloth whose cells are set forward (or, on a lateen, sideways) by how
 * full it is there; where one row stands out beyond the next, a stair of the same cloth takes up the step, which both
 * ties the rows together and rounds the belly.
 */
final class Canvas {
    private final Mason m;
    private final String spar, tie;
    private final Sails set;
    private final Sailcloth cloth;

    Canvas(Mason m, String spar, String tie, Sails set, Sailcloth cloth) {
        this.m = m;
        this.spar = spar;
        this.tie = tie;
        this.set = set;
        this.cloth = cloth;
    }

    private static String wool(String colour) {
        return "minecraft:" + colour + "_wool";
    }

    /** Colour at u (-1..1 across) and v (0 at the yard, 1 at the foot) of a sail so many blocks half wide and high. */
    private String colour(double u, double v, int hw, int high, boolean edge, boolean emblem) {
        double z = u * hw, y = (v - 0.46) * high;
        return switch (cloth) {
            case PLAIN -> wool(edge ? "light_gray" : "white");
            case STRIPED -> {
                double stripe = Math.max(1.5, hw / 4.5);
                yield wool(Math.floorMod((int) Math.floor(z / stripe + 0.5), 2) == 0 ? "red" : "white");
            }
            case CROSS -> {
                double arm = Math.min(hw, high / 2.0) * 0.78, a = Math.abs(z), b = Math.abs(y), thick = Math.max(0.6, arm * 0.13), flare = arm < 6 ? 0 : 0.42;
                // Arms that spread towards their ends.
                boolean cross = emblem && (b <= thick + Math.max(0, a - arm * 0.3) * flare && a <= arm || a <= thick + Math.max(0, b - arm * 0.3) * flare && b <= arm);
                yield wool(cross ? "red" : edge ? "light_gray" : "white");
            }
            case TANNED -> edge ? "minecraft:brown_wool" : "minecraft:terracotta";
        };
    }

    private String shaped(String block) {
        return block.equals("minecraft:terracotta") ? "minecraft:granite_stairs" : block + "_stairs";
    }

    private String slab(String block) {
        return block.equals("minecraft:terracotta") ? "minecraft:granite_slab" : block + "_slab";
    }

    // ---- Square sails -------------------------------------------------------------------------

    /** A square sail on a yard across the ship at (x, yard), its foot at {@code foot}, half as wide as given at head and foot. */
    void square(int x, int yard, int foot, int head, int base, double belly, boolean emblem) {
        int wide = head + 1;
        for (int z = -wide - 1; z <= wide + 1; z++) {
            if (Math.abs(z) > wide || spar.endsWith("_fence")) m.set(x, yard, z, tie);
            else m.set(x, yard, z, spar, "axis", "z");
            if (wide > 12 && Math.abs(z) <= wide / 3) m.setIfAir(x, yard + 1, z, spar, "axis", "z");
        }
        int high = yard - foot;
        if (set == Sails.NONE || high < 3) return;
        if (set == Sails.FURLED) {
            furl(x, yard, head, high);
            return;
        }
        belly = Math.min(belly, high * 0.3);
        int[][] at = new int[2 * Math.max(head, base) + 3][high + 1];
        int mid = Math.max(head, base) + 1;
        for (int[] r : at) java.util.Arrays.fill(r, -1);
        for (int j = 1; j <= high; j++) {
            double v = j / (double) high, hw = head + (base - head) * v;
            // The foot is cut in an arch, for those who have to see under it.
            int w = (int) Math.round(hw);
            for (int z = -w; z <= w; z++) {
                double u = z / Math.max(1.0, hw);
                if (high >= 9 && v > 1 - 0.14 * (1 - Math.pow(Math.min(1, Math.abs(u) / 0.8), 2)) + 1e-6) continue;
                double full = Math.sin(Math.PI * Math.pow(v, 0.8) * 0.80) * (1 - Math.pow(Math.abs(u), 2.6) * 0.72);
                // So small a cloth has no room to round off at the sides as well: it would be a box. It curves from head to foot only.
                if (hw <= 5) full = Math.sin(Math.PI * Math.pow((j - 1) / (high - 1.0), 0.85) * 0.86);
                at[z + mid][j] = (int) Math.round(belly * Math.max(0, full));
            }
        }
        for (int i = 1; i < at.length - 1; i++) for (int j = 1; j <= high; j++) {
            int f = at[i][j];
            if (f < 0) continue;
            int z = i - mid, y = yard - j;
            double v = j / (double) high, u = z / Math.max(1.0, head + (base - head) * v);
            boolean edge = high >= 9 && (at[i - 1][j] < 0 || at[i + 1][j] < 0 || j == high || at[i][j + 1] < 0);
            String c = colour(u, v, base, high, edge, emblem);
            m.set(x + f, y, z, c);
            int up = j == 1 ? 0 : at[i][j - 1], down = j == high ? -1 : at[i][j + 1];
            int from = Math.min(up < 0 ? f : up, down < 0 ? f : down) + 1;
            // Straight under the yard, and wherever she swells by more than a block, the rows need a web between them.
            if (up >= 0 && (j == 1 || f - up > 1)) from = Math.min(from, up);
            if (down >= 0 && f - down > 1) from = Math.min(from, down);
            for (int k = from; k < f; k++) m.set(x + k, y, z, c);
            if (up == f + 1) m.stairs(x + f + 1, y, z, shaped(c), "west", true);
            if (down == f + 1) m.stairs(x + f + 1, y, z, shaped(c), "west", false);
            // A cloth that starts below the yard hangs from its neighbour.
            if (up < 0 && j > 1) {
                int g = at[z > 0 ? i - 1 : i + 1][j];
                for (int k = f; k <= g; k++) m.set(x + k, y, z, c);
            }
            // Sideways steps of more than one would let daylight through.
            for (int side : new int[]{i - 1, i + 1}) if (at[side][j] >= 0) for (int k = at[side][j] + 1; k < f; k++) m.setIfAir(x + k, y, z, c);
        }
    }

    /** Rolled up along the yard and tied. */
    private void furl(int x, int yard, int head, int high) {
        for (int z = -head; z <= head; z++) {
            boolean gasket = Math.floorMod(z, 5) == 2;
            String c = gasket ? wool("brown") : colour(z / (double) head, 0.5, head, high, false, false);
            m.set(x, yard - 1, z, c);
            if (high > 9) m.stairs(x + 1, yard - 1, z, shaped(c), "west", false);
            // The bunt hangs heavier than the yardarms.
            if (high > 9 && Math.abs(z) < head * 2 / 3) m.set(x, yard - 2, z, gasket ? c + "_slab" : slab(c), "type", "top");
        }
    }

    // ---- Lateen sails -------------------------------------------------------------------------

    /**
     * A three-cornered sail on a long yard that crosses the mast at {@code cross} and climbs aft, set
     * on one side of the mast and bellying that way.
     */
    void lateen(int mast, int side, int cross, double slope, int clew, int ahead, int back, double belly) {
        int peak = (int) Math.round(cross + slope * back), low = (int) Math.round(cross - slope * ahead);
        int prev = Integer.MIN_VALUE;
        for (int x = mast + ahead; x >= mast - back; x--) {
            int y = yard(mast, cross, slope, x), from = prev == Integer.MIN_VALUE ? y : Math.min(prev + 1, y);
            for (int q = from; q <= y; q++) m.set(x, q, side, spar, "axis", slope > 1 && q > from ? "y" : "x");
            // The underside of the step, so that the spar slants and does not climb like a stair.
            if (prev != Integer.MIN_VALUE && y > prev && m.air(x, from - 1, side)) m.set(x, from - 1, side, spar, "axis", "x");
            prev = y;
        }
        if (set == Sails.NONE) return;
        int n = ahead + back + 1;
        if (set == Sails.FURLED) {
            for (int i = 1; i < n - 1; i++) {
                int x = mast + ahead - i, y = yard(mast, cross, slope, x) - 1;
                while (!m.air(x, y, side)) y--;
                boolean gasket = i % 4 == 2;
                m.set(x, y, side, gasket || cloth == Sailcloth.TANNED && i % 4 == 0 ? "minecraft:brown_wool" : cloth == Sailcloth.TANNED ? "minecraft:terracotta" : wool("white"));
            }
            return;
        }
        int tall = peak + 2;
        int[][] at = new int[n + 2][tall];
        for (int[] r : at) java.util.Arrays.fill(r, -1);
        for (int i = 0; i < n; i++) {
            int x = mast + ahead - i;
            double f = i / (double) (n - 1);
            int hi = yard(mast, cross, slope, x) - 1;
            double foot = low - 1 + (clew - low + 1) * Math.min(1, f / 0.93) + Math.sin(f * Math.PI) * 1.2;
            // The leech runs up from the clew to the peak, hollowed a little.
            if (f > 0.93) foot = clew + (hi - clew) * Math.pow((f - 0.93) / 0.07, 1.5);
            for (int y = (int) Math.round(foot); y <= hi; y++) if (y > 0) {
                double v = (hi - y + 0.5) / Math.max(1.0, hi - foot + 1);
                at[i + 1][y] = (int) Math.round(belly * Math.sin(Math.PI * Math.min(1, f * 1.02)) * Math.sin(Math.PI * Math.pow(v, 0.75) * 0.8));
            }
        }
        for (int i = 1; i <= n; i++) for (int y = 1; y < tall - 1; y++) {
            int f = at[i][y];
            if (f < 0) continue;
            int x = mast + ahead - i + 1;
            boolean edge = at[i][y - 1] < 0 || at[i + 1][y] < 0;
            double stripe = Math.max(2, n / 8.0);
            boolean red = cloth == Sailcloth.STRIPED && Math.floorMod((int) (i / stripe), 2) == 0 || cloth == Sailcloth.CROSS && cross(i / (double) n, y, low, peak, clew, n);
            String c = cloth == Sailcloth.TANNED ? edge ? "minecraft:brown_wool" : "minecraft:terracotta" : wool(red ? "red" : edge && cloth != Sailcloth.STRIPED ? "light_gray" : "white");
            if (m.air(x, y, side * (1 + f)) || f > 0) m.set(x, y, side * (1 + f), c);
            int up = at[i][y + 1], down = at[i][y - 1];
            int from = Math.min(up < 0 ? 0 : up, down < 0 ? f : down) + 1;
            if (up < 0 && f > 0 || up >= 0 && f - up > 1 || down >= 0 && f - down > 1) from--;
            for (int k = from; k < f; k++) m.setIfAir(x, y, side * (1 + k), c);
            if (up == f + 1) m.stairs(x, y, side * (2 + f), shaped(c), Mason.dir(0, -side), true);
            if (down == f + 1) m.stairs(x, y, side * (2 + f), shaped(c), Mason.dir(0, -side), false);
        }
    }

    private static boolean cross(double f, int y, int low, int peak, int clew, int n) {
        double x = (f - 0.66) * n, q = y - (clew + (peak - clew) * 0.40), arm = Math.max(2, (peak - clew) * 0.22), thick = Math.max(0.6, arm * 0.2);
        return Math.abs(x) <= thick && Math.abs(q) <= arm || Math.abs(q) <= thick && Math.abs(x) <= arm;
    }

    private static int yard(int mast, int cross, double slope, int x) {
        return (int) Math.round(cross + slope * (mast - x));
    }

    // ---- Colours ------------------------------------------------------------------------------

    /** A swallow-tailed streamer blowing forward from (x, y, z), in slow waves. */
    void pennant(int x, int y, int z, int length) {
        String a = cloth == Sailcloth.TANNED ? wool("orange") : wool("red"), b = wool(cloth == Sailcloth.TANNED ? "brown" : "white");
        int wave = 0;
        for (int i = 0; i < length; i++) {
            int w = length < 7 ? 0 : (int) Math.round(Math.sin(i * 0.75) * 1.0), from = wave;
            boolean tail = i >= length * 2 / 3;
            for (int q = Math.min(w, from); q <= Math.max(w, from); q++) {
                m.setIfAir(x + i, y, z + q, tail ? b : a);
                if (length >= 7 && i < length / 3) m.setIfAir(x + i, y - 1, z + q, b);
            }
            wave = w;
        }
    }
}
