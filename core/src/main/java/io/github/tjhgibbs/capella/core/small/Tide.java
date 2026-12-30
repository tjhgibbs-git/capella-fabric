package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;

import java.util.ArrayDeque;

/**
 * Tells what the sea can get at. Below y = 0 water comes in from outside through anything that is not a full block:
 * shaped blocks it reaches are waterlogged, and empty cells it reaches are left to the world. Empty cells it cannot
 * reach are rooms, written as cave air so that they are pumped dry when the building is placed. A generator therefore
 * never says what is wet: it only has to build walls without holes.
 */
final class Tide {
    static final String DRY = "minecraft:cave_air";

    private Tide() {
    }

    /** @return how many cells below the water were found dry */
    static int settle(Mason m) {
        int[] b = m.bounds();
        if (b == null || b[1] >= 0) return 0;
        int x0 = b[0] - 1, y0 = b[1] - 1, z0 = b[2] - 1, w = b[3] - x0 + 2, h = -y0, l = b[5] - z0 + 2;
        boolean[] wet = new boolean[w * h * l];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        wet[0] = true;
        q.add(0);
        while (!q.isEmpty()) {
            int i = q.poll(), x = i % w, z = i / w % l, y = i / w / l;
            for (int d = 0; d < 6; d++) {
                int nx = x + (d == 0 ? 1 : d == 1 ? -1 : 0), ny = y + (d == 2 ? 1 : d == 3 ? -1 : 0), nz = z + (d == 4 ? 1 : d == 5 ? -1 : 0);
                if (nx < 0 || ny < 0 || nz < 0 || nx >= w || ny >= h || nz >= l) continue;
                int j = (ny * l + nz) * w + nx;
                if (wet[j] || holds(m.get(x0 + nx, y0 + ny, z0 + nz))) continue;
                wet[j] = true;
                q.add(j);
            }
        }
        int dry = 0;
        for (int y = 0; y < h; y++) for (int z = 0; z < l; z++) for (int x = 0; x < w; x++) {
            int wx = x0 + x, wy = y0 + y, wz = z0 + z;
            BlockState s = m.get(wx, wy, wz);
            if (wet[(y * l + z) * w + x]) {
                if (s == null) continue;
                if (s.name.equals(DRY)) m.clear(wx, wy, wz);
                else m.put(wx, wy, wz, Blockstates.waterlog(s));
            } else if (s == null) {
                m.set(wx, wy, wz, DRY);
                dry++;
            } else if (!holds(s)) dry++;
        }
        return dry;
    }

    /** Whether a block keeps water out on every side. */
    static boolean holds(BlockState s) {
        if (s == null || Blockstates.isAir(s)) return false;
        if (s.name.endsWith("_slab")) return "double".equals(s.prop("type"));
        if (Blockstates.isWaterloggable(s)) return false;
        for (String soft : new String[]{"_door", "_carpet", "_button", "_pressure_plate", "torch", "_banner", "_rail", "water", "_bed", "_chest", ":chest", "_sapling", "_tulip"}) {
            if (s.name.endsWith(soft)) return false;
        }
        return true;
    }
}
