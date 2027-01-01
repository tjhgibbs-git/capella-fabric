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

/** The gabled keep from the great door to the rooms under the roof. */
class GabledKeepTest {
    static Walker.World world(BlockVolume v) {
        return (x, y, z) -> {
            int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? "" : v.get(a, b, c);
        };
    }

    /** How much of a level is walked on inside a rectangle. */
    static long at(Set<Long> seen, int y, int x0, int z0, int x1, int z1) {
        long n = 0;
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) if (seen.contains(Walker.key(x, y, z))) n++;
        return n;
    }

    private static BuildingParams keep(int length, int width, int height, int stages, int tiers) {
        return Presets.get("gabledkeep").params(1).set(Params.LENGTH, length).set(Params.WIDTH, width).set(Params.HEIGHT, height).set(Params.PART_STAGES, stages).set(Params.PART_TIERS, tiers);
    }

    /** Furniture and stairwells take their share, but the greater part of every storey is walked, and so is what stands on top. */
    @Test
    void everyStoreyIsReachedFromTheGreatDoor() {
        int[][] sizes = {{21, 21, 30, 2, 2}, {29, 21, 40, 2, 1}, {29, 29, 60, 3, 2}, {41, 41, 100, 4, 2}, {41, 41, 100, 4, 1}, {35, 61, 90, 4, 3}, {61, 33, 60, 4, 1}, {81, 81, 160, 5, 2}};
        for (int[] q : sizes) for (Params.PartRoof roof : Params.PartRoof.values()) {
            BuildingParams p = keep(q[0], q[1], q[2], q[3], q[4]).set(Params.PART_ROOF, roof);
            String tag = q[0] + "x" + q[1] + "x" + q[2] + " " + roof + " tiers " + q[4];
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 3_000_000);
            int top = q[4] == 1 ? q[2] : Math.round(q[2] * 0.7f), stages = Math.min(q[4] == 1 ? q[3] : Math.max(2, q[3] - 1), top / 6), half = q[1] / 2;
            long area = (long) (q[0] - 6) * (q[1] - 6);
            for (int i = 0; i < stages; i++) {
                int y = (int) Math.round(i * top / (double) stages);
                long got = at(seen, y, 3, 3 - half, q[0] - 4, half - 3);
                assertTrue(got * 3 >= area, tag + ": storey at " + y + ", " + got + " of " + area);
            }
            int inset = Math.max(4, Math.min(q[0], q[1]) / 5);
            if (q[4] > 1) assertTrue(at(seen, top, inset + 3, inset + 3 - half, q[0] - 4 - inset, half - 3 - inset) > 12, tag + ": the lord's first room at " + top);
        }
    }
}
