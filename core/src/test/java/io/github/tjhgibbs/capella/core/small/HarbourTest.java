package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.raster.Volume;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What holds for everything in the harbour, whatever it looks like. */
class HarbourTest {
    @Test
    void tideFillsWhatIsOpenAndLeavesWhatIsClosed() {
        Mason m = new Mason(1);
        for (int x = 0; x < 5; x++) for (int y = -4; y <= 0; y++) for (int z = 0; z < 5; z++) {
            if (x == 0 || x == 4 || z == 0 || z == 4 || y == -4) m.set(x, y, z, "minecraft:oak_planks");
        }
        m.stairs(2, -3, 2, "minecraft:oak_stairs", "north", false);
        m.stairs(5, -1, 2, "minecraft:oak_stairs", "north", false);
        assertEquals(27, Tide.settle(m));
        assertEquals("false", m.get(2, -3, 2).prop("waterlogged"));
        assertEquals("true", m.get(5, -1, 2).prop("waterlogged"));
        m.slab(0, -2, 2, "minecraft:oak_slab", false);
        assertEquals(0, Tide.settle(m));
        assertTrue(m.air(2, -2, 2));
    }

    /** No water stands against a dry room: every neighbour of a dry cell below the surface is dry too, or solid. */
    static void assertTight(Mason m, String what) {
        int[] b = m.bounds();
        for (int y = b[1]; y < 0; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
            if (!m.is(x, y, z, Tide.DRY)) continue;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) {
                if (y + d[1] >= 0) continue;
                BlockState s = m.get(x + d[0], y + d[1], z + d[2]);
                assertTrue(s != null && !"true".equals(s.prop("waterlogged")), what + ": water beside a room at " + x + " " + y + " " + z);
            }
        }
    }

    @Test
    void randomSettingsBuildSoundly() {
        Random r = new Random(20261229);
        for (Params.BuildingType type : Params.BuildingType.values()) {
            if (!type.harbour()) continue;
            for (int i = 0; i < 14; i++) {
                BuildingParams p = new BuildingParams().seed(r.nextLong(1, 1L << 48));
                for (Param<?> param : Params.all()) randomise(p, param, r);
                p.set(Params.TYPE, type);
                for (Param.Int size : java.util.List.of(Params.LENGTH, Params.WIDTH, Params.HEIGHT)) {
                    int[] range = Params.range(size, type);
                    p.set(size, i == 0 ? range[0] : i == 1 ? range[1] : range[0] + r.nextInt(range[1] - range[0] + 1));
                }
                Mason m = Harbour.blocks(p);
                assertTrue(m.size() > 60, p.encode());
                assertTight(m, p.encode());
            }
        }
    }

    /** Taking the lamps out must not leave holes for the sea: an empty cell among dry ones keeps the water that was there. */
    @Test
    void darkRoomsStayDry() {
        for (Presets.Preset preset : Presets.all()) {
            BuildingParams p = preset.params(1).set(Params.LIGHTING, io.github.tjhgibbs.capella.core.params.Params.Lighting.NONE);
            if (!p.get(Params.TYPE).harbour()) continue;
            Volume v = finished(p);
            for (int y = v.minY; y < 0; y++) for (int z = v.minZ + 1; z < v.minZ + v.sizeZ - 1; z++) for (int x = v.minX + 1; x < v.minX + v.sizeX - 1; x++) {
                if (v.idAt(x, y, z) != 0) continue;
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int id = v.idAt(x + d[0], y, z + d[2]);
                    assertFalse(id != 0 && v.stateOfId(id).name.equals(Tide.DRY), preset.id() + ": sea left in a room at " + x + " " + y + " " + z);
                }
            }
        }
    }

    private static Volume finished(BuildingParams p) {
        Volume v = Harbour.build(p, 0);
        io.github.tjhgibbs.capella.core.detail.Finish.decorative(v, p);
        return v;
    }

    @Test
    void presetsUseLegalStatesAndStayDryInside() {
        for (Presets.Preset preset : Presets.all()) {
            BuildingParams p = preset.params(5);
            if (!p.get(Params.TYPE).harbour()) continue;
            Mason m = Harbour.blocks(p);
            assertTight(m, preset.id());
            int[] b = m.bounds();
            for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
                BlockState s = m.get(x, y, z);
                if (s != null) assertTrue(Blockstates.domainViolations(s).isEmpty(), preset.id() + ": " + s.key());
            }
        }
    }

    @Test
    void settingsShownAreTheOnesThatApply() {
        for (Params.BuildingType t : Params.BuildingType.values()) {
            for (Param<?> p : Params.basic(t)) assertTrue(Params.applies(p, t), t + ": " + p.key());
            if (!t.harbour()) assertFalse(Params.applies(Params.QUAY_HEIGHT, t));
        }
    }

    private static <T> void randomise(BuildingParams p, Param<T> param, Random r) {
        Object v = switch (param) {
            case Param.Num n -> n.min() + Math.round(r.nextDouble() * (n.max() - n.min()) / n.step()) * n.step();
            case Param.Int n -> n.min() + r.nextInt(n.max() - n.min() + 1);
            case Param.Choice<?> c -> c.values()[r.nextInt(c.values().length)];
            case Param.Bool b -> r.nextBoolean();
        };
        @SuppressWarnings("unchecked") T t = (T) v;
        p.set(param, param.sanitize(t));
    }
}
