package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

/** Compact defensive and domestic castle buildings. West threshold is always (0,0,0). */
final class Garrison {
    private Garrison() {
    }

    static Volume build(BuildingParams source, int turns) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        return switch (p.get(Params.TYPE)) {
            case STABLES -> new Stables(p).volume(turns);
            case SENTRY_TOWER -> new SentryTower(p).volume(turns);
            case TIMBER_WATCHTOWER -> new TimberTower(p).volume(turns);
            default -> new Barracks(p).volume(turns);
        };
    }
}
