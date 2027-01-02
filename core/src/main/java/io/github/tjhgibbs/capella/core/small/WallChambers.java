package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

import java.util.ArrayList;
import java.util.List;

/**
 * What is inside a castle wall. A thick curtain has vaulted passages one over the other, with a casemate and loops in every
 * bay and stairs in the thickness of the court side, as at Caernarfon and Beaumaris. A thinner wall has arched embrasures
 * open to the court and one stair doubling back on itself up to the walk. Everything stays inside the wall: its ends are
 * solid and its court face flush, so lengths still join each other and the towers.
 */
final class WallChambers {
    private static final int ENDS = 2;
    private final Mason m;
    private final Style s;
    private final Params.BuildingType type;
    private final double seed;
    private final int w, h, z0, z1, from, to;
    private final List<int[]> bays;
    private final boolean walk, furnish, stopped;

    WallChambers(Mason m, Style s, BuildingParams p, int[] run, List<int[]> bays) {
        this.m = m;
        this.s = s;
        this.bays = bays;
        type = p.get(Params.TYPE);
        seed = p.seed();
        w = p.integer(Params.WIDTH);
        h = p.integer(Params.HEIGHT);
        z0 = -w / 2;
        z1 = z0 + w - 1;
        from = run[0];
        to = run[1];
        walk = p.bool(Params.WALKABLE);
        furnish = p.bool(Params.FURNISHINGS);
        stopped = p.get(Params.RUINATION).compareTo(Params.Ruination.BREACHED) >= 0;
    }

    /** Standing levels inside a thick wall, the walk last. From eighteen up each has its own tier of panels outside. */
    static int[] levels(int h) {
        int n = h >= 18 ? (h + 2) / 10 : h >= 13 ? 2 : 1;
        int[] out = new int[n + 1];
        for (int i = 0; i <= n; i++) out[i] = i * h / n;
        return out;
    }

    private static int tallest(int[] levels) {
        int r = 0;
        for (int i = 0; i + 1 < levels.length; i++) r = Math.max(r, levels[i + 1] - levels[i]);
        return r;
    }

    /** Whether the run is thick, tall and long enough for passages and the stairs between them. */
    boolean passages() {
        return type == BuildingType.CURTAIN_WALL && w >= 7 && h >= 10 && to - from + 1 >= tallest(levels(h)) + 4 + 2 * ENDS;
    }

    /** Passages in thick walls, embrasures and a folded stair in the others. {@code stair} is off where gate towers have the way up. */
    void build(boolean stair) {
        if (passages()) {
            gallery();
            return;
        }
        int[] taken = stair ? stairSpan() : null;
        if (taken != null) foldedStair(taken[0], taken[1]);
        if (type == BuildingType.ARCADED_WALL || h < 8) return;
        for (int[] bay : bays) if (taken == null || bay[1] < taken[0] - 1 || bay[0] > taken[1] + 1) embrasure(bay);
    }

    // ---- Thin walls ---------------------------------------------------------------------------

    private int flights() {
        return (h + 5) / 6;
    }

    /** First and last column of the folded stair, centred on the middle bay, or null where there is no room or no walk to reach. */
    int[] stairSpan() {
        int len = (h + flights() - 1) / flights() + 2;
        // A breached wall is climbed by its torn flank, which a stair inside would hollow out.
        if (stopped || !walk || w < 5 || passages() || bays.isEmpty() || to - from + 1 < len + 4) return null;
        if (type == BuildingType.ARCADED_WALL && bays.size() < 3) return null;
        int[] bay = bays.get(bays.size() / 2);
        // An enclosure wall has pilasters on the court side too: its door keeps clear of them.
        int a = type == BuildingType.PLAIN_WALL ? Math.min(bay[0], to - 1 - len) : Math.clamp((bay[0] + bay[1] + 1 - len) / 2, from + 2, to - 1 - len);
        return new int[]{a, a + len - 1};
    }

    /** Flights in two lanes either side of a spine, landings at both ends; the last one comes up beside the court kerb. */
    private void foldedStair(int a, int b) {
        int n = flights(), court = z1 - 1, back = z1 - 3, level = 0;
        // No recess where the back lane runs close behind the face: the panel is filled flush there.
        if (back - 1 <= z0) for (int x = a; x <= b; x++) for (int y = 0; y < h - 2; y++) if (m.air(x, y, z0)) stone(x, y, z0);
        for (int i = 0; i < n; i++) {
            int rise = (i + 1) * h / n - level, dir = i % 2 == 0 ? 1 : -1, lane = (n - 1 - i) % 2 == 0 ? court : back;
            int start = dir > 0 ? a : b, end = dir > 0 ? b : a;
            for (int z = back; z <= court; z++) if (n > 1 || z == court) hollow(start, level, z);
            climb(start, level, lane, rise, dir);
            if (i < n - 1) for (int x = start + dir * (rise + 1); x != end + dir; x += dir) hollow(x, level + rise, lane);
            // A slit half way up, to the court or to the field.
            int k = rise / 2 + 1, face = lane == court ? z1 : z0;
            if (face == z1 || back - 1 <= z0) slit(start + dir * k, level + k + 1, face);
            level += rise;
        }
        door(a);
    }

    /** An arched recess from the court with a step up to the loop, like the ones along the walls of Aigues-Mortes. */
    private void embrasure(int[] bay) {
        int span = bay[1] - bay[0] + 1, half = span % 2 == 0 ? Math.min(2, span / 2) : Math.min(1, span / 2);
        int lo = span % 2 == 0 ? (bay[0] + bay[1] + 1) / 2 - half : (bay[0] + bay[1]) / 2 - half, hi = span % 2 == 0 ? lo + 2 * half - 1 : lo + 2 * half;
        int recess = type == BuildingType.CURTAIN_WALL && h >= 9 ? 1 : 0, slit = stopped ? Math.max(z0 + recess, z1 - 2) : z0 + recess;
        Fortification.Pointed arch = Fortification.Pointed.fit(lo, hi, 0, Math.min(5, h - 5), 2);
        for (int x = lo - 1; x <= hi + 1; x++) for (int y = 0; y <= Math.min(6, h - 3); y++) for (int z = slit + 1; z <= z1; z++) {
            int step = arch.step(x, y);
            if (arch.open(x, y)) m.clear(x, y, z);
            else if (step != 0) m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), step > 0 ? "east" : "west", true);
            else if (z == z1 && arch.ring(x, y)) trim(x, y, z);
        }
        for (int x = lo; x <= hi; x++) m.clear(x, 0, z1 + 1);
        for (int x = lo; x <= hi; x++) m.stairs(x, 0, slit + 1, s.trim.stairs(seed, x, 0, slit + 1, 0), "north", false);
        // In a broken wall they are walled up: the torn end is climbed there, and an open slit would cut the way up.
        if (!stopped) for (int x : loops(lo, hi)) loop(x, 2, z0, slit);
        int deep = z1 - slit;
        int crown = 0;
        while (arch.open((lo + hi) / 2, crown + 1)) crown++;
        if (deep >= 5 && crown >= 3) m.set((lo + hi) / 2, crown, slit + 3, "minecraft:lantern", "hanging", "true");
        if (furnish && deep >= 4) {
            m.set(lo, 0, slit + 2, "minecraft:barrel", "facing", "up");
            if (hi > lo + 1) m.stairs(hi, 0, slit + 2, s.timberStairs, "east", false);
        }
    }

    // ---- Thick walls --------------------------------------------------------------------------

    private void gallery() {
        int[] lv = levels(h);
        int n = lv.length - 1, outer = w >= 8 ? 3 : 2, za = z0 + outer, zb = z1 - 3, a = from + ENDS, b = to - ENDS;
        // Two stairs, mirrored, where there is room: more than one way round.
        int[] ways = b - a + 1 >= 2 * (tallest(lv) + 4) ? new int[]{1, -1} : new int[]{1};
        for (int i = 0; i < n; i++) {
            int L = lv[i], top = L + Math.min(lv[i + 1] - L - 3, 5);
            for (int x = a; x <= b; x++) for (int z = za; z <= zb; z++) vault(x, L, top, z, za, zb);
            for (int b2 = 0; b2 + 1 < bays.size(); b2++) {
                int p0 = bays.get(b2)[1] + 1, p1 = bays.get(b2 + 1)[0] - 1;
                // Every second pier comes down into the passage as a wall with a doorway: somewhere to hold.
                // Never where a stair comes out.
                boolean closed = (b2 + i) % 2 == 1 && zb - za >= 2;
                for (int dir : ways) {
                    int foot = dir > 0 ? a + 1 : b - 1, head = i > 0 ? foot + dir * (lv[i] - lv[i - 1] + 1) : foot;
                    closed &= (foot < p0 || foot > p1) && (head < p0 || head > p1);
                }
                for (int x = Math.max(a, p0); x <= Math.min(b, p1); x++) rib(x, L, top, za, zb, closed);
            }
            for (int[] bay : bays) casemate(bay, L, za);
        }
        // The floors show on the plain court face as courses of dressed stone.
        for (int i = 1; i < n; i++) for (int x = from; x <= to; x++) trim(x, lv[i] - 1, z1);
        List<Integer> doors = new ArrayList<>();
        for (int dir : ways) {
            int foot = dir > 0 ? a + 1 : b - 1;
            for (int i = 0; i < (walk ? n : n - 1); i++) {
                int rise = lv[i + 1] - lv[i], head = foot + dir * (rise + 1);
                hollow(foot, lv[i], z1 - 1);
                opening(foot, lv[i]);
                doors.add(foot);
                climb(foot, lv[i], z1 - 1, rise, dir);
                for (int k = 3; k < rise - 2; k += 4) slit(foot + dir * k, lv[i] + k + 1, z1);
                if (i < n - 1) {
                    hollow(head, lv[i + 1], z1 - 1);
                    opening(head, lv[i + 1]);
                    doors.add(head);
                } else {
                    // A low wall keeps people out of the stair's well on the walk.
                    for (int k = rise - 3; k < rise; k++) trim(foot + dir * k, h, z1 - 2);
                    for (int z = z1 - 2; z < z1; z++) trim(foot + dir * (rise - 4), h, z);
                }
            }
            if (n == 1 && !walk) {
                hollow(foot, 0, z1 - 1);
                opening(foot, 0);
                doors.add(foot);
            }
            door(foot);
        }
        for (int i = 0; i < n; i++) for (int j = 0; j < bays.size(); j++) {
            int[] bay = bays.get(j);
            int L = lv[i], top = L + Math.min(lv[i + 1] - L - 3, 5);
            for (int x : loops(bay[0], bay[1])) window(x, L);
            if (j % 2 == 0) m.set((bay[0] + bay[1]) / 2, top, (za + zb) / 2, "minecraft:lantern", "hanging", "true");
            if (furnish) fit(bay, L, zb, j + 2 * i, doors, zb > za + 1);
        }
    }

    /**
     * The court face of a thick wall: one tall arch to each bay from pier to pier, carrying the back of the walk on a
     * cornice. Built before the chambers, whose doors, slits and lights are then cut through it.
     */
    void courtArcade() {
        int out = z1 + 1, crown = h - 5;
        boolean[] open = new boolean[to + 2];
        for (int[] bay : bays) {
            Fortification.Pointed arch = Fortification.Pointed.fit(bay[0], bay[1], 0, crown, Math.min(6, h / 2));
            for (int x = bay[0]; x <= bay[1]; x++) {
                open[x] = true;
                for (int y = 0; y <= h - 2; y++) {
                    int step = arch.step(x, y);
                    if (arch.open(x, y)) continue;
                    if (step != 0) m.stairs(x, y, out, s.trim.stairs(seed, x, y, out, 0), step > 0 ? "east" : "west", true);
                    else if (arch.ring(x, y)) trim(x, y, out);
                    else stone(x, y, out);
                }
            }
        }
        for (int x = from; x <= to; x++) {
            if (!open[x]) for (int y = -1; y <= h - 2; y++) if (y == 1) trim(x, y, out); else stone(x, y, out);
            trim(x, h - 1, out);
        }
    }

    /** One column of a vaulted passage: haunches at both sides, a second pair in the wide ones. */
    private void vault(int x, int L, int top, int z, int za, int zb) {
        int d = Math.min(z - za, zb - z), wide = zb - za >= 3 ? 1 : 0;
        m.set(x, L - 1, z, s.floorField.block(seed, x, L - 1, z, 0));
        for (int y = L; y <= top; y++) m.clear(x, y, z);
        if (d <= wide) {
            int at = top - wide + d;
            for (int y = at + 1; y <= top; y++) stone(x, y, z);
            m.stairs(x, at, z, s.trim.stairs(seed, x, at, z, 0), z - za < zb - z ? "north" : "south", true);
        }
    }

    private void rib(int x, int L, int top, int za, int zb, boolean closed) {
        for (int z = za; z <= zb; z++) {
            int d = Math.min(z - za, zb - z);
            trim(x, top + 1, z);
            trim(x, L - 1, z);
            if (closed) {
                boolean door = d >= Math.max(1, (zb - za) / 2 - (zb - za >= 4 ? 1 : 0));
                for (int y = L; y <= top; y++) if (!door) stone(x, y, z); else if (y >= L + 3) trim(x, y, z); else m.clear(x, y, z);
            } else if (d == 0 && zb > za + 1) {
                for (int y = top - (zb - za >= 3 ? 1 : 0); y <= top; y++) trim(x, y, z);
                int y = top - (zb - za >= 3 ? 2 : 1);
                m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), z == za ? "north" : "south", true);
            }
        }
    }

    /** A step up to each loop; where the wall allows it a recess with seats at both sides. */
    private void casemate(int[] bay, int L, int za) {
        int slit = z0 + 1, step = slit + 1;
        for (int x : loops(bay[0], bay[1])) {
            if (x <= from + ENDS || x >= to - ENDS) continue;
            if (step < za) for (int dx = -1; dx <= 1; dx++) for (int z = step; z < za; z++) {
                for (int y = L; y <= L + 3; y++) if (y < L + 3 || dx == 0) m.clear(x + dx, y, z);
                if (dx != 0) m.stairs(x + dx, L, z, s.trim.stairs(seed, x + dx, L, z, 0), dx < 0 ? "west" : "east", false);
            }
            m.stairs(x, L, step, s.trim.stairs(seed, x, L, step, 0), "north", false);
            loop(x, L + 2, z0, slit);
        }
    }

    /** Barred light from the court, unless a stair is in the way. */
    private void window(int x, int L) {
        for (int dx = -1; dx <= 1; dx++) for (int y = L; y <= L + 3; y++) for (int z = z1 - 2; z <= z1; z++)
            if (m.air(x + dx, y, z) || m.get(x + dx, y, z).name.endsWith("_stairs")) return;
        for (int y = L + 1; y <= L + 2; y++) {
            m.clear(x, y, z1 - 2);
            m.clear(x, y, z1 - 1);
            m.set(x, y, z1, "minecraft:iron_bars");
            for (int dx : new int[]{-1, 1}) trim(x + dx, y, z1);
        }
        trim(x, L, z1);
        trim(x, L + 3, z1);
    }

    /** Each bay along the court side is for something else: stores, a mess table, an arms bench, bedding, a brazier. */
    private void fit(int[] bay, int L, int z, int kind, List<Integer> doors, boolean wide) {
        List<Integer> free = new ArrayList<>();
        for (int x = Math.max(bay[0], from + ENDS + 1); x <= Math.min(bay[1], to - ENDS - 1); x++) {
            boolean door = false;
            for (int q : doors) door |= Math.abs(q - x) <= 1;
            if (!door && m.air(x, L, z) && !m.air(x, L, z + 1) && (wide || !loops(bay[0], bay[1]).contains(x))) free.add(x);
        }
        for (int j = 0; j < free.size(); j++) {
            int x = free.get(j);
            switch (Math.floorMod(kind, 5)) {
                case 0 -> {
                    if (j == 2) m.set(x, L, z, "minecraft:chest", "facing", "north");
                    else if (j != 3) m.set(x, L, z, "minecraft:barrel", "facing", "up");
                    if (j == 0 && m.air(x, L + 1, z)) m.set(x, L + 1, z, "minecraft:barrel", "facing", "north");
                }
                case 1 -> {
                    if (j == 0 || j == 3) m.stairs(x, L, z, s.timberStairs, j == 0 ? "west" : "east", false);
                    else if (j < 3) m.slab(x, L, z, s.timberSlab, true);
                    if (j == 1) m.set(x, L + 1, z, "minecraft:candle", "candles", "2", "lit", "true");
                }
                case 2 -> {
                    if (j == 0) m.set(x, L, z, "minecraft:fletching_table");
                    else if (j == 1) m.set(x, L, z, "minecraft:grindstone", "face", "floor", "facing", "east");
                    else if (j == 2) m.set(x, L, z, "minecraft:barrel", "facing", "up");
                }
                case 3 -> {
                    String bed = s.carpet.replace("_carpet", "_bed");
                    if (j % 3 == 0 && j + 1 < free.size() && free.get(j + 1) == x + 1) {
                        m.set(x, L, z, bed, "part", "head", "facing", "west");
                        m.set(x + 1, L, z, bed, "part", "foot", "facing", "west");
                    } else if (j == 2) m.set(x, L, z, "minecraft:chest", "facing", "north");
                }
                default -> {
                    // Stones to throw, heaped where they can be reached.
                    if (j < 2) m.set(x, L, z, "minecraft:cobblestone");
                    else if (j == 2) m.slab(x, L, z, "minecraft:cobblestone_slab", false);
                }
            }
        }
    }

    // ---- Parts --------------------------------------------------------------------------------

    /** Where a bay's loops go: one in the middle of an odd bay, a pair in an even one. */
    private List<Integer> loops(int lo, int hi) {
        int span = hi - lo + 1, c = (lo + hi) / 2;
        if (span % 2 == 1) return List.of(c);
        return span >= 4 ? List.of(lo + (span >= 6 ? span / 2 - 2 : 0), hi - (span >= 6 ? span / 2 - 2 : 0)) : List.of(lo + hi < from + to ? hi : lo);
    }

    /** An arrow loop: open below, half closed above, so that one sees and shoots through it but does not climb out. */
    private void loop(int x, int y, int za, int zb) {
        for (int z = za; z <= zb; z++) {
            m.clear(x, y, z);
            if (z == zb) m.slab(x, y + 1, z, s.trim.slab(seed, x, y, z, 0), true);
            else m.clear(x, y + 1, z);
        }
    }

    private void slit(int x, int y, int z) {
        m.clear(x, y, z);
        if (z == z1) m.clear(x, y, z1 + 1);
        trim(x, y - 1, z);
        trim(x, y + 1, z);
    }

    /** Headroom for somebody standing at this level. */
    private void hollow(int x, int level, int z) {
        for (int y = level; y <= level + 2; y++) m.clear(x, y, z);
    }

    private void climb(int start, int level, int z, int rise, int dir) {
        for (int k = 1; k <= rise; k++) {
            int x = start + dir * k, y = level + k - 1;
            m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), dir > 0 ? "east" : "west", false);
            for (int c = 1; c <= 3; c++) m.clear(x, y + c, z);
        }
    }

    /** From the passage through the wall between it and the stair. */
    private void opening(int x, int level) {
        for (int y = level; y <= level + 1; y++) m.clear(x, y, z1 - 2);
        for (int dx = -1; dx <= 1; dx++) trim(x + dx, level + 2, z1 - 2);
    }

    private void door(int x) {
        for (int y = 0; y <= 2; y++) m.clear(x, y, z1 + 1);
        for (int y = 0; y <= 2; y++) for (int dx = -1; dx <= 1; dx++) trim(x + dx, y, z1);
        for (int y = 0; y <= 1; y++)
            m.set(x, y, z1, s.door, "facing", "north", "half", y == 0 ? "lower" : "upper", "hinge", "left", "open", "false");
    }

    private void stone(int x, int y, int z) {
        Fortification.stone(m, s, x, y, z, false);
    }

    private void trim(int x, int y, int z) {
        Fortification.stone(m, s, x, y, z, true);
    }
}
