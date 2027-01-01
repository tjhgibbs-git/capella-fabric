package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.DockHead;

/**
 * What stands on a quay: the light tower, a rampart along its weather side with a covered arcade under the walk, cranes
 * at the south edge, and sheds set so that no line of sight runs the whole length.
 */
final class QuayDeck {
    /** The rampart walk above the deck, and the least width of quay that carries one. */
    static final int WALK = 4, RAMPART_WIDTH = 13;
    private final Quay k;
    private final Mason m;
    private final Style s;
    private final double seed;
    private final int q, z0, z1, w;
    private final Wharf.Rect head;
    private final int seaward;

    QuayDeck(Quay k, Wharf.Rect head, int seaward) {
        this.k = k;
        this.head = head;
        this.seaward = seaward;
        m = k.m;
        s = k.s;
        seed = k.seed;
        q = k.q;
        z0 = k.z0;
        z1 = k.z1;
        w = k.w;
    }

    void build() {
        if (k.head == DockHead.BEACON) beacon();
        if (k.watch != null) new LightTower(k, k.watch[0], k.watch[1], 2, 3, false).build();
        if (w >= RAMPART_WIDTH) rampart();
        else parapet();
        cranes();
        if (k.sheds) sheds();
        cresset();
        edgeFurniture();
        goods();
    }

    /** A fire basket on a stepped pillar near the end of a quay that has no head: the mark a pilot steers for. */
    private void cresset() {
        int x = k.l - 4;
        if (k.head != DockHead.PLAIN || w < 9 || !k.free(x - 1, x + 1, -1, 1)) return;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            k.trimStairs(x + dx, q, dz, dx != 0 ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), false);
            if (dx != 0 && dz != 0) continue;
            k.trimStairs(x + dx, q + 4, dz, Mason.dir(-dx, -dz), true);
            m.set(x + dx, q + 5, dz, "minecraft:iron_bars");
        }
        for (int y = q; y <= q + 3; y++) k.stone(x, y, 0);
        k.trim(x, q + 4, 0);
        m.set(x, q + 5, 0, k.p.get(Params.LIGHTING) == Params.Lighting.NONE ? "minecraft:coal_block" : "minecraft:shroomlight");
        k.take(x - 1, x + 1, -1, 1);
    }

    private void beacon() {
        int cx = (head.x0() + head.x1()) / 2, cz = (head.z0() + head.z1()) / 2;
        new LightTower(k, cx, cz, k.towerRoom(), Math.clamp(1 + k.l / 28, 2, 5), false).build();
    }

    // ---- The weather side ----------------------------------------------------------------------

    private boolean line(int x) {
        for (int a : k.xLines) if (a == x) return true;
        return false;
    }

    private int bay(int x) {
        int i = 0;
        while (i + 1 < k.xLines.length && k.xLines[i + 1] <= x) i++;
        return i;
    }

    /** A sea wall three blocks deep: arcaded recesses at deck level, a battlemented walk over them, steps at both ends. */
    private void rampart() {
        int a = k.watch == null ? k.ramp + 1 : k.watch[0] + 6, b = seaward - 1;
        if (b - a < 2 * WALK + 4) {
            parapet();
            return;
        }
        for (int x = a; x <= b; x++) {
            int up = Math.min(x - a, b - x);
            boolean pier = line(x) || up == WALK || x == a || x == b;
            boolean steps = up < WALK;
            for (int y = q; y < q + WALK; y++) k.stone(x, y, z0);
            // Steps, solid beneath, at the ends; between them the walk on piers and arches.
            for (int z = z0 + 1; z <= z0 + 2; z++) {
                if (steps) {
                    for (int y = q; y < q + up; y++) k.stone(x, y, z);
                    k.trimStairs(x, q + up, z, x - a < b - x ? "east" : "west", false);
                    continue;
                }
                k.m.set(x, q + WALK - 1, z, z == z0 + 2 ? s.trim.block(seed, x, q, z, 0) : s.floorField.block(seed, x, q, z, 0));
                if (pier) for (int y = q; y < q + WALK - 1; y++) k.stone(x, y, z);
                else if (z == z0 + 2 && (pierAt(x - 1, a, b) || pierAt(x + 1, a, b))) k.trimStairs(x, q + WALK - 2, z, pierAt(x - 1, a, b) ? "west" : "east", true);
            }
            // Battlements, and shallow buttresses on the outside standing on the coping.
            boolean merlon = Math.floorMod(x - a, 4) < 2;
            k.stone(x, q + WALK, z0);
            if (merlon) {
                k.stone(x, q + WALK + 1, z0);
                k.trimSlab(x, q + WALK + 2, z0, false);
            } else k.trimSlab(x, q + WALK + 1, z0, false);
            if (line(x)) {
                for (int y = q; y < q + WALK - 1; y++) k.stone(x, y, z0 - 1);
                k.trimStairs(x, q + WALK - 1, z0 - 1, "south", false);
            } else k.trimStairs(x, q + WALK - 1, z0 - 1, "south", true);
        }
        gates(a, b);
    }

    private boolean pierAt(int x, int a, int b) {
        return line(x) || Math.min(x - a, b - x) == WALK;
    }

    /** Every third bay is pierced, so that a ship can put its gangplank through. */
    private void gates(int a, int b) {
        for (int i = 0; i + 1 < k.xLines.length; i++) {
            int xa = k.xLines[i], xb = k.xLines[i + 1], xc = (xa + xb) / 2;
            if (xa < a + WALK || xb > b - WALK || xb - xa < 5) continue;
            if (i % 3 != 1) {
                // The others have a loop at the back of the recess.
                m.clear(xc, q + 1, z0);
                m.clear(xc, q + 2, z0);
                continue;
            }
            for (int x = xc - 1; x <= xc + 1; x++) for (int y = q; y <= q + 2; y++) {
                if (y == q + 2 && x != xc) k.trimStairs(x, y, z0, x < xc ? "west" : "east", true);
                else m.clear(x, y, z0);
            }
        }
    }

    /** On a narrow quay, a breast-high wall broken at every other bay. */
    private void parapet() {
        for (int x = k.ramp + 1; x < seaward; x++) {
            if (bay(x) % 2 == 1 && !line(x)) continue;
            k.stone(x, q, z0);
            if (line(x)) {
                k.stone(x, q + 1, z0);
                k.trimSlab(x, q + 2, z0, false);
            } else k.trimSlab(x, q + 1, z0, false);
        }
    }

    // ---- Cranes and sheds ----------------------------------------------------------------------

    private void cranes() {
        int height = Math.clamp(12 + w / 5, 13, 18);
        for (int[] c : k.cranes) HarbourKit.crane(m, s, c[0], q, c[1], "south", height, 8);
    }

    private void sheds() {
        boolean wide = w >= 25;
        int deep = w < RAMPART_WIDTH ? 5 : wide ? Math.min(11, (w - 9) / 2 | 1) : 7;
        int za = w < RAMPART_WIDTH ? z0 + 1 : wide ? z0 + 6 : z0 + 4, long_ = w < RAMPART_WIDTH ? 9 : wide ? 17 : 13;
        row(za, long_, deep);
        // Between the hatches and the cranes there may only be room for something smaller.
        if (!wide && deep > 5) row(za, 9, 5);
        // A second row, nearer the ships, of open market roofs.
        if (wide) for (int x = k.ramp + 14; x + 11 < seaward - 2; ) {
            int a = za + deep + 4;
            if (!k.free(x - 1, x + 11, a, a + 6) || a + 6 > z1 - 3) {
                x++;
                continue;
            }
            shelter(new Wharf.Rect(x, x + 10, a, a + 6));
            x += 26;
        }
        if (head != null && k.head != DockHead.BEACON) headShed();
    }

    private void row(int za, int long_, int deep) {
        for (int x = k.ramp + 5, i = 0; x + long_ < seaward - 2; ) {
            if (!k.free(x - 3, x + long_ + 2, za, za + deep - 1)) {
                x++;
                continue;
            }
            shed(new Wharf.Rect(x, x + long_ - 1, za, za + deep - 1), true, w >= 25 || deep >= 7 && i % 2 == 1);
            x += long_ + 7;
            i++;
        }
    }

    /** One more across the north arm of a T, or at the corner of an L, its back to the open sea. */
    private void headShed() {
        int deep = Math.min(9, head.x1() - head.x0() - 5), x1 = head.x1() - 2;
        int from = k.head == DockHead.TEE ? head.z0() + 2 : z0 + 2;
        for (int n = Math.min(13, (head.z1() - head.z0()) / 2); n >= 7; n--) {
            if (deep < 5 || !k.free(x1 - deep + 1, x1, from, from + n - 1)) continue;
            shed(new Wharf.Rect(x1 - deep + 1, x1, from, from + n - 1), false, deep >= 7 && n >= 9);
            return;
        }
    }

    private void shed(Wharf.Rect r, boolean alongX, boolean loft) {
        Shed h = new Shed(m, s, r, q, alongX).stoneBase().furnish(k.furnish);
        if (loft) h.loft();
        h.side(alongX ? h.lu / 2 + 2 : h.lu / 2, true);
        if (h.lv >= 9) h.side(h.lu - 4, false);
        h.build();
        k.take(r.x0() - 1, r.x1() + 1, r.z0(), r.z1());
    }

    private void shelter(Wharf.Rect r) {
        new Shed(m, s, r, q, true).open().eave(4).build();
        for (int x = r.x0() + 1; x + 1 < r.x1(); x += 4) k.wares.put(x == r.x0() + 1 ? Wares.Kind.CASKS : x == r.x0() + 5 ? Wares.Kind.BALES : Wares.Kind.SACKS, x, r.z0() + 2 + x % 2, true, 2, 0);
        k.take(r.x0(), r.x1(), r.z0(), r.z1());
    }

    // ---- Edges and cover -----------------------------------------------------------------------

    /** Bollards and lamps along the berthing edges, on the lines of the buttresses. */
    private void edgeFurniture() {
        int n = 0;
        for (int x = k.ramp; x < k.l; x++) for (int z = k.zLines[0] - 12; z <= k.zLines[k.zLines.length - 1] + 12; z++) {
            if (!k.free(x, x, z, z)) continue;
            boolean e = !k.deck(x + 1, z), wst = !k.deck(x - 1, z), so = !k.deck(x, z + 1), no = !k.deck(x, z - 1);
            if (!e && !wst && !so && !no) continue;
            boolean corner = (e || wst) && (so || no), on = corner;
            for (int a : so || no ? k.xLines : k.zLines) on |= a == (so || no ? x : z);
            if (!on || !corner && (k.taken(x - 1, z) || k.taken(x + 1, z) || k.taken(x, z - 1) || k.taken(x, z + 1))) continue;
            if (!corner && (cornerAt(x - 1, z) || cornerAt(x + 1, z) || cornerAt(x, z - 1) || cornerAt(x, z + 1))) continue;
            // The corner piers carry their own light.
            if (corner && q >= 3) continue;
            if (corner || (so || no ? bay(x) % 3 == 1 : n++ % 3 == 1)) k.wares.lamp(x, z, so || no ? 0 : e ? -1 : 1, so ? -1 : no ? 1 : 0, true);
            else k.wares.bollard(x, z);
            k.take(x, x, z, z);
        }
    }

    private boolean cornerAt(int x, int z) {
        return k.deck(x, z) && (!k.deck(x + 1, z) || !k.deck(x - 1, z)) && (!k.deck(x, z + 1) || !k.deck(x, z - 1));
    }

    /** Cargo in rows that run with the quay, a lane round every piece, and the rows out of step so that no line of sight is long. */
    private void goods() {
        int turn = (int) (seed % 7);
        int[] rows = w < RAMPART_WIDTH ? new int[]{k.rampHalf + 2} : w < 21 ? new int[]{z1 - 4, -k.rampHalf - 4} : new int[]{z1 - 5, k.rampHalf + 3, -k.rampHalf - 6};
        for (int r = 0; r < rows.length; r++) for (int x = k.ramp + 4 + 4 * r; x < k.l - 4; x++) {
            if (k.wares.any(Wares.TRADE, turn, x, rows[r], true, w < RAMPART_WIDTH ? 1 : 3, w < RAMPART_WIDTH ? 0 : 1) == null) continue;
            turn++;
            x += 9;
        }
        if (head == null || k.head == DockHead.BEACON) return;
        for (int x = head.x0() + 3; x < head.x1() - 4; x += 8) for (int z = head.z0() + 3; z < head.z1() - 4; z++) {
            if (k.wares.any(Wares.TRADE, turn, x, z, false, 3, 1) == null) continue;
            turn++;
            z += 9;
        }
    }
}
