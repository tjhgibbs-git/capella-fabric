package io.github.tjhgibbs.capella.core.cathedral;

import io.github.tjhgibbs.capella.core.kit.WallStair;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.geom.Axis;
import io.github.tjhgibbs.capella.core.geom.Vec3;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes single blocks into a finished church in the plan's own frame: +x east up the nave, +z
 * south, facings in that frame, whichever way the building is turned. {@link #mirrored} is the
 * same brush reflected about the nave's axis, so one half can be built and the other follows
 * exactly.
 */
final class PlanBrush implements WallStair.Blocks {
    static final String TIMBER = "minecraft:spruce_planks";
    static final String TIMBER_STAIRS = "minecraft:spruce_stairs";
    static final String TIMBER_SLAB = "minecraft:spruce_slab";
    static final String BEAM = "minecraft:stripped_spruce_log";
    static final String CHAIN = "minecraft:iron_chain";
    static final String LANTERN = "minecraft:lantern";

    final Volume v;
    final PlanLayout layout;
    final Detailer.Kit kit;
    private final boolean flip;
    private final Map<String, BlockState> cache = new HashMap<>();

    PlanBrush(Volume v, PlanLayout layout, Detailer.Kit kit) {
        this(v, layout, kit, false);
    }

    private PlanBrush(Volume v, PlanLayout layout, Detailer.Kit kit, boolean flip) {
        this.v = v;
        this.layout = layout;
        this.kit = kit;
        this.flip = flip;
    }

    PlanBrush mirrored() {
        return new PlanBrush(v, layout, kit, !flip);
    }

    int[] at(int x, int y, int z) {
        Vec3 p = layout.frame.point(new Vec3(x, y, flip ? 2 * layout.axisZ - 1 - z : z));
        return new int[]{(int) Math.round(p.x()), y, (int) Math.round(p.z())};
    }

    @Override
    public boolean air(int x, int y, int z) {
        int[] p = at(x, y, z);
        return v.contains(p[0], p[1], p[2]) && v.isAirAt(p[0], p[1], p[2]);
    }

    @Override
    public boolean solid(int x, int y, int z) {
        int[] p = at(x, y, z);
        return v.contains(p[0], p[1], p[2]) && !v.isAirAt(p[0], p[1], p[2]);
    }

    /** {@code props} alternate name, value. */
    @Override
    public void put(int x, int y, int z, String name, String... props) {
        int[] p = at(x, y, z);
        if (!v.contains(p[0], p[1], p[2])) return;
        BlockState s = cache.computeIfAbsent(name + String.join(",", props), k -> {
            Map<String, String> m = new LinkedHashMap<>();
            for (int i = 0; i + 1 < props.length; i += 2) m.put(props[i], props[i + 1]);
            BlockState made = Blockstates.makeState(name, m);
            if (flip) made = Blockstates.mirrorState(made, Axis.Z, false);
            return Blockstates.rotateState(made, layout.frame.turns(), false);
        });
        v.set(p[0], p[1], p[2], s, RasterPass.DECORATION);
    }

    @Override
    public void putIfAir(int x, int y, int z, String name, String... props) {
        if (air(x, y, z)) put(x, y, z, name, props);
    }

    @Override
    public void stairs(int x, int y, int z, String name, String facing, boolean top) {
        put(x, y, z, name, "facing", facing, "half", top ? "top" : "bottom");
    }

    @Override
    public void clear(int x, int y, int z) {
        int[] p = at(x, y, z);
        if (v.contains(p[0], p[1], p[2])) v.setId(p[0], p[1], p[2], 0, RasterPass.DECORATION);
    }

    /** Fills [x0, x1) × [y0, y1) × [z0, z1). */
    void fill(int x0, int y0, int z0, int x1, int y1, int z1, String name, String... props) {
        for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) put(x, y, z, name, props);
    }

    void clear(int x0, int y0, int z0, int x1, int y1, int z1) {
        for (int x = x0; x < x1; x++) for (int y = y0; y < y1; y++) for (int z = z0; z < z1; z++) clear(x, y, z);
    }

    String slab(String stairs) {
        return stairs.replace("_stairs", "_slab");
    }

    /** A lantern on a chain of at most {@code reach} blocks from whatever is overhead; nothing where it is out of reach. */
    void lantern(int x, int y, int z, int reach) {
        if (!air(x, y, z)) return;
        int c = y + 1;
        while (c <= y + reach && air(x, c, z)) c++;
        if (!solid(x, c, z)) return;
        for (int q = y + 1; q < c; q++) put(x, q, z, CHAIN, "axis", "y");
        put(x, y, z, LANTERN, "hanging", "true");
    }
}
