package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

/**
 * Docks, ships and dockyards. They share one datum, so that any of them can be put beside any other from the same
 * water: <b>y = 0 is the first block of air above the water</b>, y = -1 the top layer of water. The working level of
 * docks and yards, and the foot of a gangplank, is {@link Params#QUAY_HEIGHT}: a player there stands at y = quay height.
 * x runs seaward from the shore end of a dock or yard, and forward from the stern of a ship; z = 0 is the centreline.
 */
public final class Harbour {
    private Harbour() {
    }

    public static Volume build(BuildingParams source, int turns) {
        return blocks(source).toVolume(turns);
    }

    /** The finished blocks in their own frame, water and dry rooms told apart. */
    static Mason blocks(BuildingParams source) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        Mason m = switch (p.get(Params.TYPE).group) {
            case DOCKS -> Docks.build(p);
            case SHIPS -> Ships.build(p);
            case DOCKYARDS -> Dockyards.build(p);
            default -> throw new IllegalArgumentException("Not of the harbour");
        };
        Loose.drop(m);
        Tide.settle(m);
        return m;
    }
}
