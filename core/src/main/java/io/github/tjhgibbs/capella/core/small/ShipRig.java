package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Sailcloth;
import io.github.tjhgibbs.capella.core.params.Params.Sails;

/** Masts and tops, yards and the sails on them, shrouds and pennants. The wind is always from right astern. */
final class ShipRig {
    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;
    private final Canvas canvas;

    ShipRig(Ship s) {
        this.s = s;
        m = s.m;
        t = s.t;
        canvas = new Canvas(m, t.wale(), t.frameFence(), s.p.get(Params.SAILS), s.p.get(Params.SAILCLOTH));
    }

    void build() {
        for (Ship.Mast a : s.masts()) mast(a);
        if (s.type == BuildingType.CARRACK) carrack();
        else if (s.type == BuildingType.COG) cog();
        else caravel();
        for (Ship.Mast a : s.masts()) canvas.pennant(a.x() + 1, a.top() - 2, 0, Math.max(4, s.l / (a == s.main ? 8 : 12)));
    }

    private void cog() {
        int foot = s.weather + 4, yard = s.main.crow() > 0 ? s.main.crow() - 2 : (int) Math.round(s.top * 0.82);
        int hw = Math.max(4, (int) Math.round(Math.min(s.b * 1.75, (yard - foot) * 0.62)));
        canvas.square(s.main.x() + 1, yard, foot, hw, hw, Math.max(2, s.l / 10.0), true);
        shrouds(s.main, 1, yard - 1);
        if (s.l >= 27) bowsprit(s.weather + s.storey, s.l / 6, false);
    }

    private void caravel() {
        java.util.List<Ship.Mast> masts = new java.util.ArrayList<>(s.mizzens);
        masts.add(0, s.main);
        for (int i = 0; i < masts.size(); i++) {
            Ship.Mast a = masts.get(i);
            int next = i + 1 < masts.size() ? masts.get(i + 1).x() + 2 : -s.l / 9;
            int before = i > 0 ? (masts.get(i - 1).x() - a.x()) * 6 / 10 : s.l - 3 - a.x();
            lateen(a, i % 2 == 0 ? 1 : -1, a.x() - next, before, Math.max(2, s.l / 16.0));
            // On a narrow quarterdeck they would hang across the stairs.
            if (i == 0 || s.b >= 6) shrouds(a, 1, a.crow() > 0 ? a.crow() - 2 : (int) (a.top() * 0.86));
        }
    }

    private void carrack() {
        double beam = 2 * s.b + 1;
        square(s.main, s.weather + 6, beam * 0.92, Math.max(3, s.l / 13.0), true);
        square(s.foremast, s.foremast.foot() + 4, beam * 0.66, Math.max(2, s.l / 18.0), false);
        for (int i = 0; i < s.mizzens.size(); i++) {
            Ship.Mast a = s.mizzens.get(i);
            int next = i + 1 < s.mizzens.size() ? s.mizzens.get(i + 1).x() + 2 : -s.l / 12;
            lateen(a, i % 2 == 0 ? 1 : -1, a.x() - next, (s.main.x() - a.x()) / 2, Math.max(2, s.l / 26.0));
            shrouds(a, 1, (int) (a.top() * 0.86));
        }
        shrouds(s.main, s.l < 58 ? 2 : 3, s.main.crow() - 2);
        shrouds(s.foremast, 2, s.foremast.crow() - 2);
        bowsprit(s.weather + s.fore.length * s.storey, (int) Math.round(s.l * 0.2), s.l >= 58);
    }

    /** A lateen that keeps clear of the castle it swings over, on a yard as long as there is room for. */
    private void lateen(Ship.Mast a, int side, int back, int ahead, double belly) {
        int over = Math.max(s.deckAt(a.x()), s.deckAt(Math.max(0, a.x() - back))) + 4;
        int peak = a.top() - 1, cross = Math.max(over + 3, (int) Math.round(s.deckAt(a.x()) + (peak - s.deckAt(a.x())) * 0.62));
        double slope = Math.min(1.7, Math.max(0.8, (peak - cross) / (double) back));
        back = Math.max(3, Math.min(back, (int) ((peak - cross) / slope)));
        int low = a.x() + ahead > s.aft[0] ? s.weather + 4 : over;
        canvas.lateen(a.x(), side, cross, slope, over, Math.max(2, Math.min(ahead, (int) ((cross - low) / slope))), back, belly);
    }

    /** A course under the top and a topsail above it. */
    private void square(Ship.Mast a, int foot, double half, double belly, boolean emblem) {
        int x = a.x() + a.r() + 1, yard = a.crow() - 3, hw = (int) Math.round(Math.min(half, (yard - foot) * 0.95));
        if (yard - foot >= 5) canvas.square(x, yard, foot, hw, hw + 1, belly, emblem);
        int upper = (int) Math.round(a.crow() + (a.top() - a.crow()) * 0.72);
        if (upper - a.crow() >= 7) canvas.square(a.x() + 1, upper, a.crow() + 4, (int) Math.round(hw * 0.42), (int) Math.round(hw * 0.66), belly * 0.7, false);
    }

    // ---- Spars --------------------------------------------------------------------------------

    private void mast(Ship.Mast a) {
        int thin = a.crow() > 0 ? a.crow() : a.foot() + (a.top() - a.foot()) / 2;
        for (int y = s.decks[0]; y < a.top(); y++) {
            int r = y < thin ? a.r() : 0;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) if (Math.abs(dx) + Math.abs(dz) <= r) {
                // Iron-bound where it is made up of several trees.
                boolean band = a.r() > 0 && y > a.foot() && Math.floorMod(y - a.foot(), 7) == 6 && y < thin - 2;
                s.log(a.x() + dx, y, dz, band ? t.wale() : t.spar, "y");
            }
        }
        m.set(a.x(), a.top(), 0, t.frameFence());
        m.slab(a.x(), a.top() + 1, 0, t.frameSlab(), false);
        if (a.crow() > 0) top(a);
    }

    /** A round top on a flared bowl, climbed to by a ladder on the after side of the mast. */
    private void top(Ship.Mast a) {
        int y = a.crow(), r = a.crowR();
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (!disc(dx, dz, r) || dx == 0 && dz == 0) continue;
            int x = a.x() + dx;
            m.set(x, y - 1, dz, t.trimPlanks());
            boolean rim = !disc(dx + 1, dz, r) || !disc(dx - 1, dz, r) || !disc(dx, dz + 1, r) || !disc(dx, dz - 1, r);
            String in = Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
            if (rim) {
                m.set(x, y, dz, t.framePlanks());
                if (r > 2 && (dx + dz & 1) == 0) m.set(x, y + 1, dz, t.trimPlanks());
                else m.slab(x, y + 1, dz, t.trimSlab(), false);
                m.stairs(x, y - 1, dz, t.frameStairs(), in, true);
            } else if (disc(dx, dz, r - 1) && m.air(x, y - 2, dz)) m.stairs(x, y - 2, dz, t.frameStairs(), in, true);
        }
        int lx = a.x() - a.r() - 1;
        for (int q = a.foot(); q < y; q++) m.set(lx, q, 0, "minecraft:ladder", "facing", "west");
        for (int q = y; q < y + 3; q++) m.clear(lx, q, 0);
        s.keep(lx, a.foot(), 0);
        s.keep(lx - 1, a.foot(), 0);
    }

    private static boolean disc(int dx, int dz, int r) {
        return dx * dx + dz * dz <= (r + 0.35) * (r + 0.35);
    }

    private void bowsprit(int deck, int reach, boolean sail) {
        int from = s.l - 1, y0 = deck + 1;
        while (!m.air(from, y0, 0) || !m.air(from + 1, y0, 0)) from++;
        for (int i = -2; i <= reach; i++) {
            int x = from + i, y = y0 + Math.floorDiv(i, 2);
            s.log(x, y, 0, t.spar, "x");
            if (Math.floorMod(i, 2) == 1 && i < reach) m.stairs(x, y + 1, 0, t.trimStairs(), "east", false);
            if (Math.floorMod(i, 2) == 0 && i > 0) m.stairs(x, y - 1, 0, t.trimStairs(), "west", true);
        }
        if (sail) {
            int i = reach * 7 / 10, hw = (int) Math.round(s.b * 0.62), y = y0 + i / 2 - 2;
            canvas.square(from + i, y, Math.max(3, y - (int) (hw * 1.1) - 1), hw, hw, 1.6, false);
        }
    }

    // ---- Standing rigging ---------------------------------------------------------------------

    /** Ropes from the masthead to the sides, abaft the mast where the sail does not foul them. */
    private void shrouds(Ship.Mast a, int n, int head) {
        for (int side = -1; side <= 1; side += 2) for (int k = 0; k < n; k++) {
            int x = n == 1 ? a.x() : a.x() - a.r() - 2 - 3 * k, foot = s.weather;
            int w = s.side(x) + 1;
            // On a castle they come down outside its breastwork.
            for (int y = a.top(); y > s.weather; y--) if (!m.air(x, y - 1, side * (w - 1)) || !m.air(x, y - 1, side * (w - 2))) {
                foot = y;
                w = !m.air(x, y - 1, side * (w - 1)) ? w - 1 : w - 2;
                break;
            }
            line(x, foot, side * w, n == 1 ? x : a.x() - a.r() - (k > 0 ? 1 : 0), head, side * (a.r() + (k > 0 ? 0 : 1)));
        }
    }

    /** A steep rope of fence, which joins to itself where it steps in towards the mast. */
    private void line(int x0, int y0, int z0, int x1, int y1, int z1) {
        int px = x0, pz = z0;
        for (int y = y0; y <= y1; y++) {
            double f = (y - y0) / Math.max(1.0, y1 - y0);
            int x = (int) Math.round(x0 + (x1 - x0) * f), z = (int) Math.round(z0 + (z1 - z0) * f);
            if (z != pz) m.setIfAir(px, y, z, t.frameFence());
            if (x != px || z != pz) m.setIfAir(px, y, pz, t.frameFence());
            m.setIfAir(x, y, z, t.frameFence());
            px = x;
            pz = z;
        }
    }
}
