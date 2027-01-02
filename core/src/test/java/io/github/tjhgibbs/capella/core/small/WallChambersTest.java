package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.raster.Volume;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One gets up on a wall and through a gatehouse on foot, whatever their size, and the wall still joins on at both ends. */
class WallChambersTest {
    private static final int[][] SIZES = {{24, 5, 7}, {24, 6, 9}, {25, 7, 12}, {40, 5, 12}, {41, 7, 13}, {33, 7, 18}, {30, 9, 30}, {46, 9, 30}, {77, 10, 36}, {64, 9, 24}, {41, 8, 28}, {90, 11, 40}, {50, 10, 17}, {60, 5, 40}, {160, 6, 31}};

    private static BuildingParams wall(BuildingType type, int[] size) {
        return new BuildingParams().set(Params.TYPE, type).set(Params.LENGTH, size[0]).set(Params.WIDTH, size[1]).set(Params.HEIGHT, size[2]).set(Params.WALKABLE, true).seed(5);
    }

    /** The wall on level ground. */
    private static Walker.World world(Volume v) {
        return (x, y, z) -> {
            BlockState s = v.at(x, y, z);
            return s != null && !v.isAirAt(x, y, z) ? s.toString() : y < 0 ? "minecraft:stone" : "minecraft:air";
        };
    }

    /** From the court, at the middle of the wall. */
    private static Set<Long> walked(BuildingParams p, Volume v) {
        int w = p.integer(Params.WIDTH);
        return Walker.walk(world(v), p.integer(Params.LENGTH) / 2, 0, -w / 2 + w + 4, 200000);
    }

    /** And up and down the ladders of the gate towers, from any floor one stands on. */
    private static Set<Long> climbed(CastleGatehouse.Layout a, Volume v, Set<Long> got) {
        for (boolean more = true; more; ) {
            more = false;
            for (int cx : new int[]{(a.x0() + a.gate0() - 1) / 2, (a.gate1() + 1 + a.x1()) / 2}) {
                int z = a.z1() - 1, y0 = -1;
                for (int y = 0; y <= a.towerHeight(); y++) if (got.contains(Walker.key(cx, y, z - 1))) y0 = y;
                if (y0 < 0) continue;
                for (int y = 0; y < a.towerHeight(); y++) assertTrue(v.keyAt(cx, y, z).contains("ladder"), "ladder at " + y);
                for (int y = 0; y <= a.towerHeight(); y++) if (!got.contains(Walker.key(cx, y, z - 1))) more |= got.addAll(Walker.walk(world(v), cx, y, z - 1, 200000));
            }
        }
        return got;
    }

    @Test
    void theWalkAndEveryPassageAreReachedFromTheCourt() {
        for (BuildingType type : new BuildingType[]{BuildingType.CURTAIN_WALL, BuildingType.ARCADED_WALL, BuildingType.PLAIN_WALL}) for (int[] size : SIZES) {
            BuildingParams p = wall(type, size);
            Volume v = Fortification.build(p, 0);
            Set<Long> got = walked(p, v);
            String what = type + " " + size[0] + "x" + size[1] + "x" + size[2];
            for (int x = 1; x < size[0] - 1; x++) assertTrue(got.contains(Walker.key(x, size[2], 0)), what + ": walk at " + x);
            if (type != BuildingType.CURTAIN_WALL || size[1] < 7 || size[2] < 10) continue;
            int za = -size[1] / 2 + (size[1] >= 8 ? 3 : 2), zb = -size[1] / 2 + size[1] - 4;
            int[] levels = WallChambers.levels(size[2]);
            for (int i = 0; i + 1 < levels.length; i++) {
                int n = 0;
                for (int x = 2; x < size[0] - 2; x++) {
                    boolean here = false;
                    for (int z = za; z <= zb; z++) here |= got.contains(Walker.key(x, levels[i], z)) || got.contains(Walker.key(x, levels[i] + 1, z));
                    if (here) n++;
                }
                assertTrue(n > (size[0] - 4) * 0.8, what + ": passage at " + levels[i] + " walked for " + n);
            }
        }
    }

    @Test
    void endsStaySolidAndTheCourtFaceFlushOrArcaded() {
        for (int[] size : SIZES) {
            Volume v = Fortification.build(wall(BuildingType.CURTAIN_WALL, size), 0);
            int z0 = -size[1] / 2, z1 = z0 + size[1] - 1;
            for (int x : new int[]{0, 1, size[0] - 2, size[0] - 1}) for (int y = -1; y < size[2]; y++) for (int z = z0 + 1; z <= z1; z++)
                assertFalse(v.isAirAt(x, y, z), size[0] + "x" + size[1] + "x" + size[2] + ": open end at " + x + "," + y + "," + z);
            // A thick wall has an arcade one block deep below the walk, closed at both ends; the others are flush.
            boolean arcade = !v.isAirAt(0, 0, z1 + 1);
            assertTrue(!arcade || size[1] >= 7, "a thin wall has no arcade");
            for (int x = 0; x < size[0]; x++) for (int y = 0; y < size[2] + 3; y++) {
                if (!arcade || y >= size[2]) assertTrue(v.isAirAt(x, y, z1 + 1), "court face");
                assertTrue(v.isAirAt(x, y, z1 + 2), "nothing stands further out");
            }
            if (arcade) for (int x = 0; x < size[0]; x++) assertFalse(v.isAirAt(x, size[2] - 1, z1 + 1), "the cornice runs through");
            if (arcade) for (int y = 0; y < size[2]; y++) for (int x : new int[]{0, size[0] - 1}) assertFalse(v.isAirAt(x, y, z1 + 1), "closed end");
        }
    }

    /** Every floor of both towers, the winch room and the roof over it; a shut timber gate has its wicket. */
    @Test
    void everyRoomOfAGatehouseIsReached() {
        for (int[] size : new int[][]{{32, 5, 8}, {40, 5, 12}, {48, 7, 16}, {30, 5, 5}, {60, 9, 24}, {80, 11, 40}, {41, 6, 10}}) for (Params.GateTower towers : Params.GateTower.values())
            for (Params.GateStyle style : new Params.GateStyle[]{Params.GateStyle.OPEN, Params.GateStyle.RAISED_PORTCULLIS, Params.GateStyle.TIMBER}) {
                BuildingParams p = wall(BuildingType.CURTAIN_WALL, size).set(Params.GATEHOUSE, true).set(Params.GATE_TOWERS, towers).set(Params.GATE_STYLE, style);
                CastleGatehouse.Layout a = CastleGatehouse.layout(p);
                assertFalse(a.compact(), "has rooms");
                Volume v = Fortification.build(p, 0);
                Set<Long> got = climbed(a, v, walked(p, v));
                String what = size[0] + "x" + size[1] + "x" + size[2] + " " + towers + " " + style;
                assertTrue(got.contains(Walker.key(a.centre(), 0, a.z0() - 3)), what + ": through the gate");
                for (int cx : new int[]{(a.x0() + a.gate0() - 1) / 2, (a.gate1() + 1 + a.x1()) / 2}) {
                    int floors = 0;
                    for (int y = 0; y <= a.towerHeight(); y++) {
                        if (Double.isNaN(Walker.stand(world(v), cx, y, a.z1() - 2))) continue;
                        floors++;
                        assertTrue(got.contains(Walker.key(cx, y, a.z1() - 2)), what + ": tower floor at " + y);
                    }
                    assertEquals(Math.max(1, size[2] / 5) + 1 + (a.towerHeight() - a.wallHeight()) / 5, floors, what + ": floors");
                }
                assertTrue(got.contains(Walker.key(a.centre(), a.wallHeight(), 0)), what + ": winch room");
                if (towers != Params.GateTower.ROOFED) assertTrue(got.contains(Walker.key(a.centre(), a.gateDeck(), 0)), what + ": gate deck");
            }
    }

    /** A round tower has no room in the corners of its square, and nothing stands there. */
    @Test
    void furnitureStaysInsideTheRoundTowers() {
        for (int[] size : new int[][]{{32, 5, 8}, {48, 7, 16}, {80, 11, 40}}) {
            BuildingParams p = wall(BuildingType.CURTAIN_WALL, size).set(Params.GATEHOUSE, true).set(Params.GATE_TOWERS, Params.GateTower.ROUND);
            CastleGatehouse.Layout a = CastleGatehouse.layout(p);
            Volume v = Fortification.build(p, 0);
            for (int x = a.x0(); x <= a.x1(); x++) if (x < a.gate0() || x > a.gate1()) for (int y = 0; y < a.towerHeight(); y++) for (int z = a.z0(); z < 0; z++) {
                if (!v.keyAt(x, y, z).matches(".*(barrel|_bed|chest|oak|spruce|candle|cobblestone$).*")) continue;
                boolean wall = false;
                for (int out = z - 1; out >= a.z0(); out--) wall |= !v.isAirAt(x, y + 2, out) || !v.isAirAt(x, y, out);
                assertTrue(wall, size[0] + "x" + size[1] + "x" + size[2] + ": " + v.keyAt(x, y, z) + " out of doors at " + x + "," + y + "," + z);
            }
        }
    }
}
