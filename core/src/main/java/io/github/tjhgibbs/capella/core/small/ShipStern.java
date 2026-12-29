package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;

/**
 * The stern a ship shows to the quay: rows of pointed lights between mullions, one above the other from the transom
 * to the poop, each on its carved sill; a balustraded gallery outside the great cabin; a painted gable over the
 * taffrail and a lantern on each quarter.
 */
final class ShipStern {
    private static final String GLASS = "minecraft:glass_pane";
    private final Ship s;
    private final ShipCastles castles;
    private final Mason m;
    private final ShipTimbers t;
    private final int h, last;

    ShipStern(Ship s, ShipCastles castles) {
        this.s = s;
        this.castles = castles;
        m = s.m;
        t = s.t;
        h = s.storey;
        last = s.aft.length - 1;
    }

    void build() {
        if (s.type == BuildingType.COG) return;
        boolean gallery = s.type == BuildingType.CARRACK && s.l >= 58 && last > 0;
        for (int i = 0; i <= last; i++) face(i, !(gallery && i == 1));
        if (gallery) gallery();
        gable();
        lanterns();
    }

    private int width(int i) {
        return castles.afterSide(i).applyAsInt(Math.max(0, castles.stern(i)));
    }

    // ---- Lights -------------------------------------------------------------------------------

    /** Whether a mullion stands at z in a stern so many blocks half wide. A light too narrow for its arch is left solid. */
    private static boolean mullion(int z, int w) {
        int a = Math.abs(z), k = Math.floorMod(a - 2, 3);
        return a >= w || w > 3 && a > 0 && (a == 1 || k == 2 || a - k + 1 >= w);
    }

    private void face(int i, boolean relief) {
        int x = castles.stern(i), y = s.weather + i * h, w = width(i), head = y + h - 2;
        for (int z = -w; z <= w; z++) {
            if (Math.abs(z) < w) {
                if (mullion(z, w)) for (int q = y; q <= head; q++) s.log(x, q, z, t.wale(), "y");
                else window(x, y, z, head, w);
            }
            // The sill the whole row stands on, and a slender shaft before every mullion.
            if (m.air(x - 1, y - 1, z)) m.stairs(x - 1, y - 1, z, t.accentStairs(), "east", true);
            if (relief && h >= 4 && Math.abs(z) < w && mullion(z, w)) for (int q = y; q <= head; q++) m.setIfAir(x - 1, q, z, t.accentFence());
        }
    }

    private void window(int x, int y, int z, int head, int w) {
        m.set(x, y, z, t.boards());
        if (h < 4) {
            m.set(x, y + 1, z, GLASS);
            return;
        }
        for (int q = y + 1; q < head; q++) m.set(x, q, z, GLASS);
        // A lone light runs up to a flat head; a pair, or the sides of a triple, lean into a point.
        if (z == 0) {
            if (w > 3) m.set(x, head, z, t.accentPlanks());
            else m.set(x, head, z, GLASS);
        } else {
            int out = w <= 3 ? Integer.signum(z) : Math.floorMod(Math.abs(z) - 2, 3) == 0 ? -Integer.signum(z) : Integer.signum(z);
            m.stairs(x, head, z, t.accentStairs(), Mason.dir(0, out), true);
        }
    }

    // ---- Gallery ------------------------------------------------------------------------------

    /** A balcony across the stern outside the cabin, on brackets, with a handrail on turned balusters. */
    private void gallery() {
        int y = s.weather + h, x0 = castles.stern(1), w = width(1), x1 = x0 - 2;
        for (int z = -w - 1; z <= w + 1; z++) for (int x = x1; x < x0; x++) {
            boolean corner = Math.abs(z) > w && x == x1, rail = Math.abs(z) > w || x == x1;
            if (Math.abs(z) > w && !m.air(x, y - 1, z) && s.full(x, y - 1, z)) continue;
            m.set(x, y - 1, z, rail ? t.framePlanks() : t.deck());
            if (corner) {
                s.log(x, y, z, t.wale(), "y");
                s.log(x, y + 1, z, t.wale(), "y");
                m.set(x, y + 2, z, "minecraft:lantern", "hanging", "false");
            } else if (rail) {
                m.set(x, y, z, t.accentFence());
                m.slab(x, y + 1, z, t.trimSlab(), false);
            }
            if (Math.floorMod(Math.abs(z), 3) == 1) {
                if (x == x0 - 1) m.set(x, y - 2, z, t.framePlanks());
                else if (m.air(x, y - 2, z)) m.stairs(x, y - 2, z, t.accentStairs(), "east", true);
                if (x == x0 - 1 && m.air(x, y - 3, z)) m.stairs(x, y - 3, z, t.accentStairs(), "east", true);
            }
        }
        for (int z = -w - 1; z <= w + 1; z++) m.stairs(x1 - 1, y - 1, z, t.accentStairs(), "east", true);
        for (int k = 0; k < 2; k++) m.set(x0, y + k, 0, t.door(), "facing", "east", "half", k == 0 ? "lower" : "upper", "hinge", "left", "open", "false");
        for (int q = y + 2; q < y + h - 1; q++) m.set(x0, q, 0, t.accentPlanks());
    }

    // ---- Head of the stern --------------------------------------------------------------------

    /** A low gable rising from the taffrail, with a device inlaid in it. */
    private void gable() {
        int x = castles.stern(last), y = s.weather + s.aft.length * h + 1, w = Math.min(3, width(last) - 1);
        if (w < 2) return;
        for (int r = 0; r <= w; r++) for (int z = r - w; z <= w - r; z++) {
            int a = Math.abs(z);
            if (r == w) m.set(x, y + r, z, t.accentSlab(), "type", "bottom");
            else if (a == w - r) m.stairs(x, y + r, z, t.accentStairs(), Mason.dir(0, -z), false);
            else m.set(x, y + r, z, a + Math.abs(r - 1) <= (w > 2 ? 1 : 0) ? t.accentPlanks() : t.boards());
        }
    }

    private void lanterns() {
        int x = castles.stern(last), y = s.weather + s.aft.length * h, w = width(last);
        for (int z = -w; z <= w; z += 2 * w) {
            for (int q = 0; q < 2; q++) s.log(x, y + q, z, t.wale(), "y");
            m.set(x, y + 2, z, t.accentFence());
            m.set(x, y + 3, z, "minecraft:lantern", "hanging", "false");
        }
    }
}
