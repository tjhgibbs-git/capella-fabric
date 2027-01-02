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

    /** @param clear keep lanterns out of the way of anyone walking: off doorways, stairs, passages and narrow walks */
    static boolean apply(Volume v, Floodlights kind, boolean clear) {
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
        boolean[] walked = clear && kind == Floodlights.LANTERNS ? walked(v) : null;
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
            if (!wall || near(placed, wx, wy, wz, apart) || walked != null && inTheWay(walked, sx, sy, sz, x, y, z)) continue;
            v.setId(wx, wy, wz, id, RasterPass.DECORATION);
            placed.computeIfAbsent(key(wx, wy, wz), k -> new ArrayList<>()).add(new int[]{wx, wy, wz});
            changed = true;
        }
        return changed;
    }

    private static final int OPEN = 1, LOW = 2, LADDER = 4;
    private static final int[][] ROUND = {{1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}, {-1, -1}, {0, -1}, {1, -1}};

    /** What a block is to someone on foot: nothing in the way, a tread to stand in, or a ladder. */
    private static int footing(BlockState s) {
        String b = s.name.substring(s.name.indexOf(':') + 1);
        if (b.equals("ladder") || b.endsWith("vine")) return OPEN | LADDER;
        if (b.endsWith("air") || b.equals("structure_void") || b.equals("light") || b.endsWith("_door") || b.endsWith("_fence_gate") || b.endsWith("trapdoor") || b.endsWith("carpet")
                || b.endsWith("_plate") || b.endsWith("_button") || b.endsWith("banner") || b.endsWith("torch") || b.endsWith("_sign")) return OPEN;
        return b.endsWith("_stairs") && "bottom".equals(s.prop("half")) || b.endsWith("_slab") && "bottom".equals(s.prop("type")) ? LOW : 0;
    }

    /** Every place that can be stood in on foot from the ground: a step up at a time (from a tread, its own height and one more), a drop of up to three, and up and down ladders. */
    private static boolean[] walked(Volume v) {
        int sx = v.sizeX, sy = v.sizeY, sz = v.sizeZ, layer = sx * sz, base = Math.max(0, -v.minY);
        int[] kind = new int[v.paletteSize()];
        kind[0] = OPEN;
        for (int id = 1; id < kind.length; id++) kind[id] = footing(v.stateOfId(id));
        byte[] at = new byte[layer * (sy + 2)];
        java.util.Arrays.fill(at, (byte) OPEN);
        for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) at[y * layer + z * sx + x] = (byte) kind[v.idAt(v.minX + x, v.minY + y, v.minZ + z)];
        boolean[] stand = new boolean[layer * sy], got = new boolean[layer * sy];
        for (int i = 0; i < stand.length; i++) {
            boolean head = (at[i + layer] & OPEN) != 0;
            if (at[i] == LOW) stand[i] = head && (at[i + 2 * layer] & OPEN) != 0;
            else if ((at[i] & OPEN) != 0 && head) stand[i] = (at[i] & LADDER) != 0 || i < layer || i / layer == base || (at[i - layer] & OPEN) == 0 && at[i - layer] != LOW || (at[i - layer] & LADDER) != 0;
        }
        int[] stack = new int[1024];
        int top = 0;
        for (int z = 0; z < sz; z++) for (int x = 0; x < sx; x++) {
            if (x > 0 && z > 0 && x < sx - 1 && z < sz - 1) continue;
            int i = base * layer + z * sx + x;
            if (i >= stand.length || !stand[i]) continue;
            got[i] = true;
            if (top == stack.length) stack = java.util.Arrays.copyOf(stack, top * 2);
            stack[top++] = i;
        }
        while (top > 0) {
            int i = stack[--top], z = i % layer / sx, x = i % sx;
            for (int d = 0; d < 5; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                if (nx < 0 || nz < 0 || nx >= sx || nz >= sz) continue;
                for (int dy = -3; dy <= (at[i] == LOW ? 2 : 1); dy++) {
                    int o = i + dy * layer + (nz - z) * sx + nx - x;
                    if (o < 0 || o >= stand.length || got[o] || !stand[o]) continue;
                    if (d == 4 && ((at[i] | at[o]) & LADDER) == 0) continue;
                    got[o] = true;
                    if (top + 1 >= stack.length) stack = java.util.Arrays.copyOf(stack, top * 2);
                    stack[top++] = o;
                }
            }
        }
        return got;
    }

    /** Whether a lamp here would part the places one can walk to on either side of it. */
    private static boolean inTheWay(boolean[] walked, int sx, int sy, int sz, int x, int y, int z) {
        int layer = sx * sz;
        if (!walked[y * layer + z * sx + x]) return false;
        // The level one stands at on each side, 0 being the lamp's own.
        int none = 9, runs = 0;
        int[] level = new int[8];
        boolean even = true;
        for (int k = 0; k < 8; k++) {
            int nx = x + ROUND[k][0], nz = z + ROUND[k][1];
            // Beyond the building lies open ground.
            if (nx < 0 || nz < 0 || nx >= sx || nz >= sz) continue;
            level[k] = none;
            for (int dy = -3; dy <= 1; dy++) {
                int ny = y + dy;
                if (ny >= 0 && ny < sy && walked[ny * layer + nz * sx + nx] && Math.abs(dy) < Math.abs(level[k])) level[k] = dy;
            }
            even &= level[k] == 0;
        }
        if (even) return false;
        // Each unbroken run of places on one level that one could step to from here is one side.
        for (int k = 0; k < 8; k++) {
            if (level[k] == none || level[(k + 7) % 8] == level[k]) continue;
            boolean step = false;
            for (int j = k; level[j % 8] == level[k]; j++) step |= j % 2 == 0;
            if (step) runs++;
        }
        return runs > 1;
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
