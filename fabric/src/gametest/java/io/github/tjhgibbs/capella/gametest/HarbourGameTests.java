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
import net.minecraft.world.level.material.Fluids;

import java.util.UUID;

/** Harbour buildings in a tank of real water: the game's own fluids and supports decide whether they are sound. */
public class HarbourGameTests {
    private static final String EMPTY_64 = "capella-gametest:empty64";
    private static final int DEPTH = 9;

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void cogStaysDryAndWhole(GameTestHelper h) {
        soak(h, "cog", true);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void caravelStaysDryAndWhole(GameTestHelper h) {
        soak(h, "caravel", true);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void fishingBoatStaysWhole(GameTestHelper h) {
        soak(h, "fishingboat", false);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void jettyStaysWhole(GameTestHelper h) {
        soak(h, "jetty", false);
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void warehouseStaysWhole(GameTestHelper h) {
        soak(h, "warehouse", false);
    }

    /** Places a preset in the tank, stirs every fluid and block of it, waits, and looks for water in its rooms and for anything that fell. */
    private static void soak(GameTestHelper h, String preset, boolean rooms) {
        ServerLevel level = h.getLevel();
        var params = Presets.get(preset).params(7);
        params.set(Params.LENGTH, Math.min(48, params.integer(Params.LENGTH)));
        BlockVolume v = BuildingGenerator.generate(params).volume();
        BlockPos corner = h.absolutePos(new BlockPos(0, 1, 0)), base = corner.offset(6, DEPTH, 32);
        for (int y = 0; y < DEPTH; y++) for (int z = 0; z < 63; z++) for (int x = 0; x < 63; x++) {
            boolean wall = y == 0 || x == 0 || z == 0 || x == 62 || z == 62;
            level.setBlock(corner.offset(x, y, z), wall ? Blocks.STONE.defaultBlockState() : Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        BuildingPlacer.enqueue(level, v, base, false, UUID.randomUUID(), placed -> {
            v.forEachBlock((x, y, z, s) -> {
                BlockPos p = base.offset(x - v.originX, y - v.originY, z - v.originZ);
                level.updateNeighborsAt(p, level.getBlockState(p).getBlock());
                for (var d : net.minecraft.core.Direction.values()) {
                    if (level.getFluidState(p.relative(d)).is(net.minecraft.tags.FluidTags.WATER)) level.scheduleTick(p.relative(d), Fluids.WATER, 5);
                }
            });
            h.runAfterDelay(120, () -> {
                int[] dry = {0};
                String[] fault = {null};
                v.forEachBlock((x, y, z, s) -> {
                    BlockPos p = base.offset(x - v.originX, y - v.originY, z - v.originZ);
                    BlockState now = level.getBlockState(p);
                    if (s.equals("minecraft:cave_air")) {
                        dry[0]++;
                        if (!now.getFluidState().isEmpty()) fault[0] = "water in a room at " + (x - v.originX) + " " + (y - v.originY) + " " + (z - v.originZ);
                    } else if (now.isAir() || !now.canSurvive(level, p)) {
                        fault[0] = s + " did not hold at " + (x - v.originX) + " " + (y - v.originY) + " " + (z - v.originZ) + ", now " + now;
                    }
                });
                if (fault[0] != null) h.fail(preset + ": " + fault[0]);
                else if (rooms && dry[0] < 50) h.fail(preset + ": only " + dry[0] + " dry cells below the water");
                else h.succeed();
            });
        });
    }
}
