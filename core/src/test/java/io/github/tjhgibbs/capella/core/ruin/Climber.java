package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.Walker;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Where a player gets to who also jumps: what {@link Walker} walks, and up one block, up and down ladders, and at a run over a gap of
 * up to {@code leap} blocks, in any direction, to a place no more than one higher. In ruins that is how one climbs a broken wall or crosses a fallen span.
 */
final class Climber {
    private Climber() {
    }

    /** @param within {min x, max x, min y, min z, max z}: the player is not followed out of this */
    static Set<Long> climb(Walker.World world, Collection<int[]> starts, int leap, int[] within) {
        Walker.World w = (x, y, z) -> x < within[0] || x > within[1] || z < within[3] || z > within[4] ? "minecraft:bedrock" : world.at(x, y, z);
        int lowest = within[2];
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int[] s : starts) if (!Double.isNaN(Walker.stand(w, s[0], s[1], s[2]))) reach(seen, q, s[0], s[1], s[2]);
        while (!q.isEmpty()) {
            int[] c = q.poll();
            int x = c[0], y = c[1], z = c[2];
            double from = Walker.stand(w, x, y, z);
            boolean ladder = ladder(w, x, y, z), foot = !Double.isNaN(from);
            if (!foot) from = y;
            for (int ny : new int[]{y + 1, y - 1}) if ((ladder || ladder(w, x, ny, z)) && room(w, x, ny, z) && ny >= lowest) reach(seen, q, x, ny, z);
            boolean head = foot && clear(w, x, y + 2, z) && (from == y || clear(w, x, y + 3, z));
            boolean edge = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + d[0], nz = z + d[1];
                if (ladder(w, nx, y, nz) && room(w, nx, y, nz)) reach(seen, q, nx, y, nz);
                edge |= clear(w, nx, y - 1, nz) && room(w, nx, y, nz);
                for (int ny = y + 1; ny >= Math.max(lowest, y - 3); ny--) {
                    double to = Walker.stand(w, nx, ny, nz);
                    if (Double.isNaN(to) || to - from > (head ? 1.25 : 0.5) + 1e-6) continue;
                    if (open(w, nx, ny + 1, y + 1, nz)) reach(seen, q, nx, ny, nz);
                    break;
                }
            }
            if (leap == 0 || !head || !edge) continue;
            for (int dx = -leap - 1; dx <= leap + 1; dx++) for (int dz = -leap - 1; dz <= leap + 1; dz++) {
                double far = Math.hypot(dx, dz);
                if (far < 1.9 || far > leap + 1.25) continue;
                for (int ny = y + 1; ny >= Math.max(lowest, y - 3); ny--) {
                    double to = Walker.stand(w, x + dx, ny, z + dz);
                    if (Double.isNaN(to) || to - from > 1.01) continue;
                    // Air for the whole body all the way.
                    boolean open = open(w, x + dx, ny + 1, y + 2, z + dz);
                    for (double t = 0.4; t < far && open; t += 0.4) {
                        int mx = (int) Math.round(x + dx * t / far), mz = (int) Math.round(z + dz * t / far);
                        if ((mx != x + dx || mz != z + dz) && (mx != x || mz != z)) open = open(w, mx, Math.max(y + 1, ny), y + 2, mz);
                    }
                    if (open) reach(seen, q, x + dx, ny, z + dz);
                    break;
                }
            }
        }
        return seen;
    }

    private static void reach(Set<Long> seen, ArrayDeque<int[]> q, int x, int y, int z) {
        if (seen.add(Walker.key(x, y, z))) q.add(new int[]{x, y, z});
    }

    private static boolean open(Walker.World w, int x, int from, int to, int z) {
        for (int y = from; y <= to; y++) if (!clear(w, x, y, z)) return false;
        return true;
    }

    private static boolean ladder(Walker.World w, int x, int y, int z) {
        return w.at(x, y, z).contains("ladder[");
    }

    private static boolean room(Walker.World w, int x, int y, int z) {
        return clear(w, x, y, z) && clear(w, x, y + 1, z);
    }

    private static boolean clear(Walker.World w, int x, int y, int z) {
        return Walker.clear(w.at(x, y, z));
    }
}
