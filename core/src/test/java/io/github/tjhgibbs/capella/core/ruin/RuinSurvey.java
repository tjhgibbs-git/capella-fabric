package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Measures of a ruined building for the tests: what hangs in the air, and where a player on foot can get to. */
final class RuinSurvey {
    final BuildingParams params;
    final BlockVolume v;
    /** Level ground lies all round, its top at the feet level of the ground floor. */
    final int ground;

    RuinSurvey(BuildingParams p, int ground) {
        params = p;
        v = BuildingGenerator.generate(p).volume();
        this.ground = ground;
    }

    static BuildingParams preset(String id, long seed, Params.Ruination state) {
        return Presets.get(id).params(seed).set(Params.RUINATION, state);
    }

    /** The block at a place measured from the door; stone under the ground where the building leaves it be. */
    String at(int x, int y, int z) {
        int a = x + v.originX, b = y + v.originY, c = z + v.originZ;
        boolean in = a >= 0 && b >= 0 && c >= 0 && a < v.width && b < v.height && c < v.length;
        String s = in ? v.get(a, b, c) : BlockVolume.AIR;
        return s.equals(BlockVolume.AIR) && y < ground ? "minecraft:stone" : s;
    }

    /** Every place reached on foot from outside the west end, as {@link Walker#key}. */
    Set<Long> walk() {
        return Walker.walk(this::at, -v.originX - 2, ground, -v.originZ - 2, 6_000_000);
    }

    /** Places to stand at feet levels {@code from} to {@code to}, within the building's box. */
    Set<Long> floors(int from, int to) {
        Set<Long> out = new HashSet<>();
        for (int y = from; y <= to; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++)
            if (!Double.isNaN(Walker.stand(this::at, x - v.originX, y, z - v.originZ))) out.add(Walker.key(x - v.originX, y, z - v.originZ));
        return out;
    }

    /** Share of {@code of} that is also in {@code reached}. */
    static double share(Set<Long> of, Set<Long> reached) {
        if (of.isEmpty()) return 1;
        int n = 0;
        for (long k : of) if (reached.contains(k)) n++;
        return n / (double) of.size();
    }

    /** Blocks above the ground with no chain of blocks leading down to it, by any side. */
    int floating() {
        boolean[] seen = new boolean[v.width * v.height * v.length];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        int base = Math.min(v.height, Math.max(1, ground + v.originY));
        for (int y = 0; y < base; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) if (solid(x, y, z)) {
            seen[v.index(x, y, z)] = true;
            q.add(new int[]{x, y, z});
        }
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] s : RuinGrid.SIDES) {
                int x = c[0] + s[0], y = c[1] + s[1], z = c[2] + s[2];
                if (x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length || !solid(x, y, z) || seen[v.index(x, y, z)]) continue;
                seen[v.index(x, y, z)] = true;
                q.add(new int[]{x, y, z});
            }
        }
        int n = 0;
        for (int y = base; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) if (solid(x, y, z) && !seen[v.index(x, y, z)]) n++;
        return n;
    }

    private boolean solid(int x, int y, int z) {
        String s = v.get(x, y, z);
        return !s.endsWith("air") && !s.contains(":light[") && !s.contains(":water");
    }
}
