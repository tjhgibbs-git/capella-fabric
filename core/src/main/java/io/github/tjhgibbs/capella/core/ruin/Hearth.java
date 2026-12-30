package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.params.Params.Ruination;

/** A house falls and its chimney stands. The brick stack is left out of the scars, and only shortened when little else is left. */
final class Hearth implements RuinProfile.Special {
    private final Ruination state;

    Hearth(Ruination state) {
        this.state = state;
    }

    @Override
    public void before(RuinGrid g, RuinProfile r) {
        if (state == Ruination.WEATHERED || state == Ruination.BREACHED) Ways.keep(g, false);
        for (int z = 0; z < g.sz; z++) for (int x = 0; x < g.sx; x++) {
            int top = -1, n = 0;
            for (int y = g.ground; y < g.sy; y++) if (g.before(x, y, z) == RuinGrid.STONE && brick(g, x, y, z)) {
                top = y;
                n++;
            }
            if (n < 5 || n < (top - g.ground) * 2 / 3) continue;
            int keep = g.ground + (int) ((top - g.ground) * (state == Ruination.REMNANTS ? 0.5 : state == Ruination.RUINED ? 0.72 : 1));
            for (int y = g.ground; y <= top; y++) {
                int i = g.at(x, y, z);
                g.apart[i] = true;
                // Laid in one with itself from the ground, it needs no roof to steady it.
                g.braced[i] = RuinGrid.FAR;
                if (y > keep) g.is[i] = RuinGrid.AIR;
            }
        }
    }

    private static boolean brick(RuinGrid g, int x, int y, int z) {
        String n = g.state(x, y, z).name;
        return n.equals("minecraft:bricks") || n.equals("minecraft:brick_wall");
    }
}
