package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CourtyardTest {
    private static BuildingParams court(Params.CourtShape shape, int l, int w, int h, int floors, Params.CourtTop top) {
        BuildingParams p = new BuildingParams().seed(5);
        Params.changeType(p, Params.BuildingType.COURTYARD);
        return p.set(Params.COURT_SHAPE, shape).set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.HEIGHT, h)
                .set(Params.COURT_FLOORS, floors).set(Params.COURT_TOP, top);
    }

    private static Walker.World world(BlockVolume v) {
        return (x, y, z) -> {
            int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? "" : v.get(a, b, c);
        };
    }

    @Test
    void everyFloorOfEveryShapeIsReachedFromTheWestDoor() {
        for (Params.CourtShape shape : Params.CourtShape.values()) for (int[] size : new int[][]{{17, 17, 5}, {24, 30, 6}, {33, 33, 6}, {45, 41, 7}, {61, 37, 12}, {37, 61, 8}, {81, 81, 9}})
            for (int floors : new int[]{1, 2, 4}) for (Params.CourtTop top : Params.CourtTop.values()) {
                String tag = shape + " " + size[0] + "x" + size[1] + "x" + size[2] + " floors " + floors + " " + top;
                BlockVolume v = BuildingGenerator.generate(court(shape, size[0], size[1], size[2], floors, top)).volume();
                Walker.World w = world(v);
                Set<Long> seen = Walker.walk(w, 0, 0, 0, 1_000_000);
                assertTrue(seen.size() > 40, tag + " way in, " + seen.size());
                // The east side has a stair; only the tightest walks make do with a ladder there too.
                boolean stair = false;
                for (int x = v.width / 2; x < v.width; x++) for (int z = -v.originZ; z < v.length - v.originZ; z++) stair |= w.at(x, 1, z).contains("half=bottom") && w.at(x, 1, z).contains("facing=south") && w.at(x, 2, z + 1).contains("facing=south");
                if (!stair) {
                    assertTrue(Math.min(size[0], size[1]) < 29, tag + " has room for a stair");
                    continue;
                }
                // The topmost is the terrace, or the loft under the roof.
                int levels = floors + 1;
                for (int f = 0; f < levels; f++) {
                    int y = f * size[2], stand = 0, got = 0;
                    StringBuilder missed = new StringBuilder();
                    for (int x = 1; x < v.width; x++) for (int z = -v.originZ; z < v.length - v.originZ; z++) {
                        if (Double.isNaN(Walker.stand(w, x, y, z)) || w.at(x, y, z).contains("ladder") || w.at(x, y, z).contains("slab")) continue;
                        String below = w.at(x, y - 1, z);
                        // Standing on a hedge or a stair tread is not standing on the floor.
                        if (below.contains("leaves") || below.contains("stairs") || below.contains("grass")) continue;
                        stand++;
                        if (seen.contains(Walker.key(x, y, z))) got++;
                        else missed.append(' ').append(x).append(',').append(z);
                    }
                    assertTrue(stand > 30, tag + " level " + f + " has a floor: " + stand);
                    assertTrue(got >= stand * 0.95, tag + " level " + f + " reached " + got + "/" + stand + " missed" + missed);
                }
            }
    }

    @Test
    void theCourtIsOpenToTheSkyAndTheWalksAreNot() {
        BlockVolume v = BuildingGenerator.generate(court(Params.CourtShape.OCTAGON, 41, 41, 7, 2, Params.CourtTop.ROOF)).volume();
        Walker.World w = world(v);
        for (int y = 6; y < 30; y++) assertTrue(Walker.clear(w.at(20, y, 0)), "open at " + y);
        for (int x = 1; x <= 5; x++) {
            boolean covered = false;
            for (int y = 2; y < 30; y++) covered |= !Walker.clear(w.at(x, y, 0));
            assertTrue(covered, "covered at " + x);
        }
    }

    /** The slanted roofs of the eight- and six-sided courts once had gaps between their tiles, and the loft none in some walls. */
    @Test
    void theLoftIsShutAgainstTheWeather() {
        for (Params.CourtShape shape : Params.CourtShape.values()) for (int[] size : new int[][]{{17, 17, 5}, {33, 33, 6}, {41, 41, 7}, {61, 45, 8}}) {
            BlockVolume v = BuildingGenerator.generate(court(shape, size[0], size[1], size[2], 2, Params.CourtTop.ROOF)).volume();
            Walker.World w = world(v);
            int y = 2 * size[2], cells = 0;
            for (int x = 1; x < v.width; x++) for (int z = -v.originZ; z < v.length - v.originZ; z++) {
                if (Double.isNaN(Walker.stand(w, x, y, z)) || !covered(w, v, x, y, z)) continue;
                cells++;
                for (int up = 0; up <= 1; up++) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    for (int a = x, b = z; w.at(a, y + up, b).isEmpty() || w.at(a, y + up, b).endsWith(":air"); a += d[0], b += d[1])
                        assertTrue(covered(w, v, a, y + up, b), shape + " " + size[0] + "x" + size[1] + " open at " + a + "," + (y + up) + "," + b);
                }
            }
            assertTrue(cells > 20, shape + " loft " + cells);
        }
    }

    private static boolean covered(Walker.World w, BlockVolume v, int x, int y, int z) {
        for (int up = y + 1; up < v.height; up++) if (!w.at(x, up, z).isEmpty() && !w.at(x, up, z).endsWith(":air")) return true;
        return false;
    }

    /** Something to find on every floor, and not the same thing on each. */
    @Test
    void everyStoreyIsFurnishedForItsOwnUse() {
        for (Params.CourtShape shape : Params.CourtShape.values()) {
            BlockVolume v = BuildingGenerator.generate(court(shape, 41, 41, 7, 3, Params.CourtTop.ROOF).set(Params.FUNCTIONAL_BLOCKS, true)).volume();
            Set<Set<String>> kinds = new java.util.HashSet<>();
            for (int f = 0; f <= 3; f++) {
                int y = f * 7 + v.originY;
                Set<String> found = new java.util.TreeSet<>();
                for (int x = 0; x < v.width; x++) for (int z = 0; z < v.length; z++) {
                    String n = v.get(x, y, z).replaceFirst("\\[.*", "").replace("minecraft:", "");
                    if (n.matches("chest|barrel|lectern|bookshelf|.*_bed|loom|crafting_table|stonecutter|smithing_table|water_cauldron")) found.add(n);
                }
                assertTrue(found.size() >= 2, shape + " floor " + f + " " + found);
                kinds.add(found);
            }
            assertEquals(4, kinds.size(), shape + " " + kinds);
        }
    }

    @Test
    void sameSettingsSameBlocks() {
        BuildingParams p = court(Params.CourtShape.ROUND, 45, 45, 7, 3, Params.CourtTop.TERRACE);
        assertEquals(p, BuildingParams.decode(p.encode()));
        assertArrayEquals(BuildingGenerator.generate(p).volume().data(), BuildingGenerator.generate(p).volume().data());
    }
}
