package io.github.tjhgibbs.capella.core;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Walks blocks the way a player does without jumping: up a stair or a half block, down up to three, never through a wall. */
public final class Walker {
    public interface World {
        String at(int x, int y, int z);
    }

    private Walker() {
    }

    public static long key(int x, int y, int z) {
        return ((long) (x + 4096) << 40) | ((long) (y + 512) << 20) | (z + 4096);
    }

    private static String name(String s) {
        int b = s.indexOf('[');
        return b < 0 ? s : s.substring(0, b);
    }

    public static boolean clear(String s) {
        String n = name(s);
        return s.isEmpty() || n.endsWith("air") || n.endsWith(":light") || n.endsWith("carpet") || n.endsWith("torch") || n.endsWith("button") || n.endsWith("_door")
                || n.endsWith("ladder") || n.endsWith("tulip") || n.endsWith("allium") || n.endsWith("bluet") || n.endsWith("daisy") || n.endsWith("fern") || n.endsWith("cornflower");
    }

    /** Height a foot rests at in this block, or -1 where nothing stands. */
    static double top(String s) {
        if (clear(s)) return -1;
        String n = name(s);
        if (n.endsWith("water") || n.endsWith("lantern") || n.endsWith("chain")) return -1;
        if (n.endsWith("_slab") && s.contains("type=bottom")) return 0.5;
        if (n.endsWith("_wall") || n.endsWith("_fence")) return 1.5;
        return 1;
    }

    private static boolean open(World w, int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) if (!clear(w.at(x, y, z))) return false;
        return true;
    }

    /** Whether a head can rise half a block into this cell. */
    private static boolean headroom(String s) {
        return top(s) < 0 || name(s).endsWith("_slab") && s.contains("type=top");
    }

    private static boolean stair(String s) {
        return name(s).endsWith("_stairs") && s.contains("half=bottom");
    }

    /** Cells (feet positions, where a slab's own cell counts as the feet) reached from a start. */
    public static Set<Long> walk(World w, int x, int y, int z, int limit) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        double start = stand(w, x, y, z);
        if (Double.isNaN(start)) return seen;
        q.add(new int[]{x, y, z});
        seen.add(key(x, y, z));
        while (!q.isEmpty() && seen.size() < limit) {
            int[] c = q.poll();
            double from = stand(w, c[0], c[1], c[2]);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                for (int dy = 1; dy >= -3; dy--) {
                    int nx = c[0] + d[0], ny = c[1] + dy, nz = c[2] + d[1];
                    double to = stand(w, nx, ny, nz);
                    if (Double.isNaN(to)) continue;
                    double rise = to - from;
                    boolean onStair = stair(w.at(nx, (int) Math.floor(to - 0.01), nz));
                    if (rise > (onStair ? 1.0 : 0.5) + 1e-6) continue;
                    // Room to step out over the edge,
                    // and nothing solid on the way down.
                    if (rise < 0 && !open(w, nx, ny + 1, c[1] + 1, nz)) continue;
                    // Going up lifts the head while still under this cell's ceiling.
                    if (rise > 0 && !headroom(w.at(c[0], c[1] + 2, c[2]))) continue;
                    if (seen.add(key(nx, ny, nz))) q.add(new int[]{nx, ny, nz});
                    break;
                }
            }
        }
        return seen;
    }

    /** Foot height when standing in this cell, or NaN. */
    public static double stand(World w, int x, int y, int z) {
        String in = w.at(x, y, z);
        double t = top(in);
        if (t == 0.5) return clear(w.at(x, y + 1, z)) && clear(w.at(x, y + 2, z)) ? y + 0.5 : Double.NaN;
        if (!clear(in) || !clear(w.at(x, y + 1, z))) return Double.NaN;
        return top(w.at(x, y - 1, z)) == 1 ? y : Double.NaN;
    }
}
