package io.github.tjhgibbs.capella.core.detail;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.Params.Floodlights;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lights a finished building from outside, the way a real one is: from its ledges, up the wall behind. Reads the
 * placed blocks, so it works on any building. A place for a lamp is open air that can be reached from outside,
 * stands on something, and has a wall going up beside it.
 */
public final class Floodlight {
    /** Blocks between lamps, on the level and up and down: near enough to overlap, far enough to leave shadow. */
    public static final int APART = 8, STOREY = 11;
    /** Wall wanted behind a lamp. */
    private static final int RISE = 5;

    private Floodlight() {
    }

    /** The light itself, or null for none. Never the full 15: pools of light with dusk between them show off relief. */
    public static String state(Floodlights kind) {
        return switch (kind) {
            case NONE, ACCENTS -> null;
            case LANTERNS -> "minecraft:lantern[hanging=false,waterlogged=false]";
            case HIDDEN -> "minecraft:light[level=13,waterlogged=false]";
        };
    }

    static boolean apply(Volume v, Floodlights kind) {
        if (kind == Floodlights.NONE) return false;
        boolean accents = kind == Floodlights.ACCENTS;
        int apart = accents ? APART * 3 / 2 : APART;
        int sx = v.sizeX, sy = v.sizeY, sz = v.sizeZ, n = v.paletteSize();
        boolean[] full = new boolean[n], stands = new boolean[n], any = new boolean[n], hood = new boolean[n];
        for (int id = 1; id < n; id++) {
            BlockState s = v.stateOfId(id);
            String b = s.name;
            if (b.equals("minecraft:air") || b.equals("minecraft:cave_air") || b.equals("minecraft:structure_void")) continue;
            any[id] = true;
            boolean thin = b.endsWith("_pane") || b.endsWith("_wall") || b.endsWith("_fence") || b.endsWith("lantern") || b.endsWith("_chain")
                    || b.endsWith("rod") || b.endsWith("candle") || b.endsWith("_door") || b.endsWith("trapdoor") || b.endsWith("carpet");
            hood[id] = b.endsWith("_stairs") && "top".equals(s.prop("half"));
            full[id] = !thin && !b.endsWith("_slab") && !b.endsWith("_stairs") && !b.endsWith("glass");
            stands[id] = full[id] || b.endsWith("_wall") || b.endsWith("_stairs") && "top".equals(s.prop("half")) || b.endsWith("_slab") && "top".equals(s.prop("type"));
        }
        // Air joined to the outside.
        int layer = sx * sz;
        boolean[] out = new boolean[layer * sy];
        int[] stack = new int[1024];
        int top = 0;
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            if (x > 0 && z > 0 && x < sx - 1 && z < sz - 1 && y < sy - 1) continue;
            int i = y * layer + z * sx + x;
            if (any[v.idAt(v.minX + x, v.minY + y, v.minZ + z)]) continue;
            out[i] = true;
            if (top == stack.length) stack = java.util.Arrays.copyOf(stack, top * 2);
            stack[top++] = i;
        }
        while (top > 0) {
            int i = stack[--top], y = i / layer, z = i % layer / sx, x = i % sx;
            for (int d = 0; d < 6; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0), nz = z + (d == 4 ? 1 : d == 5 ? -1 : 0);
                if (nx < 0 || ny < 0 || nz < 0 || nx >= sx || ny >= sy || nz >= sz) continue;
                int o = ny * layer + nz * sx + nx;
                if (out[o] || any[v.idAt(v.minX + nx, v.minY + ny, v.minZ + nz)]) continue;
                out[o] = true;
                if (top == stack.length) stack = java.util.Arrays.copyOf(stack, top * 2);
                stack[top++] = o;
            }
        }
        Map<Long, List<int[]>> placed = new HashMap<>();
        int id = v.intern(kind != Floodlights.LANTERNS ? new BlockState("minecraft:light", Map.of("level", "13", "waterlogged", "false"))
                : new BlockState("minecraft:lantern", Map.of("hanging", "false", "waterlogged", "false")));
        boolean changed = false;
        for (int y = Math.max(0, -v.minY); y < sy - 1; y++) for (int z = 1; z < sz - 1; z++) for (int x = 1; x < sx - 1; x++) {
            int i = y * layer + z * sx + x, wx = v.minX + x, wy = v.minY + y, wz = v.minZ + z;
            if (!out[i]) continue;
            if (accents) {
                // Only under a moulding, against a wall.
                int over = v.idAt(wx, wy + 1, wz);
                if (over >= n || !hood[over]) continue;
            } else if (!out[i + layer]) continue;
            int below = v.idAt(wx, wy - 1, wz);
            boolean footing = accents || below < n && (kind == Floodlights.HIDDEN ? any[below] || wy == 0 : stands[below]);
            if (!footing) continue;
            boolean wall = false;
            for (int d = 0; d < 4 && !wall; d++) {
                if (accents && wy < RISE) break;
                int dx = d == 0 ? 1 : d == 1 ? -1 : 0, dz = d == 2 ? 1 : d == 3 ? -1 : 0, solid = 0;
                for (int k = 0; k < RISE; k++) {
                    int o = v.idAt(wx + dx, wy + (accents ? -k : k), wz + dz);
                    if (o < n && full[o]) solid++;
                }
                wall = solid >= RISE - 1;
            }
            if (!wall || near(placed, wx, wy, wz, apart)) continue;
            v.setId(wx, wy, wz, id, RasterPass.DECORATION);
            placed.computeIfAbsent(key(wx, wy, wz), k -> new ArrayList<>()).add(new int[]{wx, wy, wz});
            changed = true;
        }
        return changed;
    }

    private static long key(int x, int y, int z) {
        return (long) Math.floorDiv(x, APART) * 73856093L ^ (long) Math.floorDiv(y, STOREY) * 19349663L ^ (long) Math.floorDiv(z, APART) * 83492791L;
    }

    private static boolean near(Map<Long, List<int[]>> placed, int x, int y, int z, int apart) {
        for (int a = -2; a <= 2; a++) for (int b = -1; b <= 1; b++) for (int c = -2; c <= 2; c++) {
            for (int[] o : placed.getOrDefault(key(x + a * APART, y + b * STOREY, z + c * APART), List.of())) {
                int dx = o[0] - x, dz = o[2] - z;
                if (dx * dx + dz * dz < apart * apart && Math.abs(o[1] - y) < STOREY) return true;
            }
        }
        return false;
    }
}
