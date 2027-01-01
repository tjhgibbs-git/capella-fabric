package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** Where ships are built and laid up, and their cargoes stored. See {@link Harbour} for the datum. */
final class Dockyards {
    private Dockyards() {
    }

    static Mason build(BuildingParams p) {
        if (p.get(Params.TYPE) == Params.BuildingType.BOATHOUSE) return Boathouse.build(p);
        Yard yard = switch (p.get(Params.TYPE)) {
            case SLIPWAY -> new Slipway(p);
            case BOATHALL -> new BoatHall(p);
            default -> new Warehouse(p);
        };
        yard.build();
        yard.headroom();
        return yard.m;
    }
}
