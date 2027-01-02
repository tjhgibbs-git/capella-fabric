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

/** The rose front and the rose gatehouse are climbed on foot to the top, have a rose at every size, and hang their lamps from something. */
class FrontsTest {
    private static final int[][] FRONTS = {{17, 16}, {17, 80}, {20, 21}, {24, 30}, {29, 34}, {37, 41}, {45, 52}, {61, 80}};
    private static final int[][] GATES = {{13, 29, 24, 3}, {13, 81, 24, 3}, {15, 35, 50, 4}, {19, 43, 42, 4}, {20, 44, 42, 2}, {31, 61, 80, 6}, {41, 81, 90, 5}};

    private static Walker.World world(BlockVolume v) {
        return (x, y, z) -> {
            int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? "" : v.get(a, b, c);
        };
    }

    private static BuildingParams front(int[] size) {
        return Presets.get("rosefront").params(1).set(Params.WIDTH, size[0]).set(Params.HEIGHT, size[1]);
    }

    private static BuildingParams gate(int[] size) {
        return Presets.get("gatefront").params(1).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]).set(Params.PART_STAGES, size[3]);
    }

    @Test
    void theRoseFrontIsClimbedToItsLoftAndToBothLookOuts() {
        for (int[] size : FRONTS) {
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(front(size)).volume()), 0, 0, 0, 1_000_000);
            int half = (size[0] - 1) / 2, loft = size[1] / 4 * 4;
            String tag = size[0] + "x" + size[1];
            assertTrue(seen.contains(Walker.key(3, loft, 0)), tag + ": loft under the gable");
            for (int side = -1; side <= 1; side += 2) assertTrue(seen.contains(Walker.key(3, loft + 8, side * (half - 1))), tag + ": look-out " + side);
            assertTrue(seen.contains(Walker.key(7, 0, 0)), tag + ": out at the back");
        }
    }

    @Test
    void bothTowersOfTheRoseGatehouseJoinOverTheRoad() {
        for (int[] size : GATES) {
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(gate(size)).volume()), 1, 0, 0, 2_000_000);
            String tag = size[0] + "x" + size[1] + "x" + size[2];
            int top = Math.round(size[2] * (Math.max(3, size[3]) - 1f) / Math.max(3, size[3]));
            for (int level : new int[]{top, size[2]}) for (int side = -1; side <= 1; side += 2) {
                int s = side, at = level;
                assertTrue(seen.stream().anyMatch(k -> Math.abs((int) (k >> 20 & 0xfffff) - 512 - at) <= 1 && Integer.signum((int) (k & 0xfffff) - (int) (Walker.key(0, 0, 0) & 0xfffff)) == s
                        && Math.abs((int) (k & 0xfffff) - (int) (Walker.key(0, 0, 0) & 0xfffff)) > size[1] / 4), tag + ": tower " + side + " at " + level);
            }
            assertTrue(seen.contains(Walker.key(size[0] / 2, top, 0)), tag + ": loft over the road");
        }
    }

    @Test
    void thereIsARoseAtEverySize() {
        for (int i = 0; i < FRONTS.length + GATES.length; i++) {
            BuildingParams p = i < FRONTS.length ? front(FRONTS[i]) : gate(GATES[i - FRONTS.length]);
            int[] glass = {0};
            BuildingGenerator.generate(p).volume().forEachBlock((x, y, z, s) -> {
                if (s.contains("stained_glass_pane") && !s.contains("yellow")) glass[0]++;
            });
            assertTrue(glass[0] >= 20, p.encode() + ": " + glass[0]);
        }
    }

    @Test
    void lampsHangFromSomething() {
        for (int i = 0; i < FRONTS.length + GATES.length; i++) {
            BuildingParams p = i < FRONTS.length ? front(FRONTS[i]) : gate(GATES[i - FRONTS.length]);
            BlockVolume v = BuildingGenerator.generate(p).volume();
            v.forEachBlock((x, y, z, s) -> {
                if (!s.contains("lantern[") || !s.contains("hanging=true")) return;
                int up = y + 1;
                while (up < v.height && v.get(x, up, z).contains("iron_chain")) up++;
                String over = up < v.height ? v.get(x, up, z) : "";
                assertTrue(!over.isEmpty() && !over.endsWith("air"), p.encode() + ": lamp at " + (x - v.originX) + "," + (y - v.originY) + "," + (z - v.originZ));
            });
        }
    }
}
