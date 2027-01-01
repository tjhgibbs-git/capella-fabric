package io.github.tjhgibbs.capella.core.small;

/**
 * The landward front of a stone quay: a pointed gateway over the foot of the ramp, a battlemented breastwork to either side,
 * and blind arches in the wall under it, set out alike on both hands. The Crane Gate at Danzig and the sea gates of Visby are
 * built so. Everything stands on or behind x = 0, so that a bank can lie against it.
 */
final class QuayGate {
    private final Quay k;
    private final int q, half, out;

    QuayGate(Quay k) {
        this.k = k;
        q = k.q;
        half = k.rampHalf;
        out = half + 2;
    }

    void build() {
        face();
        if (k.w < 9 || q < 2) return;
        breastwork();
        if (k.w >= 13) arch();
        else for (int side : new int[]{-1, 1}) {
            // No room for a gateway: two piers with a lantern on each.
            int z = side * (half + 1);
            for (int y = q; y <= q + 2; y++) k.trim(0, y, z);
            k.trimSlab(0, q + 3, z, false);
            k.m.clear(0, q + 3, z);
            k.m.set(0, q + 3, z, "minecraft:lantern", "hanging", "false");
        }
    }

    /** Dressed corners and a string under the deck, and arched recesses where the wall is high enough to need them. */
    private void face() {
        for (int side : new int[]{-1, 1}) {
            int a = half + 1, b = side < 0 ? -k.z0 : k.z1, n = b - a + 1;
            for (int v = a; v <= b; v++) k.trim(0, q - 1, side * v);
            if (q < 3) continue;
            for (int y = 0; y < q - 1; y++) for (int v : new int[]{a, b}) k.trim(0, y, side * v);
            if (q < 6) continue;
            int bays = Math.max(1, Math.round((n - 1) / 5f));
            for (int i = 0; i < bays; i++) {
                int va = a + Math.round(i * (n - 1) / (float) bays) + 1, vb = a + Math.round((i + 1) * (n - 1) / (float) bays) - 1;
                if (vb - va < 1) continue;
                for (int v = va; v <= vb; v++) {
                    int in = Math.min(v - va, vb - v), top = q - 3 - Math.max(0, (vb - va) / 2 - in) + ((vb - va) / 2 > 1 ? 1 : 0);
                    top = Math.min(top, q - 3);
                    for (int y = 0; y <= top; y++) k.m.clear(0, y, side * v);
                    if (in < (vb - va + 1) / 2 && top >= 1) k.trimStairs(0, top, side * v, Mason.dir(0, side * (v - va < vb - v ? -1 : 1)), true);
                }
                if (i > 0) for (int y = 0; y < q - 1; y++) k.trim(0, y, side * (va - 1));
            }
        }
    }

    private void breastwork() {
        for (int side : new int[]{-1, 1}) {
            int from = (k.w >= 13 ? out : half + 1) + 1, to = side < 0 ? -k.z0 : k.z1;
            for (int v = from; v <= to; v++) {
                int z = side * v;
                k.stone(0, q, z);
                // Merlons stand in pairs from the gate outwards, and one always on the corner.
                if (Math.floorMod(v - from, 4) > 1 || v == to) {
                    k.stone(0, q + 1, z);
                    k.trimSlab(0, q + 2, z, false);
                } else k.trimSlab(0, q + 1, z, false);
            }
        }
    }

    /** Two piers, the arch set back between them, and a battlemented walk of corbels over it all. */
    private void arch() {
        int spring = Math.max(q, 3), crown = spring + half + 1, top = crown + 3;
        for (int x = 0; x <= 2; x++) for (int z = -out; z <= out; z++) {
            int a = Math.abs(z);
            if (a > half) {
                for (int y = a == half + 1 ? 0 : q; y <= top; y++) {
                    if (y == spring || y == top || y == 0) k.trim(x, y, z);
                    else k.stone(x, y, z);
                }
            } else {
                int clear = crown - (int) Math.round(a * .7 + a * a * .12);
                for (int y = q - 1; y <= (x == 0 ? top : clear); y++) if (y >= x + 1) k.m.clear(x, y, z);
                if (x == 0) {
                    k.trimStairs(x, top - 1, z, "east", true);
                    k.trim(x, top, z);
                } else {
                    for (int y = clear + 1; y <= top; y++) k.stone(x, y, z);
                    if (a == 0) k.trim(x, clear + 1, z);
                    else k.trimStairs(x, clear, z, Mason.dir(0, z), true);
                }
            }
            if (x == 1) continue;
            k.trimSlab(x, top + 1, z, false);
            if ((out - a) % 2 == 0) {
                k.stone(x, top + 1, z);
                k.trimSlab(x, top + 2, z, false);
            }
        }
        k.m.set(1, crown, 0, "minecraft:lantern", "hanging", "true");
        k.take(0, 2, -out, out);
    }
}
