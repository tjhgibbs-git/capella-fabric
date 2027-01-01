package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Great halls and palace ranges are climbed on foot from the west door, and their lamps hang from something. */
class HallTest {
    private static Walker.World world(BlockVolume v) {
        return (x, y, z) -> {
            int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? "" : v.get(a, b, c);
        };
    }

    private static long at(Set<Long> seen, int level) {
        return seen.stream().filter(k -> (int) (k >> 20 & 0xfffff) - 512 == level).count();
    }

    @Test
    void theGalleryAndTheWallHeadOfAGreatHallAreWalked() {
        for (int[] size : new int[][]{{49, 19, 18}, {49, 20, 18}, {49, 27, 18}, {61, 33, 24}, {121, 41, 60}}) {
            BuildingParams p = Presets.get("greathall").params(1).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]);
            String tag = size[0] + "x" + size[1] + "x" + size[2];
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 1_000_000);
            assertTrue(at(seen, 10) >= 20, tag + " gallery over the screens");
            int half = (size[1] - 1) / 2 - 3;
            for (int side = -1; side <= 1; side += 2) assertTrue(seen.contains(Walker.key(size[0] / 2, size[2], side * half)), tag + " walk at the wall head, side " + side);
        }
    }

    @Test
    void everyFloorOfAPalaceRangeIsReachedAtEveryWidth() {
        for (int wide : new int[]{11, 15, 17, 19, 21, 24, 30, 41}) for (long seed = 1; seed <= 2; seed++) {
            BuildingParams p = Presets.get("palacehall").params(seed).set(Params.WIDTH, wide);
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 1_000_000);
            for (int floor : new int[]{0, 11, 22}) assertTrue(at(seen, floor) >= 50, wide + " wide, floor at " + floor + ": " + at(seen, floor));
            if (wide >= 19) assertTrue(at(seen, 33) >= 100, wide + " wide, walk at the wall head");
        }
    }

    @Test
    void lampsHangFromSomething() {
        for (String id : new String[]{"greathall", "palacehall"}) for (int wide : new int[]{11, 19, 27, 41}) for (Params.PartRoof roof : Params.PartRoof.values()) {
            BlockVolume v = BuildingGenerator.generate(Presets.get(id).params(1).set(Params.WIDTH, wide).set(Params.PART_ROOF, roof)).volume();
            Walker.World w = world(v);
            v.forEachBlock((x, y, z, s) -> {
                if (!s.contains("lantern[") || !s.contains("hanging=true")) return;
                String over = w.at(x - v.originX, y + 1 - v.originY, z - v.originZ);
                int up = 1;
                while (over.contains("iron_chain")) over = w.at(x - v.originX, y + ++up - v.originY, z - v.originZ);
                assertTrue(!over.isEmpty() && !over.endsWith("air"), id + " " + wide + " " + roof + ": lamp at " + (x - v.originX) + "," + (y - v.originY) + "," + (z - v.originZ));
            });
        }
    }
}
