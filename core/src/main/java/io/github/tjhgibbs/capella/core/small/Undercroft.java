package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;

import java.util.ArrayList;
import java.util.List;

/**
 * The vaults under a quay, a block above the water or, where the quay is too low for that, sunk below it: a grid of groined bays, some thrown together into halls by open
 * arches, some shut off as stores behind doors or grilles. The widest quays have a flooded canal down the middle, crossed
 * by bridges and open to the sea at the end; outer bays may have a water gate. In deep water there is a dry cellar below
 * the lot, which runs from one side to the other underneath whatever lies between.
 */
final class Undercroft {
    private enum Way { WALL, OPEN, DOOR, GRILLE }

    /** Standing level of the cellar, and the least depth of water it fits in. */
    private static final int CELLAR = -6, CELLAR_DEPTH = 9;
    private final Quay k;
    private final Mason m;
    private final Style s;
    private final double seed;
    private final int[] xs, zs;
    /** The level of the floor blocks: 0, or below the water under a quay too low for vaults above it. */
    private final int floor;
    /** Bays along and across, and the clear height of a vault at its crown. */
    private final int nc, nr, top;
    private final int canal;
    private final boolean[][] cell, gate, wet, stair;
    private final Way[][] alongX, alongZ;
    /** Walls that a flight of steps leans on, which can have no door in them. */
    private final boolean[][] leaned;
    private int cellarAt = -1;
    private final VaultRooms rooms;

    Undercroft(Quay k) {
        this.k = k;
        m = k.m;
        s = k.s;
        seed = k.seed;
        rooms = new VaultRooms(k);
        xs = k.xLines;
        zs = k.zLines;
        nc = xs.length - 1;
        nr = zs.length - 1;
        floor = floor(k.q);
        top = k.q - 2 - floor;
        canal = floor == 0 && k.mainRows >= 3 && k.d >= 5 ? k.mainRow + k.mainRows / 2 : -1;
        cell = new boolean[nc][nr];
        gate = new boolean[nc][nr];
        wet = new boolean[nc][nr];
        stair = new boolean[nc][nr];
        alongX = new Way[nc + 1][nr];
        alongZ = new Way[nc][nr + 1];
        leaned = new boolean[nc][nr + 1];
    }

    private static int floor(int q) {
        return q >= Quay.VAULTED ? 0 : q - 6;
    }

    /** Whether there is depth enough for vaults under a quay of this height. */
    static boolean deepEnough(int q, int d) {
        return q >= Quay.VAULTED || d >= 2 - floor(q);
    }

    /** Clear height at the j-th cell of a pointed vault n wide and {@code top} high at the crown. */
    static double rise(int j, int n, int top) {
        int spring = Math.max(2, top - (top > 5 ? 3 : 2));
        double f = Math.min(1, (Math.min(j, n - 1 - j) + .5) / (n / 2.0));
        return Math.round(2 * (spring + (top - spring) * (1 - Math.pow(1 - f, 1.7)))) / 2.0;
    }

    void build() {
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) cell[i][r] = fits(i, r);
        plan();
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) if (cell[i][r]) vault(i, r);
        for (int i = 0; i <= nc; i++) for (int r = 0; r < nr; r++) if (alongX[i][r] != null) opening(xs[i], true, r, alongX[i][r]);
        for (int i = 0; i < nc; i++) for (int r = 0; r <= nr; r++) if (alongZ[i][r] != null) opening(zs[r], false, i, alongZ[i][r]);
        if (canal >= 0) canal();
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) if (cell[i][r]) outer(i, r);
        deckStairs();
        if (cellarAt >= 0) cellar();
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) if (cell[i][r]) furnish(i, r);
    }

    private boolean fits(int i, int r) {
        for (int x = xs[i] - 1; x <= xs[i + 1] + 1; x++) for (int z = zs[r] - 1; z <= zs[r + 1] + 1; z++) if (!k.deck(x, z)) return false;
        return true;
    }

    private boolean cell(int i, int r) {
        return i >= 0 && r >= 0 && i < nc && r < nr && cell[i][r];
    }

    private double chance(String key, int i, int r) {
        return Hash.hash(seed, key, i, 0, r);
    }

    // ---- Plan ----------------------------------------------------------------------------------

    private boolean aisle(int r) {
        return canal >= 0 && Math.abs(r - canal) == 1;
    }

    private void plan() {
        int[] room = new int[nc * nr];
        for (int i = 0; i < room.length; i++) room[i] = i;
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r]) continue;
            // The first bay of the canal is dry, and joins the walks on its two sides.
            wet[i][r] = r == canal && i > 0;
        }
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r]) continue;
            if (cell(i - 1, r)) alongX[i][r] = way(i, r, true);
            if (cell(i, r - 1)) alongZ[i][r] = way(i, r, false);
        }
        planCellar();
        planStairs();
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r]) continue;
            if (passable(alongX[i][r]) && !wet[i][r] && !wet[i - 1][r]) join(room, i * nr + r, (i - 1) * nr + r);
            if (passable(alongZ[i][r]) && !wet[i][r] && !wet[i][r - 1]) join(room, i * nr + r, i * nr + r - 1);
        }
        // Knock doors through until every bay can be reached.
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r] || wet[i][r]) continue;
            if (cell(i - 1, r) && !wet[i - 1][r] && join(room, i * nr + r, (i - 1) * nr + r)) alongX[i][r] = Way.DOOR;
            if (cell(i, r - 1) && !wet[i][r - 1] && !leaned[i][r] && join(room, i * nr + r, i * nr + r - 1)) alongZ[i][r] = Way.DOOR;
        }
        if (cellarAt >= 0) join(room, cellarAt * nr + cellarRows()[0], cellarAt * nr + cellarRows()[cellarRows().length - 1]);
        fillCutOff(room);
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r] || wet[i][r] || stair[i][r] || overCellar(i, r)) continue;
            gate[i][r] = floor == 0 && outward(i, r) != null && !beside(i, r) && Math.floorMod(i + r * 2 + (int) (seed % 3), 3) == 0;
        }
    }

    /** Bays that no steps lead to stay solid ground. */
    private void fillCutOff(int[] room) {
        boolean[] reached = new boolean[nc * nr];
        for (int[] f : flights) reached[root(room, f[0] * nr + f[1])] = true;
        // The steps in the face have a door into vaults that stand above the water.
        if (floor == 0) for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) if (cell[i][r] && beside(i, r)) reached[root(room, i * nr + r)] = true;
        for (int i = 0; i < nc; i++) for (int r = 0; r < nr; r++) {
            if (!cell[i][r] || wet[i][r] || reached[root(room, i * nr + r)]) continue;
            cell[i][r] = false;
            alongX[i][r] = alongX[i + 1][r] = null;
            alongZ[i][r] = alongZ[i][r + 1] = null;
        }
    }

    private static boolean passable(Way w) {
        return w == Way.OPEN || w == Way.DOOR;
    }

    private static int root(int[] of, int i) {
        while (of[i] != i) i = of[i];
        return i;
    }

    /** @return whether the two were apart */
    private static boolean join(int[] of, int a, int b) {
        int ra = root(of, a), rb = root(of, b);
        of[ra] = rb;
        return ra != rb;
    }

    private Way way(int i, int r, boolean x) {
        double c = chance(x ? "way-x" : "way-z", i, r);
        if (r == canal && x) return i == 1 ? Way.WALL : Way.OPEN;
        if (!x && (r == canal || r - 1 == canal)) return Way.OPEN;
        if (x && aisle(r)) return i % 4 == 2 ? Way.DOOR : Way.OPEN;
        if (x) return c < .3 ? Way.DOOR : c < .55 ? Way.WALL : c < .75 ? Way.GRILLE : Way.OPEN;
        return c < .45 ? Way.DOOR : c < .6 ? Way.OPEN : c < .78 ? Way.GRILLE : Way.WALL;
    }

    /** Which way the sea lies from a bay: {dx, dz}, or null where none of its walls is the quay's face. */
    private int[] outward(int i, int r) {
        int xc = (xs[i] + xs[i + 1]) / 2, zc = (zs[r] + zs[r + 1]) / 2;
        if (!k.deck(xc, zs[r + 1] + 2)) return new int[]{0, 1};
        if (!k.deck(xc, zs[r] - 2)) return new int[]{0, -1};
        if (!k.deck(xs[i + 1] + 2, zc)) return new int[]{1, 0};
        return null;
    }

    /** Whether the steps in the south face run past this bay. */
    private boolean beside(int i, int r) {
        return zs[r + 1] == k.z1 - 1 && k.stairAt(xs[i], xs[i + 1]);
    }

    /**
     * Stairs from the deck stand in pairs of bays: near the shore, near the end, and one more in the middle of the
     * longest. They want ground that nothing on the deck has claimed.
     */
    private final List<int[]> flights = new ArrayList<>();

    private void planStairs() {
        int n = Math.max(2, 1 + k.l / 48), last = k.mainRow + k.mainRows - 1;
        for (int f = 0; f < n; f++) {
            int want = (int) Math.round((nc - 2) * (n == 1 ? .5 : f / (double) (n - 1)));
            int[] best = null;
            for (int i = 0; i + 1 < nc; i++) for (int r = k.mainRow; r <= last; r++) {
                if (!cell[i][r] || !cell(i + 1, r) || r == canal || overCellar(i, r) || overCellar(i + 1, r) || stair[i][r] || stair[i + 1][r]) continue;
                if (beside(i, r) || beside(i + 1, r)) continue;
                if (xs[i] + k.q - floor >= xs[i + 2]) continue;
                for (int za : new int[]{zs[r] + 1, zs[r + 1] - 2}) {
                    if (!k.free(xs[i], xs[i] + k.q - floor + 1, za - 1, za + 2)) continue;
                    // Out of the way of the sheds: along the edge of a narrow quay, beside the canal of a broad one.
                    int score = Math.abs(i - want) * 4 + (Math.floorMod(r + f, 2) == 0 ? 0 : 3) + (canal >= 0 ? aisle(r) ? 0 : 5 : 9 - Math.min(9, Math.abs(za)));
                    // A flight leans on one wall: not the only one between the body and an arm of the head.
                    int line = za == zs[r] + 1 ? r : r + 1;
                    if (line == k.mainRow && (cell(i, r - 1) || cell(i + 1, r - 1)) || line == last + 1 && (cell(i, r + 1) || cell(i + 1, r + 1))) {
                        if (!flights.isEmpty() || !k.waterStairs.isEmpty()) continue;
                        score += 100;
                    }
                    if (best == null || score < best[2]) best = new int[]{i, r, score, za};
                }
            }
            if (best == null) continue;
            int i = best[0], r = best[1];
            flights.add(best);
            stair[i][r] = stair[i + 1][r] = true;
            alongX[i + 1][r] = Way.OPEN;
            int line = best[3] == zs[r] + 1 ? r : r + 1;
            for (int c = i; c <= i + 1; c++) if (alongZ[c][line] != null && line != canal && line != canal + 1) {
                leaned[c][line] = true;
                alongZ[c][line] = Way.WALL;
            }
            k.take(xs[i], xs[i] + k.q - floor + 2, best[3] - 1, best[3] + 2);
        }
    }

    // ---- Vaults --------------------------------------------------------------------------------

    private void vault(int i, int r) {
        int xa = xs[i] + 1, xb = xs[i + 1] - 1, za = zs[r] + 1, zb = zs[r + 1] - 1, nx = xb - xa + 1, nz = zb - za + 1;
        for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) {
            double h = Math.max(rise(z - za, nz, top), rise(x - xa, nx, top));
            int clear = (int) Math.floor(h);
            for (int y = 1; y <= clear; y++) m.clear(x, floor + y, z);
            boolean rib = Math.min(x - xa, xb - x) == Math.min(z - za, zb - z);
            if (h > clear && clear < top) m.slab(x, floor + clear + 1, z, rib ? s.trim.slab(seed, x, clear, z, 0) : k.wall.slab(seed, x, clear, z, 0), true);
            else if (rib && clear < top) m.set(x, floor + clear + 1, z, s.trim.block(seed, x, clear, z, 0));
            m.set(x, floor, z, k.setts.block(seed, x, 0, z, 0));
        }
        for (int x : new int[]{xs[i], xs[i + 1]}) for (int z : new int[]{zs[r], zs[r + 1]}) for (int y = 1; y <= top; y++) m.set(x, floor + y, z, s.trim.block(seed, x, y, z, 0));
    }

    /** A way through the wall on a grid line, one block thick. */
    private void opening(int line, boolean crossX, int at, Way w) {
        int[] ls = crossX ? zs : xs;
        int a = ls[at] + 1, b = ls[at + 1] - 1, n = b - a + 1, da = a + (n - 1) / 2 - (n % 2 == 1 ? 1 : 0), db = b - (da - a);
        for (int c = a; c <= b; c++) {
            int x = crossX ? line : c, z = crossX ? c : line;
            int clear = switch (w) {
                case WALL -> 0;
                case OPEN -> (int) Math.floor(rise(c - a, n, top));
                case DOOR, GRILLE -> c < da || c > db ? 0 : Math.min(top, db - da < 2 || c > da && c < db ? 3 : 2);
            };
            if (w == Way.OPEN) {
                for (int y = 1; y <= clear; y++) m.clear(x, floor + y, z);
                if (clear < top) m.set(x, floor + clear + 1, z, s.trim.block(seed, x, clear, z, 0));
            } else if (clear > 0) {
                for (int y = 1; y <= clear; y++) {
                    if (w == Way.GRILLE) m.set(x, floor + y, z, "minecraft:iron_bars");
                    else m.clear(x, floor + y, z);
                }
                if (clear == 2 && top > 2) m.stairs(x, floor + 3, z, s.trim.stairs(seed, x, 3, z, 0), crossX ? Mason.dir(0, c == da ? -1 : 1) : Mason.dir(c == da ? -1 : 1, 0), true);
                if (w == Way.GRILLE && clear == 2 && top > 2) m.set(x, floor + 3, z, s.trim.block(seed, x, 3, z, 0));
            } else if (w != Way.WALL && (c == da - 1 || c == db + 1)) for (int y = 1; y <= 3 && y <= top; y++) m.set(x, floor + y, z, s.trim.block(seed, x, y, z, 0));
        }
    }

    /** Water from wall to wall, out to sea through the end, with humped bridges that a boat can pass under. */
    private void canal() {
        int za = zs[canal] + 1, zb = zs[canal + 1] - 1;
        for (int x = xs[1] + 1; x <= k.l; x++) for (int z = za; z <= zb; z++) {
            boolean out = x >= xs[nc];
            int clear = out ? (int) Math.floor(rise(z - za, zb - za + 1, top)) : 0;
            for (int y = -2; y <= (out ? clear : 0); y++) if (x < k.l || y < 0) m.clear(x, y, z);
        }
        // A kerb of dressed stone along both banks.
        for (int x = xs[1] + 1; x < xs[nc]; x++) for (int z : new int[]{zs[canal], zs[canal + 1]}) for (int y = -2; y <= 0; y++)
            m.set(x, y, z, s.trim.block(seed, x, y, z, 0));
        for (int i = 3; i < nc; i += 3) {
            int xc = (xs[i] + xs[i + 1]) / 2;
            for (int x = xc; x <= xc + 1; x++) for (int z = za; z <= zb; z++) {
                String tread = s.trim.stairs(seed, x, 1, z, 0);
                if (z == za || z == zb) {
                    m.stairs(x, 1, z, tread, z == za ? "south" : "north", false);
                    m.stairs(x, 0, z, tread, z == za ? "north" : "south", true);
                } else m.set(x, 1, z, s.trim.block(seed, x, 1, z, 0));
            }
        }
    }

    /** What an outer wall has in it: a water gate with a slip for a boat, or a loop. */
    private void outer(int i, int r) {
        int[] o = outward(i, r);
        if (o == null || floor < 0 || wet[i][r] || beside(i, r)) return;
        int xc = (xs[i] + xs[i + 1]) / 2, zc = (zs[r] + zs[r + 1]) / 2;
        int wall = o[0] != 0 ? xs[i + 1] : o[1] > 0 ? zs[r + 1] : zs[r], sign = o[0] + o[1];
        int deep = Math.min(3, (o[0] != 0 ? xs[i + 1] - xs[i] : zs[r + 1] - zs[r]) - 3);
        if (!gate[i][r]) {
            for (int v = 0; v <= 1; v++) for (int y = 2; y <= Math.min(3, top - 1); y++) {
                if (o[0] != 0) m.clear(wall + sign * v, y, zc);
                else m.clear(xc, y, wall + sign * v);
            }
            return;
        }
        for (int c = -1; c <= 1; c++) for (int v = -deep; v <= 2; v++) {
            int x = o[0] != 0 ? wall + sign * v : xc + c, z = o[0] != 0 ? zc + c : wall + sign * v;
            int up = v < 0 ? 0 : v == 2 ? -1 : c == 0 ? Math.min(4, top) : Math.min(3, top);
            for (int y = -2; y <= up; y++) m.clear(x, y, z);
            if (v == 0 || v == 1) {
                if (up < top && c == 0) m.set(x, up + 1, z, s.trim.block(seed, x, up, z, 0));
                if (c != 0) m.stairs(x, up, z, s.trim.stairs(seed, x, up, z, 0), o[0] != 0 ? Mason.dir(0, c) : Mason.dir(c, 0), true);
            }
        }
    }

    /** Broad straight flights, coming up through a kerbed hatch in the deck. */
    private void deckStairs() {
        int q = k.q, steps = q - 1 - floor;
        for (int[] f : flights) {
            int x0 = xs[f[0]] + 1, za = f[3];
            for (int t = 0; t < steps; t++) for (int z = za; z <= za + 1; z++) {
                int x = x0 + t, tread = floor + 1 + t;
                for (int y = tread + 1; y <= Math.min(q - 1, tread + 4); y++) m.clear(x, y, z);
                for (int y = floor + 1; y < tread; y++) m.set(x, y, z, k.wall.block(seed, x, y, z, 0));
                m.stairs(x, tread, z, s.trim.stairs(seed, x, tread, z, 0), "east", false);
            }
            int from = x0 + Math.max(0, steps - 5), to = x0 + steps - 2;
            for (int x = from - 1; x <= to; x++) for (int z = za - 1; z <= za + 2; z++) {
                if (x >= from && z >= za && z <= za + 1) continue;
                if (x < from || z < za || z > za + 1) hatch(x, z);
            }
            for (int z : new int[]{za - 1, za + 2}) if (z == za + 2) k.wares.lamp(to + 1, z, 0, -1, true);
            else hatch(to + 1, z);
        }
    }

    private void hatch(int x, int z) {
        if (m.air(x, k.q, z)) m.set(x, k.q, z, s.trim.block(seed, x, k.q, z, 0));
        m.slab(x, k.q + 1, z, s.trim.slab(seed, x, k.q + 1, z, 0), false);
    }

    // ---- The cellar ----------------------------------------------------------------------------

    /** The cellar's rows: the outermost of the main body, or the only one. */
    private int[] cellarRows() {
        return k.mainRows == 1 ? new int[]{k.mainRow} : new int[]{k.mainRow, k.mainRow + k.mainRows - 1};
    }

    private boolean overCellar(int i, int r) {
        if (cellarAt < 0 || i < cellarAt || i > cellarAt + 2) return false;
        for (int c : cellarRows()) if (c == r) return true;
        return false;
    }

    /** Three bays long, somewhere past the middle, clear of the steps in the face. */
    private void planCellar() {
        if (floor < 0 || k.d < CELLAR_DEPTH || nc < (k.mainRows == 1 ? 12 : 6)) return;
        for (int t = 0; t < nc; t++) for (int i : new int[]{nc / 2 - 1 + t, nc / 2 - 1 - t}) {
            if (i < 1 || i + 2 >= nc || xs[i + 1] - xs[i] < 5) continue;
            boolean ok = true;
            for (int c = i; c <= i + 2; c++) for (int r : cellarRows()) ok &= cell[c][r] && !beside(c, r);
            if (!ok) continue;
            cellarAt = i;
            for (int r : cellarRows()) for (int c = i; c <= i + 2; c++) stair[c][r] |= c == i;
            return;
        }
    }

    private void cellar() {
        int c = cellarAt;
        for (int r : cellarRows()) {
            for (int i = c + 1; i <= c + 2; i++) {
                int xa = xs[i] + 1, xb = xs[i + 1] - 1, za = zs[r] + 1, zb = zs[r + 1] - 1;
                for (int x = xa; x <= xb; x++) for (int z = za; z <= zb; z++) {
                    double h = Math.max(rise(z - za, zb - za + 1, 4), rise(x - xa, xb - xa + 1, 4));
                    for (int y = 0; y < Math.floor(h); y++) m.clear(x, CELLAR + y, z);
                    m.set(x, CELLAR - 1, z, k.setts.block(seed, x, CELLAR - 1, z, 0));
                }
            }
            // The two rooms are parted by a grille with a gap at one end: whoever is inside sees who comes.
            int za = zs[r] + 1, zb = zs[r + 1] - 1;
            for (int z = za; z <= zb; z++) for (int y = CELLAR; y < CELLAR + 3; y++) {
                if (z >= zb - 1 && y < CELLAR + 2) m.clear(xs[c + 2], y, z);
                else if (z > za && z < zb - 1 && y < CELLAR + 2) m.set(xs[c + 2], y, z, "minecraft:iron_bars");
            }
            int lane = r == k.mainRow ? zs[r] + 1 : zs[r + 1] - 2;
            for (int t = 0; t < 1 - CELLAR; t++) for (int z = lane; z <= lane + 1; z++) {
                int x = xs[c] + 1 + t, stand = -t;
                for (int y = stand; y <= Math.min(0, stand + 2); y++) m.clear(x, y, z);
                if (stand > CELLAR) m.stairs(x, stand - 1, z, s.trim.stairs(seed, x, stand - 1, z, 0), "west", false);
            }
            int curb = lane == zs[r] + 1 ? lane + 2 : lane - 1;
            for (int x = xs[c] + 2; x <= xs[c] + 4; x++) m.set(x, 1, curb, s.trim.wall(seed, x, 1, curb, 0));
        }
        if (cellarRows().length < 2) return;
        // Under the canal, or through the middle wall: low and narrow, a lamp in a niche every few steps.
        int xc = (xs[c + 2] + xs[c + 3]) / 2, r0 = cellarRows()[0], r1 = cellarRows()[1];
        for (int z = zs[r0 + 1]; z <= zs[r1]; z++) for (int x = xc; x <= xc + 1; x++) for (int y = CELLAR; y < CELLAR + 2; y++) m.clear(x, y, z);
        for (int z = zs[r0 + 1] + 2; z < zs[r1]; z += 7) m.set(xc + 2, CELLAR + 1, z, "minecraft:lantern", "hanging", "false");
    }

    // ---- Contents ------------------------------------------------------------------------------

    private void furnish(int i, int r) {
        int xa = xs[i] + 1, xb = xs[i + 1] - 1, za = zs[r] + 1, zb = zs[r + 1] - 1, xc = (xs[i] + xs[i + 1]) / 2, zc = (zs[r] + zs[r + 1]) / 2;
        // Lamps burn in every other bay, over the steps and low over the canal; the bays between borrow their light.
        if (top >= 3 && (wet[i][r] ? i % 2 == 1 : stair[i][r] || Math.floorMod(i + r, 2) == 0)) lamp(xc, zc, wet[i][r] ? 3 : Math.max(3, top - 1));
        // A boat lies where the canal runs longest without a bridge.
        if (wet[i][r] && i % 3 == 2 && i > nc - 5 && i < nc - 1 && zb - za >= 4) k.wares.moor(xs[i] - 2, za + 1);
        if (cellarAt >= 0 && (i == cellarAt + 1 || i == cellarAt + 2) && overCellar(i, r)) cellarGoods(i, xa, xb, za, zb);
        if (!k.furnish || wet[i][r] || stair[i][r] || gate[i][r] || xb - xa < 3 || zb - za < 3) return;
        VaultRooms.Use[] all = VaultRooms.Use.values();
        // A bay with one way in is a place to hide, or to be shut up in; through aisles hold only trade.
        int turn = Math.floorMod(i * 2 + r * 3 + (int) (seed % 11), 7);
        VaultRooms.Use use = dead(i, r) ? new VaultRooms.Use[]{VaultRooms.Use.DEN, VaultRooms.Use.CELL, VaultRooms.Use.ARMS}[turn % 3] : aisle(r) ? all[turn % 4] : all[turn];
        rooms.fit(use, xa, xb, za, zb, floor + 1, (x, z) -> way(i, r, x, z, xa, xb, za, zb));
    }

    private void lamp(int x, int z, int at) {
        if (!m.air(x, floor + at, z) || m.air(x, floor + top + 1, z)) return;
        m.set(x, floor + at, z, "minecraft:lantern", "hanging", "true");
        for (int y = at + 1; y <= top; y++) m.set(x, floor + y, z, "minecraft:iron_chain", "axis", "y");
    }

    /** Whether a cell lies before a door or an arch of this bay. */
    private boolean way(int i, int r, int x, int z, int xa, int xb, int za, int zb) {
        if (x == xa && before(alongX[i][r], z, za, zb) || x == xb && before(alongX[i + 1][r], z, za, zb)) return true;
        if (z == za && before(alongZ[i][r], x, xa, xb) || z == zb && before(alongZ[i][r + 1], x, xa, xb)) return true;
        return beside(i, r) && z >= zb - 1;
    }

    private static boolean before(Way w, int c, int a, int b) {
        if (w == null || w == Way.WALL) return false;
        return w == Way.OPEN ? c > a && c < b : Math.abs(2 * c - a - b) <= 3;
    }

    /** A bay with one way in, where something worth finding may be kept. */
    private boolean dead(int i, int r) {
        int n = 0;
        if (passable(alongX[i][r])) n++;
        if (passable(alongX[i + 1][r])) n++;
        if (passable(alongZ[i][r])) n++;
        if (passable(alongZ[i][r + 1])) n++;
        return n == 1;
    }

    private void cellarGoods(int i, int xa, int xb, int za, int zb) {
        if (i == cellarAt + 2) {
            m.set(xb, CELLAR, za, "minecraft:chest", "facing", "west");
            m.set(xb, CELLAR, za + 1, "minecraft:barrel", "facing", "up");
            m.set(xb, CELLAR + 1, za + 1, "minecraft:candle", "candles", "3", "lit", "true");
            if (k.furnish) for (int z = zb - 1; z <= zb; z++) m.set(xb, CELLAR, z, "minecraft:hay_block", "axis", "z");
        } else if (k.furnish) for (int x = xb - 1; x <= xb; x++) for (int y = CELLAR; y <= CELLAR + 1; y++) m.set(x, y, za, "minecraft:barrel", "facing", "south");
        int x = (xa + xb) / 2, z = (za + zb) / 2;
        if (!m.air(x, CELLAR + 4, z) && m.air(x, CELLAR + 3, z)) m.set(x, CELLAR + 3, z, "minecraft:lantern", "hanging", "true");
    }
}
