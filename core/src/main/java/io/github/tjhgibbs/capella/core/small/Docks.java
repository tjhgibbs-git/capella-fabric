package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** Jetties of timber and quays of stone: see {@link Harbour} for where the water is. */
final class Docks {
    private Docks() {
    }

    static Mason build(BuildingParams p) {
        return p.get(Params.TYPE) == Params.BuildingType.JETTY ? new Jetty(p).build() : new Quay(p).build();
    }
}
