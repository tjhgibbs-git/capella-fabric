package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    private final Cells all;
    /** Ground and water level of every wet column. */
    private final Map<Long, int[]> wet = new HashMap<>();
    private final Map<Integer, BlockState> states = new HashMap<>();
    private final Set<Long> reached = new HashSet<>();

    private Sea(Cells all) {
        this.all = all;
    }

    /** @param afloat what the harbour buildings are made of */
    static void settle(Cells all, List<Ground> grounds, List<Cells> afloat) {
        Sea sea = new Sea(all);
        for (Ground g : grounds) if (g != null) for (int z = g.z0; z < g.z0 + g.l; z++) for (int x = g.x0; x < g.x0 + g.w; x++) {
            if (g.water(x, z) > g.y(x, z)) sea.wet.put(Ground.cell(x, 0, z), new int[]{g.y(x, z), g.water(x, z)});
        }
        if (!sea.wet.isEmpty()) sea.rise();
        for (Cells c : afloat) sea.dry(c);
    }

    private boolean natural(int x, int y, int z) {
        int[] c = wet.get(Ground.cell(x, 0, z));
        return c != null && y > c[0] && y <= c[1];
    }

    private void rise() {
        int top = Integer.MIN_VALUE;
        for (int[] c : wet.values()) top = Math.max(top, c[1]);
        int highest = top;
        ArrayDeque<int[]> q = new ArrayDeque<>();
        List<int[]> shore = new ArrayList<>();
        all.forEach((x, y, z, id) -> {
            if (y > highest) return;
            for (int[] d : SIDES) if (natural(x + d[0], y + d[1], z + d[2]) && all.get(x + d[0], y + d[1], z + d[2]) == 0) {
                shore.add(new int[]{x, y, z, wet.get(Ground.cell(x + d[0], 0, z + d[2]))[1]});
                break;
            }
        });
        for (int[] c : shore) enter(c[0], c[1], c[2], c[3], q);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : SIDES) enter(c[0] + d[0], c[1] + d[1], c[2] + d[2], c[3], q);
        }
    }

    private void enter(int x, int y, int z, int level, ArrayDeque<int[]> q) {
        int id = y > level ? 0 : all.get(x, y, z);
        if (id == 0 || reached.contains(Ground.cell(x, y, z))) return;
        if (room(x, y, z)) return;
        BlockState s = state(id);
        if (Blockstates.isAir(s)) all.set(x, y, z, natural(x, y, z) ? 0 : WATER);
        else {
            if (!Blockstates.isWaterloggable(s) || holds(s)) return;
            for (int[] d : SIDES) if (y + d[1] <= level && room(x + d[0], y + d[1], z + d[2])) return;
            all.set(x, y, z, StateIds.of(Blockstates.waterlog(s).key()));
        }
        reached.add(Ground.cell(x, y, z));
        q.add(new int[]{x, y, z, level});
    }

    /** Air that a building keeps for itself. */
    private boolean room(int x, int y, int z) {
        int id = all.get(x, y, z);
        return id != 0 && all.prio(x, y, z) >= Layer.room(0) && Blockstates.isAir(state(id));
    }

    private void dry(Cells c) {
        c.forEach((x, y, z, id) -> {
            if (all.get(x, y, z) != id || reached.contains(Ground.cell(x, y, z))) return;
            BlockState s = state(id);
            if ("true".equals(s.prop("waterlogged"))) all.set(x, y, z, StateIds.of(Blockstates.withProp(s, "waterlogged", "false").key()));
        });
    }

    private BlockState state(int id) {
        return states.computeIfAbsent(id, i -> Blockstates.parseState(StateIds.name(i)));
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
