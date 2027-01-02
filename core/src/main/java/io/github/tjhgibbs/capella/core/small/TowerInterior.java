package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;

/** What the castle towers' plans share: floor levels drawn from the seed, as feet elevations from the ground to the fighting deck. */
public final class TowerInterior {
    private TowerInterior() {}

    public static List<Integer> floorLevels(BuildingParams source) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        int h = p.integer(Params.HEIGHT), spacing = p.integer(Params.FLOOR_HEIGHT);
        int count = Math.max(1, Math.min(h / 5, (int) Math.round(h / (double) spacing)));
        int[] gaps = new int[count];
        for (int i = 0; i < count; i++) gaps[i] = h / count + (i < h % count ? 1 : 0);
        if (p.bool(Params.VARY_FLOORS)) {
            for (int i = 0; i < count; i++) {
                int next = (i + 1) % count;
                int amount = 1 + (int) (Hash.hash(p.seed(), "floor-height", p.get(Params.TYPE).name(), i) * 2);
                if (gaps[i] - amount >= 5) { gaps[i] -= amount; gaps[next] += amount; }
            }
        }
        List<Integer> levels = new ArrayList<>();
        levels.add(0);
        int y = 0;
        for (int gap : gaps) { y += gap; levels.add(y); }
        return List.copyOf(levels);
    }

    /** {x, z} of a tower's ladder, and {dx, dz} to what holds it. */
    public static int[] ladder(BuildingParams p) {
        return CastleTower.ladder(p);
    }
}
