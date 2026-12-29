package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** Placeholder: see {@link Harbour}. */
final class Dockyards {
    private Dockyards() {
    }

    static Mason build(BuildingParams p) {
        Mason m = new Mason(p.seed());
        int l = p.integer(Params.LENGTH), w = p.integer(Params.WIDTH), z0 = -w / 2;
        for (int x = 0; x < l; x++) for (int z = z0; z < z0 + w; z++) for (int y = -3; y < p.integer(Params.QUAY_HEIGHT); y++) m.set(x, y, z, "minecraft:oak_planks");
        return m;
    }
}
