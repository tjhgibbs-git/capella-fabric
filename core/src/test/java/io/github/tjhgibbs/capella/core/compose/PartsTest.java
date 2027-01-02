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
    void everyFloorOfAHallIsReachedFromTheWestDoor() {
        for (int[] size : new int[][]{{29, 21, 40}, {41, 41, 100}, {61, 33, 60}, {81, 41, 80}}) for (PartRoof roof : PartRoof.values()) for (int stages : new int[]{2, 4}) {
            for (BuildingType t : new BuildingType[]{BuildingType.GREAT_HALL}) {
                BuildingParams p = part(t).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]).set(Params.PART_ROOF, roof)
                        .set(Params.PART_STAGES, stages).set(Params.PART_TIERS, 1).set(Params.PART_FLOORS, true).set(Params.TURRETS, Turrets.FULL);
                String tag = t + " " + size[0] + "x" + size[1] + "x" + size[2] + " " + roof + " " + stages;
                Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 500_000);
                Set<Integer> reached = floors(seen, size[0] * size[1] / 4);
                // A hall's stairs go on to the wall head, or out on to a flat roof. Level 1 is its dais and the tops of its tables.
                if (t == BuildingType.GREAT_HALL) reached.removeIf(y -> y == 1 || y >= Math.min(size[2], 80));
                assertEquals(stages, reached.size(), tag + " floors reached: " + reached);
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
            // Buttresses have only the caps of their piers to colour.
            if (p.get(Params.TYPE) == BuildingType.BUTTRESS_ROW) assertTrue(changed > 0, preset.id());
            else if (p.get(Params.TYPE).group == Params.Group.PARTS || p.get(Params.TYPE).group == Params.Group.CATHEDRALS) assertTrue(changed > 100, preset.id() + " " + changed);
        }
    }

    @Test
    void outsideLightsOnlyAddLamps() {
        for (String id : new String[]{"cathedral", "gabledkeep", "greathall", "spiretower", "tieredspire", "statelytower", "octagoncourt"}) for (Params.Floodlights kind : new Params.Floodlights[]{Params.Floodlights.LANTERNS, Params.Floodlights.HIDDEN, Params.Floodlights.ACCENTS}) {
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

    /** Lanterns outside never stand in a doorway, on a stair or across a passage: every place reached without them is reached with them. */
    @Test
    void outsideLanternsLeaveEveryWayOpen() {
        for (String id : new String[]{"squarekeep", "roundwatchtower", "gothicturret", "gabledkeep", "greathall", "gatefront", "tieredspire", "statelytower"}) for (int seed = 1; seed <= 2; seed++) {
            BuildingParams p = Presets.get(id).params(seed);
            BlockVolume dark = BuildingGenerator.generate(p).volume(), lit = BuildingGenerator.generate(p.copy().set(Params.FLOODLIGHTS, Params.Floodlights.LANTERNS)).volume();
            Set<Long> before = onFoot(dark), after = onFoot(lit);
            assertTrue(before.size() > 200, id + " " + before.size());
            int lamps = 0;
            for (int i = 0; i < dark.data().length; i++) if (!dark.palette().get(dark.data()[i]).equals(lit.palette().get(lit.data()[i]))) lamps++;
            before.removeAll(after);
            // The lamp's own place is gone, and now and then a corner behind it.
            assertTrue(before.size() <= 2 * lamps, id + " " + seed + ": " + lamps + " lamps cut off " + before.size() + " places");
        }
    }

    private static Set<Long> onFoot(BlockVolume v) {
        return Walker.walk((x, y, z) -> {
            int vx = x + v.originX, vy = y + v.originY, vz = z + v.originZ;
            if (vx < -3 || vz < -3 || vx > v.width + 2 || vz > v.length + 2) return "minecraft:stone";
            String s = vx < 0 || vy < 0 || vz < 0 || vx >= v.width || vy >= v.height || vz >= v.length ? "minecraft:air" : v.palette().get(v.idAt(vx, vy, vz));
            return y < 0 && s.endsWith("air") ? "minecraft:stone" : s;
        }, -v.originX - 2, 0, 0, 400000);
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

    /** At every size: in at the door, up to the lit room, and out on to the gallery on all four sides. */
    @Test
    void aStatelyTowerIsClimbedAndItsGalleryWalked() {
        for (int[] size : new int[][]{{15, 40, 4}, {17, 60, 5}, {21, 80, 6}, {27, 110, 6}, {35, 160, 6}}) for (Turrets turrets : Turrets.values()) {
            BuildingParams p = part(BuildingType.STATELY_TOWER).set(Params.WIDTH, size[0]).set(Params.HEIGHT, size[1]).set(Params.PART_STAGES, size[2]).set(Params.TURRETS, turrets);
            String tag = size[0] + "x" + size[1] + " " + turrets;
            Set<Long> seen = Walker.walk(world(BuildingGenerator.generate(p).volume()), 0, 0, 0, 1_000_000);
            int half = size[0] / 2, mid = size[0] / 2, stages = Math.max(4, size[2]);
            int ledge = (int) Math.round(Math.max(2, stages / 2) * size[1] / (double) stages), crown = (int) Math.round((stages - 1) * size[1] / (double) stages);
            for (int[] at : new int[][]{{0, 0}, {size[0] - 1, 0}, {mid, -half}, {mid, half}}) assertTrue(seen.contains(Walker.key(at[0], ledge, at[1])), tag + " gallery at " + at[0] + "," + at[1]);
            assertTrue(seen.stream().filter(k -> (int) (k >> 20 & 0xfffff) - 512 == crown).count() > 8, tag + " room at the top");
        }
    }

    /** Flyers stand on the ground, reach the wall, and leave the doors and floors as they were. */
    @Test
    void flyingButtressesReachFromGroundToWall() {
        for (Params.Buttresses kind : new Params.Buttresses[]{Params.Buttresses.FLANKS, Params.Buttresses.ALL}) for (String id : new String[]{"greathall", "gabledkeep"}) {
            BuildingParams bare = Presets.get(id).params(1), p = bare.copy().set(Params.BUTTRESSES, kind);
            Walker.World a = world(BuildingGenerator.generate(bare).volume()), b = world(BuildingGenerator.generate(p).volume());
            Set<Long> before = Walker.walk(a, 0, 0, 0, 2_000_000), after = Walker.walk(b, 0, 0, 0, 2_000_000);
            int inside = 0, kept = 0, l = p.integer(Params.LENGTH), half = p.integer(Params.WIDTH) / 2;
            for (int x = 4; x < l - 4; x++) for (int z = 4 - half; z <= half - 4; z++) for (int y = 0; y < p.integer(Params.HEIGHT); y++) {
                if (!before.contains(Walker.key(x, y, z))) continue;
                inside++;
                if (after.contains(Walker.key(x, y, z))) kept++;
            }
            assertTrue(inside > 100, id);
            assertEquals(inside, kept, id + " " + kind + " rooms still reached");
        }
        for (int[] size : new int[][]{{8, 3, 12}, {25, 25, 12}, {25, 25, 20}, {25, 25, 27}, {8, 81, 90}, {12, 25, 32}, {25, 81, 90}}) {
            BuildingParams p = part(BuildingType.BUTTRESS_ROW).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]);
            BlockVolume v = BuildingGenerator.generate(p).volume();
            boolean ground = false, wall = false;
            for (int z = 0; z < v.length; z++) {
                for (int x = 0; x < v.width; x++) ground |= !StateIds.isAir(v.get(x, v.originY - 1, z));
                for (int y = v.originY + 1; y < v.height; y++) wall |= !StateIds.isAir(v.get(v.originX + size[0] - 1, y, z));
            }
            assertTrue(ground && wall, size[0] + "x" + size[1] + "x" + size[2] + " stands " + ground + ", reaches the wall " + wall);
        }
    }
}
