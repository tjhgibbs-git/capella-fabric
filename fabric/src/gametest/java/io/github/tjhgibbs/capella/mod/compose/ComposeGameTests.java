package io.github.tjhgibbs.capella.mod.compose;

import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Door;
import io.github.tjhgibbs.capella.core.compose.Doors;
import io.github.tjhgibbs.capella.core.compose.JsonOut;
import io.github.tjhgibbs.capella.core.compose.Piece;
import io.github.tjhgibbs.capella.core.compose.Project;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.util.Json;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.Map;

/** Compose mode against a real world: what it builds, and above all that it gives the land back. */
public class ComposeGameTests {
    private static final String EMPTY_64 = "capella-gametest:empty64";

    /** A bumpy stone field with a pit, a tree and a chest with something in it. */
    private static void land(GameTestHelper h) {
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) {
            int top = 6 + (x / 9 + z / 7) % 4;
            for (int y = 1; y <= top; y++) h.setBlock(new BlockPos(x, y, z), y == top ? Blocks.GRASS_BLOCK : y > top - 3 ? Blocks.DIRT : Blocks.STONE);
        }
        for (int y = 7; y < 14; y++) h.setBlock(new BlockPos(30, y, 32), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(26, 11, 32), Blocks.CHEST);
        h.<ChestBlockEntity>getBlockEntity(new BlockPos(26, 11, 32), ChestBlockEntity.class).setItem(3, new ItemStack(Items.DIAMOND, 5));
    }

    private static BlockState[] snapshot(GameTestHelper h) {
        BlockState[] out = new BlockState[64 * 64 * 60];
        int i = 0;
        for (int y = 0; y < 60; y++) for (int z = 0; z < 64; z++) for (int x = 0; x < 64; x++) out[i++] = h.getBlockState(new BlockPos(x, y, z));
        return out;
    }

    private static int differs(BlockState[] a, BlockState[] b) {
        int n = 0;
        for (int i = 0; i < a.length; i++) if (!a[i].equals(b[i])) n++;
        return n;
    }

    /** How many blocks differ, and the first of them. */
    private static String difference(BlockState[] a, BlockState[] b) {
        for (int i = 0; i < a.length; i++) {
            if (!a[i].equals(b[i])) return differs(a, b) + " blocks; at " + i % 64 + "," + i / 4096 + "," + i / 64 % 64 + " " + a[i] + " became " + b[i];
        }
        return "none";
    }

    private static Map<String, Object> op(String op, Object... rest) {
        JsonOut o = new JsonOut().put("op", op);
        for (int i = 0; i < rest.length; i += 2) {
            if (rest[i + 1] instanceof Integer n) o.put((String) rest[i], n);
            else o.put((String) rest[i], (String) rest[i + 1]);
        }
        return Json.object(Json.parse(o.toString()));
    }

    private static void edit(GameTestHelper h, ComposeSite s, Map<String, Object> o) {
        BlockPos c = h.absolutePos(new BlockPos(32, 8, 32));
        String wrong = ComposeServer.edit(s, o, c.getX(), c.getZ());
        if (wrong != null) h.fail("refused: " + wrong);
    }

    private static void settled(GameTestHelper h, ComposeSite s) {
        h.assertTrue(!s.composing && !s.working() && s.result != null, "still building");
    }

    /** A pool with a stony bed: a jetty set down in it stands on the bed, wet below the surface and dry above it, and moves with its water. */
    @GameTest(structure = EMPTY_64, maxTicks = 1200)
    public void aJettyTakesTheWaterItStandsIn(GameTestHelper h) {
        jetty(h, false);
    }

    /** The same pool frozen over. */
    @GameTest(structure = EMPTY_64, maxTicks = 1200)
    public void aJettyTakesTheWaterUnderIce(GameTestHelper h) {
        jetty(h, true);
    }

    private static void jetty(GameTestHelper h, boolean frozen) {
        int surface = 24;
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) {
            int bed = x == 0 || z == 0 || x == 63 || z == 63 ? surface + 1 : 4 + (x / 9 + z / 7) % 4;
            for (int y = 1; y <= surface; y++) h.getLevel().setBlock(h.absolutePos(new BlockPos(x, y, z)), (y <= bed ? Blocks.STONE : frozen && y == surface ? Blocks.ICE : Blocks.WATER).defaultBlockState(), 2);
        }
        BlockState[] before = snapshot(h);
        ComposeSite s = ComposeServer.create(h.getLevel(), "gametest water");
        Piece p = Piece.of("jetty", Presets.get("jetty").params(7).set(Params.LENGTH, 30));
        BlockPos at = h.absolutePos(new BlockPos(14, surface + 1, 30));
        p.x = at.getX();
        p.y = at.getY();
        p.z = at.getZ();
        p.autoY = false;
        h.startSequence().thenExecute(() -> edit(h, s, op("piece", "piece", p.toJson())))
                .thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    wet(h, surface);
                    int feet = 0;
                    for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) if (h.getBlockState(new BlockPos(x, 5 + (x / 9 + z / 7) % 4, z)).is(BlockTags.LOGS)) feet++;
                    h.assertTrue(feet >= 6, "only " + feet + " piles reach the bed");
                    Piece q = s.project.pieces.get(0).copy();
                    q.y += 4;
                    edit(h, s, op("piece", "piece", q.toJson()));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    wet(h, surface);
                    edit(h, s, op("remove", "id", s.project.pieces.get(0).id));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> h.assertTrue(differs(before, snapshot(h)) == 0, "the water is not as it was: " + difference(before, snapshot(h)))).thenSucceed();
    }

    /** Everything that can hold water does below the surface, where the water is, and nothing above it; no air is left in it. */
    private static void wet(GameTestHelper h, int surface) {
        int built = 0;
        for (int x = 1; x < 63; x++) for (int z = 1; z < 63; z++) for (int y = 9; y < 50; y++) {
            BlockPos at = new BlockPos(x, y, z);
            BlockState b = h.getBlockState(at);
            if (!b.isAir() && !b.is(Blocks.WATER) && !b.is(Blocks.ICE)) built++;
            if (y <= surface) h.assertTrue(!b.isAir(), "air in the water at " + at.toShortString());
            if (b.hasProperty(BlockStateProperties.WATERLOGGED)) h.assertTrue(b.getValue(BlockStateProperties.WATERLOGGED) == y <= surface, b + " at " + at.toShortString());
        }
        h.assertTrue(built > 100, "nothing was built");
    }

    @GameTest(structure = EMPTY_64, maxTicks = 1200)
    public void movingAndRemovingGivesTheLandBack(GameTestHelper h) {
        // Grass dies under a new wall and spreads over bare earth by itself; that is the world's doing, not the project's.
        var server = h.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamerule random_tick_speed 0");
        land(h);
        BlockState[] before = snapshot(h);
        ComposeSite s = ComposeServer.create(h.getLevel(), "gametest");
        Piece p = Piece.of("chapel", Presets.get("chapel").params(7));
        BlockPos at = h.absolutePos(new BlockPos(22, 8, 30));
        p.x = at.getX();
        p.z = at.getZ();
        p.lift = -2;
        BlockState[][] seen = new BlockState[3][];
        h.startSequence().thenExecute(() -> edit(h, s, op("piece", "piece", p.toJson())))
                .thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    seen[0] = snapshot(h);
                    h.assertTrue(differs(before, seen[0]) > 500, "nothing was built: " + differs(before, seen[0]) + " applied " + s.appliedCount() + " " + s.result.pieces().values().stream().map(i -> i.id() + " y" + i.y() + java.util.Arrays.toString(i.min()) + java.util.Arrays.toString(i.max())).toList() + " at " + at);
                    h.assertTrue(!h.getBlockState(new BlockPos(26, 11, 32)).is(Blocks.CHEST), "the chest is still in the nave");
                    Piece q = s.project.pieces.get(0).copy();
                    q.z += 8;
                    q.turns = 1;
                    edit(h, s, op("piece", "piece", q.toJson()));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    seen[1] = snapshot(h);
                    h.assertTrue(differs(seen[0], seen[1]) > 500, "it did not move");
                    edit(h, s, op("undo"));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    h.assertTrue(differs(seen[0], snapshot(h)) == 0, "undo gave something else: " + differs(seen[0], snapshot(h)));
                    // As if the world had been closed and opened again.
                    s.saveWorld().run();
                    Path folder = h.getLevel().getServer().getWorldPath(LevelResource.ROOT).resolve("capella").resolve("compose");
                    ComposeSite again = new ComposeSite(h.getLevel(), s.project.copy(), folder);
                    h.assertTrue(again.appliedCount() == s.appliedCount() && again.originalCount() == s.originalCount(), "saved and read back differently");
                    edit(h, s, op("redo"));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    h.assertTrue(differs(seen[1], snapshot(h)) == 0, "redo gave something else: " + difference(seen[1], snapshot(h)));
                    // A block changed by hand outside anything that moves is left alone.
                    edit(h, s, op("remove", "id", s.project.pieces.get(0).id));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    BlockState[] after = snapshot(h);
                    h.assertTrue(differs(before, after) == 0, "land not put back: " + difference(before, after));
                    h.assertTrue(h.<ChestBlockEntity>getBlockEntity(new BlockPos(26, 11, 32), ChestBlockEntity.class).getItem(3).getCount() == 5, "the chest came back empty");
                    edit(h, s, op("delete"));
                }).thenExecuteAfter(20, () -> h.assertTrue(ComposeServer.site(h.getLevel(), s.project.id) == null, "the project is still there")).thenSucceed();
    }

    @GameTest(structure = EMPTY_64, maxTicks = 600)
    public void handWorkSurvivesAndLockedPiecesStay(GameTestHelper h) {
        land(h);
        ComposeSite s = ComposeServer.create(h.getLevel(), "gametest lock");
        Piece p = Piece.of("chapel", Presets.get("chapel").params(7));
        BlockPos at = h.absolutePos(new BlockPos(22, 8, 30));
        p.x = at.getX();
        p.z = at.getZ();
        BlockPos[] mine = {null};
        h.startSequence().thenExecute(() -> edit(h, s, op("piece", "piece", p.toJson())))
                .thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    mine[0] = new BlockPos(p.x + 3, s.result.pieces().get(1).y() - 1, p.z);
                    h.getLevel().setBlockAndUpdate(mine[0], Blocks.GOLD_BLOCK.defaultBlockState());
                    Piece q = s.project.pieces.get(0).copy();
                    q.locked = true;
                    edit(h, s, op("piece", "piece", q.toJson()));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    h.assertTrue(h.getLevel().getBlockState(mine[0]).is(Blocks.GOLD_BLOCK), "a hand-placed block was overwritten");
                    Piece q = s.project.pieces.get(0).copy();
                    q.x += 5;
                    h.assertTrue("locked".equals(ComposeServer.edit(s, op("piece", "piece", q.toJson()), q.x, q.z)), "a locked piece moved");
                    h.assertTrue("locked".equals(ComposeServer.edit(s, op("remove", "id", 1), q.x, q.z)), "a locked piece was removed");
                    edit(h, s, op("delete"));
                }).thenExecuteAfter(20, () -> {
                }).thenSucceed();
    }

    /** A tower's own door walled up, and another cut upstairs with a balcony on it: in the world, in the file, and undone. */
    @GameTest(structure = EMPTY_64, maxTicks = 900)
    public void doorsAreCutWalledUpAndPutBack(GameTestHelper h) {
        var server = h.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "gamerule random_tick_speed 0");
        land(h);
        BlockState[] before = snapshot(h);
        ComposeSite s = ComposeServer.create(h.getLevel(), "gametest doors");
        Piece p = Piece.of("sentrytower", Presets.get("sentrytower").params(3));
        BlockPos at = h.absolutePos(new BlockPos(20, 8, 32));
        p.x = at.getX();
        p.z = at.getZ();
        BlockState[][] seen = new BlockState[2][];
        BlockPos[] door = {null, null};
        h.startSequence().thenExecute(() -> edit(h, s, op("piece", "piece", p.toJson())))
                .thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    seen[0] = snapshot(h);
                    Piece q = s.project.pieces.get(0).copy();
                    Composer.Shape shape = Composer.shape(q);
                    Doors.Mark front = shape.doors().get(0);
                    Door shut = new Door();
                    shut.was = front.was();
                    q.add(shut);
                    Doors.Fit up = null;
                    Doors on = Doors.on(shape, q);
                    for (int y = 6; up == null && y < 16; y++) for (int x = -24; x < 24; x++) {
                        Doors.Fit f = on.fit(x, y, 0, front.dx(), front.dz(), Door.Kind.SINGLE);
                        if (f.spot() != null && f.y() >= 5) up = f;
                    }
                    h.assertTrue(up != null, "no wall upstairs for a door");
                    Door cut = new Door();
                    cut.at = up.spot();
                    cut.kind = Door.Kind.SINGLE;
                    cut.balcony = true;
                    q.add(cut);
                    int y = s.result.pieces().get(q.id).y();
                    door[0] = new BlockPos(q.x + front.x(), y + front.y(), q.z + front.z());
                    door[1] = new BlockPos(q.x + up.x() + up.dx() * 2, y + up.y() - 1, q.z + up.z() + up.dz() * 2);
                    h.assertTrue(h.getLevel().getBlockState(door[1]).isAir(), "something is there already");
                    edit(h, s, op("piece", "piece", q.toJson()));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    seen[1] = snapshot(h);
                    h.assertTrue(differs(seen[0], seen[1]) > 20, "no door was cut");
                    h.assertTrue(h.getLevel().getBlockState(door[0]).isSolidRender(), "the front door is still open: " + h.getLevel().getBlockState(door[0]));
                    h.assertTrue(!h.getLevel().getBlockState(door[1]).isAir(), "no balcony outside the new door");
                    // As if the world had been closed and opened again.
                    s.saveWorld().run();
                    Path folder = server.getWorldPath(LevelResource.ROOT).resolve("capella").resolve("compose");
                    ComposeSite again = new ComposeSite(h.getLevel(), Project.fromJson(s.project.toJson()), folder);
                    h.assertTrue(again.project.pieces.get(0).doors.size() == 2, "the doors were not saved");
                    edit(h, s, op("undo"));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    h.assertTrue(differs(seen[0], snapshot(h)) == 0, "undo gave something else: " + difference(seen[0], snapshot(h)));
                    edit(h, s, op("redo"));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    h.assertTrue(differs(seen[1], snapshot(h)) == 0, "redo gave something else: " + difference(seen[1], snapshot(h)));
                    edit(h, s, op("remove", "id", s.project.pieces.get(0).id));
                }).thenExecuteAfter(5, () -> {
                }).thenWaitUntil(() -> settled(h, s)).thenExecute(() -> {
                    BlockState[] after = snapshot(h);
                    h.assertTrue(differs(before, after) == 0, "land not put back: " + difference(before, after));
                    edit(h, s, op("delete"));
                }).thenExecuteAfter(20, () -> h.assertTrue(ComposeServer.site(h.getLevel(), s.project.id) == null, "the project is still there")).thenSucceed();
    }
}
