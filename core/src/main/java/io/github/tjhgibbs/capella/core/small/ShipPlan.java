package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;
import java.util.function.IntUnaryOperator;

/**
 * The measures of a ship without her blocks, for whoever has to find her masts and decks again in the finished ones. Same frame as
 * {@link Harbour}: x forward from the stern, y = 0 the first air above the water.
 *
 * @param half    half the greatest beam
 * @param weather standing level of the weather deck; of the floor in an open boat
 * @param decks   standing levels inside the hull, the hold first and the weather deck last
 * @param masts   the main mast first
 * @param deckAt  standing level of the highest deck over an x
 * @param side    half the outside breadth of the hull at (x, y), negative where there is none
 */
public record ShipPlan(int length, int half, int weather, int[] decks, List<Mast> masts, IntUnaryOperator deckAt, IntBinaryOperator side) {
    /**
     * @param r    half its thickness less a half
     * @param foot standing level of the deck it rises from
     * @param crow level of the floor of its top, or 0 for none
     */
    public record Mast(int x, int r, int foot, int top, int crow) {
    }

    public static ShipPlan of(BuildingParams source) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        if (p.get(Params.TYPE) == Params.BuildingType.SAILBOAT) return Boat.plan(p);
        Ship s = new Ship(p);
        List<Mast> masts = new ArrayList<>();
        masts.add(of(s.main));
        if (s.foremast != null) masts.add(of(s.foremast));
        for (Ship.Mast m : s.mizzens) masts.add(of(m));
        return new ShipPlan(s.l, s.b, s.weather, s.decks, masts, s::deckAt, s.lines::half);
    }

    private static Mast of(Ship.Mast m) {
        return new Mast(m.x(), m.r(), m.foot(), m.top(), m.crow());
    }
}
