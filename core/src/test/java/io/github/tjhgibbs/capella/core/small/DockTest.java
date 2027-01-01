package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.DockHead;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Jetties and quays: everything there is to stand on can be walked to from the beach. */
class DockTest {
    private static BuildingParams dock(Params.BuildingType type, int l, int w, int d, int q, DockHead head) {
        return new BuildingParams().seed(7).set(Params.TYPE, type).set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.HEIGHT, d)
                .set(Params.QUAY_HEIGHT, q).set(Params.DOCK_HEAD, head);
    }

    /** The blocks with water where the sea is, and a beach level with it before the landward end. */
    private static Walker.World world(Mason m) {
        return (x, y, z) -> {
            BlockState s = m.get(x, y, z);
            if (s != null) return "true".equals(s.prop("waterlogged")) ? s.key().replace("_slab", "_wet") : s.key();
            return y >= 0 ? "" : x < 0 && x > -4 && Math.abs(z) < 30 ? "minecraft:sand" : "minecraft:water";
        };
    }

    private record Walked(Mason m, Set<Long> seen, int q) {
        static Walked of(BuildingParams p) {
            Mason m = Harbour.blocks(p);
            return new Walked(m, Walker.walk(world(m), -1, 0, 0, 3_000_000), p.integer(Params.QUAY_HEIGHT));
        }

        /** {reached, all} of the places to stand at this level that are not on top of goods, kerbs or roofs. */
        int[] at(int y) {
            return at(y, new StringBuilder());
        }

        private String missed(int y) {
            StringBuilder out = new StringBuilder();
            at(y, out);
            return out.length() > 400 ? out.substring(0, 400) : out.toString();
        }

        private int[] at(int y, StringBuilder missed) {
            Walker.World w = world(m);
            int[] b = m.bounds(), n = new int[2];
            for (int x = 0; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
                if (Walker.stand(w, x, y, z) != y) continue;
                String under = w.at(x, y - 1, z);
                if (under.matches(".*(_stairs|_wall|barrel|hay_block|_log|_wood|water).*")) continue;
                // The gunwale of a boat made fast alongside is no part of the dock.
                if (y == 1 && under.endsWith("_planks") && w.at(x, -1, z).endsWith("_planks")) continue;
                n[1]++;
                if (seen.contains(Walker.key(x, y, z))) n[0]++;
                else missed.append(x).append(',').append(z).append(' ');
            }
            return n;
        }

        void assertReached(int y, int least, String what) {
            int[] n = at(y);
            assertTrue(n[1] >= least, what + ": only " + n[1] + " places to stand at " + y);
            assertTrue(n[0] >= n[1] * .985 - 2, () -> what + ": " + n[0] + " of " + n[1] + " reached at " + y + ", not " + missed(y));
        }
    }

    @Test
    void presetsAreWalkableFromBeachToEnd() {
        for (String id : new String[]{"fishingjetty", "jetty", "berthedjetty", "quay", "harbourmole", "grandquay"}) {
            Walked k = Walked.of(Presets.get(id).params(3));
            k.assertReached(k.q, 60, id);
        }
    }

    @Test
    void everySizeAndHeadIsWalkable() {
        for (DockHead head : DockHead.values()) {
            int[] small = Params.range(Params.LENGTH, Params.BuildingType.JETTY), quay = Params.range(Params.LENGTH, Params.BuildingType.QUAY);
            for (int q : new int[]{1, 4, 9}) {
                Walked.of(dock(Params.BuildingType.JETTY, small[0], 3, 3, q, head)).assertReached(q, 20, "least jetty " + head + q);
                Walked.of(dock(Params.BuildingType.JETTY, 60, 9, 8, q, head).set(Params.DOCK_BERTHS, q == 4 ? 2 : 0)).assertReached(q, 20, "jetty " + head + q);
                Walked.of(dock(Params.BuildingType.QUAY, quay[0], 9, 3, q, head)).assertReached(q, 20, "least quay " + head + q);
                Walked.of(dock(Params.BuildingType.QUAY, 70, 21, 9, q, head)).assertReached(q, 20, "quay " + head + q);
            }
        }
        Walked.of(dock(Params.BuildingType.JETTY, 129, 13, 32, 9, DockHead.BEACON).set(Params.DOCK_BERTHS, 6).set(Params.BERTH_LENGTH, 45)).assertReached(9, 20, "greatest jetty");
        Walked.of(dock(Params.BuildingType.QUAY, 161, 41, 32, 9, DockHead.TEE)).assertReached(9, 20, "greatest quay");
    }

    @Test
    void vaultsAreReachedOverWaterAndUnderIt() {
        for (int w : new int[]{9, 17, 25, 33}) for (int q : new int[]{5, 7, 9}) for (DockHead head : new DockHead[]{DockHead.PLAIN, DockHead.TEE}) {
            Walked k = Walked.of(dock(Params.BuildingType.QUAY, 90, w, 12, q, head));
            k.assertReached(1, 150, "vaults " + w + " wide, " + q + " high, " + head);
        }
        // Too low for vaults over the water: they are sunk, and dry.
        Walked low = Walked.of(dock(Params.BuildingType.QUAY, 65, 17, 8, 2, DockHead.PLAIN));
        low.assertReached(-3, 300, "sunken vaults");
    }

    @Test
    void aGreatQuayHasACanalToTheSeaAndACellarUnderIt() {
        Walked k = Walked.of(Presets.get("grandquay").params(3));
        k.assertReached(1, 1500, "vaults");
        k.assertReached(-6, 80, "cellar");
        assertTrue(k.m.air(60, -1, 0) && k.m.air(60, -2, 0) && k.m.air(130, -1, 0), "a canal from the middle to the sea");
        int crossing = 0;
        for (int x = 0; x < 129; x++) if (k.seen.contains(Walker.key(x, -6, 0))) crossing++;
        assertTrue(crossing >= 2, "a way under the canal");
        int boat = 0;
        for (int x = 60; x < 129; x++) for (int z = -2; z <= 2; z++) if (k.m.is(x, 0, z, "minecraft:spruce_planks")) boat++;
        assertTrue(boat >= 8, "a boat in the canal");
    }

    @Test
    void lightTowersAreClimbedToTheLamp() {
        for (Params.BuildingType type : new Params.BuildingType[]{Params.BuildingType.JETTY, Params.BuildingType.QUAY}) for (int l : new int[]{40, 100}) {
            BuildingParams p = dock(type, l, 11, 10, 3, DockHead.BEACON).set(Params.CRANE, false);
            Walked k = Walked.of(p);
            int storeys = type == Params.BuildingType.QUAY ? Math.clamp(1 + l / 28, 2, 5) : Math.clamp(1 + l / 32, 1, 4);
            k.assertReached(3 + LightTower.STOREY * storeys, 40, type + " lamp gallery");
        }
    }

    /** A stair from the vaults must not come up inside the tower, nor a bay of the vaults be left without a way in. */
    @Test
    void oddShapesHaveNothingCutOff() {
        Walked tower = Walked.of(dock(Params.BuildingType.QUAY, 106, 13, 16, 1, DockHead.BEACON).seed(14920).set(Params.CRANE, false));
        tower.assertReached(1 + LightTower.STOREY * 4, 40, "lamp gallery over sunken vaults");
        Walked.of(dock(Params.BuildingType.QUAY, 60, 11, 12, 6, DockHead.TEE)).assertReached(1, 200, "arms of a narrow quay");
        Walked.of(dock(Params.BuildingType.QUAY, 26, 35, 12, 9, DockHead.ELL).seed(52022)).assertReached(1, 100, "short broad quay");
        Walked.of(dock(Params.BuildingType.QUAY, 19, 41, 19, 2, DockHead.PLAIN).seed(34357)).assertReached(-3, 50, "short quay, sunken");
    }

    @Test
    void craneFloorsAndRampartsAreReached() {
        Walked k = Walked.of(Presets.get("quay").params(3).set(Params.DOCK_SHEDS, false));
        k.assertReached(k.q + QuayDeck.WALK, 60, "rampart");
        k.assertReached(k.q + HarbourKit.CRANE_FLOOR, 4, "crane floor");
    }

    @Test
    void fingersLeaveBerths() {
        for (int l : new int[]{40, 81, 129}) for (int n = 1; n <= 6; n++) {
            Mason m = Harbour.blocks(dock(Params.BuildingType.JETTY, l, 5, 6, 2, DockHead.TEE).set(Params.DOCK_BERTHS, n).set(Params.BERTH_LENGTH, 21));
            int gap = 0, least = 99, z = 14;
            boolean after = false;
            for (int x = 0; x < l; x++) {
                if (m.air(x, 1, z)) gap++;
                else {
                    if (after && gap > 0) least = Math.min(least, gap);
                    after = true;
                    gap = 0;
                }
            }
            assertTrue(least >= Jetty.LEAST_BERTH, l + " long, " + n + " fingers: a berth of " + least);
        }
    }

    @Test
    void everySettingChangesTheBuilding() {
        BuildingParams jetty = Presets.get("berthedjetty").params(3), quay = Presets.get("harbourmole").params(3);
        assertEquals(blocks(jetty), blocks(jetty));
        for (BuildingParams base : new BuildingParams[]{jetty, quay}) {
            String was = blocks(base);
            for (Param<?> p : new Param<?>[]{Params.QUAY_HEIGHT, Params.DOCK_HEAD, Params.DOCK_BERTHS, Params.BERTH_LENGTH, Params.DOCK_SHEDS, Params.DOCK_VAULTS, Params.CRANE,
                    Params.FURNISHINGS, Params.STONE, Params.LENGTH, Params.WIDTH, Params.HEIGHT}) {
                if (!Params.applies(p, base.get(Params.TYPE))) continue;
                BuildingParams other = base.copy();
                change(other, p);
                assertNotEquals(was, blocks(other), base.get(Params.TYPE) + ": " + p.key());
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void change(BuildingParams b, Param<?> p) {
        switch (p) {
            case Param.Int i -> b.set(i, b.integer(i) - 1);
            case Param.Bool f -> b.set(f, !b.bool(f));
            case Param.Choice<?> c -> {
                Object now = b.get(c);
                for (Object v : c.values()) if (v != now) {
                    b.set((Param<Object>) (Param<?>) c, v);
                    return;
                }
            }
            default -> throw new IllegalStateException(p.key());
        }
    }

    private static String blocks(BuildingParams p) {
        Mason m = Harbour.blocks(p);
        int[] b = m.bounds();
        long h = 17;
        for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
            BlockState s = m.get(x, y, z);
            h = h * 1000003 + (s == null ? 0 : s.key().hashCode());
        }
        return m.size() + ":" + h;
    }

    /** Every dry bay of the vaults has a lamp in it or in a bay next to it, and the vaults are not all used alike. */
    @Test
    void vaultsAreLitAndUsed() {
        for (String id : new String[]{"harbourmole", "grandquay"}) {
            Mason m = Harbour.blocks(Presets.get(id).params(3));
            int[] b = m.bounds();
            java.util.Set<String> things = new java.util.HashSet<>();
            java.util.List<int[]> lamps = new java.util.ArrayList<>();
            for (int y = -6; y <= 5; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
                BlockState s = m.get(x, y, z);
                if (s == null) continue;
                things.add(s.name.substring(10));
                if (s.name.endsWith("lantern") || s.name.endsWith("candle")) lamps.add(new int[]{x, y, z});
            }
            for (String t : new String[]{"barrel", "chest", "hay_block", "crafting_table", "bookshelf", "iron_bars", "candle"}) assertTrue(things.contains(t), id + ": no " + t);
            Walked k = Walked.of(Presets.get(id).params(3));
            for (int x = 8; x < b[3] - 2; x++) for (int z = b[2] + 4; z < b[5] - 4; z++) for (int y : new int[]{1, -6}) {
                if (!k.seen.contains(Walker.key(x, y, z))) continue;
                int near = 99;
                for (int[] l : lamps) if (Math.abs(l[1] - y) <= 5) near = Math.min(near, Math.abs(l[0] - x) + Math.abs(l[2] - z));
                assertTrue(near <= 15, id + ": dark at " + x + " " + y + " " + z);
            }
        }
    }

    /** What lies on the decks is of many kinds, and none of it is left when it is asked away. */
    @Test
    void decksCarryCargoOnlyWhenAsked() {
        for (String id : new String[]{"jetty", "berthedjetty", "quay", "harbourmole", "grandquay"}) {
            int with = wares(Presets.get(id).params(3)), without = wares(Presets.get(id).params(3).set(Params.FURNISHINGS, false));
            assertTrue(with >= 3, id + ": only " + with + " kinds of goods");
            assertEquals(0, without, id);
        }
    }

    private static int wares(BuildingParams p) {
        Mason m = Harbour.blocks(p);
        int[] b = m.bounds();
        int q = p.integer(Params.QUAY_HEIGHT);
        java.util.Set<String> kinds = new java.util.HashSet<>();
        for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
            BlockState s = m.get(x, q, z);
            if (s != null && s.name.matches(".*(hay_block|white_wool|packed_mud|brown_wool|polished_blackstone|oak_planks)")) kinds.add(s.name);
        }
        return kinds.size();
    }

    @Test
    void hangingThingsHang() {
        for (String id : new String[]{"jetty", "berthedjetty", "quay", "harbourmole", "grandquay"}) {
            Mason m = Harbour.blocks(Presets.get(id).params(3));
            int[] b = m.bounds();
            for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
                BlockState s = m.get(x, y, z);
                if (s == null) continue;
                if (s.name.endsWith("lantern")) assertFalse(m.air(x, "true".equals(s.prop("hanging")) ? y + 1 : y - 1, z), id + ": lantern at " + x + " " + y + " " + z);
                if (s.name.endsWith("ladder")) {
                    String f = s.prop("facing");
                    BlockState wall = m.get(x + (f.equals("west") ? 1 : f.equals("east") ? -1 : 0), y, z + (f.equals("north") ? 1 : f.equals("south") ? -1 : 0));
                    assertTrue(wall != null && Tide.holds(wall), id + ": ladder at " + x + " " + y + " " + z);
                }
            }
        }
    }
}
