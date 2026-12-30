package io.github.tjhgibbs.capella.core.compose;

import java.util.HashMap;
import java.util.Map;

/**
 * Sparse world-space blocks in 16-cubed sections. A cell holds a {@link StateIds} id (0 = the project has no
 * say here, 1 = air) and the priority it was written with: a write only lands on a cell of equal or lower
 * priority. That one rule is how pieces, their ground and their links join: see {@link Layer}.
 */
public final class Cells {
    public static final class Section {
        public final int[] ids = new int[4096];
        final byte[] prio = new byte[4096];
    }

    private final Map<Long, Section> sections = new HashMap<>();
    private long lastKey = Long.MIN_VALUE;
    private Section last;

    public static long key(int sx, int sy, int sz) {
        return ((long) (sx & 0x3FFFFF) << 42) | ((long) (sy & 0xFFFFF) << 22) | (sz & 0x3FFFFF);
    }

    public static int keyX(long k) {
        return (int) (k >> 42);
    }

    public static int keyY(long k) {
        return (int) (k << 22 >> 44);
    }

    public static int keyZ(long k) {
        return (int) (k << 42 >> 42);
    }

    public static int index(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | x & 15;
    }

    public Map<Long, Section> sections() {
        return sections;
    }

    private Section section(int x, int y, int z, boolean create) {
        long k = key(x >> 4, y >> 4, z >> 4);
        if (k == lastKey && last != null) return last;
        Section s = create ? sections.computeIfAbsent(k, q -> new Section()) : sections.get(k);
        if (s != null) {
            lastKey = k;
            last = s;
        }
        return s;
    }

    public int get(int x, int y, int z) {
        long k = key(x >> 4, y >> 4, z >> 4);
        Section s = sections.get(k);
        return s == null ? 0 : s.ids[index(x, y, z)];
    }

    int prio(int x, int y, int z) {
        Section s = sections.get(key(x >> 4, y >> 4, z >> 4));
        return s == null ? 0 : s.prio[index(x, y, z)];
    }

    public void put(int x, int y, int z, int id, int prio) {
        Section s = section(x, y, z, true);
        int i = index(x, y, z);
        if (prio >= s.prio[i]) {
            s.ids[i] = id;
            s.prio[i] = (byte) prio;
        }
    }

    public void put(int x, int y, int z, String state, int prio) {
        put(x, y, z, StateIds.of(state), prio);
    }

    /** Puts a block where there is nothing so far but air, however firmly kept clear, and gives the cell that priority. */
    void hang(int x, int y, int z, String state, int prio) {
        if (get(x, y, z) > StateIds.AIR) return;
        Section s = section(x, y, z, true);
        s.ids[index(x, y, z)] = StateIds.of(state);
        s.prio[index(x, y, z)] = (byte) prio;
    }

    /** Replaces a cell whatever its priority; for the record of what stands in the world. */
    public void set(int x, int y, int z, int id) {
        section(x, y, z, true).ids[index(x, y, z)] = id;
    }

    /** Overlays {@code other}, cell by cell, by the same priority rule. */
    public void merge(Cells other) {
        for (Map.Entry<Long, Section> e : other.sections.entrySet()) {
            Section from = e.getValue(), to = sections.computeIfAbsent(e.getKey(), k -> new Section());
            for (int i = 0; i < 4096; i++) {
                if (from.ids[i] != 0 && from.prio[i] >= to.prio[i]) {
                    to.ids[i] = from.ids[i];
                    to.prio[i] = from.prio[i];
                }
            }
        }
    }

    public int count() {
        int n = 0;
        for (Section s : sections.values()) for (int id : s.ids) if (id != 0) n++;
        return n;
    }

    public interface Visitor {
        void visit(int x, int y, int z, int id);
    }

    public void forEach(Visitor v) {
        for (Map.Entry<Long, Section> e : sections.entrySet()) {
            int bx = keyX(e.getKey()) << 4, by = keyY(e.getKey()) << 4, bz = keyZ(e.getKey()) << 4;
            int[] ids = e.getValue().ids;
            for (int i = 0; i < 4096; i++) {
                if (ids[i] != 0) v.visit(bx + (i & 15), by + (i >> 8), bz + (i >> 4 & 15), ids[i]);
            }
        }
    }
}
