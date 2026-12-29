package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** Sailing ships of the later middle ages, from a fishing boat to a royal carrack. See {@link Harbour} for the frame. */
final class Ships {
    private Ships() {
    }

    static Mason build(BuildingParams p) {
        if (p.get(Params.TYPE) == Params.BuildingType.SAILBOAT) return Boat.build(p);
        return raise(p).m;
    }

    /** A decked ship with everything in her. */
    static Ship raise(BuildingParams p) {
        Ship s = new Ship(p);
        new ShipHull(s).build();
        ShipCastles castles = new ShipCastles(s);
        castles.build();
        new ShipRig(s).build();
        new ShipWays(s).build();
        new ShipRooms(s, castles).build();
        return s;
    }
}
