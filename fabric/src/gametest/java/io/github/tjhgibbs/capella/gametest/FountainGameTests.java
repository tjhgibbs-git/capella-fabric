package io.github.tjhgibbs.capella.gametest;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import io.github.tjhgibbs.capella.mod.BuildingPlacer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Fountains with the game's own water running in them: what is placed is what stays, and the square keeps dry. */
public class FountainGameTests {
    private static final String EMPTY_64 = "capella-gametest:empty64";

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void marketFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "marketfountain", 13, 11);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void broadMarketFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "marketfountain", 27, 20);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void grandFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "grandfountain", 27, 14);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void leastGrandFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "grandfountain", 15, 9);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void greatestGrandFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "grandfountain", 33, 24);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void palaceFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "palacefountain", 45, 26);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void leastPalaceFountainRunsWithinItsBasin(GameTestHelper h) {
        run(h, "palacefountain", 37, 16);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void wallFountainRunsWithinItsTrough(GameTestHelper h) {
        run(h, "wallfountain", 13, 10);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void washHouseRunsWithinItsPool(GameTestHelper h) {
        run(h, "washhouse", 21, 13);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void villageWellStandsStill(GameTestHelper h) {
        run(h, "villagewell", 9, 10);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void wellHouseStandsStill(GameTestHelper h) {
        run(h, "wellhouse", 13, 13);
    }

    /** Set four blocks above the bottom of the world, as on a superflat one, a well leaves no way out below. */
    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void wellLeavesTheFloorOfTheWorldWhole(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockVolume v = BuildingGenerator.generate(Presets.get("villagewell").params(7)).volume();
        BlockPos at = h.absolutePos(new BlockPos(20, 1, 31));
        BlockPos base = new BlockPos(at.getX(), level.getMinY() + 4, at.getZ());
        for (int y = -4; y < 0; y++) for (int z = -12; z <= 12; z++) for (int x = -3; x <= 20; x++) level.setBlock(base.offset(x, y, z), (y == -4 ? Blocks.BEDROCK : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS);
        BuildingPlacer.enqueue(level, v, base, UUID.randomUUID(), placed -> {
            boolean dug = false;
            for (int z = -12; z <= 12; z++) for (int x = -3; x <= 20; x++) {
                BlockPos p = base.offset(x, -4, z);
                if (!level.getBlockState(p).isCollisionShapeFullBlock(level, p)) {
                    h.fail("a hole in the floor of the world: " + level.getBlockState(p) + " at " + p.subtract(base));
                    return;
                }
                dug |= level.getBlockState(p.above()).getBlock() == Blocks.LADDER;
            }
            if (dug) h.succeed();
            else h.fail("the well was not dug at all");
        });
    }

    /** Places it on a stone floor, wakes every drop and block of it, waits, and looks for anything that is not as it was placed. */
    private static void run(GameTestHelper h, String preset, int width, int height) {
        ServerLevel level = h.getLevel();
        BlockVolume v = BuildingGenerator.generate(Presets.get(preset).params(7).set(Params.WIDTH, width).set(Params.HEIGHT, height)).volume();
        BlockPos corner = h.absolutePos(new BlockPos(0, 1, 0)), base = corner.offset(10, 12, 31);
        for (int y = 0; y < 12; y++) for (int z = 0; z < 63; z++) for (int x = 0; x < 63; x++) level.setBlock(corner.offset(x, y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        BuildingPlacer.enqueue(level, v, base, UUID.randomUUID(), placed -> {
            Map<BlockPos, BlockState> before = new HashMap<>();
            for (int y = -v.originY - 1; y <= v.height; y++) for (int z = -v.originZ - 2; z < v.length - v.originZ + 2; z++) for (int x = -2; x < v.width + 2; x++) {
                BlockPos p = base.offset(x, y, z);
                before.put(p, level.getBlockState(p));
            }
            before.forEach((p, s) -> {
                level.updateNeighborsAt(p, s.getBlock());
                if (!s.getFluidState().isEmpty()) level.scheduleTick(p, s.getFluidState().getType(), 5);
            });
            h.runAfterDelay(160, () -> {
                int[] wet = {0};
                String[] fault = {null};
                before.forEach((p, s) -> {
                    BlockState now = level.getBlockState(p);
                    if (!s.getFluidState().isEmpty()) wet[0]++;
                    if (!now.equals(s)) fault[0] = s + " became " + now + " at " + p.subtract(base);
                });
                if (fault[0] != null) h.fail(preset + ": " + fault[0]);
                else if (wet[0] < 16) h.fail(preset + ": only " + wet[0] + " blocks of water");
                else h.succeed();
            });
        });
    }
}
