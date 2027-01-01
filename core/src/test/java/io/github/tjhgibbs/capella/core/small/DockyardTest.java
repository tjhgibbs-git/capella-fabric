package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.HullStage;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DockyardTest {
    /** Fewer cells than this is a gap between goods or the pointed end of a hold, not a floor. */
    private static final int PATCH = 24;

    private static BuildingParams of(BuildingType type) {
        return new BuildingParams().seed(3).set(Params.TYPE, type);
    }

    private static BuildingParams sized(BuildingType type, int length, int width, int height) {
        return of(type).set(Params.LENGTH, length).set(Params.WIDTH, width).set(Params.HEIGHT, height);
    }

    private static BuildingParams preset(String id) {
        return Presets.get(id).params(1);
    }

    private static Walker.World world(Mason m) {
        return (x, y, z) -> {
            BlockState s = m.get(x, y, z);
            return s == null ? "" : s.key();
        };
    }

    /** Everything one can walk to from the foot of the landward steps. */
    private static Set<Long> walk(BuildingParams p, Mason m) {
        return Walker.walk(world(m), -p.integer(Params.QUAY_HEIGHT) - 1, 0, 0, 3_000_000);
    }

    private static int reachedAt(Set<Long> seen, Mason m, int y) {
        int[] b = m.bounds();
        int n = 0;
        for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) if (seen.contains(Walker.key(x, y, z))) n++;
        return n;
    }

    /** Boarded floors under cover, above the water, that the walk never came to. */
    private static List<String> cutOff(Mason m, Set<Long> seen) {
        return cutOff(m, seen, 0, m.bounds()[4], "_planks", PATCH);
    }

    private static List<String> cutOff(Mason m, Set<Long> seen, int y0, int y1, String floor, int least) {
        Walker.World world = world(m);
        int[] b = m.bounds();
        Set<Long> done = new HashSet<>();
        List<String> out = new ArrayList<>();
        for (int y = y0; y <= y1; y++) for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
            if (!open(world, seen, done, x, y, z, floor)) continue;
            int cells = 0, covered = 0;
            ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[]{x, z}));
            while (!queue.isEmpty()) {
                int[] c = queue.poll();
                cells++;
                for (int u = y + 2; u <= y + 16; u++) if (!m.air(c[0], u, c[1])) {
                    covered++;
                    break;
                }
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (open(world, seen, done, c[0] + d[0], y, c[1] + d[1], floor)) queue.add(new int[]{c[0] + d[0], c[1] + d[1]});
            }
            // The kerb between the buttresses of a front is one step wide and leads nowhere.
            if (x == 0 && floor.isEmpty()) continue;
            if (cells >= least && covered * 2 > cells) out.add(cells + " at " + x + " " + y + " " + z);
        }
        return out;
    }

    private static boolean open(Walker.World world, Set<Long> seen, Set<Long> done, int x, int y, int z, String floor) {
        long k = Walker.key(x, y, z);
        if (seen.contains(k) || done.contains(k) || !world.at(x, y - 1, z).contains(floor) || Double.isNaN(Walker.stand(world, x, y, z))) return false;
        return done.add(k);
    }

    private static Set<Long> assertAllReached(BuildingParams p) {
        Params.clampSizes(p);
        Mason m = Harbour.blocks(p);
        Set<Long> seen = walk(p, m);
        assertTrue(reachedAt(seen, m, p.integer(Params.QUAY_HEIGHT)) > 60, "no way up to the quay: " + p.encode());
        assertEquals(List.of(), cutOff(m, seen), p.encode());
        // On the quay any floor counts, and a closet as much as a hall.
        int q = p.integer(Params.QUAY_HEIGHT);
        // In a hall the rail of a ship afloat may lie at that level too, a dozen cells at most.
        assertEquals(List.of(), cutOff(m, seen, q, q, "", p.get(Params.TYPE) == BuildingType.BOATHALL ? 13 : 8), p.encode());
        if (p.get(Params.TYPE) == BuildingType.WAREHOUSE) assertStairsClear(p, m, seen);
        return seen;
    }

    /** The strongroom is come at, and nothing stands in the stairs of a store, up to the second loft. */
    private static void assertStairsClear(BuildingParams p, Mason m, Set<Long> seen) {
        Warehouse store = new Warehouse(p);
        if (store.office) assertTrue(reachedAt(seen, m, store.q - 6) >= 12, "strongroom shut: " + p.encode());
        for (int x = store.a + 1; x < store.b; x++) for (int z = 1 - store.hw; z < store.hw; z++) for (int y = store.q; y < store.loft + 6; y++) {
            boolean stair = y < store.loft && store.stairwell(x, z);
            if (y >= store.loft && store.cockLoft()) for (int[] f : store.cockStairs()) stair |= x == f[0] + f[1] * (y - store.loft) && (z == f[2] || z == f[2] + 1);
            BlockState s = m.get(x, y, z);
            if (!stair || s == null || !s.name.endsWith("_stairs") || !"bottom".equals(s.prop("half"))) continue;
            for (int v = y + 1; v <= y + 2; v++) {
                BlockState over = m.get(x, v, z);
                assertTrue(over == null || over.name.contains("lantern"), "in the stair at " + x + " " + v + " " + z + ": " + over + " " + p.encode());
            }
        }
    }

    @Test
    void everyFloorOfThePresetsIsReached() {
        for (String id : List.of("slipway", "greatslip", "boathall", "arsenal", "warehouse", "granary")) assertAllReached(preset(id));
    }

    @Test
    void everyFloorIsReachedAtTheEndsOfTheRange() {
        for (BuildingType type : List.of(BuildingType.SLIPWAY, BuildingType.BOATHALL, BuildingType.WAREHOUSE)) {
            int[] l = Params.range(Params.LENGTH, type), w = Params.range(Params.WIDTH, type), h = Params.range(Params.HEIGHT, type);
            assertAllReached(of(type));
            for (int k = 0; k < 8; k++) {
                // The greatest halls side by side are the arsenal again, several times over; two show what there is to show.
                BuildingParams p = sized(type, l[k & 1], w[k >> 1 & 1], h[k >> 2 & 1]).set(Params.HALL_BAYS, 1 + k % 2);
                assertAllReached(p.set(Params.QUAY_HEIGHT, k % 3 == 0 ? 1 : k % 3 == 1 ? 9 : 4).set(Params.HULL_STAGE, HullStage.values()[(k + 2) % 4]));
            }
        }
    }

    @Test
    void everyFloorIsReachedInBetween() {
        Random r = new Random(4);
        for (int i = 0; i < Integer.getInteger("capella.yards", 240); i++) assertAllReached(random(r, i));
    }

    private static BuildingParams random(Random r, int i) {
        BuildingType type = List.of(BuildingType.SLIPWAY, BuildingType.BOATHALL, BuildingType.WAREHOUSE).get(i % 3);
        BuildingParams p = of(type).seed(r.nextInt(10_000));
        for (Param.Int size : List.of(Params.LENGTH, Params.WIDTH, Params.HEIGHT)) {
            int[] range = Params.range(size, type);
            p.set(size, range[0] + r.nextInt(range[1] - range[0] + 1));
        }
        return p.set(Params.QUAY_HEIGHT, 1 + r.nextInt(9)).set(Params.HALL_BAYS, 1 + r.nextInt(3)).set(Params.HULL_STAGE, HullStage.values()[r.nextInt(4)]);
    }

    /** Whether there is a way round: the place is still reached when a plug stands in the middle of the usual one. */
    @Test
    void aStoreHasTwoWaysUp() {
        BuildingParams p = preset("granary");
        Warehouse store = new Warehouse(p);
        assertTrue(store.twoStairs && store.turret);
        Mason m = Harbour.blocks(p);
        int y = store.level(1);
        for (int plug = 0; plug < 2; plug++) {
            Mason shut = Harbour.blocks(p);
            int x0 = plug == 0 ? store.a + 1 : store.seaStair() - 6, x1 = plug == 0 ? store.a + 9 : store.seaStair() + 1;
            for (int x = x0; x <= x1; x++) for (int z = plug == 0 ? -store.hw : 1; z <= (plug == 0 ? -1 : store.hw); z++) {
                if (m.air(x, store.q + 1, z)) shut.set(x, store.q + 1, z, "minecraft:stone");
            }
            assertTrue(reachedAt(walk(p, shut), shut, y) > 200, "stair " + plug + " is the only one");
        }
    }

    @Test
    void theStrongroomIsDryAndReached() {
        BuildingParams p = preset("warehouse");
        Warehouse store = new Warehouse(p);
        Mason m = Harbour.blocks(p);
        assertTrue(store.office);
        assertTrue(reachedAt(walk(p, m), m, store.q - 6) >= 12);
        HarbourTest.assertTight(m, "warehouse");
    }

    /** Every water gate is open from the bay to the head of the berth, at the water and well over it. */
    @Test
    void theHallsOpenOnTheWater() {
        BuildingParams p = preset("arsenal").set(Params.HULL_STAGE, HullStage.EMPTY);
        BoatHall halls = new BoatHall(p);
        Mason m = Harbour.blocks(p);
        int open = 0;
        for (int i = 0; i < p.integer(Params.HALL_BAYS); i++) {
            boolean through = true;
            for (int x = p.integer(Params.LENGTH) - 1; x > p.integer(Params.LENGTH) - 12; x--) for (int y = -1; y < 6; y++) {
                BlockState s = m.get(x, y, halls.centre(i));
                through &= s == null || s.key().startsWith("minecraft:water") || y < 0 && s.key().contains("slab");
            }
            if (through) open++;
        }
        assertTrue(open >= 2, "gates open: " + open);
    }

    @Test
    void theHullGrowsStageByStage() {
        for (String id : List.of("slipway", "greatslip")) {
            int last = -1;
            for (HullStage stage : HullStage.values()) {
                BuildingParams p = preset(id).set(Params.HULL_STAGE, stage).set(Params.SHIP_TIMBER, Params.ShipTimber.PALE_OAK);
                Mason m = Harbour.blocks(p);
                int[] b = m.bounds();
                int timber = 0;
                for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = -p.integer(Params.WIDTH) / 5; z <= p.integer(Params.WIDTH) / 5; z++) {
                    BlockState s = m.get(x, y, z);
                    if (s != null && s.key().contains("pale_oak")) timber++;
                }
                assertTrue(timber > last, id + " " + stage + ": " + timber + " after " + last);
                last = timber;
            }
        }
    }

    private static int differences(BuildingParams p, BuildingParams q) {
        Mason a = Harbour.blocks(p), b = Harbour.blocks(q);
        int[] r = a.bounds(), t = b.bounds();
        int n = 0;
        for (int x = Math.min(r[0], t[0]); x <= Math.max(r[3], t[3]); x++) for (int y = Math.min(r[1], t[1]); y <= Math.max(r[4], t[4]); y++) for (int z = Math.min(r[2], t[2]); z <= Math.max(r[5], t[5]); z++) {
            BlockState s = a.get(x, y, z), u = b.get(x, y, z);
            if (s == null ? u != null : u == null || !s.key().equals(u.key())) n++;
        }
        return n;
    }

    @Test
    void theSameSettingsBuildTheSameAndOthersDoNot() {
        for (String id : List.of("slipway", "boathall", "warehouse")) {
            assertEquals(0, differences(preset(id), preset(id)), id);
            assertNotEquals(0, differences(preset(id), Presets.get(id).params(2)), id);
            assertTrue(differences(preset(id), preset(id).set(Params.QUAY_HEIGHT, 5)) > 500, id);
            assertTrue(differences(preset(id), preset(id).set(Params.CRANE, !preset(id).get(Params.CRANE))) > 5, id);
            assertTrue(differences(preset(id), preset(id).set(Params.FURNISHINGS, false)) > 60, id);
        }
        assertTrue(differences(preset("boathall"), preset("boathall").set(Params.HALL_BAYS, 4)) > 2000);
        assertTrue(differences(preset("boathall"), preset("boathall").set(Params.HULL_STAGE, HullStage.EMPTY)) > 100);
        assertTrue(differences(preset("slipway"), preset("slipway").set(Params.SHIP_TIMBER, Params.ShipTimber.PALE_OAK)) > 300);
    }

    /** The game's own rule for a lantern: a whole face or a centre post, above it if it hangs and under it if it stands. */
    private static boolean holds(BlockState s, boolean above) {
        if (s == null) return false;
        String name = s.name;
        if (name.endsWith("_slab") && !"double".equals(s.prop("type"))) return s.prop("type").equals(above ? "bottom" : "top");
        if (name.endsWith("_stairs")) return s.prop("half").equals(above ? "bottom" : "top");
        return !name.matches(".*(_trapdoor|_door|_pane|_bars|_carpet|_button|_bed|lantern|ladder|water|candle|lectern)");
    }

    private static void assertLanternsHeld(BuildingParams p) {
        Mason m = Harbour.blocks(p);
        int[] b = m.bounds();
        for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
            if (!m.is(x, y, z, "minecraft:lantern")) continue;
            boolean hangs = "true".equals(m.get(x, y, z).prop("hanging"));
            int at = y + (hangs ? 1 : -1);
            // A chain holds nothing unless it hangs from something itself.
            while (hangs && m.get(x, at, z) != null && m.get(x, at, z).name.endsWith("chain") && "y".equals(m.get(x, at, z).prop("axis"))) at++;
            BlockState by = m.get(x, at, z);
            assertTrue(holds(by, hangs), "lantern at " + x + " " + y + " " + z + " by " + (by == null ? "air" : by.key()) + ": " + p.encode());
        }
    }

    @Test
    void everyLanternIsHeld() {
        for (String id : List.of("slipway", "greatslip", "boathall", "arsenal", "boathouse", "warehouse", "granary")) for (int seed : new int[]{1, 7}) assertLanternsHeld(Presets.get(id).params(seed));
        Random r = new Random(11);
        for (int i = 0; i < 120; i++) assertLanternsHeld(random(r, i));
    }

    @Test
    void noStairBeginsUnderALowCeiling() {
        for (String id : List.of("slipway", "greatslip", "boathall", "arsenal", "warehouse", "granary")) assertFeetOpen(preset(id));
        Random r = new Random(23);
        for (int i = 0; i < 90; i++) assertFeetOpen(random(r, i));
    }

    /** Sizes at which something once stood in the way: long slips, short broad ones, small halls with a planked hull. */
    @Test
    void everyFloorIsReachedOnAGridOfSizes() {
        HullStage[] stages = HullStage.values();
        int k = 0;
        for (int l = 41; l <= 129; l += 8) for (int w : new int[]{25, 29, 31, 41}) sweep(sized(BuildingType.SLIPWAY, l, w, k % 2 == 0 ? 12 : 16).set(Params.HULL_STAGE, stages[k++ % 2 + 2]));
        for (int w = 33; w <= 57; w += 8) sweep(sized(BuildingType.SLIPWAY, 41, w, 12));
        for (int l : new int[]{33, 37, 45, 57, 65}) for (int w : new int[]{21, 29, 41}) sweep(sized(BuildingType.BOATHALL, l, w, 8 + 5 * (k++ % 3)).set(Params.HULL_STAGE, HullStage.PLANKED));
        for (int l : new int[]{17, 25, 29, 33, 38, 45, 57, 65}) for (int w : new int[]{11, 15, 19, 25, 33}) sweep(sized(BuildingType.WAREHOUSE, l, w, new int[]{5, 10, 15, 22}[k++ % 4]));
        sweep(sized(BuildingType.WAREHOUSE, 29, 15, 15));
        sweep(BuildingParams.decode("seed=6886;type=slipway;length=114;width=31;height=16;quay_height=2;hull_stage=frames"));
    }

    private static void sweep(BuildingParams p) {
        assertAllReached(p);
        assertFeetOpen(p);
        assertLanternsHeld(p);
    }

    /** The crane's stair is free at the foot, and nothing has been built through its floor. */
    @Test
    void theCraneIsClimbed() {
        int climbed = 0;
        for (int l = 66; l <= 129; l += 9) for (int w = 25; w <= 61; w += 9) {
            BuildingParams p = sized(BuildingType.SLIPWAY, l, w, 18);
            Mason m = Harbour.blocks(p);
            Set<Long> seen = walk(p, m);
            Slipway yard = new Slipway(p);
            int y = yard.q + HarbourKit.CRANE_FLOOR, z = -(Math.min(yard.hw, yard.shopFront) - 5), n = 0;
            for (int x = yard.head - 8; x <= yard.head - 4; x++) for (int o = z - 2; o <= z + 2; o++) if (seen.contains(Walker.key(x, y, o))) n++;
            assertTrue(n >= 3, l + " by " + w + ": " + n);
            climbed++;
        }
        assertEquals(40, climbed);
    }

    /** No flight begins under a ceiling so low that the head strikes it on the first step. */
    private static void assertFeetOpen(BuildingParams p) {
        Mason m = Harbour.blocks(p);
        Walker.World world = world(m);
        Set<Long> seen = walk(p, m);
        int[] b = m.bounds();
        for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
            BlockState s = m.get(x, y, z);
            if (s == null || !s.name.endsWith("_stairs") || !"bottom".equals(s.prop("half")) || !seen.contains(Walker.key(x, y + 1, z))) continue;
            String f = s.prop("facing");
            int dx = f.equals("east") ? 1 : f.equals("west") ? -1 : 0, dz = f.equals("south") ? 1 : f.equals("north") ? -1 : 0;
            // Three in a row make a flight; two may be the flare of a hull.
            boolean flight = true;
            for (int i = 1; i <= 2; i++) {
                BlockState next = m.get(x + dx * i, y + i, z + dz * i);
                flight &= next != null && next.name.equals(s.name) && f.equals(next.prop("facing")) && "bottom".equals(next.prop("half"));
            }
            if (!flight) continue;
            if (Walker.stand(world, x - dx, y, z - dz) != y) continue;
            BlockState over = m.get(x - dx, y + 2, z - dz);
            assertTrue(over == null || over.name.matches(".*(water|air|lantern|chain|_door)"), "low over the foot at " + x + " " + y + " " + z + ": " + over + " " + p.encode());
        }
    }

    /** Lanterns, ladders and torches all have something to hang on or stand against. */
    @Test
    void nothingHangsInTheAir() {
        for (String id : List.of("slipway", "greatslip", "boathall", "arsenal", "warehouse", "granary")) {
            Mason m = Harbour.blocks(preset(id));
            int[] b = m.bounds();
            for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
                BlockState s = m.get(x, y, z);
                if (s == null) continue;
                String at = id + ": " + s.key() + " at " + x + " " + y + " " + z;
                if (s.key().startsWith("minecraft:ladder")) {
                    String f = s.prop("facing");
                    assertFalse(m.air(x + (f.equals("west") ? 1 : f.equals("east") ? -1 : 0), y, z + (f.equals("north") ? 1 : f.equals("south") ? -1 : 0)), at);
                }
                if (s.key().matches("minecraft:(gravel|sand|red_sand|.*_carpet|.*_button)(\\[.*)?")) assertFalse(m.air(x, y - 1, z), at);
            }
        }
    }

    private static int cells(Set<Long> seen, int x0, int x1, int y, int h) {
        int n = 0;
        for (int x = x0; x <= x1; x++) for (int z = -h; z <= h; z++) if (seen.contains(Walker.key(x, y, z))) n++;
        return n;
    }

    /** Dock, rooms and loft of the boathouse are all walked, at every size and quay, and no floor is left out. */
    @Test
    void theBoathouseIsWalkedToTheLoft() {
        int i = 0;
        for (int l = 15; l <= 31; l++) for (int w = 11; w <= 17; w += 2) {
            BuildingParams p = of(BuildingType.BOATHOUSE).set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.QUAY_HEIGHT, 1 + i++ % 9);
            p.set(Params.HOUSE_ROOF, Params.HOUSE_ROOF.values()[i % Params.HOUSE_ROOF.values().length]);
            Params.clampSizes(p);
            Mason m = Harbour.blocks(p);
            int q = p.integer(Params.QUAY_HEIGHT), h = w / 2;
            // It has no quay before it: the shore runs up to the foot of the steps.
            Set<Long> seen = Walker.walk((x, y, z) -> x < 0 && x > -20 && y < 0 && m.air(x, y, z) ? "minecraft:stone" : world(m).at(x, y, z), -q - 1, 0, 0, 1_000_000);
            assertTrue(cells(seen, 1, l + 2, q, h) > l, "dock: " + p.encode());
            assertTrue(cells(seen, 1, 7, q + 5, h) > 12, "kitchen: " + p.encode());
            assertTrue(cells(seen, l - 6, l - 2, q + 5, h) > 12, "room over the water: " + p.encode());
            assertTrue(cells(seen, 1, l - 2, q + 10, h) > l, "loft: " + p.encode());
            assertEquals(List.of(), cutOff(m, seen, q, q + 10, "_planks", 12), p.encode());
        }
    }

    /** Every floor of a store has goods on it, the lowest rather less for its office, doors and loggia, and no two floors next to each other have the same. */
    @Test
    void everyFloorOfAStoreHoldsSomething() {
        for (String id : List.of("warehouse", "granary")) for (int seed = 1; seed <= 3; seed++) {
            BuildingParams p = Presets.get(id).params(seed), bare = Presets.get(id).params(seed).set(Params.FURNISHINGS, false);
            Warehouse store = new Warehouse(p);
            Mason m = Harbour.blocks(p), empty = Harbour.blocks(bare);
            Set<String> last = Set.of();
            for (int i = 0; i <= store.n; i++) {
                int y = i == store.n ? store.loft : store.level(i), n = 0;
                Set<String> plan = new HashSet<>();
                for (int x = store.a + 1; x < store.b; x++) for (int z = 1 - store.hw; z < store.hw; z++) {
                    if (m.air(x, y, z) || !empty.air(x, y, z)) continue;
                    n++;
                    plan.add(x + " " + z + " " + m.get(x, y, z).name);
                }
                int area = (store.b - store.a - 1) * (2 * store.hw - 1);
                // Bins are built with the house and stand there bare or full; what is in them counts, but not the boards.
                boolean bins = i < store.n && store.stock[i] == Warehouse.Stock.BINS;
                assertTrue(n * (bins ? 40 : i == 0 ? 18 : 12) >= area, id + " " + seed + " floor " + i + ": " + n + " of " + area);
                Set<String> same = new HashSet<>(plan);
                same.retainAll(last);
                assertTrue(same.size() * 2 < plan.size(), id + " " + seed + " floor " + i + " is the one below again");
                last = plan;
            }
        }
    }

    /** The hold of a planked ship is lit from end to end and has things in it. */
    @Test
    void theHoldIsLitAndLoaded() {
        BuildingParams p = preset("greatslip").set(Params.HULL_STAGE, HullStage.PLANKED);
        int lamps = count(p, "lantern") - count(preset("greatslip").set(Params.HULL_STAGE, HullStage.EMPTY), "lantern");
        assertTrue(lamps >= 6, "lamps aboard: " + lamps);
        int casks = count(p, "barrel") - count(preset("greatslip").set(Params.HULL_STAGE, HullStage.EMPTY), "barrel");
        assertTrue(casks >= 6, "casks aboard: " + casks);
    }

    private static int count(BuildingParams p, String name) {
        Mason m = Harbour.blocks(p);
        int[] b = m.bounds();
        int n = 0;
        for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) if (m.get(x, y, z) != null && m.get(x, y, z).name.contains(name)) n++;
        return n;
    }
}
