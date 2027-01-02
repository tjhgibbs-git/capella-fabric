package io.github.tjhgibbs.capella.core.small;

/**
 * The bells of a {@link GreatTower}: a frame of oak standing free of the walls, as it must so that the swing does not shake them,
 * with the great bell in the middle and small ones at the corners. In a tall belfry a gallery goes round at the bell's lip.
 */
final class GreatTowerBells {
    /** Radius of the bell at each height from the lip up, by size. */
    private static final int[][] PROFILE = {{}, {1, 1, 0}, {2, 1, 1, 0}, {3, 2, 2, 2, 1, 0}};
    private static final String BRONZE = "minecraft:waxed_exposed_cut_copper";

    private final GreatTower g;
    private final GreatTowerRooms rooms;

    GreatTowerBells(GreatTower g, GreatTowerRooms rooms) {
        this.g = g;
        this.rooms = rooms;
    }

    static int height(int r) {
        return PROFILE[r].length;
    }

    /** A bronze bell whose crown is at {@code top}: hollow, with a flared lip and a clapper. */
    static void bell(Mason m, int cx, int top, int cz, int r) {
        int[] p = PROFILE[r];
        int lip = top - p.length + 1;
        for (int n = 0; n < p.length; n++) {
            int y = lip + n, above = n + 1 < p.length ? p[n + 1] : -1;
            for (int u = -p[n]; u <= p[n]; u++) for (int v = -p[n]; v <= p[n]; v++) {
                if (Math.hypot(u, v) > p[n] + 0.5) continue;
                boolean shell = Math.hypot(Math.abs(u) + 1, v) > p[n] + 0.5 || Math.hypot(u, Math.abs(v) + 1) > p[n] + 0.5;
                // The lip is thick: nothing of it hangs by a corner.
                shell |= n == 0 && above > 0 && Math.hypot(u, v) > above - 0.5;
                boolean covered = above >= 0 && Math.hypot(u, v) <= above + 0.5;
                if (!covered && above >= 0) {
                    m.stairs(cx + u, y, cz + v, "minecraft:waxed_exposed_cut_copper_stairs", Math.abs(u) >= Math.abs(v) ? Mason.dir(-u, 0) : Mason.dir(0, -v), false);
                } else if (shell || above < 0) m.set(cx + u, y, cz + v, BRONZE);
                else if (u == 0 && v == 0) m.set(cx, y, cz, n == 0 ? "minecraft:polished_blackstone_wall" : "minecraft:iron_chain", n == 0 ? new String[0] : new String[]{"axis", "y"});
            }
        }
    }

    /** {@code up} is where feet go on the gallery, or less than nothing where there is none. */
    void build(int y, int up, int ht) {
        int q = g.q, cx = g.cx, p = up > 0 ? q - 1 : q;
        Mason m = g.m;
        int r = Math.max(1, Math.min(3, q - 3));
        int roof = ht - 3;
        // The lip hangs over the heads of anyone below, or level with the gallery.
        while (r > 1 && roof - height(r) < y + 3) r--;
        int beam = Math.min(roof, up > 0 ? up + height(r) + 1 : y + 3 + height(r) + 1);
        String log = g.st.timberLog;
        for (int sx : new int[]{-1, 1}) for (int sz : new int[]{-1, 1}) {
            for (int k = y; k < beam; k++) m.set(cx + sx * p, k, sz * p, log, "axis", "y");
            // Braces under the head beams.
            g.bracket(g.st.timberStairs, cx + sx * (p - 1), beam - 1, sz * p, Mason.dir(sx, 0));
            g.bracket(g.st.timberStairs, cx + sx * p, beam - 1, sz * (p - 1), Mason.dir(0, sz));
        }
        for (int k = -p; k <= p; k++) for (int s : new int[]{-1, 1}) {
            m.set(cx + k, beam, s * p, log, "axis", "x");
            if (Math.abs(k) < p) m.set(cx + s * p, beam, k, log, "axis", "z");
        }
        for (int k = -p + 1; k < p; k++) m.set(cx + k, beam, 0, log, "axis", "x");
        bell(m, cx, beam - 1, 0, r);
        int c = p - 1;
        if (c > r) for (int s : new int[]{-1, 1}) {
            for (int k = -p + 1; k < p; k++) m.set(cx + k, beam, s * c, log, "axis", "x");
            for (int sz : new int[]{-1, 1}) m.set(cx + s * c, beam - 1, sz * c, "minecraft:bell", "attachment", "ceiling", "facing", "north");
        }
        if (g.spec.furnished()) rooms.fit(TowerRoom.Use.LOFT, y);
        else rooms.lamps(y, up > 0 ? up : ht);
        if (up > 0) rooms.lamps(up, ht);
    }
}
