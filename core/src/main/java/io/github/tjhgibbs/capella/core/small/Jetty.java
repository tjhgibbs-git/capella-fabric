package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.DockHead;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A timber jetty on driven piles. The deck is a union of rectangles (the walk, its head, finger piers, platforms for a
 * store or a crane), with an edge beam and kerb all round and a bent of piles every few blocks under each. Flights go
 * down to the water: at the shore, and at boat landings with their foot level with the surface. A deck high enough to
 * walk under has a second, lower stage between the landings.
 */
final class Jetty extends Wharf {
    private static final int BENT = 5;
    /** Clear water between finger piers that a boat of any use can lie in. */
    static final int LEAST_BERTH = 7;
    private final int l, half;
    private final List<Rect> rects = new ArrayList<>();
    private final List<Flight> flights = new ArrayList<>();
    /** Lengths of either edge that are spoken for: {side, from, to}. */
    private final List<int[]> edges = new ArrayList<>();
    private Rect headRect;
    private int seaward;
    /** The number of the bent each outer pile belongs to, by (x, z): what stands on its head follows from it. */
    private final Map<Long, Integer> bentAt = new HashMap<>();
    final int fingers;

    /** A stair two or three wide from the water up to the deck: its lowest step at (x, z), rising towards (dx, dz). */
    private record Flight(int x, int z, int dx, int dz, int wx, int wz, int wide, boolean landing) {
    }

    Jetty(BuildingParams clamped) {
        super(clamped);
        int asked = p.integer(Params.LENGTH);
        // The shore steps and the head have to fit whatever the length.
        l = Math.max(asked, q + 3 + (head == DockHead.PLAIN ? 2 : head == DockHead.BEACON ? 11 : 7));
        half = w / 2;
        fingers = fingers(p.integer(Params.DOCK_BERTHS));
    }

    private int fingerWidth() {
        return w >= 7 ? 4 : 3;
    }

    private int headLength() {
        return switch (head) {
            case PLAIN -> 0;
            case BEACON -> Math.max(beaconSide(), 9);
            default -> Math.clamp(l / 6 + 2, 7, 11);
        };
    }

    private int beaconSide() {
        return l >= 25 ? 11 : 9;
    }

    /** As many finger piers a side as leave a berth between each two of them. */
    private int fingers(int asked) {
        int room = l - headLength() - q - 3 - 3;
        for (int n = asked; n > 0; n--) if (room >= n * (fingerWidth() + 2) + (n - (head == DockHead.PLAIN ? 1 : 0)) * LEAST_BERTH) return n;
        return 0;
    }

    Mason build() {
        layout();
        for (Rect r : rects) lay(r);
        abutment();
        for (Rect r : rects) bents(r);
        planks();
        for (Flight f : flights) flight(f);
        edge();
        lowerStage();
        furnishHead();
        furnishWalk();
        skiffs();
        return m;
    }

    // ---- Layout --------------------------------------------------------------------------------

    private void layout() {
        rects.add(new Rect(0, l - 1, z0, z1));
        seaward = l - headLength();
        switch (head) {
            case TEE -> {
                int a = arm();
                headRect = new Rect(seaward, l - 1, z0 - a, z1 + a);
            }
            case ELL -> headRect = new Rect(seaward, l - 1, z0, z1 + arm() * 3 / 2 + 2);
            case BEACON -> {
                int s = Math.max(headLength(), w);
                headRect = new Rect(seaward, l - 1, -(s / 2), -(s / 2) + s - 1);
            }
            default -> headRect = null;
        }
        if (headRect != null) rects.add(headRect);
        shoreSteps(1);
        if (w >= 7) shoreSteps(-1);
        fingerPiers();
        platforms();
        landings();
    }

    private int arm() {
        return Math.clamp(l / 5 + 1, 8, 16);
    }

    private void shoreSteps(int side) {
        int z = side > 0 ? z1 + 1 : z0 - 2;
        flights.add(new Flight(0, z, 1, 0, 0, 1, 2, false));
        rects.add(new Rect(q, q + 1, z, z + 1));
        claim(side, 0, q + 2);
    }

    private void claim(int side, int from, int to) {
        edges.add(new int[]{side, from, to});
    }

    private boolean clear(int side, int from, int to) {
        if (from < 0 || to >= seaward) return false;
        for (int[] e : edges) if (e[0] == side && from <= e[2] && to >= e[1]) return false;
        return true;
    }

    /** The nearest free length of an edge to {@code at}, or -1. */
    private int berth(int side, int at, int length) {
        for (int k = 0; k < l; k++) for (int x : new int[]{at - k, at + k}) if (clear(side, x - 1, x + length)) return x;
        return -1;
    }

    private void fingerPiers() {
        if (fingers == 0) return;
        int fw = fingerWidth(), from = q + 6, to = seaward - 1, bl = p.integer(Params.BERTH_LENGTH);
        boolean open = head == DockHead.PLAIN;
        double gap = (to - from + 1 - fingers * (fw + 2)) / (double) Math.max(1, open ? fingers - 1 : fingers);
        for (int i = 0; i < fingers; i++) {
            int x = from + 1 + (int) Math.floor(i * (fw + 2 + gap));
            if (open && fingers == 1) x = to - fw;
            for (int side : new int[]{-1, 1}) {
                // Every other finger ends in steps to the water, as part of its length.
                boolean steps = (i + (side > 0 ? 0 : 1)) % 2 == 0 && bl >= q + 7;
                int n = bl - (steps ? q + 2 : 0);
                rects.add(side > 0 ? new Rect(x, x + fw - 1, z1 + 1, z1 + n) : new Rect(x, x + fw - 1, z0 - n, z0 - 1));
                if (steps) flights.add(new Flight(x, side > 0 ? z1 + n + q : z0 - n - q, 0, -side, 1, 0, fw, true));
            }
        }
        claim(-1, 0, seaward);
        claim(1, 0, seaward);
    }

    private Rect storeAt, craneAt;

    /** Bays built out at the side of a walk too narrow to stand a store or a crane on. */
    private void platforms() {
        boolean onHead = head == DockHead.TEE || head == DockHead.ELL;
        if (crane && !onHead && l - q >= 14) {
            if (w >= 11) craneAt = new Rect(seaward - 8, seaward - 4, z1 - 4, z1);
            else {
                int x = berth(1, seaward - 9, 7);
                if (x >= 0) {
                    rects.add(new Rect(x, x + 6, z1 + 1, z1 + 6));
                    craneAt = new Rect(x + 1, x + 5, z1 + 1, z1 + 5);
                    claim(1, x - 1, x + 7);
                }
            }
        }
        if (sheds && (!onHead || l >= 61)) {
            int n = l < 31 ? 5 : 7, x = berth(-1, onHead ? l * 2 / 5 : l >= 45 ? q + 7 : (seaward + q) / 2 - n / 2, n);
            if (x >= 0) {
                rects.add(new Rect(x - 1, x + n, z0 - 6, z0 - 1));
                storeAt = new Rect(x, x + n - 1, z0 - 5, z0 - 1);
                claim(-1, x - 2, x + n + 1);
            }
        }
    }

    /** Boat landings down either side, turn about, wherever there is no berth. */
    private void landings() {
        int need = q + 5, n = Math.max(1, l / 24), side = 1;
        for (int i = 0; i < n; i++, side = -side) {
            int x = berth(side, seaward - need - 1 - i * (seaward / n), need);
            if (x < 0) continue;
            rects.add(new Rect(x, x + 1, side > 0 ? z1 + 1 : z0 - 2, side > 0 ? z1 + 2 : z0 - 1));
            flights.add(new Flight(x + 1 + q, side > 0 ? z1 + 1 : z0 - 2, -1, 0, 0, 1, 2, true));
            claim(side, x - 1, x + need);
        }
    }

    // ---- Structure -----------------------------------------------------------------------------

    /** A stone sill at the shore, that the first planks and the shore steps bear on. */
    private void abutment() {
        for (int x = 0; x <= 1; x++) for (int z = z0; z <= z1; z++) for (int y = -d; y < q - 1; y++) stone(x, y, z);
        // A high one is faced with piles and tied by a beam, in even bays.
        if (q >= 4) {
            int bays = Math.max(1, Math.round((w - 1) / 3f));
            for (int z = z0; z <= z1; z++) dark(0, q - 2, z, "z");
            for (int i = 0; i <= bays; i++) pile(0, -d, q - 2, z0 + Math.round(i * (w - 1) / (float) bays));
        }
        for (Flight f : flights) {
            if (f.landing) continue;
            for (int i = 0; i < q; i++) for (int k = 0; k < f.wide; k++) for (int y = -d; y < i; y++) stone(f.x + i, y, f.z + k);
        }
    }

    /** Rows of piles under a rectangle, across its longer way, with a cap over each and knees to the edge beams. */
    private void bents(Rect r) {
        boolean alongX = r.x1() - r.x0() >= r.z1() - r.z0();
        int a = alongX ? r.x0() : r.z0(), b = alongX ? r.x1() : r.z1(), c0 = (alongX ? r.z0() : r.x0()) - 1, c1 = (alongX ? r.z1() : r.x1()) + 1;
        if (b - a < 3) return;
        // The end bents stand under the end beams, so that a corner is one post and not two.
        boolean main = r == rects.get(0);
        if (!main && !deck(alongX ? a - 1 : r.x0(), alongX ? r.z0() : a - 1)) a--;
        if (!deck(alongX ? b + 1 : r.x0(), alongX ? r.z0() : b + 1)) b++;
        int n = Math.max(1, Math.round((b - a) / (float) BENT));
        for (int i = 0; i <= n; i++) {
            int u = a + Math.round(i * (b - a) / (float) n);
            if (alongX && u < 2) continue;
            for (int c = c0; c <= c1; c++) {
                boolean pile = c == c0 || c == c1 || c1 - c0 >= 9 && c == (c0 + c1) / 2 || c1 - c0 >= 17 && (c - c0) % 6 == 0 && c1 - c > 3;
                int x = alongX ? u : c, z = alongX ? c : u;
                if (inFlight(x, z)) continue;
                if (pile) pile(x, -d, q - 2, z);
                else log(x, q - 2, z, alongX ? "z" : "x");
                // Tall bents are tied again half way down.
                if (!pile && q >= 6) dark(x, q / 2 - 1, z, alongX ? "z" : "x");
                if (c == c0 || c == c1) bentAt.putIfAbsent(at(x, z), i);
            }
        }
    }

    private boolean inFlight(int x, int z) {
        for (Flight f : flights) for (int i = f.landing ? -2 : 0; i < q; i++) for (int k = 0; k < f.wide; k++)
            if (f.x + f.dx * i + f.wx * k == x && f.z + f.dz * i + f.wz * k == z) return true;
        return false;
    }

    /** Boards across the walk, a bearer showing through at every other bent. */
    private void planks() {
        for (Rect r : rects) for (int x = r.x0(); x <= r.x1(); x++) for (int z = r.z0(); z <= r.z1(); z++) {
            boolean walk = z >= z0 && z <= z1;
            if (walk && x < seaward && x % 10 == 0 && x > 1) log(x, q - 1, z, "z");
            else m.set(x, q - 1, z, s.timber);
        }
    }

    private void flight(Flight f) {
        for (int i = f.landing ? -2 : 0; i < q; i++) for (int k = 0; k < f.wide; k++) {
            int x = f.x + f.dx * i + f.wx * k, z = f.z + f.dz * i + f.wz * k;
            take(x, x, z, z);
            if (i < 0) {
                m.set(x, -1, z, s.timber);
                if (i == -2 && (k == 0 || k == f.wide - 1)) pile(x, -d, -2, z);
                continue;
            }
            m.stairs(x, i, z, s.timberStairs, Mason.dir(f.dx, f.dz), false);
            if (f.landing) m.stairs(x, i - 1, z, s.timberStairs, Mason.dir(-f.dx, -f.dz), true);
        }
    }

    private static long at(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    /**
     * The edge beam under a kerb that runs unbroken but for ladders and steps. What the piles carry follows the bents, alike on
     * both sides: bollards on every other one, lamps and ladders in turn between them, posts at the corners.
     */
    private void edge() {
        List<int[]> ladders = new ArrayList<>();
        for (int x = 0; x <= l + 1; x++) for (int z = -90; z <= 90; z++) {
            if (deck(x, z) || inFlight(x, z)) continue;
            boolean e = deck(x + 1, z), wst = deck(x - 1, z), so = deck(x, z + 1), no = deck(x, z - 1);
            boolean diagonal = deck(x + 1, z + 1) || deck(x - 1, z - 1) || deck(x + 1, z - 1) || deck(x - 1, z + 1);
            if (!e && !wst && !so && !no) {
                if (!diagonal) continue;
                pile(x, -d, q, z);
                m.slab(x, q + 1, z, s.timberSlab, false);
                continue;
            }
            boolean alongX = so || no;
            dark(x, q - 1, z, alongX ? "x" : "z");
            boolean standing = m.is(x, q - 2, z, bark) || q == 1 && m.is(x, -1, z, bark);
            if (!standing) {
                if (q >= 3) knee(x, z, alongX);
                if (!(alongX && nearStep(x, z))) m.slab(x, q, z, s.timberSlab, false);
                continue;
            }
            pile(x, q - 1, q - 1, z);
            int bent = bentAt.getOrDefault(at(x, z), 1), ix = e ? 1 : wst ? -1 : 0, iz = ix != 0 ? 0 : so ? 1 : -1;
            if (bent % 2 == 1) HarbourKit.bollard(m, s, x, q, z);
            else if (bent % 4 == 2) wares.lamp(x, z, ix, iz, false);
            else if (!inFlight(x - ix, z - iz) && !deck(x - ix, z - iz)) ladders.add(new int[]{x - ix, z - iz, -ix, -iz});
            else m.slab(x, q, z, s.timberSlab, false);
        }
        for (int[] a : ladders) for (int y = -2; y < q; y++) m.set(a[0], y, a[1], "minecraft:ladder", "facing", Mason.dir(a[2], a[3]));
    }

    private boolean nearStep(int x, int z) {
        return inFlight(x + 1, z) || inFlight(x - 1, z);
    }

    /** A brace from the pile to the beam it carries. */
    private void knee(int x, int z, boolean alongX) {
        for (int k : new int[]{-1, 1}) {
            int px = alongX ? x + k : x, pz = alongX ? z : z + k;
            if (m.is(px, q - 2, pz, bark) && m.air(x, q - 2, z)) m.stairs(x, q - 2, z, s.timberStairs, alongX ? Mason.dir(k, 0) : Mason.dir(0, k), true);
        }
    }

    /** Under a high deck, a stage at the water between the first landing and the last: a way past below. */
    private void lowerStage() {
        if (q < 4) return;
        int from = l, to = 0;
        for (Flight f : flights) if (f.landing && f.dz == 0) {
            from = Math.min(from, f.x - q);
            to = Math.max(to, f.x + 2);
        }
        if (to == 0) return;
        for (int x = from; x <= to; x++) for (int z = z0; z <= z1; z++) {
            // Wide stages have wells down to the water, crossed at every bent.
            if (w >= 7 && Math.abs(z) <= half - 3 && Math.floorMod(x, BENT) > 1) continue;
            if (m.air(x, -1, z)) m.set(x, -1, z, s.timber);
        }
        for (Flight f : flights) if (f.landing && f.dz == 0) for (int i = 1; i <= 2; i++) {
            int z = f.z > 0 ? z1 + 1 : z0 - 1;
            if (m.air(f.x + i, -1, z)) m.set(f.x + i, -1, z, s.timber);
        }
        if (q >= 5) for (int x = from; x <= to; x++) if (!m.air(x, q - 2, 0) && x % 2 == 0) m.set(x, q - 3, 0, "minecraft:lantern", "hanging", "true");
    }

    // ---- What stands on it ---------------------------------------------------------------------

    private void furnishHead() {
        if (craneAt != null) {
            craneAt(craneAt, "south");
        }
        if (storeAt != null) {
            new Shed(m, s, storeAt, q, true).eave(3).gables(false, false).side((storeAt.x1() - storeAt.x0()) / 2, true).furnish(furnish).build();
            int door = (storeAt.x0() + storeAt.x1()) / 2;
            take(storeAt.x0(), storeAt.x1(), storeAt.z0(), storeAt.z1());
            take(door - 1, door + 1, z0, z0 + 2);
        }
        if (headRect == null) {
            if (crane && craneAt == null) davit(l - 1, z1 + 1);
            return;
        }
        Rect h = headRect;
        int cx = (h.x0() + h.x1()) / 2;
        if (head == DockHead.BEACON) {
            int side = beaconSide(), in = side == 11 ? 3 : 2, storeys = Math.clamp(1 + l / 32, 1, 4);
            new LightTower(this, l - 1 - side / 2, 0, in, storeys, true).build();
            take(l - side, l - 1, -side / 2, side / 2);
            return;
        }
        if (crane) craneAt(new Rect(cx - 2, cx + 2, h.z1() - 5, h.z1() - 1), "south");
        if (sheds) {
            int deep = Math.min(7, h.x1() - h.x0() - 1), long_ = head == DockHead.TEE ? Math.min(9, z0 - h.z0() - 1) : Math.min(9, h.z1() - 7 - z1);
            int from = head == DockHead.TEE ? h.z0() : z1 + 1;
            if (long_ >= 5) {
                Rect r = new Rect(h.x1() - deep + 1, h.x1(), from, from + long_ - 1);
                new Shed(m, s, r, q, false).eave(deep >= 7 ? 4 : 3).gables(head == DockHead.ELL, true).side(long_ / 2, true).furnish(furnish).build();
                take(r.x0(), r.x1(), r.z0(), r.z1());
            }
        }
        // The head is where the work is done: gear between the store and the crane, clear of the way.
        boolean boat = h.x1() - h.x0() >= 8 && wares.put(Wares.Kind.BOAT, h.x0() + 2, h.z1() - 11, true, 3, 0);
        wares.put(Wares.Kind.CABLE, h.x1() - 2, h.z0() + (sheds ? 11 : 1), true, 3, 0);
        for (int z = h.z0(), i = boat ? 1 : 2; z <= h.z1() - 3; z++) {
            if (wares.any(Wares.FISHING, i, h.x1() - 1, z, false, 2, 0) == null) continue;
            i++;
            z += 7;
        }
    }

    private void craneAt(Rect r, String dir) {
        int height = Math.clamp(9 + l / 7, 10, 17);
        HarbourKit.crane(m, s, (r.x0() + r.x1()) / 2, q, (r.z0() + r.z1()) / 2, dir, height, height >= HarbourKit.GREAT_CRANE ? 8 : 5);
        take(r.x0(), r.x1(), r.z0(), r.z1());
    }

    /** The least of cranes: a post at the edge with an arm over the water. */
    private void davit(int x, int z) {
        pile(x, q, q + 3, z);
        log(x, q + 4, z, "z");
        log(x, q + 4, z + 1, "z");
        m.stairs(x, q + 3, z + 1, s.timberStairs, "north", true);
        log(x, q + 4, z + 2, "z");
        m.set(x, q + 3, z + 2, "minecraft:iron_chain", "axis", "y");
        m.set(x, q + 2, z + 2, "minecraft:barrel", "facing", "up");
    }

    private void furnishWalk() {
        // Whatever opens off the walk keeps its mouth clear.
        for (Rect r : rects) if (r != rects.get(0) && r != headRect) take(r.x0(), r.x1(), r.z0() > z1 ? z1 - 2 : z0, r.z0() > z1 ? z1 : z0 + 2);
        gate();
        market();
        if (w >= 5) for (int x = q + 6, i = 0; x < seaward - 3; x++) {
            boolean north = i % 2 == 0;
            int deep = w >= 9 ? 2 : 1;
            if (wares.any(w >= 9 ? Wares.TRADE : Wares.FISHING, i + (int) (seed % 5), x, north ? z0 : z1 - deep + 1, true, deep, 0) == null) continue;
            x += 9;
            i++;
        }
        if (furnish && w <= 5) nets();
    }

    /** Two tall piles and a beam over the walk where it leaves the shore, with a lamp to find it by. */
    private void gate() {
        for (int x = q + 3; x < Math.min(seaward - 1, q + 7); x++) {
            boolean room = free(x, x, z0, z1);
            for (int z : new int[]{z0 - 1, z1 + 1}) for (int a = x - 1; a <= x + 1; a++) room &= !deck(a, z) && !inFlight(a, z);
            for (int z = z0 - 2; z <= z1 + 2 && room; z++) for (int y = q + 2; y <= q + 5; y++) room = m.air(x, y, z);
            if (!room) continue;
            for (int z : new int[]{z0 - 1, z1 + 1}) {
                int in = z < 0 ? 1 : -1;
                m.clear(x, q, z);
                for (int y = -2; y < q; y++) if (m.is(x, y, z - in, "minecraft:ladder")) m.clear(x, y, z - in);
                pile(x, -d, q + 3, z);
                m.stairs(x, q + 3, z + in, s.timberStairs, Mason.dir(0, -in), true);
            }
            for (int z = z0 - 2; z <= z1 + 2; z++) {
                dark(x, q + 4, z, "z");
                m.slab(x, q + 5, z, s.timberSlab, false);
            }
            m.set(x, q + 3, (z0 + z1) / 2, "minecraft:lantern", "hanging", "true");
            take(x, x, z0, z1);
            return;
        }
    }

    /** A rowing boat beside the steps, where there are no berths for anything larger. */
    private void skiffs() {
        if (fingers > 0) return;
        for (Flight f : flights) {
            if (!f.landing || f.dz != 0) continue;
            int z = f.z > 0 ? f.z + 4 : f.z - 3;
            for (int x = f.x - 1; x >= f.x - q - 4; x--) if (wares.moor(x, z)) return;
        }
    }

    private void market() {
        // A market roof astride a long walk: shelter, and the one place on it that is out of sight from above.
        if (sheds && w >= 5 && l >= 45) {
            int n = Math.min(13, l / 5), x = (seaward + q) / 2 - n / 2;
            // Beside a store on the same side of the middle, not over it.
            if (storeAt != null) x = Math.max(x, storeAt.x1() + 4);
            if (x + n > seaward - 2) return;
            Rect r = new Rect(x, x + n - 1, z0 - 1, z1 + 1);
            for (int i = x; i < x + n; i++) for (int z : new int[]{z0 - 1, z1 + 1}) for (int y = q; y < q + 6; y++) m.clear(i, y, z);
            new Shed(m, s, r, q, true).open().eave(4).build();
            if (furnish) stalls(r);
            take(r.x0(), r.x1(), z0, z1);
        }
    }

    /** Counters down both sides of the market, open at the posts. */
    private void stalls(Rect r) {
        if (w < 7) return;
        for (int x = r.x0() + 1; x < r.x1(); x++) for (int z : new int[]{z0, z1}) {
            if ((x - r.x0()) % 4 == 0 || deck(x, z < 0 ? z0 - 1 : z1 + 1)) continue;
            if ((x - r.x0()) % 4 == 2) m.set(x, q, z, "minecraft:barrel", "facing", "up");
            else m.slab(x, q, z, s.timberSlab, true);
        }
    }

    /** Nets hung to dry over a rail along the edge. */
    private void nets() {
        int x = q + 5;
        for (int k = 0; k < l; k++, x++) {
            boolean ok = x + 4 < seaward;
            for (int i = 0; i <= 4 && ok; i++) ok = !deck(x + i, z1 + 1) && !inFlight(x + i, z1 + 1) && !inFlight(x + i, z1 + 2);
            if (!ok) continue;
            for (int i = 0; i <= 4; i++) {
                for (int y = q; y <= q + 4; y++) m.clear(x + i, y, z1 + 1);
                m.clear(x + i, q + 2, z1);
                m.clear(x + i, q + 3, z1);
                for (int y = q; y <= q + 1; y++) {
                    if (i % 4 == 0) pile(x + i, y, y, z1 + 1);
                    else if (y > q) m.set(x + i, y, z1 + 1, "minecraft:cobweb");
                }
                log(x + i, q + 2, z1 + 1, "x");
            }
            return;
        }
    }
}
