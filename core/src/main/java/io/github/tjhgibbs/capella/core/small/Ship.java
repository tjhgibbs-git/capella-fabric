package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One decked ship as she is being built: her measurements, which everything hangs on, and her blocks. Decks are named
 * by the level a player stands at. The castles are stacks of storeys over the ends of the weather deck: storey i has its
 * floor at {@code weather + i * storey}, and the open deck in front of it ends at its break.
 */
final class Ship {
    record Mast(int x, int r, int foot, int top, int crow, int crowR) {
    }

    final BuildingParams p;
    final BuildingType type;
    final double seed;
    final Mason m;
    final ShipTimbers t;
    final HullLines lines;
    /** Length from transom to stem, half the greatest beam, draught, weather deck, masthead and the height of a storey. */
    final int l, b, d, weather, top, storey;
    /** Standing levels inside the hull, the hold first and the weather deck last. */
    final int[] decks;
    /** Last x of each storey of the sterncastle, and first x of each of the forecastle, lowest first. */
    final int[] aft, fore;
    final Mast main;
    final Mast foremast;
    /** From the main mast aft. */
    final List<Mast> mizzens = new ArrayList<>();
    /** First x of the entry port, and how wide it is. */
    final int port, portWide;
    final boolean furnish;
    /** Where the gangplank comes down, if there is one: a cell of its foot. */
    int footX, footZ;
    /** Landings and doorsteps: from each of them every other on its level has to be in reach. */
    final List<int[]> goals = new ArrayList<>();
    /** Where one stands on the open stairs of the castles. */
    final List<int[]> climbs = new ArrayList<>();
    /** The feet and heads of the stairs, and the doors, below decks: there is a light near most of them. */
    final List<int[]> dark = new ArrayList<>();
    /** Where one steps on to the castle stairs and the gangplank: no well or rail may take these. */
    final Set<Long> feet = new HashSet<>();
    /** Cells over a stair or its foot that nothing may be hung in. */
    final Set<Long> head = new HashSet<>();
    private final Set<Long> kept = new HashSet<>();

    Ship(BuildingParams p) {
        this.p = p;
        type = p.get(Params.TYPE);
        seed = p.seed();
        m = new Mason(seed);
        t = ShipTimbers.of(p.get(Params.SHIP_TIMBER));
        furnish = p.bool(Params.FURNISHINGS);
        l = p.integer(Params.LENGTH);
        top = p.integer(Params.HEIGHT);
        boolean carrack = type == BuildingType.CARRACK, cog = type == BuildingType.COG;
        b = halfBeam(p.integer(Params.WIDTH), l);
        d = Math.max(2, Math.min(9, (int) Math.round((2 * b + 1) * (carrack ? 0.31 : 0.29))));
        int[] below = switch (d) {
            case 2 -> new int[]{-1};
            case 3 -> new int[]{-2};
            case 4 -> new int[]{-3, 1};
            case 5 -> new int[]{-4, 1};
            case 6 -> new int[]{-5, 1};
            case 7 -> new int[]{-6, -2, 2};
            case 8 -> new int[]{-7, -2, 3};
            default -> new int[]{-7, -2, 3};
        };
        weather = cog ? d + 1 : new int[]{2, 3, 5, 5, 6, 6, 8, 8}[d - 2];
        decks = java.util.Arrays.copyOf(below, below.length + 1);
        decks[below.length] = weather;
        storey = carrack ? l < 90 ? 4 : 5 : cog ? l < 27 ? 3 : 5 : l < 35 ? 3 : 4;
        lines = new HullLines(l, 2 * b + 1, d, weather, carrack ? HullLines.Form.ROUND : cog ? HullLines.Form.COG : HullLines.Form.LEAN);

        // A stumpy rig gets low castles, so that there is still room to set a sail over them.
        int high = carrack ? Math.max(1, Math.min(l < 58 ? 2 : 3, (int) ((0.36 * top - weather) / storey))) : 1;
        int bows = carrack ? Math.max(1, Math.min(l < 58 ? 1 : 2, (int) ((0.30 * top - weather) / storey))) : cog ? 1 : 0;
        if (carrack) {
            double[] at = {0.335, 0.21, 0.108};
            aft = new int[high];
            for (int i = 0; i < high; i++) aft[i] = (int) Math.round(at[i] * l);
            for (int i = 1; i < high; i++) aft[i] = Math.min(aft[i], aft[i - 1] - storey - 2);
            fore = new int[bows];
            fore[0] = (int) Math.round(0.735 * l);
            if (bows > 1) fore[1] = fore[0] + storey + 2;
        } else if (cog) {
            aft = new int[]{(int) Math.round(0.30 * l)};
            fore = new int[]{(int) Math.round(0.86 * l)};
        } else {
            int q = (int) Math.round(0.40 * l);
            boolean poop = l >= 33 && top >= weather + 2 * storey + 12;
            aft = poop ? new int[]{q, (int) Math.round(0.17 * l)} : new int[]{q};
            fore = new int[0];
        }

        int r = l >= 80 && carrack ? 1 : 0;
        if (carrack) {
            main = mast(0.50, r, weather, top, 0.60, r == 1 ? 3 : 2);
            int fx = Math.max(fore[bows - 1] + 3 + r, (int) Math.round(0.83 * l));
            foremast = mast(fx, r, weather + bows * storey, (int) Math.round(top * 0.84), (int) Math.round(top * 0.56), r == 1 ? 3 : 2);
            boolean open = high > 1;
            int mx = open ? aft[1] + (aft[0] - aft[1]) / 2 + 1 : aft[0] / 2;
            mizzens.add(mast(mx, 0, weather + storey, (int) Math.round(top * 0.68), 0, 0));
            if (l >= 90 && high > 2) mizzens.add(mast(aft[2] / 2 + 1, 0, weather + 3 * storey, (int) Math.round(top * 0.58), 0, 0));
        } else if (cog) {
            main = mast(0.52, 0, weather, top, l < 27 ? 0 : 0.80, 2);
            foremast = null;
        } else {
            main = mast(0.585, 0, weather, top, l >= 40 ? 0.74 : 0, 2);
            mizzens.add(mast((int) Math.round(0.265 * l), 0, weather + storey, Math.max(weather + storey + 10, (int) Math.round(top * 0.76)), 0, 0));
            if (l >= 48 && aft.length > 1) mizzens.add(mast((int) Math.round(0.075 * l), 0, weather + 2 * storey, Math.max(weather + 2 * storey + 9, (int) Math.round(top * 0.60)), 0, 0));
            foremast = null;
        }
        portWide = b >= 7 ? 3 : 2;
        int last = (fore.length > 0 ? fore[0] - storey - 1 : (int) (0.85 * l)) - portWide;
        port = Math.max(aft[0] + storey + 1, Math.min(last, main.x + main.r + 3));
    }

    /**
     * Half the breadth of a hull asked to be so wide and so long. Nobody ever floated a ship much more than half as
     * broad as long, so beyond nine parts in twenty she only fills out a third as fast as she is asked to.
     */
    static int halfBeam(int width, int length) {
        double most = length * 0.45;
        if (width <= most) return Math.max(1, (width - 1) / 2);
        return Math.max((int) (most - 1) / 2, (int) Math.round((most + (width - most) * 0.36 - 1) / 2));
    }

    private Mast mast(double at, int r, int foot, int top, double crow, int crowR) {
        return mast((int) Math.round(at * l), r, foot, top, (int) Math.round(crow * top), crowR);
    }

    private static Mast mast(int x, int r, int foot, int top, int crow, int crowR) {
        return new Mast(x, r, foot, top, crow, crowR);
    }

    List<Mast> masts() {
        List<Mast> all = new ArrayList<>(mizzens);
        all.add(main);
        if (foremast != null) all.add(foremast);
        return all;
    }

    /** Half the outside width at the weather deck; aft of the transom as at the transom. */
    int side(int x) {
        return lines.half(Math.max(0, Math.min(l - 1, x)), weather);
    }

    /** Standing level of the highest deck over x. */
    int deckAt(int x) {
        int n = 0;
        for (int a : aft) if (x <= a) n++;
        for (int f : fore) if (x >= f) n++;
        return weather + n * storey;
    }

    /** The top of the bulwark: breast high in the waist, sweeping up to the ends. */
    double rail(int x) {
        return weather + 1.5 + lines.lift(x);
    }

    boolean hull(int x, int y, int z) {
        return Math.abs(z) <= lines.half(x, y);
    }

    /** Inside the planking: a cell with hull on every side of it. */
    boolean within(int x, int y, int z) {
        return hull(x, y, z) && hull(x + 1, y, z) && hull(x - 1, y, z) && hull(x, y, z + 1) && hull(x, y, z - 1) && hull(x, y - 1, z);
    }

    double hash(String salt, int x, int y, int z) {
        return Hash.hash(seed, salt, x, y, z);
    }

    /** Keeps furniture off a cell, by the level a player stands at. */
    void keep(int x, int y, int z) {
        kept.add(key(x, y, z));
    }

    boolean kept(int x, int y, int z) {
        return kept.contains(key(x, y, z));
    }

    boolean full(int x, int y, int z) {
        BlockState s = m.get(x, y, z);
        return s != null && Tide.holds(s);
    }

    /** Floor underfoot and two clear above, and nothing said against using it. */
    boolean free(int x, int y, int z) {
        return m.air(x, y, z) && m.air(x, y + 1, z) && full(x, y - 1, z) && !kept(x, y, z);
    }

    /** Whether one can pass here: through doors and over carpets too, but not over anything one would have to climb. */
    boolean pass(int x, int y, int z) {
        return soft(x, y, z) && soft(x, y + 1, z) && full(x, y - 1, z);
    }

    private boolean soft(int x, int y, int z) {
        BlockState s = m.get(x, y, z);
        return s == null || s.name.endsWith("_door") || s.name.endsWith("_carpet") || s.name.endsWith(":ladder") || s.name.endsWith("air");
    }

    /** All that can be walked to on one level from (x, z) while the given cells are shut. */
    Set<Long> reach(int x, int y, int z, Set<Long> shut) {
        Set<Long> got = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        if (!pass(x, y, z) || shut.contains(key(x, y, z))) return got;
        q.add(new int[]{x, z});
        got.add(key(x, y, z));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] n : new int[][]{{c[0] + 1, c[1]}, {c[0] - 1, c[1]}, {c[0], c[1] + 1}, {c[0], c[1] - 1}}) {
                long k = key(n[0], y, n[1]);
                if (!got.contains(k) && !shut.contains(k) && pass(n[0], y, n[1])) {
                    got.add(k);
                    q.add(n);
                }
            }
        }
        return got;
    }

    /** Keeps a way clear, before anything is put down, between all the goals on one level. */
    void joinGoals(int y) {
        int[] from = null;
        for (int[] g : goals) {
            if (g[1] != y || !pass(g[0], y, g[2])) continue;
            if (from == null) {
                from = g;
                continue;
            }
            // Along what is kept already as far as may be, so that it runs down the lanes and leaves the rest of the deck for furniture.
            java.util.Map<Long, int[]> back = new java.util.HashMap<>();
            java.util.Map<Long, Integer> cost = new java.util.HashMap<>();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(from);
            cost.put(key(from[0], y, from[2]), 0);
            while (!q.isEmpty()) {
                int[] c = q.poll();
                int so = cost.get(key(c[0], y, c[2]));
                for (int[] n : new int[][]{{c[0] + 1, y, c[2]}, {c[0] - 1, y, c[2]}, {c[0], y, c[2] + 1}, {c[0], y, c[2] - 1}}) {
                    if (!pass(n[0], y, n[2])) continue;
                    boolean known = kept(n[0], y, n[2]);
                    int to = so + (known ? 0 : 1);
                    if (to >= cost.getOrDefault(key(n[0], y, n[2]), Integer.MAX_VALUE)) continue;
                    cost.put(key(n[0], y, n[2]), to);
                    back.put(key(n[0], y, n[2]), c);
                    if (known) q.addFirst(n);
                    else q.addLast(n);
                }
            }
            if (!back.containsKey(key(g[0], y, g[2]))) continue;
            for (int[] c = g; c[0] != from[0] || c[2] != from[2]; c = back.get(key(c[0], y, c[2]))) keep(c[0], y, c[2]);
        }
    }

    static long key(int x, int y, int z) {
        return (long) (x + 512) << 40 | (long) (y + 512) << 20 | (z + 512);
    }

    void log(int x, int y, int z, String name, String axis) {
        m.set(x, y, z, name, "axis", axis);
    }
}
