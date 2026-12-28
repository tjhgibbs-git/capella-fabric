package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.geom.Axis;
import io.github.tjhgibbs.capella.core.geom.Vec3;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

/**
 * Makes the dressed fabric answer itself across the nave's axis. The plan is already symmetrical;
 * the detailer walks each wall in one direction, so its corbels and panels land differently on the
 * two sides. Shapes are taken from the north half. Where both halves have a full block each keeps
 * its own, so the stone's weathering is not a mirror image, and so do windows away from the axis.
 */
final class Symmetry {
    private Symmetry() {
    }

    static void mirror(Volume v, PlanLayout l) {
        // A lone stair turret is asymmetrical on purpose.
        if (l.plan.stairTurret) return;
        int turns = l.frame.turns();
        Axis across = turns % 2 == 0 ? Axis.Z : Axis.X;
        BlockState[] reflected = new BlockState[v.paletteSize()];
        double reach = Math.max(l.outerHalf, l.maxTranseptReach) + 12;
        int x0 = (int) l.westX - 24, x1 = (int) (l.eastX + l.chevetDepth) + 24;
        for (int x = x0; x < x1; x++) for (int off = 0; off < reach; off++) {
            Vec3 a = l.frame.point(new Vec3(x, 0, l.axisZ - 1 - off)), c = l.frame.point(new Vec3(x, 0, l.axisZ + off));
            int ax = (int) Math.round(a.x()), az = (int) Math.round(a.z()), cx = (int) Math.round(c.x()), cz = (int) Math.round(c.z());
            if (!v.contains(ax, v.minY, az) || !v.contains(cx, v.minY, cz)) continue;
            for (int y = v.minY; y < v.minY + v.sizeY; y++) {
                int from = v.idAt(ax, y, az), to = v.idAt(cx, y, cz);
                if (from == to && from == 0) continue;
                BlockState n = v.stateOfId(from), s = v.stateOfId(to);
                if (from != 0 && to != 0) {
                    boolean glass = n.name.contains("glass") && s.name.contains("glass");
                    if (glass ? off >= l.naveHalf : Blockstates.isFullCube(n) && Blockstates.isFullCube(s) && !n.name.contains("glass") && !s.name.contains("glass")) continue;
                }
                if (from == 0) {
                    v.setId(cx, y, cz, 0, RasterPass.NONE);
                    continue;
                }
                if (from >= reflected.length) continue;
                if (reflected[from] == null) reflected[from] = Blockstates.mirrorState(n, across, false);
                v.set(cx, y, cz, reflected[from], v.passAt(ax, y, az));
            }
        }
    }
}
