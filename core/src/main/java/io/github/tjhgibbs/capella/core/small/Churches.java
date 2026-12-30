package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.raster.Volume;

/** The way in to the churches {@link ChurchKit} draws: town, round and stave. */
public final class Churches {
    private Churches() {
    }

    /** Built and turned, its (0, 0, 0) the west door's threshold; not yet finished or normalised. */
    public static Volume build(BuildingParams p, int turns) {
        return ChurchKit.build(p, turns);
    }
}
