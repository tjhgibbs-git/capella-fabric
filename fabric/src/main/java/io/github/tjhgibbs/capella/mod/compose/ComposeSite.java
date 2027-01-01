package io.github.tjhgibbs.capella.mod.compose;

import io.github.tjhgibbs.capella.core.compose.Cells;
import io.github.tjhgibbs.capella.core.compose.Composer;
import io.github.tjhgibbs.capella.core.compose.Ground;
import io.github.tjhgibbs.capella.core.compose.Project;
import io.github.tjhgibbs.capella.core.compose.StateIds;
import io.github.tjhgibbs.capella.mod.CapellaMod;
import io.github.tjhgibbs.capella.mod.McBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluids;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * One project standing in one level: what it has put in the world, and what was there before. Everything it does
 * to the world goes through {@link #work}, which moves the world from {@link #applied} to the latest
 * {@link #target} cell by cell and touches nothing that is the same in both. So a cell the player changes by hand
 * stays changed until the design itself wants something different there, and a cell the design lets go of gets
 * its original block back. Server thread only, except {@link #ground} and {@link #composer}.
 */
final class ComposeSite {
    /** Time spent placing blocks in one tick. */
    private static final long BUDGET_NANOS = 22_000_000;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS
            | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS | Block.UPDATE_SKIP_ON_PLACE;
    private static final int UNDO_DEPTH = 100;

    final ServerLevel level;
    Project project;
    final Composer composer = new Composer();
    Composer.Result result;
    final Deque<String> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    /** Bumped by each edit; a composition for an older revision is dropped. */
    int revision;
    boolean composing, deleting;
    /** Times in a row the land has been slow to load. */
    int waits;
    private final Path folder;

    private Cells applied = new Cells();
    private final Long2IntOpenHashMap originals = new Long2IntOpenHashMap();
    private final Long2ObjectOpenHashMap<CompoundTag> originalEntities = new Long2ObjectOpenHashMap<>();
    private final Map<Long, Ground> land = new ConcurrentHashMap<>();

    private Cells target;
    private List<Long> todo = List.of();
    private int next, cell;
    private long placed;

    ComposeSite(ServerLevel level, Project project, Path folder) {
        this.level = level;
        this.project = project;
        this.folder = folder;
        load();
    }

    // ---- The land --------------------------------------------------------------------------------

    /** The land as it was, chunk by chunk, read on the server thread and kept. */
    Ground.Source ground() {
        return (x0, z0, x1, z1) -> {
            List<int[]> missing = new ArrayList<>();
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
                if (!land.containsKey(chunk(cx, cz))) missing.add(new int[]{cx, cz});
            }
            for (int i = 0; i < missing.size(); i += 8) {
                List<int[]> some = missing.subList(i, Math.min(missing.size(), i + 8));
                Runnable read = () -> {
                    for (int[] c : some) land.computeIfAbsent(chunk(c[0], c[1]), k -> read(c[0], c[1]));
                };
                if (level.getServer().isSameThread()) read.run();
                else CompletableFuture.runAsync(read, level.getServer()).orTimeout(60, TimeUnit.SECONDS).join();
            }
            Ground out = new Ground(x0, z0, x1, z1);
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                Ground c = land.get(chunk(x >> 4, z >> 4));
                out.set(x, z, c.y(x, z), c.top(x, z), c.surface(x, z), c.soil(x, z), c.rock(x, z));
                out.flood(x, z, c.water(x, z), c.bed(x, z));
            }
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) out.trees.putAll(land.get(chunk(cx, cz)).trees);
            return out;
        };
    }

    private static long chunk(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    private Ground read(int cx, int cz) {
        ChunkAccess chunk = level.getChunk(cx, cz);
        Ground g = new Ground(cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int min = level.getMinY();
        // What was there may have stood higher than what is there now.
        int[] tops = new int[256];
        Arrays.fill(tops, min);
        for (long k : originals.keySet()) {
            int x = BlockPos.getX(k), z = BlockPos.getZ(k);
            if (x >> 4 == cx && z >> 4 == cz) tops[(z & 15) << 4 | x & 15] = Math.max(tops[(z & 15) << 4 | x & 15], BlockPos.getY(k));
        }
        for (int z = cz << 4; z < (cz << 4) + 16; z++) for (int x = cx << 4; x < (cx << 4) + 16; x++) {
            int y = Math.max(chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), tops[(z & 15) << 4 | x & 15]), plant = min, water = Ground.DRY;
            for (; y > min; y--) {
                BlockState s = original(chunk, p.set(x, y, z));
                if (s.isAir() || s.is(Blocks.BARRIER) || s.is(Blocks.LIGHT)) continue;
                boolean log = s.is(BlockTags.LOGS), leaves = s.is(BlockTags.LEAVES);
                if (log || leaves) g.trees.put(Ground.cell(x, y, z), log ? Ground.LOG : Ground.LEAVES);
                boolean fluid = !s.getFluidState().isEmpty() && s.getBlock() == s.getFluidState().createLegacyBlock().getBlock();
                if (ground(s)) break;
                // Still water, whether or not something grows in it.
                if (still(s)) water = Math.max(water, y);
                if (!fluid) plant = Math.max(plant, y);
            }
            String surface = name(original(chunk, p.set(x, y, z)), "minecraft:stone");
            g.set(x, z, y, plant, surface, name(original(chunk, p.set(x, y - 2, z)), surface), name(original(chunk, p.set(x, y - 6, z)), "minecraft:stone"));
            int bed = y;
            if (water == Ground.DRY) {
                // Under ice, or anything one block thick such as a pier, the water goes on.
                int k = y;
                while (k > min && original(chunk, p.set(x, k, z)).is(BlockTags.ICE)) k--;
                boolean ice = k < y;
                if (!ice) k--;
                if (k > min && still(original(chunk, p.set(x, k, z)))) {
                    water = ice ? k + 1 : k;
                    for (bed = k; bed > min && !ground(original(chunk, p.set(x, bed, z))); ) bed--;
                }
            }
            g.flood(x, z, water, bed);
        }
        return g;
    }

    private static boolean still(BlockState s) {
        return s.getFluidState().isSourceOfType(Fluids.WATER);
    }

    /** Whether a block is land, or as good as: not a plant, a tree or a fluid. */
    private static boolean ground(BlockState s) {
        boolean fluid = !s.getFluidState().isEmpty() && s.getBlock() == s.getFluidState().createLegacyBlock().getBlock();
        return !s.isAir() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !fluid && !s.canBeReplaced() && s.isSolid() && !s.is(Blocks.SNOW) && !s.is(Blocks.BARRIER) && !s.is(Blocks.MUSHROOM_STEM)
                && !s.is(Blocks.RED_MUSHROOM_BLOCK) && !s.is(Blocks.BROWN_MUSHROOM_BLOCK) && !s.is(Blocks.CACTUS) && !s.is(Blocks.BAMBOO);
    }

    /** A block to build land from; anything that is not a plain full block falls back. */
    private static String name(BlockState s, String fallback) {
        return s.isSolidRender() && !s.hasBlockEntity() ? BlockStateParser.serialize(s) : fallback;
    }

    private BlockState original(ChunkAccess chunk, BlockPos p) {
        if (applied.get(p.getX(), p.getY(), p.getZ()) == 0) return chunk.getBlockState(p);
        int id = originals.getOrDefault(p.asLong(), StateIds.AIR);
        BlockState s = McBlocks.parse(StateIds.name(id));
        return s == null ? Blocks.AIR.defaultBlockState() : s;
    }

    /** Reads the land again, for when the player has been shaping it. */
    void forgetLand() {
        land.clear();
        composer.clear();
    }

    // ---- Moving the world to the design ----------------------------------------------------------

    void setTarget(Composer.Result r) {
        result = r;
        target = r.cells();
        Set<Long> keys = new HashSet<>(applied.sections().keySet());
        keys.addAll(target.sections().keySet());
        List<Long> order = new ArrayList<>(keys);
        // Bottom up, so what is half built looks like building work.
        order.sort((a, b) -> Cells.keyY(a) != Cells.keyY(b) ? Integer.compare(Cells.keyY(a), Cells.keyY(b)) : Long.compare(a, b));
        todo = order;
        next = 0;
        cell = 0;
        placed = 0;
    }

    boolean working() {
        return next < todo.size();
    }

    double progress() {
        return todo.isEmpty() ? 1 : (double) next / todo.size();
    }

    /** Places blocks until the tick's time is up. Returns true when it has just finished. */
    boolean work() {
        if (!working()) return false;
        long end = System.nanoTime() + BUDGET_NANOS;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int[] none = new int[4096];
        while (next < todo.size()) {
            long key = todo.get(next);
            Cells.Section was = applied.sections().get(key), will = target.sections().get(key);
            int[] a = was == null ? none : was.ids, b = will == null ? none : will.ids;
            int bx = Cells.keyX(key) << 4, by = Cells.keyY(key) << 4, bz = Cells.keyZ(key) << 4;
            if (by >= level.getMinY() && by <= level.getMaxY()) {
                for (; cell < 4096; cell++) {
                    if (a[cell] == b[cell]) continue;
                    change(p.set(bx + (cell & 15), by + (cell >> 8), bz + (cell >> 4 & 15)), a[cell], b[cell]);
                    if ((++placed & 63) == 0 && System.nanoTime() > end) {
                        cell++;
                        return false;
                    }
                }
            }
            if (will == null) applied.sections().remove(key);
            cell = 0;
            next++;
            if (System.nanoTime() > end) break;
        }
        if (working()) return false;
        // The record of sections emptied along the way is gone; drop any cached pointer to them.
        applied = compact(applied);
        return true;
    }

    private static Cells compact(Cells c) {
        Cells out = new Cells();
        out.sections().putAll(c.sections());
        return out;
    }

    private void change(BlockPos p, int from, int to) {
        long at = p.asLong();
        BlockState state;
        CompoundTag entity = null;
        if (to == 0) {
            state = McBlocks.parse(StateIds.name(originals.getOrDefault(at, StateIds.AIR)));
            originals.remove(at);
            entity = originalEntities.remove(at);
        } else {
            state = McBlocks.parse(StateIds.name(to));
            if (from == 0) {
                BlockState there = level.getBlockState(p);
                if (!there.isAir()) {
                    originals.put(at, StateIds.of(BlockStateParser.serialize(there)));
                    BlockEntity be = there.hasBlockEntity() ? level.getBlockEntity(p) : null;
                    if (be != null) originalEntities.put(at, be.saveWithFullMetadata(level.registryAccess()));
                }
            }
        }
        applied.set(p.getX(), p.getY(), p.getZ(), to);
        if (state == null) state = Blocks.AIR.defaultBlockState();
        level.setBlock(p, state, FLAGS);
        if (entity != null) {
            BlockEntity be = BlockEntity.loadStatic(p.immutable(), state, entity, level.registryAccess());
            if (be != null) level.setBlockEntity(be);
        }
    }

    // ---- History ---------------------------------------------------------------------------------

    /** Records the project as it is, before an edit. */
    void remember() {
        undo.push(project.toJson());
        while (undo.size() > UNDO_DEPTH) undo.removeLast();
        redo.clear();
    }

    boolean step(Deque<String> from, Deque<String> to) {
        if (from.isEmpty()) return false;
        to.push(project.toJson());
        Project back = Project.fromJson(from.pop());
        // Ids never go backwards, or a redone piece could take another's place.
        back.nextId = Math.max(back.nextId, project.nextId);
        back.name = project.name;
        project = back;
        return true;
    }

    // ---- Files -----------------------------------------------------------------------------------

    private Path data() {
        return folder.resolve(project.id + ".dat");
    }

    static Path json(Path folder, String id) {
        return folder.resolve(id + ".json");
    }

    void saveProject() {
        try {
            Files.createDirectories(folder);
            Path tmp = folder.resolve(project.id + ".json.tmp");
            Files.writeString(tmp, project.toJson());
            Files.move(tmp, json(folder, project.id), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            CapellaMod.LOG.error("Could not save the project {}", project.name, e);
        }
    }

    /** Copies what must be saved, for writing on another thread. */
    Runnable saveWorld() {
        java.util.HashMap<Integer, Integer> ids = new java.util.HashMap<>();
        ListTag palette = new ListTag();
        java.util.function.IntUnaryOperator pal = id -> ids.computeIfAbsent(id, i -> {
            palette.add(StringTag.valueOf(StateIds.name(i)));
            return palette.size() - 1;
        });
        pal.applyAsInt(0);
        long[] keys = new long[applied.sections().size()];
        int[] cells = new int[keys.length * 4096];
        int i = 0;
        for (Map.Entry<Long, Cells.Section> e : applied.sections().entrySet()) {
            keys[i] = e.getKey();
            int[] from = e.getValue().ids;
            int last = -1, lastTo = 0;
            for (int c = 0; c < 4096; c++) {
                if (from[c] != last) {
                    last = from[c];
                    lastTo = pal.applyAsInt(last);
                }
                cells[i * 4096 + c] = lastTo;
            }
            i++;
        }
        long[] at = new long[originals.size()];
        int[] was = new int[at.length];
        int n = 0;
        for (Long2IntOpenHashMap.Entry e : originals.long2IntEntrySet()) {
            at[n] = e.getLongKey();
            was[n++] = pal.applyAsInt(e.getIntValue());
        }
        ListTag entities = new ListTag();
        originalEntities.forEach((p, tag) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("at", p);
            c.put("tag", tag);
            entities.add(c);
        });
        CompoundTag root = new CompoundTag();
        root.put("palette", palette);
        root.putLongArray("sections", keys);
        root.putIntArray("cells", cells);
        root.putLongArray("at", at);
        root.putIntArray("was", was);
        root.put("entities", entities);
        Path to = data(), tmp = folder.resolve(project.id + ".dat.tmp");
        return () -> {
            try {
                Files.createDirectories(folder);
                NbtIo.writeCompressed(root, tmp);
                Files.move(tmp, to, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                CapellaMod.LOG.error("Could not save the land under a project", e);
            }
        };
    }

    private void load() {
        if (!Files.exists(data())) return;
        try {
            CompoundTag root = NbtIo.readCompressed(data(), NbtAccounter.unlimitedHeap());
            ListTag palette = root.getListOrEmpty("palette");
            int[] ids = new int[palette.size()];
            for (int i = 0; i < ids.length; i++) ids[i] = StateIds.of(palette.getStringOr(i, "minecraft:air"));
            long[] keys = root.getLongArray("sections").orElse(new long[0]);
            int[] cells = root.getIntArray("cells").orElse(new int[0]);
            for (int i = 0; i < keys.length; i++) {
                Cells.Section s = new Cells.Section();
                for (int c = 0; c < 4096; c++) s.ids[c] = ids[cells[i * 4096 + c]];
                applied.sections().put(keys[i], s);
            }
            long[] at = root.getLongArray("at").orElse(new long[0]);
            int[] was = root.getIntArray("was").orElse(new int[0]);
            for (int i = 0; i < at.length; i++) originals.put(at[i], ids[was[i]]);
            for (var t : root.getListOrEmpty("entities")) {
                CompoundTag c = (CompoundTag) t;
                originalEntities.put(c.getLongOr("at", 0), c.getCompoundOrEmpty("tag"));
            }
        } catch (IOException | RuntimeException e) {
            throw new IllegalStateException("The land under project " + project.name + " could not be read", e);
        }
    }

    void deleteFiles() {
        for (Path p : List.of(json(folder, project.id), data())) {
            try {
                Files.deleteIfExists(p);
            } catch (IOException e) {
                CapellaMod.LOG.warn("Could not delete {}", p, e);
            }
        }
    }

    /** Blocks the project has a say over, for tests and the status line. */
    int appliedCount() {
        return applied.count();
    }

    int originalCount() {
        return originals.size();
    }
}
