package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.small.Yard.Face;

/**
 * The long walls of a {@link Warehouse}. Blind arches run from buttress to buttress, and the bays between are of three
 * kinds, the same outwards from the middle both ways: a timbered bay over the side door, then pairs of lights and bare
 * stone by turns. The top storey is lit all along, which holds the wall together.
 */
final class WarehouseWalls {
    private final Warehouse b;
    private final Mason m;
    private final Style s;
    private final int middle, bays;

    WarehouseWalls(Warehouse b) {
        this.b = b;
        m = b.m;
        s = b.s;
        bays = b.bays.length - 1;
        middle = bays / 2;
    }

    private Face face(int side) {
        return b.new Face(true, side * b.hw, side);
    }

    /** Ledges, buttresses and arches, before the roof goes on. */
    void frame() {
        for (int side : new int[]{-1, 1}) {
            Face f = face(side);
            for (int u = b.a; u <= b.b; u++) {
                f.ledge(u, b.q, 1, false);
                if (b.n > 1) f.ledge(u, b.level(1) - 1, 1, true);
                f.ledge(u, b.eaves - 1, 1, true);
            }
            belt(f, b.a, b.b);
            for (int k = 0; k <= bays; k++) {
                int u = b.bays[k];
                if (k == 0) u++;
                if (k == bays) u--;
                f.buttress(u, 0, b.q, b.eaves - 2, 1, 0);
                // A broad store has great buttresses either side of its middle, and at every second bay from there.
                int away = k <= middle ? middle - k : k - middle - 1;
                if (b.hw >= 10 && (away % 2 == 0 || bays < 5)) deepen(f, u);
            }
            if (b.n > 1) for (int k = 0; k < bays; k++) b.giantArch(f, b.bays[k] + (k == 0 ? 2 : 1), b.bays[k + 1] - (k + 1 == bays ? 2 : 1), b.eaves);
        }
    }

    /** A second string half way up a tall store, which would be one unbroken cliff of windows otherwise. */
    void belt(Face f, int u0, int u1) {
        if (b.n >= 5) for (int u = u0; u <= u1; u++) if (f.air(u, b.level(b.n / 2 + 1) - 1, 1)) f.ledge(u, b.level(b.n / 2 + 1) - 1, 1, true);
    }

    /** Board shutters folded back against the wall on either side of a light from u0 to u1, where nothing stands in front. */
    void shutters(Face f, int u0, int u1, int y) {
        for (int u : new int[]{u0 - 1, u1 + 1}) {
            if (!f.air(u, y, 1) || !f.air(u, y + 1, 1) || f.air(u, y, 0)) continue;
            for (int v = y; v <= y + 1; v++) f.set(u, v, 1, s.timberTrapdoor, "facing", f.outward, "open", "true", "half", "bottom");
        }
    }

    /**
     * The gable over an end wall, in relief: the piers below go on up through the steps and out at the top as pinnacles, with a blind
     * arch between each pair and a shuttered hatch in it. {@code piers} are their places from the middle outwards on each side.
     */
    void gable(Face f, int[] piers, boolean middle, int onlySide) {
        for (int side : new int[]{-1, 1}) {
            if (onlySide != 0 && side != onlySide) continue;
            for (int i = 0; i < piers.length; i++) {
                int top = b.gableTop(piers[i]);
                for (int y = b.eaves; y <= top + 1; y++) f.trim(side * piers[i], y, 1);
                b.trimWall(f.x(0, 1), top + 2, side * piers[i]);
                if (i == 0) continue;
                int in = piers[i - 1] + 1, out = piers[i] - 1;
                b.giantArch(f, side > 0 ? in : -out, side > 0 ? out : -in, b.gableTop(out) + 1);
                for (int u = in; u <= out; u++) {
                    if (out - in == 2 && u != in + 1) continue;
                    for (int y = b.eaves; y <= b.eaves + 1; y++) if (f.air(side * u, y, 1) && !f.air(side * u, y, 0) && !m.get(f.x(0, 0), b.eaves + 1, side * u).name.endsWith("_pane"))
                        f.set(side * u, y, 1, s.timberTrapdoor, "facing", f.outward, "open", "true", "half", "bottom");
                }
            }
        }
        if (middle && piers.length > 0) b.giantArch(f, -piers[0] + 1, piers[0] - 1, b.gableTop(piers[0] - 1) + 1);
    }

    private void deepen(Face f, int u) {
        int top = b.q + (b.eaves - 2 - b.q) * 3 / 5;
        for (int y = b.q; y <= top; y++) {
            if (y == b.q || y == top) f.trim(u, y, 2);
            else f.stone(u, y, 2);
        }
        f.ledge(u, top + 1, 2, false);
    }

    /** Whether goods come in on this floor by a door in the middle of the north or south wall, off a hoist of its own. */
    boolean hoists(int side) {
        if (side < 0 || !b.crane || b.n < 3 || b.hw < 7 || b.sideDoorBay() != middle) return false;
        for (int x = b.bays[middle] + 1; x < b.bays[middle + 1]; x++) if (b.stairwell(x, b.hw - 1)) return false;
        return true;
    }

    /** Whether this place inside is wanted clear for those doors. */
    boolean landing(int x, int z) {
        return hoists(Integer.signum(z)) && Math.abs(z) >= b.hw - 3 && x > b.bays[middle] && x < b.bays[middle + 1];
    }

    void openings() {
        for (int side : new int[]{-1, 1}) {
            Face f = face(side);
            boolean timbered = b.n >= 3 && b.bays[middle + 1] - b.bays[middle] >= 5;
            for (int i = 0; i < b.n; i++) for (int k = 0; k < bays; k++) {
                int away = Math.abs(k - middle), u0 = b.bays[k] + 1, u1 = b.bays[k + 1] - 1;
                if (i == 0) {
                    if (k != b.sideDoorBay()) barred(f, (b.bays[k] + b.bays[k + 1]) / 2, b.level(0) + 1);
                } else if (away == 0 && timbered) {
                    timber(f, u0, u1, i, hoists(side));
                } else if (b.stock[i] == Warehouse.Stock.BINS) {
                    // Grain wants air, not light.
                    if (away % 2 == 1) f.window((u0 + u1) / 2, 0, b.level(i) + 1, b.level(i) + 2, 1, 0, 0, 0, "minecraft:iron_bars");
                } else if (away % 2 == 1 || i == b.n - 1 || bays < 5) {
                    b.lights(f, u0, u1, b.level(i) + (i == b.n - 1 ? 0 : 1));
                } else if (i % 2 == 0) {
                    // A slit on every other floor, and no sill, so that these bays stay plain.
                    for (int v = 1; v <= 2; v++) f.set((u0 + u1) / 2, b.level(i) + v, 0, "minecraft:iron_bars");
                    f.trim((u0 + u1) / 2, b.level(i) + 3, 0);
                }
            }
            if (b.sideDoorBay() >= 0) b.doorway(f, (b.bays[b.sideDoorBay()] + b.bays[b.sideDoorBay() + 1]) / 2);
            if (timbered && hoists(side)) hoist(f, (b.bays[middle] + b.bays[middle + 1]) / 2);
        }
    }

    /** Barred lights in a blind arch: nobody climbs in from the quay. */
    void barred(Face f, int u, int y) {
        for (int v = y; v <= y + 1; v++) f.set(u, v, 0, "minecraft:iron_bars");
        for (int t = -1; t <= 1; t++) f.trim(u + t, y + 2, 0);
        for (int t : new int[]{-1, 1}) for (int v = y - 1; v <= y + 1; v++) f.trim(u + t, v, 0);
        f.ledge(u, y + 2, 1, true);
    }

    /** One storey of a framed bay: posts and rails with boards between, and in it a row of lights, or a loading door. */
    private void timber(Face f, int u0, int u1, int i, boolean door) {
        int y = b.level(i), top = i == b.n - 1 ? b.eaves - 2 : y + Warehouse.STOREY - 1, mid = (u0 + u1) / 2;
        boolean odd = (u1 - u0) % 2 == 0;
        for (int u = u0; u <= u1; u++) for (int v = y; v <= top; v++) {
            boolean post = u == u0 || u == u1 || odd && u == mid && !door;
            if (v == top) f.set(u, v, 0, s.timberLog, "axis", "x");
            else if (post) f.set(u, v, 0, s.timberLog, "axis", "y");
            else if (v == y + 2 || v == y + 1 && !door) f.set(u, v, 0, "minecraft:glass_pane");
            else f.set(u, v, 0, s.lining);
        }
        if (!door) return;
        for (int u = mid; u <= (odd ? mid : mid + 1); u++) {
            for (int v = 0; v < 2; v++) f.set(u, y + v, 0, s.door, "facing", f.inward, "half", v == 0 ? "lower" : "upper", "hinge", u == mid ? "left" : "right", "open", "false");
        }
        for (int u = u0 + 1; u < u1; u++) if (f.air(u, y - 1, 1)) b.trimSlab(f.x(u, 1), y - 1, f.z(u, 1), true);
    }

    /** A beam out over the edge of the quay, for lighters lying alongside. */
    private void hoist(Face f, int u) {
        int y = b.eaves - 2;
        for (int d = -1; d <= 3; d++) f.set(u, y, d, s.timberLog, "axis", "z");
        f.set(u, y - 1, 1, s.timberStairs, "facing", f.inward, "half", "top");
        int load = b.q + Math.max(4, b.h / 3);
        for (int v = load + 1; v < y; v++) b.chain(f.x(u, 3), v, f.z(u, 3));
        f.set(u, load, 3, "minecraft:barrel", "facing", "up");
    }
}
