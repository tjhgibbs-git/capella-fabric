package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.PartRoof;
import io.github.tjhgibbs.capella.core.params.Params.PartWindows;
import io.github.tjhgibbs.capella.core.params.Params.Turrets;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.small.Grid;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The parts of great buildings: halls, fronts, keeps, spires and grids of crossings. */
class PartsTest {
    private static BuildingParams part(BuildingType t) {
        BuildingParams p = new BuildingParams().seed(3);
        Params.changeType(p, t);
        return p;
    }

    private static Walker.World world(BlockVolume v) {
        return (x, y, z) -> {
            int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
            return a < 0 || b < 0 || c < 0 || a >= v.width || b >= v.height || c >= v.length ? "" : v.get(a, b, c);
        };
    }

    /** Distinct heights with a proper floor's worth of cells walked on. */
    private static Set<Integer> floors(Set<Long> seen, int atLeast) {
        Map<Integer, Integer> n = new java.util.HashMap<>();
        for (long k : seen) n.merge((int) (k >> 20 & 0xFFFFF) - 512, 1, Integer::sum);
        Set<Integer> out = new TreeSet<>();
        n.forEach((y, c) -> {
            if (c >= atLeast) out.add(y);
        });
        return out;
    }

    @Test
    void everyFloorOfAHallOrKeepIsReachedFromTheWestDoor() {
        for (int[] size : new int[][]{{29, 21, 40}, {41, 41, 100}, {61, 33, 60}, {81, 41, 80}}) for (PartRoof roof : PartRoof.values()) for (int stages : new int[]{2, 4}) {
            for (BuildingType t : new BuildingType[]{BuildingType.GREAT_HALL, BuildingType.GABLED_KEEP}) {
                BuildingParams p = part(t).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]).set(Params.PART_ROOF, roof)
                        .set(Params.PART_STAGES, stages).set(Params.PART_TIERS, 1).set(Params.PART_FLOORS, true).set(Params.TURRETS, Turrets.FULL);
                String tag = t + " " + size[0] + "x" + size[1] + "x" + size[2] + " " + roof + " " + stages;
                Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 500_000);
                assertEquals(stages, floors(seen, size[0] * size[1] / 4).size(), tag + " floors reached");
            }
        }
    }

    @Test
    void aGatehouseIsAWayThrough() {
        for (int[] size : new int[][]{{13, 29, 24}, {19, 43, 42}, {31, 61, 80}, {41, 81, 90}}) {
            BuildingParams p = part(BuildingType.GATE_FRONT).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]);
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 1, 0, 0, 200_000);
            assertTrue(seen.contains(Walker.key(size[0] - 3, 0, 0)), size[1] + " wide: out the far side");
            assertTrue(seen.contains(Walker.key(size[0] / 2, 0, size[1] / 2 - 5)) && seen.contains(Walker.key(size[0] / 2, 0, 5 - size[1] / 2)), size[1] + " wide: into both towers");
        }
    }

    @Test
    void anyNumberOfNavesCrossAnyNumberOfTranseptsOnAnyLand() {
        for (Map.Entry<String, IntBinaryOperator> land : ComposerTest.LANDS.entrySet()) for (int[] n : new int[][]{{1, 1}, {4, 4}, {2, 3}, {3, 1}}) {
            int turns = (land.getKey().length() + n[0]) % 4;
            String tag = n[0] + "x" + n[1] + " on " + land.getKey() + " turned " + turns;
            BuildingParams q = part(BuildingType.CROSSING_GRID).set(Params.GRID_NAVES_ALONG, n[0]).set(Params.GRID_NAVES_ACROSS, n[1]).set(Params.GRID_TOWER, 0);
            Project p = new Project();
            Piece piece = Piece.of("", q);
            assertEquals(Piece.Fit.DRAPE, piece.fit);
            piece.turns = turns;
            p.add(piece);
            Composer.Result r = new Composer().compose(p, Ground.of(land.getValue()));
            int[] min = r.pieces().get(piece.id).min(), max = r.pieces().get(piece.id).max();
            Walker.World w = (x, y, z) -> {
                // Only through the building: the way round outside does not count.
                if (x < min[0] || z < min[2] || x > max[0] || z > max[2]) return "";
                int id = r.cells().get(x, y, z);
                return id != 0 ? StateIds.name(id) : y <= land.getValue().applyAsInt(x, z) ? "minecraft:stone" : "";
            };
            Grid grid = new Grid(q);
            int[] level = grid.levels(land.getValue(), turns, 0);
            Set<Long> seen = null;
            for (int j = 0; j < n[1]; j++) for (int i = 0; i < n[0]; i++) {
                int[] c = grid.centre(i, j, turns);
                int y = level[j * n[0] + i];
                if (seen == null) seen = Walker.walk(w, c[0], y, c[1], 2_000_000);
                assertTrue(seen.contains(Walker.key(c[0], y, c[1])), tag + ": crossing " + i + "," + j + " reached at " + y);
            }
            // Held up everywhere: no floor stands over a gap.
            for (int j = 0; j < n[1]; j++) for (int i = 0; i < n[0]; i++) {
                int[] c = grid.centre(i, j, turns);
                for (int y = level[j * n[0] + i] - 1; y > land.getValue().applyAsInt(c[0], c[1]); y--) {
                    assertFalse(w.at(c[0], y, c[1]).isEmpty() || w.at(c[0], y, c[1]).equals("minecraft:air"), tag + ": gap under crossing " + i + "," + j);
                }
            }
        }
    }

    @Test
    void everyLookBuildsTheSameTwice() {
        for (BuildingType t : BuildingType.values()) {
            if (t.group != Params.Group.PARTS) continue;
            for (PartWindows w : PartWindows.values()) for (Turrets turrets : Turrets.values()) {
                BuildingParams p = part(t).set(Params.PART_WINDOWS, w).set(Params.TURRETS, turrets);
                BlockVolume a = BuildingGenerator.generate(p).volume(), b = BuildingGenerator.generate(p).volume();
                assertArrayEquals(a.data(), b.data(), t + " " + w);
            }
        }
    }

    @Test
    void roofsTakeTheColourAskedForAndWallsKeepTheirs() {
        for (Presets.Preset preset : Presets.all()) {
            BuildingParams p = preset.params(1);
            if (!Params.applies(Params.ROOFING, p.get(Params.TYPE)) || preset.id().equals("colossal") || preset.id().equals("great")) continue;
            BlockVolume plain = BuildingGenerator.generate(p).volume(), red = BuildingGenerator.generate(p.copy().set(Params.ROOFING, Params.Roofing.RED)).volume();
            int changed = 0;
            for (int i = 0; i < plain.data().length; i++) {
                String a = plain.palette().get(plain.data()[i]), b = red.palette().get(red.data()[i]);
                if (a.equals(b)) continue;
                assertTrue(b.contains("nether_brick"), preset.id() + " " + a + " to " + b);
                changed++;
            }
            if (p.get(Params.TYPE).group == Params.Group.PARTS || p.get(Params.TYPE).group == Params.Group.CATHEDRALS) assertTrue(changed > 100, preset.id() + " " + changed);
        }
    }

    @Test
    void outsideLightsOnlyAddLamps() {
        for (String id : new String[]{"cathedral", "gabledkeep", "greathall", "spiretower", "tieredspire", "octagoncourt"}) for (Params.Floodlights kind : new Params.Floodlights[]{Params.Floodlights.LANTERNS, Params.Floodlights.HIDDEN, Params.Floodlights.ACCENTS}) {
            BuildingParams p = Presets.get(id).params(1);
            BlockVolume dark = BuildingGenerator.generate(p).volume(), lit = BuildingGenerator.generate(p.copy().set(Params.FLOODLIGHTS, kind)).volume();
            int lamps = 0;
            for (int i = 0; i < dark.data().length; i++) {
                String a = dark.palette().get(dark.data()[i]), b = lit.palette().get(lit.data()[i]);
                if (a.equals(b)) continue;
                assertTrue(b.startsWith(kind != Params.Floodlights.LANTERNS ? "minecraft:light[" : "minecraft:lantern["), id + " " + a + " to " + b);
                lamps++;
            }
            assertTrue(lamps >= 8, id + " " + kind + " " + lamps);
        }
    }

    @Test
    void aCathedralTakesFourTransepts() {
        BuildingParams p = Presets.get("minster").params(1).set(Params.LENGTH, 180);
        int before = 0;
        for (Params.Transepts t : Params.Transepts.values()) {
            BlockVolume v = BuildingGenerator.generate(p.copy().set(Params.TRANSEPTS, t)).volume();
            int blocks = 0;
            for (int id : v.data()) if (id != 0) blocks++;
            assertTrue(t == Params.Transepts.NONE || blocks > before, t + " adds to the last: " + before + " then " + blocks);
            before = blocks;
        }
    }

    /** The hall over the passage, and the storeys above the first set-back, are places to fight from and not only to look at. */
    @Test
    void upperRoomsAreReached() {
        for (String id : new String[]{"gatefront", "tieredspire", "gabledkeep"}) {
            BuildingParams p = Presets.get(id).params(1);
            BlockVolume v = BuildingGenerator.generate(p).volume();
            Set<Long> seen = Walker.walk(world(v), id.equals("gatefront") ? 1 : 0, 0, 0, 2_000_000);
            int top = 0;
            for (long k : seen) top = Math.max(top, (int) (k >> 20 & 0xfffff) - 512);
            assertTrue(top >= (id.equals("gatefront") ? 0.4 : 0.55) * p.integer(Params.HEIGHT), id + " climbed to " + top + " of " + p.integer(Params.HEIGHT));
            if (!id.equals("gatefront")) continue;
            boolean over = false;
            for (int y = 9; y < p.integer(Params.HEIGHT) && !over; y++) over = seen.contains(Walker.key(p.integer(Params.LENGTH) / 2 + 1, y, 1));
            assertTrue(over, "the room over the passage opens off the towers");
        }
    }
}
