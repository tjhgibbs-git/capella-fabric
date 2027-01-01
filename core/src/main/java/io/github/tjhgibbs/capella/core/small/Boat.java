package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * An open clinker boat with one mast and one sail: a double-ended hull of overlapping strakes, a dry floor to stand
 * on, thwarts to step over, and the gear of whoever fishes from her.
 */
final class Boat {
    private final Mason m;
    private final ShipTimbers t;
    private final HullLines lines;
    private final Canvas canvas;
    private final int l, b, d, top;

    private Boat(BuildingParams p) {
        m = new Mason(p.seed());
        t = ShipTimbers.of(p.get(Params.SHIP_TIMBER));
        l = p.integer(Params.LENGTH);
        top = p.integer(Params.HEIGHT);
        b = Ship.halfBeam(p.integer(Params.WIDTH), l);
        d = b > 1 ? 2 : 1;
        lines = new HullLines(l, 2 * b + 1, d, 1, HullLines.Form.BOAT);
        canvas = new Canvas(m, b > 2 ? t.wale() : t.frameFence(), t.frameFence(), p.get(Params.SAILS), p.get(Params.SAILCLOTH));
    }

    static Mason build(BuildingParams p) {
        Boat o = new Boat(p);
        o.hull();
        o.inside();
        o.rig();
        return o.m;
    }

    static ShipPlan plan(BuildingParams p) {
        Boat o = new Boat(p);
        return new ShipPlan(o.l, o.b, 0, new int[]{0}, java.util.List.of(new ShipPlan.Mast(o.mast(), 0, 0, o.top, 0)), x -> 0, o.lines::half);
    }

    /** Where a man can only just stand between the sides the mast goes right forward, out of his way. */
    private int mast() {
        return b > 1 ? (int) Math.round(l * 0.56) : (int) Math.round(l * 0.74);
    }

    private boolean in(int x, int y, int z) {
        return Math.abs(z) <= lines.half(x, y);
    }

    private boolean within(int x, int y, int z) {
        return in(x, y, z) && in(x + 1, y, z) && in(x - 1, y, z) && in(x, y, z + 1) && in(x, y, z - 1) && in(x, y - 1, z);
    }

    /** Top of the gunwale: low enough to look over from the floor, high at both ends. */
    private double rail(int x) {
        return 1.5 + lines.lift(x);
    }

    private void hull() {
        for (int x = 0; x < l; x++) {
            double rail = rail(x) + 0.25;
            int full = (int) rail;
            for (int y = -d; y <= full; y++) for (int z = -lines.half(x, y); z <= lines.half(x, y); z++) {
                if (y >= 0 && within(x, y, z)) continue;
                // Strakes in two close tones, lapped over one another, under a dark gunwale.
                if (y == full) {
                    if (rail - full >= 0.5) m.slab(x, y, z, t.frameSlab(), false);
                } else ShipHull.lay(m, x, y, z, y == full - 1 && rail - full < 0.5 ? t.wale() : y >= 0 && within(x, y, z) ? t.deck() : (y + d) % 2 == 0 ? t.planks() : t.strake());
            }
        }
        for (int x = -1; x <= l; x++) for (int y = -d; y < 1; y++) for (int z = -b; z <= b; z++) {
            if (!m.air(x, y, z) || in(x, y, z) || !in(x, y + 1, z)) continue;
            int s = -Integer.signum(z);
            String f = s != 0 && in(x, y, z + s) ? Mason.dir(0, s) : in(x - 1, y, z) ? "west" : in(x + 1, y, z) ? "east" : null;
            if (f != null) m.stairs(x, y, z, t.hullStairs(), f, true);
        }
        int bow = (int) rail(l - 1), stern = (int) rail(0);
        for (int y = -d; y <= bow; y++) m.set((int) Math.round(lines.stem(y)) + (y >= 0 ? 0 : 1), y, 0, t.wale(), "axis", "y");
        m.stairs(l - 1, bow + 1, 0, t.frameStairs(), "west", false);
        for (int y = 0; y < stern; y++) m.set(0, y, 0, t.wale(), "axis", "y");
        for (int y = -d; y <= stern - 1; y++) m.set((int) Math.round(lines.sternpost(y)) - 1, y, 0, t.trimPlanks());
        // The tiller comes in over the sternpost.
        m.set(0, stern, 0, t.trimFence());
        m.set(1, stern, 0, t.trimFence());
        // A light to bring the fish up by.
        m.set(0, stern + 1, 0, "minecraft:lantern", "hanging", "false");
    }

    private void inside() {
        int first = l, last = 0;
        for (int x = 1; x < l - 1; x++) for (int z = -b; z <= b; z++) if (within(x, 0, z)) {
            m.set(x, -1, z, t.deck());
            first = Math.min(first, x);
            last = Math.max(last, x);
        }
        for (int x = first + 1; x < last - 1; x += b > 1 ? 3 : 4) for (int z = -b; z <= b; z++) if (within(x, 0, z)) m.slab(x, 0, z, t.trimSlab(), false);
        if (b < 2) return;
        // Nets heaped in the bows, a barrel for the catch.
        m.set(last, 0, 0, "minecraft:brown_wool");
        m.set(last, 1, 0, "minecraft:brown_wool_slab", "type", "bottom");
        int keg = first;
        while (keg < l / 2 && !within(keg, 0, 1)) keg++;
        m.set(keg, 0, b > 2 && within(keg, 0, 2) ? 2 : 1, "minecraft:barrel", "facing", "up", "open", "false");
        // A locker for the spare nets across from it, and a line coiled on its lid.
        int z = b > 2 && within(keg, 0, -2) ? -2 : -1;
        if (!within(keg, 0, z)) return;
        m.set(keg, 0, z, "minecraft:chest", "facing", "south");
        m.set(keg, 1, z, "minecraft:brown_carpet");
    }

    private void rig() {
        int x = mast();
        for (int y = 0; y < top; y++) {
            if (b > 2) m.set(x, y, 0, t.spar, "axis", "y");
            else m.set(x, y, 0, t.trimFence());
        }
        m.slab(x, top, 0, t.frameSlab(), false);
        int yard = Math.max(6, (int) Math.round(top * 0.84)), foot = 3;
        int hw = Math.max(2, (int) Math.round(Math.min(b * 1.7, (yard - foot) * 0.55)));
        canvas.square(x + 1, yard, foot, hw, hw, Math.max(1.4, l / 8.0), true);
        canvas.pennant(x + 1, top - 1, 0, 3);
        if (b < 3) return;
        for (int side = -1; side <= 1; side += 2) {
            int w = lines.half(x, 0), pz = w, head = yard - 1;
            for (int y = 2; y <= head; y++) {
                int z = (int) Math.round(w + (1 - w) * (y - 1) / Math.max(1.0, head - 1));
                m.setIfAir(x, y, side * pz, t.frameFence());
                m.setIfAir(x, y, side * z, t.frameFence());
                pz = z;
            }
        }
    }
}
