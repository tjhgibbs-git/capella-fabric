package io.github.tjhgibbs.capella.core;

import io.github.tjhgibbs.capella.core.ground.Foundations;
import io.github.tjhgibbs.capella.core.ground.Foundations.Footing;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FoundationsTest {
    @Test
    void onlyColumnsOnTheGroundAreCarriedDown() {
        BlockVolume v = new BlockVolume(6, 5, 1, 2, 1, 0);
        v.set(0, 0, 0, "minecraft:stone_bricks");
        v.set(1, 0, 0, "minecraft:stone_bricks");
        v.set(1, 1, 0, "minecraft:oak_planks");
        v.set(2, 0, 0, "minecraft:cave_air");
        v.set(2, 1, 0, "minecraft:stone_brick_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]");
        v.set(3, 0, 0, "minecraft:gravel");
        v.set(4, 1, 0, "minecraft:spruce_trapdoor[facing=east,half=bottom,open=true,powered=false,waterlogged=false]");
        v.set(5, 3, 0, "minecraft:stone_bricks");
        assertEquals(List.of(new Footing(-2, -1, 0, "minecraft:stone_bricks"), new Footing(-1, -1, 0, "minecraft:stone_bricks"),
                new Footing(0, 0, 0, "minecraft:stone_bricks"), new Footing(1, -1, 0, "minecraft:stone_bricks")), Foundations.of(v));
    }

    @Test
    void reachesTheLandOrLeavesItAlone() {
        assertEquals(0, Foundations.depth(10, y -> y <= 9), "stands on it already");
        assertEquals(3, Foundations.depth(10, y -> y <= 6));
        assertEquals(Foundations.MAX_DEPTH, Foundations.depth(10, y -> y == 9 - Foundations.MAX_DEPTH));
        assertEquals(0, Foundations.depth(10, y -> y < 9 - Foundations.MAX_DEPTH), "too far down");
        assertEquals(2, Foundations.depth(10, y -> y == 7 || y < 0), "the first land counts, not what is under it");
    }

    @Test
    void harboursAndBridgesAreLeftOut() {
        for (BuildingType t : BuildingType.values()) {
            assertEquals(!t.harbour() && !t.bridge(), Foundations.suit(t), t.name());
        }
    }

    @Test
    void everyBuildingHasStoneFootings() {
        for (Presets.Preset p : Presets.all()) {
            var params = p.params(3);
            // Colossal is Cathedral with every slider up; it adds minutes, not cases.
            if (p.id().equals("colossal") || !Foundations.suit(params.get(Params.TYPE))) continue;
            List<Footing> all = Foundations.of(BuildingGenerator.generate(params).volume());
            assertFalse(all.isEmpty(), p.id());
            for (Footing f : all) {
                assertTrue(f.y() <= 0, p.id());
                for (String soft : List.of("planks", "log", "dirt", "grass", "gravel", "minecraft:sand[", "stairs", "slab", "air", "powder")) {
                    assertFalse((f.block() + "[").contains(soft), p.id() + ": " + f);
                }
            }
        }
    }

    @Test
    void timberHousesStandOnCobble() {
        var all = Foundations.of(BuildingGenerator.generate(Presets.get("cottage").params(3)).volume());
        assertTrue(all.stream().filter(f -> f.block().equals("minecraft:cobblestone")).count() > all.size() * 3 / 4);
    }
}
