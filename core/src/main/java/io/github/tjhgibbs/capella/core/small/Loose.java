package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.geom.Dir;

import java.util.ArrayList;
import java.util.List;

/**
 * Takes down what the game would drop at the first touch: ladders with nothing sturdy behind them and lanterns hung
 * from thin air. One part of a harbour can cut away what another part leaned on, so this is looked at last.
 */
final class Loose {
    private Loose() {
    }

    /** @return how many blocks came down */
    static int drop(Mason m) {
        int[] b = m.bounds();
        if (b == null) return 0;
        List<int[]> down = new ArrayList<>();
        for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
            BlockState s = m.get(x, y, z);
            if (s != null && !holds(m, s, x, y, z)) down.add(new int[]{x, y, z});
        }
        for (int[] c : down) {
            // A ladder with a rung missing is no way up: the rest of it goes too.
            boolean ladder = m.is(c[0], c[1], c[2], "minecraft:ladder");
            m.clear(c[0], c[1], c[2]);
            if (ladder) for (int d : new int[]{-1, 1}) for (int y = c[1] + d; m.is(c[0], y, c[2], "minecraft:ladder"); y += d) m.clear(c[0], y, c[2]);
        }
        return down.size();
    }

    static boolean holds(Mason m, BlockState s, int x, int y, int z) {
        if (s.name.equals("minecraft:ladder")) {
            Dir d = Dir.of(s.prop("facing"));
            return sturdy(m.get(x - d.dx, y, z - d.dz), d.id());
        }
        if (s.name.endsWith("lantern") && "true".equals(s.prop("hanging"))) return carries(m.get(x, y + 1, z));
        return true;
    }

    /** Whether a block's side towards a facing is whole. */
    private static boolean sturdy(BlockState s, String side) {
        if (s == null || Blockstates.isAir(s)) return false;
        if (s.name.endsWith("_stairs")) return side.equals(s.prop("facing"));
        if (s.name.endsWith("_slab")) return "double".equals(s.prop("type"));
        return !thin(s) && !s.name.endsWith("_wall") && !s.name.endsWith("_fence") && !s.name.endsWith("chain");
    }

    /** Whether a lantern can hang from the middle of a block's underside. */
    private static boolean carries(BlockState s) {
        if (s == null || Blockstates.isAir(s)) return false;
        if (s.name.endsWith("_stairs")) return "bottom".equals(s.prop("half"));
        if (s.name.endsWith("_slab")) return !"top".equals(s.prop("type"));
        return !thin(s);
    }

    private static boolean thin(BlockState s) {
        for (String t : new String[]{"ladder", "lantern", "_door", "trapdoor", "_pane", "_bars", "torch", "carpet", "_banner", "_button", "_gate", "candle", "water"}) {
            if (s.name.endsWith(t)) return true;
        }
        return false;
    }
}
