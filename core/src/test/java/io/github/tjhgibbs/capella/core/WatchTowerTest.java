package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.Fortification;
import io.github.tjhgibbs.capella.core.small.TowerInterior;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The round watchtower and the Gothic turret, walked from the door without a jump. */
class WatchTowerTest {
    private static final List<String> TYPES = List.of("roundwatchtower", "gothicturret");

    private static Walker.World world(Volume v) {
        // Ground to the edge of the building's own plot, and nothing beyond to wander off over.
        return (x, y, z) -> v.contains(x, y, z) && !v.isAirAt(x, y, z) ? v.keyAt(x, y, z) : y < 0 && v.contains(x, 0, z) ? "minecraft:stone" : "minecraft:air";
    }

    private static boolean within(String id, int w, int x, int z) {
        double dx = Math.abs(x - (w - 1) / 2.0), dz = Math.abs(z - (-w / 2 + (w - 1) / 2.0)), in = w / 2.0 - 3;
        return id.equals("roundwatchtower") ? Math.hypot(dx, dz) <= in : dx < in && dz < in;
    }

    @Test
    void everyStoreyAndTheDeckIsReachedOnFootAndNoCornerIsShutOff() {
        for (String id : TYPES) for (int w : new int[]{13, 14, 17, 19, 26, 35}) for (int h : new int[]{12, 38, 96}) for (int spacing : new int[]{5, 8, 12}) for (long seed : new long[]{1, 7}) {
            BuildingParams p = Presets.get(id).params(seed).set(Params.WIDTH, w).set(Params.HEIGHT, h).set(Params.FLOOR_HEIGHT, spacing);
            String what = id + " " + w + "x" + h + " spacing " + spacing + " seed " + seed;
            Volume v = Fortification.build(p, 0);
            Walker.World at = world(v);
            Set<Long> seen = Walker.walk(at, 1, 0, 0, 200000);
            for (int feet : TowerInterior.floorLevels(p)) {
                int all = 0, got = 0;
                for (int x = 0; x < w; x++) for (int z = -w / 2; z < w - w / 2; z++) {
                    if (!within(id, w, x, z) || Double.isNaN(Walker.stand(at, x, feet, z)) || Walker.stand(at, x, feet, z) != feet) continue;
                    all++;
                    if (seen.contains(Walker.key(x, feet, z))) got++;
                }
                assertTrue(all >= w / 2, what + ": floor " + feet + " has " + all + " cells to stand on");
                assertTrue(got >= all * 0.95, what + ": floor " + feet + " reached " + got + " of " + all);
            }
        }
    }

    @Test
    void noAccessMeansNoStairNoLadderAndNoHoleInTheFloors() {
        for (String id : TYPES) for (int w : new int[]{13, 19, 26}) {
            BuildingParams p = Presets.get(id).params(3).set(Params.WIDTH, w).set(Params.ACCESS, Params.Access.NONE);
            Volume v = Fortification.build(p, 0);
            int feet = TowerInterior.floorLevels(p).get(1);
            Set<Long> seen = Walker.walk(world(v), 1, 0, 0, 200000);
            for (int x = 0; x < w; x++) for (int z = -w / 2; z < w - w / 2; z++) assertFalse(within(id, w, x, z) && seen.contains(Walker.key(x, feet, z)), id + " climbed without a stair");
            for (int i = 0; i < v.paletteSize(); i++) assertFalse(v.keyOfId(i).contains("ladder"), id);
        }
    }

    /** No storey is fitted out like the one below it. */
    @Test
    void storeysDiffer() {
        for (String id : TYPES) for (long seed = 1; seed <= 4; seed++) {
            BuildingParams p = Presets.get(id).params(seed).set(Params.HEIGHT, 60);
            Volume v = Fortification.build(p, 0);
            List<Integer> floors = TowerInterior.floorLevels(p);
            int w = p.integer(Params.WIDTH);
            String below = "";
            for (int feet : floors.subList(0, floors.size() - 1)) {
                StringBuilder s = new StringBuilder();
                for (int x = 0; x < w; x++) for (int z = -w / 2; z < w - w / 2; z++) if (within(id, w, x, z)) s.append(v.isAirAt(x, feet, z) ? "-" : v.keyAt(x, feet, z)).append(' ');
                assertNotEquals(below, s.toString(), id + " seed " + seed + " floor " + feet);
                below = s.toString();
            }
        }
    }
}
