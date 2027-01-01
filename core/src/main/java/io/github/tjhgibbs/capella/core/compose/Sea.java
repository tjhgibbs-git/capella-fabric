package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lets the water that is really there into what a project puts in it. A building is made without knowing where it will
 * stand: a house knows of no water at all, and a jetty of a sea that is everywhere and always at the same level. So
 * once everything is in place, water comes in from the cells the project leaves alone, up to its own level and no further.
 * Shaped blocks it reaches are waterlogged, and cells only cleared for room are given back to it. Rooms stay dry,
 * and so does any shaped block with a room behind it, which would leak. What a harbour building thought was under water
 * and is not, dries.
 */
final class Sea {
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
    private static final int WATER = StateIds.of("minecraft:water[level=0]");
    /** What a block is to the water. */
    private static final byte AIR = 1, SHAPED = 2, FULL = 3;

    private final Cells all;
    /** By chunk, the bed and then the water level of its 256 columns; {@link Ground#DRY} for a level where there is none. */
    private final Map<Long, int[]> wet = new HashMap<>();
    private int highest = Integer.MIN_VALUE;
    /** Cells the water has come to, by section. */
    private final Map<Long, long[]> reached = new HashMap<>();
    private byte[] kinds = new byte[256];
    // The last of each looked up: neighbours are mostly in the same one.
    private long sectionKey = Long.MIN_VALUE, chunkKey = Long.MIN_VALUE;
    private Cells.Section section;
    private int[] chunk;
    /** Cells to go on from: x, y, z, level. */
    private int[] todo = new int[1024];
    private int n;

    private Sea(Cells all) {
        this.all = all;
    }

    /** @param afloat what the harbour buildings are made of */
    static void settle(Cells all, List<Ground> grounds, List<Cells> afloat) {
        Sea sea = new Sea(all);
        for (Ground g : grounds) if (g != null) sea.add(g);
        if (!sea.wet.isEmpty()) sea.rise();
        for (Cells c : afloat) sea.dry(c);
    }

    private void add(Ground g) {
        for (int z = g.z0; z < g.z0 + g.l; z++) for (int x = g.x0; x < g.x0 + g.w; x++) {
            int level = g.water(x, z), bed = g.bed(x, z);
            if (level == Ground.DRY || level <= bed) continue;
            int[] c = wet.computeIfAbsent(chunk(x >> 4, z >> 4), k -> {
                int[] fresh = new int[512];
                Arrays.fill(fresh, 256, 512, Ground.DRY);
                return fresh;
            });
            int i = (z & 15) << 4 | x & 15;
            c[i] = bed;
            c[256 + i] = level;
            highest = Math.max(highest, level);
        }
    }

    private static long chunk(int cx, int cz) {
        return (long) cx << 32 | cz & 0xFFFFFFFFL;
    }

    /** The level of the water that was in this cell before the project, or {@link Ground#DRY}. */
    private int natural(int x, int y, int z) {
        long k = chunk(x >> 4, z >> 4);
        if (k != chunkKey) {
            chunkKey = k;
            chunk = wet.get(k);
        }
        if (chunk == null) return Ground.DRY;
        int i = (z & 15) << 4 | x & 15, level = chunk[256 + i];
        return y <= level && y > chunk[i] ? level : Ground.DRY;
    }

    private int id(int x, int y, int z) {
        Cells.Section s = section(x, y, z);
        return s == null ? 0 : s.ids[Cells.index(x, y, z)];
    }

    private Cells.Section section(int x, int y, int z) {
        long k = Cells.key(x >> 4, y >> 4, z >> 4);
        if (k != sectionKey) {
            sectionKey = k;
            section = all.sections().get(k);
        }
        return section;
    }

    private void rise() {
        List<int[]> shore = new ArrayList<>();
        for (Map.Entry<Long, Cells.Section> e : all.sections().entrySet()) {
            int sx = Cells.keyX(e.getKey()), sy = Cells.keyY(e.getKey()), sz = Cells.keyZ(e.getKey());
            if (sy << 4 > highest) continue;
            if (!wet.containsKey(chunk(sx, sz)) && !wet.containsKey(chunk(sx - 1, sz)) && !wet.containsKey(chunk(sx + 1, sz))
                    && !wet.containsKey(chunk(sx, sz - 1)) && !wet.containsKey(chunk(sx, sz + 1))) continue;
            int[] ids = e.getValue().ids;
            for (int i = 0; i < 4096; i++) {
                if (ids[i] == 0) continue;
                int x = (sx << 4) + (i & 15), y = (sy << 4) + (i >> 8), z = (sz << 4) + (i >> 4 & 15);
                if (y > highest) break;
                if (kind(ids[i]) == FULL) continue;
                int level = Ground.DRY;
                for (int[] d : SIDES) {
                    if (id(x + d[0], y + d[1], z + d[2]) == 0) level = Math.max(level, natural(x + d[0], y + d[1], z + d[2]));
                }
                if (level != Ground.DRY) shore.add(new int[]{x, y, z, level});
            }
        }
        // From the highest water down, each as far as it goes: a lower one has nothing to add where a higher has been.
        shore.sort((a, b) -> Integer.compare(b[3], a[3]));
        for (int[] c : shore) {
            enter(c[0], c[1], c[2], c[3]);
            while (n > 0) {
                n -= 4;
                int x = todo[n], y = todo[n + 1], z = todo[n + 2], level = todo[n + 3];
                for (int[] d : SIDES) enter(x + d[0], y + d[1], z + d[2], level);
            }
        }
    }

    private void enter(int x, int y, int z, int level) {
        if (y > level) return;
        Cells.Section s = section(x, y, z);
        int i = Cells.index(x, y, z), id = s == null ? 0 : s.ids[i];
        if (id == 0) return;
        byte kind = kind(id);
        if (kind == FULL || kind == AIR && s.prio[i] >= Layer.room(0)) return;
        long[] been = reached.computeIfAbsent(Cells.key(x >> 4, y >> 4, z >> 4), k -> new long[64]);
        if ((been[i >> 6] >> i & 1) != 0) return;
        if (kind == AIR) s.ids[i] = natural(x, y, z) != Ground.DRY ? 0 : WATER;
        else {
            for (int[] d : SIDES) if (y + d[1] <= level && room(x + d[0], y + d[1], z + d[2])) return;
            s.ids[i] = StateIds.of(Blockstates.waterlog(Blockstates.parseState(StateIds.name(id))).key());
        }
        been[i >> 6] |= 1L << i;
        if (n + 4 > todo.length) todo = Arrays.copyOf(todo, todo.length * 2);
        todo[n++] = x;
        todo[n++] = y;
        todo[n++] = z;
        todo[n++] = level;
    }

    /** Air that a building keeps for itself. */
    private boolean room(int x, int y, int z) {
        Cells.Section s = section(x, y, z);
        int i = Cells.index(x, y, z);
        return s != null && s.ids[i] != 0 && s.prio[i] >= Layer.room(0) && kind(s.ids[i]) == AIR;
    }

    private void dry(Cells c) {
        Map<Integer, Integer> dried = new HashMap<>();
        for (Map.Entry<Long, Cells.Section> e : c.sections().entrySet()) {
            Cells.Section s = all.sections().get(e.getKey());
            if (s == null) continue;
            long[] been = reached.get(e.getKey());
            int[] ids = e.getValue().ids;
            for (int i = 0; i < 4096; i++) {
                int id = ids[i];
                if (id == 0 || kind(id) != SHAPED || s.ids[i] != id || been != null && (been[i >> 6] >> i & 1) != 0) continue;
                s.ids[i] = dried.computeIfAbsent(id, k -> {
                    BlockState b = Blockstates.parseState(StateIds.name(k));
                    return "true".equals(b.prop("waterlogged")) ? StateIds.of(Blockstates.withProp(b, "waterlogged", "false").key()) : k;
                });
            }
        }
    }

    private byte kind(int id) {
        if (id >= kinds.length) kinds = Arrays.copyOf(kinds, Math.max(id + 1, kinds.length * 2));
        if (kinds[id] == 0) {
            BlockState s = Blockstates.parseState(StateIds.name(id));
            kinds[id] = Blockstates.isAir(s) ? AIR : holds(s) ? FULL : SHAPED;
        }
        return kinds[id];
    }

    static boolean holds(String state) {
        return holds(Blockstates.parseState(state));
    }

    /** Whether a block fills its cell, so that no water gets in. */
    private static boolean holds(BlockState s) {
        if (Blockstates.isAir(s)) return false;
        if (s.name.endsWith("_slab") && "double".equals(s.prop("type"))) return true;
        return !Blockstates.isWaterloggable(s);
    }
}
