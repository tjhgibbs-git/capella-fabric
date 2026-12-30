package io.github.tjhgibbs.capella.mod;

import io.github.tjhgibbs.capella.core.ground.Foundations;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Places buildings over several ticks (a cathedral is 10^5 to 10^6 blocks) and keeps a short undo
 * history per player. Blocks are set with complete states and without neighbour updates, so
 * stairs, walls and panes stay exactly as generated. Server thread only.
 */
public final class BuildingPlacer {
    /** Same flags 14erfabric uses for "no physics" edits. */
    static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;
    static final int BLOCKS_PER_TICK = 25_000;
    static final int UNDO_DEPTH = 5;
    private static final String STRUCTURE_VOID = "minecraft:structure_void";

    /** What a column of foundations costs of the tick's budget before it lays a block: finding the ground. */
    private static final int FOOTING_COST = 8;

    /** @param entity what the block holds, such as a chest's contents; null for most */
    private record Edit(BlockPos pos, BlockState state, CompoundTag entity) {
    }

    /** Columns to carry down to the ground once the building itself stands. */
    private record Footings(BlockPos base, List<Foundations.Footing> columns) {
        static final Footings NONE = new Footings(BlockPos.ZERO, List.of());
    }

    private static final class Job {
        final ServerLevel level;
        final List<Edit> edits;
        final Footings footings;
        final List<Edit> previous;
        final UUID owner;
        final Consumer<Integer> onDone;
        final boolean isUndo;
        int next, nextFooting;

        Job(ServerLevel level, List<Edit> edits, Footings footings, UUID owner, boolean isUndo, Consumer<Integer> onDone) {
            this.level = level;
            this.edits = edits;
            this.footings = footings;
            this.previous = new ArrayList<>(isUndo ? 0 : edits.size());
            this.owner = owner;
            this.isUndo = isUndo;
            this.onDone = onDone;
        }
    }

    private static final Deque<Job> QUEUE = new ArrayDeque<>();
    private static final Map<UUID, Deque<Job>> HISTORY = new HashMap<>();

    /** Finished chunks waiting for their light to settle, and the tick each is due. */
    private record Resend(ServerLevel level, ChunkPos chunk, long due) {
    }

    private static final Deque<Resend> RESEND = new ArrayDeque<>();
    private static final int SETTLE_TICKS = 20, RESENDS_PER_TICK = 4;

    private BuildingPlacer() {
    }

    /**
     * Queues a building with its origin (the west door's threshold) at {@code base}.
     *
     * <p>Air is written only in columns the building occupies, and only from the threshold up, so
     * the nave is cleared of whatever stood there (grass, trees, a hillside) while the ground round
     * the towers and buttresses, and under eaves and overhangs, is left alone. {@code minecraft:structure_void} is never written. Invalid states are skipped
     * and counted.
     *
     * <p>With {@code fit}, columns that end in the air over a slope or a hollow get a foundation down
     * to the ground (see {@link Foundations}). Where that is is read from the level when the time
     * comes, so it is the ground left by whatever was queued before. The caller decides whether the
     * type of building suits it.
     *
     * @return number of block states that could not be parsed (0 normally)
     */
    public static int enqueue(ServerLevel level, BlockVolume v, BlockPos base, boolean fit, UUID owner, Consumer<Integer> onDone) {
        List<Edit> edits = new ArrayList<>(v.blockCount());
        BlockState[] states = new BlockState[v.palette().size()];
        int invalid = 0;
        for (int i = 1; i < states.length; i++) {
            if (v.palette().get(i).equals(STRUCTURE_VOID)) {
                continue;
            }
            states[i] = McBlocks.parse(v.palette().get(i));
            if (states[i] == null) {
                invalid++;
            }
        }
        int voidId = v.palette().indexOf(STRUCTURE_VOID);
        int minY = level.getMinY(), maxY = level.getMaxY();
        BlockState air = Blocks.AIR.defaultBlockState();
        boolean[] occupied = new boolean[v.width * v.length];
        v.forEachBlock((x, y, z, s) -> {
            if (v.idAt(x, y, z) != voidId) {
                occupied[z * v.width + x] = true;
            }
        });
        // Bottom-up, which also makes a partially placed building look sensible.
        for (int y = 0; y < v.height; y++) {
            for (int z = 0; z < v.length; z++) {
                for (int x = 0; x < v.width; x++) {
                    int id = v.idAt(x, y, z);
                    // Implicit air clears the building's columns from the threshold up. Below
                    // it only explicit cells (excavation is cave_air) are written, so eaves,
                    // crowns and galleries do not cut a trench in the ground beneath them.
                    if (id == voidId || id == 0 && (!occupied[z * v.width + x] || y < v.originY)) {
                        continue;
                    }
                    BlockState st = id == 0 ? air : states[id];
                    BlockPos p = base.offset(x - v.originX, y - v.originY, z - v.originZ);
                    if (st != null && p.getY() >= minY && p.getY() <= maxY) {
                        edits.add(new Edit(p, st, null));
                    }
                }
            }
        }
        QUEUE.add(new Job(level, edits, fit ? new Footings(base.immutable(), Foundations.of(v)) : Footings.NONE, owner, false, onDone));
        return invalid;
    }

    /** Reverts the owner's most recent placement. Returns false if there is nothing to undo. */
    public static boolean undo(UUID owner, Consumer<Integer> onDone) {
        Deque<Job> h = HISTORY.get(owner);
        if (h == null || h.isEmpty()) {
            return false;
        }
        Job last = h.pop();
        List<Edit> restore = new ArrayList<>(last.previous);
        java.util.Collections.reverse(restore);
        QUEUE.add(new Job(last.level, restore, Footings.NONE, owner, true, onDone));
        return true;
    }

    public static boolean busy() {
        return !QUEUE.isEmpty();
    }

    /** Called at the end of every server tick. */
    public static void tick(MinecraftServer server) {
        for (int i = 0; i < RESENDS_PER_TICK && !RESEND.isEmpty() && RESEND.peek().due <= server.getTickCount(); i++) resend(RESEND.poll());
        int budget = BLOCKS_PER_TICK;
        while (budget > 0 && !QUEUE.isEmpty()) {
            Job job = QUEUE.peek();
            // Foundations are worked out as the building's own blocks run out, and join them.
            while (job.edits.size() < job.next + budget && job.nextFooting < job.footings.columns.size()) {
                addFoundation(job, job.footings.columns.get(job.nextFooting++));
                budget -= FOOTING_COST;
            }
            int end = Math.min(job.edits.size(), job.next + Math.max(0, budget));
            for (int i = job.next; i < end; i++) {
                Edit e = job.edits.get(i);
                if (!job.isUndo) {
                    BlockEntity held = job.level.getBlockEntity(e.pos);
                    job.previous.add(new Edit(e.pos, job.level.getBlockState(e.pos), held == null ? null : held.saveWithFullMetadata(job.level.registryAccess())));
                }
                job.level.setBlock(e.pos, e.state, FLAGS);
                if (e.entity != null) {
                    BlockEntity held = BlockEntity.loadStatic(e.pos, e.state, e.entity, job.level.registryAccess());
                    if (held != null) job.level.setBlockEntity(held);
                }
            }
            budget -= end - job.next;
            job.next = end;
            if (job.next >= job.edits.size() && job.nextFooting >= job.footings.columns.size()) {
                QUEUE.poll();
                Set<Long> chunks = new LinkedHashSet<>();
                for (Edit e : job.edits) {
                    if (chunks.add((long) (e.pos.getX() >> 4) << 32 | (e.pos.getZ() >> 4) & 0xFFFFFFFFL)) {
                        RESEND.add(new Resend(job.level, new ChunkPos(e.pos.getX() >> 4, e.pos.getZ() >> 4), server.getTickCount() + SETTLE_TICKS));
                    }
                }
                if (!job.isUndo) {
                    Deque<Job> h = HISTORY.computeIfAbsent(job.owner, k -> new ArrayDeque<>());
                    h.push(job);
                    while (h.size() > UNDO_DEPTH) {
                        h.removeLast();
                    }
                }
                if (job.onDone != null) {
                    job.onDone.accept(job.edits.size());
                }
            }
        }
    }

    private static void addFoundation(Job job, Foundations.Footing f) {
        BlockState state = McBlocks.parse(f.block());
        BlockPos foot = job.footings.base.offset(f.x(), f.y(), f.z());
        BlockPos.MutableBlockPos p = foot.mutable();
        int depth = Foundations.depth(foot.getY(), y -> bearsWeight(job.level, p.setY(y)));
        for (int d = depth; state != null && d > 0; d--) job.edits.add(new Edit(foot.below(d), state, null));
    }

    /** Terrain or anything else as broad as the block it is in, but not trees, plants, snow, water or chests. */
    private static boolean bearsWeight(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.isAir() || s.canBeReplaced() || s.is(Blocks.SNOW) || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS) || s.hasBlockEntity()) return false;
        VoxelShape shape = s.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.min(Direction.Axis.X) <= 0 && shape.max(Direction.Axis.X) >= 1
                && shape.min(Direction.Axis.Z) <= 0 && shape.max(Direction.Axis.Z) >= 1;
    }

    /**
     * Sends a whole chunk again. A client that first hears of a section through single block changes can keep it
     * unlit, or miss it: the tops of tall buildings then show black, or not at all, until the player rejoins.
     */
    private static void resend(Resend r) {
        LevelChunk chunk = r.level.getChunkSource().getChunkNow(r.chunk.x(), r.chunk.z());
        if (chunk == null) return;
        for (ServerPlayer p : r.level.getChunkSource().chunkMap.getPlayers(r.chunk, false)) {
            p.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, r.level.getLightEngine(), null, null));
        }
    }

    /** Drops queued work and history (server stopping). */
    public static void clear() {
        QUEUE.clear();
        RESEND.clear();
        HISTORY.clear();
    }
}
