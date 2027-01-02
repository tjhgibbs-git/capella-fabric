package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;
import io.github.tjhgibbs.capella.core.small.GreatTower;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

class GreatTowerTest {
    /** Every storey is walked to by stairs alone, its floor is open but for a corner behind the goods, and so is the walk round the top. */
    @Test
    void walkedFromDoorToCrownThroughEveryRoom() {
        List<String> wrong = new ArrayList<>();
        for (int width : new int[]{13, 15, 17, 19, 21, 23, 25, 31}) for (int height : new int[]{40, 64, 84, 118, 160}) for (long seed : new long[]{1, 2, 3})
            for (TowerCap cap : List.of(TowerCap.FLAT, TowerCap.SPIRE, TowerCap.SADDLEBACK)) {
                String what = width + "x" + height + " " + cap + " " + seed;
                Volume v = GreatTower.build(new GreatTower.Spec(width, height, cap, Params.Stone.LIMESTONE, seed), 0);
                Walker.World w = (x, y, z) -> !v.contains(x, y, z) || v.isAirAt(x, y, z) ? "" : v.keyAt(x, y, z);
                int t = width >= 19 ? 3 : 2, h = width / 2, a = h - t;
                Set<Long> seen = Walker.walk(w, t, 0, 0, 400000);
                int floors = 0;
                for (int y = 0; y < height; y++) {
                    int floor = 0, got = 0;
                    for (int x = h - a; x <= h + a; x++) for (int z = -a; z <= a; z++) {
                        String under = w.at(x, y - 1, z);
                        if (Double.isNaN(Walker.stand(w, x, y, z)) || under.contains("stairs") || under.contains("log") || under.contains("barrel")) continue;
                        floor++;
                        if (seen.contains(Walker.key(x, y, z))) got++;
                    }
                    // Less is the top of a frame or of furniture.
                    if (floor < (2 * a + 1) * (2 * a + 1) * 0.3) continue;
                    floors++;
                    if (got < floor * 0.85) wrong.add(what + ": floor " + y + " walked " + got + " of " + floor);
                }
                assertTrue(floors >= 4, what + ": only " + floors + " storeys");
                // The walk, a block in from the battlements.
                for (int b = -a; b <= a; b++) for (int s : new int[]{-1, 1})
                    if (!seen.contains(Walker.key(h + b, height, s * h))) wrong.add(what + ": walk at " + b + "," + s);
            }
        assertTrue(wrong.isEmpty(), wrong.size() + ": " + wrong.subList(0, Math.min(20, wrong.size())));
    }
}
