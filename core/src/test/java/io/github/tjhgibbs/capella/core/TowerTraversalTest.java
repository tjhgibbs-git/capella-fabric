package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.*;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Floor levels of the castle towers, which WatchTowerTest walks, and the climb of the great towers. */
class TowerTraversalTest {
    private static final List<String> TYPES = List.of("roundwatchtower", "gothicturret");

    /** From inside the door of a great tower, on foot, to the bells and to a flat roof. */
    @Test
    void greatTowersClimbToTheBellsOnFoot() {
        for (int width : new int[]{13, 17, 19, 25, 31}) for (int height : new int[]{40, 75, 118, 160})
            for (var cap : new io.github.tjhgibbs.capella.core.kit.TowerCap[]{io.github.tjhgibbs.capella.core.kit.TowerCap.FLAT, io.github.tjhgibbs.capella.core.kit.TowerCap.SPIRE}) {
                boolean flat = cap == io.github.tjhgibbs.capella.core.kit.TowerCap.FLAT;
                Volume v = GreatTower.build(new GreatTower.Spec(width, height, cap, Params.Stone.LIMESTONE, 5), 0);
                int x = width >= 19 ? 3 : 2;
                Set<List<Integer>> seen = new HashSet<>();
                Deque<List<Integer>> todo = new ArrayDeque<>(List.of(List.of(x, 0, 0)));
                int top = 0;
                while (!todo.isEmpty()) {
                    var at = todo.removeFirst();
                    if (!seen.add(at)) continue;
                    top = Math.max(top, at.get(1));
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = -1; dy <= 1; dy++) {
                        int nx = at.get(0) + d[0], ny = at.get(1) + dy, nz = at.get(2) + d[1];
                        if (nx < 0 || nx >= width || Math.abs(nz) > width / 2 || !v.contains(nx, ny + 1, nz) || ny < 0) continue;
                        // A wall is a block and a half: not a step.
                        if (v.isAirAt(nx, ny, nz) && v.isAirAt(nx, ny + 1, nz) && !v.isAirAt(nx, ny - 1, nz)
                                && !v.keyAt(nx, ny - 1, nz).contains("_wall")) todo.addLast(List.of(nx, ny, nz));
                    }
                }
                int belfry = height - Math.max(12, Math.min(34, (int) Math.round(height * 0.24))) + 1;
                assertTrue(top >= (flat ? height : belfry), width + "x" + height + " " + cap + ": climbed to " + top);
            }
    }

    @Test
    void floorHeightsAreEditableSeededAndDifferAcrossTowerTypes() {
        Set<List<Integer>> layouts = new HashSet<>();
        for (String type : TYPES) for (long seed : new long[]{1, 7, 19}) {
            var p = Presets.get(type).params(seed).set(Params.HEIGHT, 48);
            List<Integer> floors = TowerInterior.floorLevels(p);
            assertEquals(0, floors.getFirst()); assertEquals(48, floors.getLast());
            for (int i = 1; i < floors.size(); i++) assertTrue(floors.get(i) - floors.get(i - 1) >= 5);
            layouts.add(floors);
            assertEquals(floors, TowerInterior.floorLevels(BuildingParams.decode(p.encode())));
        }
        assertTrue(layouts.size() >= 4, layouts.toString());
        var p = Presets.get("roundwatchtower").params(7).set(Params.HEIGHT, 48).set(Params.FLOOR_HEIGHT, 6).set(Params.VARY_FLOORS, false);
        assertEquals(List.of(0, 6, 12, 18, 24, 30, 36, 42, 48), TowerInterior.floorLevels(p));
        p.set(Params.FLOOR_HEIGHT, 12);
        assertEquals(List.of(0, 12, 24, 36, 48), TowerInterior.floorLevels(p));
    }
}
