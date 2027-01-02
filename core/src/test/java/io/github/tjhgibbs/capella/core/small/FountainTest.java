package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Fountain;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Fountains hold their water: once placed, nothing in them or round them gets wetter or drier when the game lets it run. */
class FountainTest {
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static BuildingParams of(Fountain kind, int width, int height) {
        BuildingParams p = new BuildingParams().seed(5);
        Params.changeType(p, BuildingType.FOUNTAIN);
        return p.set(Params.FOUNTAIN, kind).set(Params.WIDTH, width).set(Params.LENGTH, width).set(Params.HEIGHT, height);
    }

    /** Every preset of the group. */
    private static List<String> ids() {
        return Presets.all().stream().filter(p -> p.params(1).get(Params.TYPE) == BuildingType.FOUNTAIN).map(Presets.Preset::id).toList();
    }

    private static List<BuildingParams> sizes() {
        List<BuildingParams> out = new ArrayList<>();
        for (Fountain kind : Fountain.values()) {
            BuildingParams any = of(kind, 9, 9);
            int[] w = Params.range(Params.WIDTH, any), h = Params.range(Params.HEIGHT, any);
            for (int width = w[0]; width <= w[1]; width++) for (int height = h[0]; height <= h[1]; height += 2) out.add(of(kind, width, height));
        }
        return out;
    }

    private static BlockVolume build(BuildingParams p, int turns) {
        return BuildingGenerator.generate(p, turns).volume();
    }

    /** A volume in the world: open air about it, and ground all round below the threshold. */
    private record World(BlockVolume v) {
        String at(int x, int y, int z) {
            String s = x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length ? BlockVolume.AIR : v.get(x, y, z);
            return s.equals(BlockVolume.AIR) ? y < v.originY ? "minecraft:dirt" : "" : s;
        }

        /** 8 for a spring or a fall, down to 1 for the thinnest; 0 where there is no water. */
        int amount(int x, int y, int z) {
            String s = at(x, y, z);
            if (!s.startsWith("minecraft:water[")) return s.contains("waterlogged=true") ? 8 : 0;
            int level = level(s);
            return level == 0 || level >= 8 ? 8 : 8 - level;
        }

        boolean spring(int x, int y, int z) {
            String s = at(x, y, z);
            return s.contains("waterlogged=true") || s.startsWith("minecraft:water[") && level(s) == 0;
        }

        static int level(String s) {
            return Integer.parseInt(s.replaceAll(".*level=(\\d+).*", "$1"));
        }

        /** Whether water of this cell runs out sideways: a spring's always does, other water only over something that stops it. */
        boolean spreads(int x, int y, int z) {
            if (amount(x, y, z) == 0) return false;
            return spring(x, y, z) ? !at(x, y - 1, z).isEmpty() : !at(x, y - 1, z).isEmpty() && amount(x, y - 1, z) == 0;
        }

        /** The water the game would have in this cell, as its level; -1 for none. */
        int settled(int x, int y, int z) {
            int most = 0, springs = 0;
            boolean fed = false;
            for (int[] d : SIDES) {
                int a = amount(x + d[0], y, z + d[1]);
                if (a == 0) continue;
                fed |= spreads(x + d[0], y, z + d[1]);
                most = Math.max(most, a);
                if (spring(x + d[0], y, z + d[1])) springs++;
            }
            boolean above = amount(x, y + 1, z) > 0, wet = amount(x, y, z) > 0;
            String below = at(x, y - 1, z);
            if (springs >= 2 && (wet || fed) && (spring(x, y - 1, z) || !below.isEmpty() && amount(x, y - 1, z) == 0)) return 0;
            if (above) return 8;
            return !wet && !fed || most < 2 ? -1 : 9 - most;
        }

        List<String> unsettled() {
            List<String> out = new ArrayList<>();
            for (int y = 0; y <= v.height; y++) for (int x = -1; x <= v.width; x++) for (int z = -1; z <= v.length; z++) {
                String s = at(x, y, z);
                boolean water = s.startsWith("minecraft:water[");
                if (water && level(s) == 0 || s.contains("waterlogged=true")) continue;
                int now = water ? level(s) : -1, then = settled(x, y, z);
                // A stair or wall keeps running water out, but a spring rising in its place would soak it.
                if (s.contains("waterlogged=false") && then != 0 || !s.isEmpty() && !water && !s.contains("waterlogged=false")) continue;
                if (now != then) out.add(s + " at " + x + " " + y + " " + z + " becomes " + then);
            }
            return out;
        }
    }

    @Test
    void waterIsAtRestAtEverySize() {
        for (BuildingParams p : sizes()) assertEquals(List.of(), new World(build(p, 0)).unsettled(), p.encode());
    }

    @Test
    void waterFallsIntoWater() {
        for (BuildingParams p : sizes()) {
            if (p.get(Params.FOUNTAIN).well()) continue;
            World w = new World(build(p, 0));
            int falls = 0;
            for (int y = 1; y < w.v.height; y++) for (int x = 0; x < w.v.width; x++) for (int z = 0; z < w.v.length; z++) {
                String s = w.at(x, y, z);
                if (!s.startsWith("minecraft:water[") || World.level(s) < 8) continue;
                falls++;
                assertTrue(w.amount(x, y - 1, z) == 8, p.encode() + ": a fall lands on " + w.at(x, y - 1, z));
            }
            assertTrue(falls >= (p.get(Params.FOUNTAIN) == Fountain.WALL ? 1 : p.get(Params.FOUNTAIN) == Fountain.WASH_HOUSE ? 4 : 8), p.encode() + ": " + falls);
        }
    }

    @Test
    void statesAreLegalAndLampsStandInEveryStone() {
        for (Params.Stone stone : Params.Stone.values()) for (Fountain kind : Fountain.values()) for (int width : new int[]{9, 13, 15, 24, 33, 42}) for (int turn = 0; turn < 4; turn++) {
            BlockVolume v = build(of(kind, width, 14).set(Params.STONE, stone), turn);
            World w = new World(v);
            assertEquals(List.of(), w.unsettled(), stone + " " + kind);
            for (String s : v.palette()) {
                BlockState b = Blockstates.parseState(s);
                assertTrue(s.equals(BlockVolume.AIR) || Blockstates.domainViolations(b).isEmpty(), s);
                assertTrue(!s.contains("fence") && !s.contains("waterlogged=true"), s);
            }
            v.forEachBlock((x, y, z, s) -> {
                if (s.contains("lantern[")) assertTrue(s.contains("hanging=true") ? w.at(x, y + 1, z).contains("_log[") || y < v.originY && !w.at(x, y + 1, z).contains("air") : w.at(x, y - 1, z).contains("_wall[") || w.at(x, y - 1, z).equals("minecraft:gold_block"), s);
            });
        }
    }

    @Test
    void turnedAboutItIsTheSameFountainOnItsWestEdge() {
        for (String id : ids()) {
            int count = build(Presets.get(id).params(1), 0).blockCount();
            for (int turn = 0; turn < 4; turn++) {
                BlockVolume v = build(Presets.get(id).params(1), turn);
                assertEquals(count, v.blockCount());
                assertEquals(turn == 1 || turn == 3 ? v.width / 2 : turn == 0 ? 0 : v.width - 1, v.originX, id + " " + turn);
                assertEquals(turn == 0 || turn == 2 ? v.length / 2 : turn == 1 ? 0 : v.length - 1, v.originZ, id + " " + turn);
            }
        }
        assertNotEquals(build(Presets.get("marketfountain").params(1), 0).blockCount(), build(Presets.get("grandfountain").params(1), 0).blockCount());
    }

    /** As tall as it is asked to be. */
    @Test
    void heightIsToTheTop() {
        for (Fountain kind : Fountain.values()) for (int asked = 7; asked <= 30; asked++) {
            BuildingParams p = of(kind, 15, asked);
            BlockVolume v = build(p, 0);
            Params.clampSizes(p);
            int h = p.integer(Params.HEIGHT);
            int[] range = Params.range(Params.HEIGHT, p);
            assertEquals(Math.clamp(asked, range[0], range[1]), h, kind + " " + asked);
            assertEquals(h, v.height - v.originY, kind + " " + h);
        }
    }

    /** In ruins the springs are dry: water is left only below the ground, where nothing breaks. */
    @Test
    void ruinsHoldOnlyRain() {
        for (String id : ids()) for (long seed = 1; seed <= 4; seed++) for (Params.Ruination r : Params.Ruination.values()) {
            BuildingParams p = Presets.get(id).params(seed).set(Params.RUINATION, r);
            World w = new World(build(p, 0));
            assertEquals(List.of(), w.unsettled(), id + " " + seed + " " + r);
            if (r == Params.Ruination.INTACT) continue;
            int[] wet = new int[2];
            w.v.forEachBlock((x, y, z, s) -> {
                if (s.contains("water[")) wet[y < w.v.originY ? 0 : 1]++;
            });
            assertTrue(wet[0] > 0 && wet[1] == 0, id + " " + r + " " + wet[1]);
        }
    }

    /** A dry shaft over a pool deep enough to drop into, a way out of it, and the jar hanging clear over the middle. */
    @Test
    void wellsCanBeDrawnFromAndClimbedOutOf() {
        for (BuildingParams p : sizes()) {
            if (!p.get(Params.FOUNTAIN).well()) continue;
            World w = new World(build(p, 0));
            int g = w.v.originY, z = w.v.originZ, x = w.v.width / 2, jars = 0;
            for (int y = g + 1; y < w.v.height; y++) for (int cz = 0; cz < w.v.length; cz++) for (int cx = 0; cx < w.v.width; cx++) if (w.at(cx, y, cz).contains("decorated_pot")) {
                jars++;
                assertTrue(cx == x && cz == z, p.encode());
                for (int up = y + 1; !w.at(cx, up, cz).contains("_log["); up++) assertTrue(w.at(cx, up, cz).contains("chain"), p.encode() + " hangs from " + w.at(cx, up, cz));
            }
            assertEquals(1, jars, p.encode());
            assertTrue(w.spring(x, g - 8, z) && w.spring(x, g - 9, z), p.encode());
            for (int y = g - 7; y <= g; y++) assertTrue(w.at(x, y, z).contains("air"), p.encode());
            int ladder = x;
            while (!w.at(ladder, g, z).contains("ladder")) ladder--;
            for (int y = g - 7; y <= g; y++) assertTrue(w.at(ladder, y, z).contains("ladder") && !w.at(ladder - 1, y, z).contains("air"), p.encode());
            assertTrue(w.spring(ladder, g - 8, z), p.encode());
            // Out over the curb, which has no coping there, and down the step.
            assertTrue(w.at(ladder - 1, g + 1, z).isEmpty() && w.at(ladder - 1, g + 2, z).isEmpty() && !w.at(ladder - 1, g, z).isEmpty(), p.encode());
            assertTrue(w.at(ladder - 2, g, z).contains("_stairs") && w.at(ladder - 2, g + 1, z).isEmpty(), p.encode());
        }
    }

    /** One walks into the wash house from every side and all round the pool, without getting wet. */
    @Test
    void theWashHouseIsOpenOnEverySide() {
        for (BuildingParams p : sizes()) {
            if (p.get(Params.FOUNTAIN) != Fountain.WASH_HOUSE) continue;
            World w = new World(build(p, 0));
            int g = w.v.originY, z = w.v.originZ, x = w.v.width / 2;
            // Only the floor of the house itself: not round it on the ground.
            Set<Long> reached = Walker.walk((cx, cy, cz) -> cx < 0 || cz < 0 || cx >= w.v.width || cz >= w.v.length ? "minecraft:stone" : w.at(cx, cy, cz), 0, g, z, 10_000);
            for (int[] at : new int[][]{{2, z}, {w.v.width - 3, z}, {w.v.width - 1, z}, {x, 2}, {x, 0}, {x, w.v.length - 3}, {x, w.v.length - 1}}) {
                assertTrue(reached.contains(Walker.key(at[0], g, at[1])), p.encode() + ": " + at[0] + " " + at[1]);
            }
        }
    }

    /** Under a well one walks all the way round the pool and up to the chest, and nothing opens into the ground. */
    @Test
    void cisternsAreSealedAndCanBeWalkedRound() {
        for (BuildingParams p : sizes()) {
            if (!p.get(Params.FOUNTAIN).well()) continue;
            World w = new World(build(p.set(Params.FUNCTIONAL_BLOCKS, true), 0));
            int g = w.v.originY, z = w.v.originZ, x = w.v.width / 2, y = g - 7, edge = x + 2;
            while (w.spring(edge, y - 1, z)) edge++;
            Set<Long> reached = Walker.walk(w::at, edge, y, z, 10_000);
            for (int cx = 0; cx < w.v.width; cx++) for (int cz = 0; cz < w.v.length; cz++) {
                if (!Double.isNaN(Walker.stand(w::at, cx, y, cz))) assertTrue(reached.contains(Walker.key(cx, y, cz)), p.encode() + ": cut off at " + cx + " " + cz);
                for (int cy = 0; cy < g - 1; cy++) {
                    String s = w.at(cx, cy, cz);
                    if (!s.contains("air") && !s.contains("water")) continue;
                    for (int[] d : SIDES) assertTrue(!w.at(cx + d[0], cy, cz + d[1]).equals("minecraft:dirt"), p.encode() + ": open to the ground at " + cx + " " + cy + " " + cz);
                    assertTrue(!w.at(cx, cy - 1, cz).equals("minecraft:dirt") && !w.at(cx, cy + 1, cz).equals("minecraft:dirt"), p.encode());
                }
            }
            int chests = 0;
            for (int cx = 0; cx < w.v.width; cx++) for (int cy = 0; cy < g; cy++) for (int cz = 0; cz < w.v.length; cz++) if (w.at(cx, cy, cz).startsWith("minecraft:chest")) {
                chests++;
                int front = cx - 1, at = cz;
                while (!w.at(front, y, at).contains("air")) front--;
                assertTrue(cx - front <= 2 && reached.contains(Walker.key(front, y, at)), p.encode());
            }
            assertEquals(1, chests, p.encode());
        }
    }
}
