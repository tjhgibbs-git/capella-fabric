package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.DockHead;

import java.util.ArrayList;
import java.util.List;

/**
 * A stone quay or mole. The body is a union of rectangles, solid from the sea bed, with a battered foot and buttressed
 * faces that carry pointed arches when it is high enough. One grid of lines sets out the buttresses outside and the
 * vaults inside ({@link Undercroft}), so that every water gate sits in the middle of an arch.
 */
final class Quay extends Wharf {
    /** Below this height there is no headroom for a vault, nor for an arch on the face. */
    static final int VAULTED = 5;
    final int l;
    /** Length of the cart ramp up from the shore, and half its width. */
    final int ramp, rampHalf;
    private final boolean gentle;
    /** Lines of the grid along and across the main body; {@code arms} are further lines beyond it, under the head. */
    final int[] xLines, zLines;
    final List<Rect> bodies = new ArrayList<>();
    final List<WaterStair> waterStairs = new ArrayList<>();
    private Rect headRect;
    /** The middle of the watch tower, or null. */
    int[] watch;
    /** Where the cranes stand: {x, z} of each. */
    final List<int[]> cranes = new ArrayList<>();
    /** Where the head begins, or the end of the quay. */
    private final int seaward;

    /** Steps cut into the south face: the first below the deck at {@code x}, the landing {@code q - 1} further on. */
    record WaterStair(int x, int length) {
        boolean near(int xa, int xb) {
            return xa <= x + length && xb >= x - 1;
        }
    }

    Quay(BuildingParams clamped) {
        super(clamped);
        vaults = p.bool(Params.DOCK_VAULTS) && Undercroft.deepEnough(q, d);
        rampHalf = Math.clamp(w / 7, 1, 3);
        int asked = p.integer(Params.LENGTH);
        gentle = w >= 13 && asked >= 7 * q;
        ramp = gentle ? 2 * q : q;
        l = Math.max(asked, ramp + 5 + (head == DockHead.PLAIN ? 6 : head == DockHead.BEACON ? padSide() : 13));
        xLines = lines(ramp + 1, l - 2, 6.4);
        int rows = w < 13 ? 1 : w < 21 ? 2 : w < 31 ? 3 : 5;
        int[] main = lines(z0 + 1, z1 - 1, (w - 3) / (double) rows);
        int north = head == DockHead.TEE ? armRows() : 0, south = head == DockHead.TEE ? armRows() : head == DockHead.ELL ? armRows() + 1 : 0;
        zLines = new int[main.length + north + south];
        for (int i = 0; i < zLines.length; i++) {
            zLines[i] = i < north ? main[0] - 6 * (north - i) : i < north + main.length ? main[i - north] : main[main.length - 1] + 6 * (i - north - main.length + 1);
        }
        mainRow = north;
        mainRows = main.length - 1;
        bodies.add(new Rect(0, l - 1, z0, z1));
        if (head == DockHead.BEACON) {
            int side = padSide();
            headRect = new Rect(l - side, l - 1, -(side / 2), -(side / 2) + side - 1);
        } else if (head != DockHead.PLAIN) {
            int cols = xLines.length - 1, k = Math.clamp(Math.round(Math.max(13, w * .7f) / 6.4f), 2, Math.max(2, cols - 1));
            headRect = new Rect(xLines[Math.max(0, cols - k)] - 1, l - 1, zLines[0] - 1, zLines[zLines.length - 1] + 1);
        }
        seaward = headRect == null ? l : headRect.x0();
        if (headRect != null) bodies.add(headRect);
    }

    /** Whether there are vaults below: over the water, or sunk below it where there is the depth. */
    final boolean vaults;

    /** The first row of cells that lies in the main body, and how many do. */
    final int mainRow, mainRows;

    private int armRows() {
        return w < 13 ? 1 : 2;
    }

    int towerRoom() {
        return w < 13 ? 2 : w < 25 ? 3 : 4;
    }

    private int padSide() {
        return Math.max(w + (w < 13 ? 2 : 4), 2 * LightTower.outer(towerRoom(), false) + 7) | 1;
    }

    private static int[] lines(int a, int b, double pitch) {
        int n = Math.max(1, (int) Math.round((b - a) / pitch));
        int[] out = new int[n + 1];
        for (int i = 0; i <= n; i++) out[i] = a + (int) Math.round(i * (b - a) / (double) n);
        return out;
    }

    Mason build() {
        for (Rect r : bodies) lay(r);
        layout();
        body();
        faces();
        paving();
        if (vaults) new Undercroft(this).build();
        rampUp();
        for (WaterStair t : waterStairs) waterStair(t);
        new QuayGate(this).build();
        new QuayDeck(this, headRect, seaward).build();
        for (WaterStair t : waterStairs) for (int x = t.x; x <= t.x + 6; x++) if (wares.moor(x, z1 + 5)) break;
        return m;
    }

    private void layout() {
        take(0, ramp, -rampHalf - 1, rampHalf + 1);
        take(0, 2, z0, z1);
        if (head == DockHead.BEACON) {
            int out = LightTower.outer(towerRoom(), false) + 1, cx = (headRect.x0() + headRect.x1()) / 2, cz = (headRect.z0() + headRect.z1()) / 2;
            take(cx - out, cx + out, cz - out, cz + out);
            take(cx - out - 2, cx - out - 1, cz - 1, cz + 1);
        }
        // A great quay is watched over from a tower at the root of its rampart.
        if (w >= 25 && seaward - ramp >= 40) {
            watch = new int[]{ramp + 6, z0 + 5};
            take(ramp + 1, ramp + 11, z0, z0 + 9);
        }
        take(ramp + 1, seaward - 1, z0, w >= QuayDeck.RAMPART_WIDTH ? z0 + 2 : z0);
        int n = q + 3, count = l < 90 ? 1 : 2;
        for (int i = 0; i < count; i++) {
            int at = ramp + (int) ((seaward - ramp) * (count == 1 ? .3 : i == 0 ? .2 : .72));
            int best = -1;
            for (int line : xLines) {
                int x = line + 1;
                if (x + n >= seaward - 1 || !waterStairs.isEmpty() && waterStairs.get(0).near(x - 3, x + n + 3)) continue;
                if (best < 0 || Math.abs(x - at) < Math.abs(best - at)) best = x;
            }
            if (best < 0) continue;
            waterStairs.add(new WaterStair(best, q + 2));
            take(best - 1, best + q + 2, z1 - 2, z1);
        }
        placeCranes();
    }

    /** Cranes along the south edge and on the arm of the head, with room to walk behind each. */
    private void placeCranes() {
        if (!crane) return;
        int z = w < QuayDeck.RAMPART_WIDTH ? z1 - 2 : z1 - 3, behind = w < 21 ? 2 : 4;
        for (int i = 0; i < (l < 90 ? 1 : 2); i++) {
            int want = i == 0 ? seaward - 6 : ramp + (seaward - ramp) * 9 / 20;
            for (int room = 4; room >= 2 && cranes.size() == i; room--) for (int t = 0; t < l && cranes.size() == i; t++) {
                int x = want + (t % 2 == 0 ? -t / 2 : t / 2 + 1);
                if (x + 3 >= Math.min(seaward, l - 1) || !free(x - room, x + room, z - 2, z + 2)) continue;
                cranes.add(new int[]{x, z});
                take(x - room, x + room, z - 2 - behind, z + 2);
            }
        }
        if (headRect == null || head == DockHead.BEACON || l < 60) return;
        int x = (headRect.x0() + headRect.x1()) / 2, za = headRect.z1() - 3;
        if (!free(x - 3, x + 3, za - 3, za + 2)) return;
        cranes.add(new int[]{x, za});
        take(x - 3, x + 3, za - 3, za + 2);
    }

    // ---- The body ------------------------------------------------------------------------------

    private void body() {
        for (Rect r : bodies) for (int x = r.x0(); x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) for (int y = -d; y < q; y++) stone(x, y, z);
        // The foot spreads by a block below the water, and by two in the deep.
        for (Rect r : bodies) for (int x = Math.max(0, r.x0() - 2); x <= r.x1() + 2; x++) for (int z = r.z0() - 2; z <= r.z1() + 2; z++) {
            if (deck(x, z)) continue;
            int out = Math.max(Math.max(r.x0() - x, x - r.x1()), Math.max(r.z0() - z, z - r.z1()));
            if (Math.abs(x - (r.x0() + r.x1()) / 2.0) - (r.x1() - r.x0()) / 2.0 + Math.abs(z - (r.z0() + r.z1()) / 2.0) - (r.z1() - r.z0()) / 2.0 > 3 && out == 2) continue;
            for (int y = -d; y < (out == 1 ? 0 : -d / 2 - 2); y++) stone(x, y, z);
        }
    }

    /** One straight length of face: u along it, v outwards from its outermost cells. */
    record Face(HarbourKit.Frame f, int length, boolean alongX, int at) {
    }

    private List<Face> runs() {
        List<Face> out = new ArrayList<>();
        int zMin = z0 - 60, zMax = z1 + 60;
        for (int[] n : new int[][]{{0, 1}, {0, -1}, {1, 0}, {-1, 0}}) {
            boolean alongX = n[0] == 0;
            int ux = n[1], uz = -n[0];
            for (int c = alongX ? zMin : 1; c <= (alongX ? zMax : l); c++) {
                int from = Integer.MIN_VALUE;
                for (int k = alongX ? 0 : zMin; k <= (alongX ? l : zMax) + 1; k++) {
                    int x = alongX ? k : c, z = alongX ? c : k;
                    boolean on = deck(x, z) && !deck(x + n[0], z + n[1]);
                    if (on && from == Integer.MIN_VALUE) from = k;
                    if (!on && from != Integer.MIN_VALUE) {
                        int start = (alongX ? ux : uz) > 0 ? from : k - 1;
                        out.add(new Face(new HarbourKit.Frame(m, alongX ? start : c, 0, alongX ? c : start, ux, uz), k - from, alongX, c));
                        from = Integer.MIN_VALUE;
                    }
                }
            }
        }
        return out;
    }

    private void faces() {
        for (Face a : runs()) face(a);
        // Copings meet at the corners.
        for (Rect r : bodies) for (int x : new int[]{r.x0() - 1, r.x1() + 1}) for (int z : new int[]{r.z0() - 1, r.z1() + 1}) {
            if (x < 0 || deck(x, z)) continue;
            trim(x, q - 1, z);
            for (int y = 0; y < q - 1; y++) if (q >= 3) stone(x, y, z);
            if (q >= 3) cornerPier(x, z, x > r.x1() ? 1 : -1, z > r.z1() ? 1 : -1);
        }
    }

    /** A chamfered pier that clasps a corner from the sea bed up, where ships turn and the sea breaks, with a lantern on its head. */
    private void cornerPier(int x, int z, int ox, int oz) {
        if (deck(x - ox, z) || deck(x, z - oz)) return;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int cx = x + ox * dx, cz = z + oz * dz;
            if (deck(cx, cz) || cx < 1 || dx == 1 && dz == 1) continue;
            boolean core = dx == 0 && dz == 0;
            for (int y = -d; y < q; y++) {
                if (y == q - 1 || y == 0 && q >= 5) trim(cx, y, cz);
                else stone(cx, y, cz);
            }
            if (core) for (int y = q; y <= q + 1; y++) trim(cx, y, cz);
            else trimSlab(cx, q, cz, false);
        }
        m.set(x, q + 2, z, "minecraft:lantern", "hanging", "false");
    }

    private void face(Face a) {
        HarbourKit.Frame f = a.f;
        int n = a.length;
        List<Integer> piers = new ArrayList<>();
        piers.add(0);
        for (int u = 2; u < n - 2; u++) {
            int c = a.alongX ? f.wx(u, 0) : f.wz(u, 0);
            for (int line : a.alongX ? xLines : zLines) if (line == c && u - piers.get(piers.size() - 1) > 3 && n - 1 - u > 3) piers.add(u);
        }
        if (n > 1) piers.add(n - 1);
        for (int u = 0; u < n; u++) copingAt(f, u);
        for (int i = 0; i < piers.size(); i++) {
            int u = piers.get(i);
            if (stairs(a, u, u)) continue;
            boolean end = i == 0 || i == piers.size() - 1;
            if (q >= 3) for (int y = 0; y < q - 1; y++) {
                if (y == 0 || y == q - 2) f.set(u, y, 1, s.trim.block(seed, f.wx(u, 1), y, f.wz(u, 1), 0));
                else stone(f.wx(u, 1), y, f.wz(u, 1));
            }
            // Rubbing timbers down the buttresses take the ships' sides.
            if (q >= 2 && !end) {
                for (int y = -2; y < q - 1; y++) f.set(u, y, q >= 3 ? 2 : 1, bark, "axis", "y");
                if (q >= 3) f.slab(u, q - 1, 2, s.timberSlab, false);
            }
        }
        for (int i = 0; i + 1 < piers.size(); i++) {
            int ua = piers.get(i) + 1, ub = piers.get(i + 1) - 1;
            if (ub - ua < 1 || stairs(a, ua, ub)) continue;
            if (q >= VAULTED) arch(f, ua, ub);
            else if (q >= 3) {
                f.stairs(ua, q - 2, 1, trimStair(f, ua, q - 2), -1, 0, true);
                f.stairs(ub, q - 2, 1, trimStair(f, ub, q - 2), 1, 0, true);
            }
            if (i % 4 == 1 || piers.size() < 4 && i == 0) for (int y = 0; y < q; y++) f.set(ua, y, 1, "minecraft:ladder", "facing", f.dir(0, 1));
        }
    }

    private String trimStair(HarbourKit.Frame f, int u, int y) {
        return s.trim.stairs(seed, f.wx(u, 1), y, f.wz(u, 1), 0);
    }

    /** Whether a length of the south face is given over to steps. */
    private boolean stairs(Face a, int ua, int ub) {
        if (!a.alongX || a.at != z1 || a.f.ux() < 0) return false;
        for (WaterStair t : waterStairs) if (t.near(a.f.wx(ua, 0) - 1, a.f.wx(ub, 0) + 1)) return true;
        return false;
    }

    private void copingAt(HarbourKit.Frame f, int u) {
        f.stairs(u, q - 1, 1, trimStair(f, u, q - 1), 0, -1, true);
    }

    /** A blind pointed arch between two buttresses, carrying the deck's edge out to them. */
    private void arch(HarbourKit.Frame f, int ua, int ub) {
        int n = ub - ua + 1, top = q - 2;
        for (int u = ua; u <= ub; u++) {
            int clear = Math.max(1, top - drop(Math.abs(2 * (u - ua) - n + 1)));
            for (int y = clear + 1; y <= top; y++) {
                int x = f.wx(u, 1), z = f.wz(u, 1);
                if (y == clear + 1 && clear < top) {
                    boolean left = u - ua < n / 2;
                    if (u - ua == n - 1 - (u - ua)) trim(x, y, z);
                    else f.stairs(u, y, 1, trimStair(f, u, y), left ? -1 : 1, 0, true);
                } else stone(x, y, z);
            }
        }
    }

    /** How far a steep pointed arch has fallen, {@code twice} half blocks from its middle. */
    private static int drop(int twice) {
        double c = twice / 2.0;
        return (int) Math.round(c * 1.1 + c * c * .2);
    }

    // ---- The deck ------------------------------------------------------------------------------

    /** A paved cart way with worn wheel lines, setts on either side, and dressed edges. */
    private void paving() {
        for (Rect r : bodies) for (int x = r.x0(); x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            boolean edge = !deck(x + 1, z) || x > 0 && !deck(x - 1, z) || !deck(x, z + 1) || !deck(x, z - 1);
            int a = Math.abs(z);
            boolean way = a <= rampHalf + 1 && z >= z0 && z <= z1;
            Style.Mix mix = edge ? s.trim : !way ? setts : a == 1 || a > rampHalf ? wall : s.floorField;
            m.set(x, q - 1, z, mix.block(seed, x, q - 1, z, 0));
        }
    }

    /** The way up from a beach, sunk between two wings that lie level with a bank at the height of the deck. */
    private void rampUp() {
        for (int x = 0; x < ramp; x++) for (int z = -rampHalf - 1; z <= rampHalf + 1; z++) {
            if (Math.abs(z) > rampHalf) {
                m.set(x, q - 1, z, s.trim.block(seed, x, q - 1, z, 0));
                if (q > 1) trimSlab(x, q, z, false);
                continue;
            }
            for (int y = 0; y < q; y++) m.clear(x, y, z);
            String slab = wall.slab(seed, x, 0, z, 0);
            int h = gentle ? (x + 1) / 2 : x;
            for (int y = 0; y < h; y++) m.set(x, y, z, s.floorField.block(seed, x, y, z, 0));
            if (!gentle) m.stairs(x, x, z, s.trim.stairs(seed, x, x, z, 0), "east", false);
            else if (x % 2 == 0) m.slab(x, x / 2, z, slab, false);
        }
        for (int z : new int[]{-rampHalf - 1, rampHalf + 1}) {
            wares.lamp(ramp, z, 0, z < 0 ? 1 : -1, true);
        }
    }

    /** Steps down inside the line of the face to a landing level with the water, open to the sea along one side. */
    private void waterStair(WaterStair t) {
        int land = t.x + q - 1, end = t.x + t.length;
        for (int x = t.x; x <= end; x++) {
            for (int z = z1 - 1; z <= z1 + 1; z++) for (int y = 0; y < q; y++) m.clear(x, y, z);
            if (vaults) for (int y = 0; y < q - 1; y++) stone(x, y, z1 - 2);
            if (x > t.x) trimSlab(x, q, z1 - 2, false);
        }
        for (int i = 0; i < q - 1; i++) for (int z = z1 - 1; z <= z1; z++) {
            for (int y = 0; y < q - 2 - i; y++) stone(t.x + i, y, z);
            trimStairs(t.x + i, q - 2 - i, z, "west", false);
        }
        for (int x = land; x <= end; x++) for (int z = z1 - 1; z <= z1 + 1; z++) trim(x, -1, z);
        for (int z = z1 - 1; z <= z1 + 1; z++) for (int y = 0; y < q - 1; y++) if (q >= 3 || z <= z1) {
            if (z == z1 + 1) stone(end + 1, y, z);
        }
        trimSlab(end, q, z1 - 1, false);
        for (int z = z1 - 1; z <= z1; z++) if (deck(end + 1, z)) trimSlab(end + 1, q, z, false);
        m.clear(end, q, z1 - 1);
        pile(end, 0, 1, z1 + 1);
        m.slab(end, 2, z1 + 1, s.timberSlab, false);
        if (q >= 4) m.set(land + 1, 2, z1 - 1, "minecraft:tripwire_hook", "facing", "south");
        if (q >= VAULTED && p.bool(Params.DOCK_VAULTS)) waterDoor(land + 1);
    }

    /** From the landing into the vaults: one step up, under a shouldered head. */
    private void waterDoor(int x) {
        for (int k = 0; k <= 1; k++) {
            for (int y = 1; y <= 2; y++) m.clear(x + k, y, z1 - 2);
            trimStairs(x + k, 0, z1 - 2, "north", false);
            trim(x + k, 3, z1 - 2);
            for (int y = 1; y <= 2; y++) for (int z = z1 - 3; z >= z1 - 4; z--) m.clear(x + k, y, z);
        }
        m.clear(x, 2, z1 - 1);
        m.clear(x + 1, 2, z1 - 1);
    }

    boolean stairAt(int xa, int xb) {
        for (WaterStair t : waterStairs) if (t.near(xa, xb)) return true;
        return false;
    }
}
