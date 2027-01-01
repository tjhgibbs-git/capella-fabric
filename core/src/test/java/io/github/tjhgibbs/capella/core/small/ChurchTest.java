package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Param;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The town, round and stave churches: every room and roof walk reached on foot, everything held up, at any size. */
class ChurchTest {
    private static final BuildingType[] TYPES = {BuildingType.TOWN_CHURCH, BuildingType.ROUND_CHURCH, BuildingType.STAVE_CHURCH};

    /** The ends of the range, the presets' own size, and a spread between. */
    private static List<BuildingParams> spread(BuildingType type, int more) {
        List<BuildingParams> out = new ArrayList<>();
        int[][] r = {Params.range(Params.LENGTH, type), Params.range(Params.WIDTH, type), Params.range(Params.HEIGHT, type)};
        for (int i = 0; i < 8; i++) out.add(sized(type, r[0][i & 1], r[1][i >> 1 & 1], r[2][i >> 2 & 1], i + 1));
        int[] d = Params.defaultSize(type);
        for (int seed = 1; seed <= 6; seed++) out.add(sized(type, d[0], d[1], d[2], seed));
        Random rnd = new Random(20261229);
        for (int i = 0; i < more; i++) {
            int[] s = new int[3];
            for (int k = 0; k < 3; k++) s[k] = r[k][0] + rnd.nextInt(r[k][1] - r[k][0] + 1);
            BuildingParams p = sized(type, s[0], s[1], s[2], rnd.nextInt(1 << 30));
            p.set(Params.TOWER_CAP, Params.choices(Params.TOWER_CAP, type)[rnd.nextInt(3)]).set(Params.PORCH, rnd.nextInt(4) > 0)
                    .set(Params.STONE, Params.Stone.values()[rnd.nextInt(Params.Stone.values().length)])
                    .set(Params.TRACERY, rnd.nextBoolean() ? Params.Tracery.LANCET : Params.Tracery.BAR)
                    .set(Params.FURNISHINGS, rnd.nextInt(5) > 0);
            out.add(p);
        }
        return out;
    }

    private static BuildingParams sized(BuildingType type, int l, int w, int h, long seed) {
        return new BuildingParams().seed(seed).set(Params.TYPE, type).set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.HEIGHT, h)
                .set(Params.LIGHTING, Params.Lighting.BRIGHT).set(Params.FUNCTIONAL_BLOCKS, true);
    }

    @Test
    void everyRoomGalleryAndRoofIsReachedOnFoot() {
        List<String> lost = new ArrayList<>();
        for (BuildingType type : TYPES) for (BuildingParams p : spread(type, 40)) {
            ChurchKit k = ChurchKit.of(p);
            Walker.World w = (x, y, z) -> {
                BlockState s = k.m.get(x, y, z);
                return s == null ? "" : s.key();
            };
            Set<Long> seen = Walker.walk(w, 0, 0, 0, 2_000_000);
            assertFalse(seen.isEmpty(), "nowhere to start: " + p.encode());
            assertFalse(k.places.isEmpty());
            // The stave church's loft and turret are the only places with ladders to them; all the rest is walked.
            Set<Long> climbed = type == BuildingType.STAVE_CHURCH ? SmallChurchTest.climb(w, 0) : seen;
            for (ChurchKit.Place a : k.places) if (!(a.name().equals("turret") || a.name().equals("loft walk") ? climbed : seen).contains(Walker.key(a.x(), a.y(), a.z()))) {
                lost.add(a + (Double.isNaN(Walker.stand(w, a.x(), a.y(), a.z())) ? " (no room to stand: " + w.at(a.x(), a.y() - 1, a.z()) + "|" + w.at(a.x(), a.y(), a.z())
                        + "|" + w.at(a.x(), a.y() + 1, a.z()) + ") " : " ") + p.encode());
            }
        }
        assertTrue(lost.isEmpty(), lost.size() + " places not reached:\n" + String.join("\n", lost.subList(0, Math.min(40, lost.size()))));
    }

    @Test
    void lanternsLaddersAndTorchesAreHeldAndNothingFloats() {
        List<String> bad = new ArrayList<>();
        for (BuildingType type : TYPES) for (BuildingParams p : spread(type, 14)) {
            BlockVolume v = BuildingGenerator.generate(p, 0).volume();
            int before = bad.size();
            v.forEachBlock((x, y, z, s) -> {
                if (bad.size() - before > 4) return;
                String why = null, id = s.replaceAll("\\[.*", "");
                if (id.endsWith("lantern") && s.contains("hanging=true") || id.endsWith("chain") && s.contains("axis=y") && !under(at(v, x, y + 1, z)) && !under(at(v, x, y - 1, z)))
                    why = under(at(v, x, y + 1, z)) ? null : "hangs from " + at(v, x, y + 1, z);
                else if (id.endsWith("lantern") || id.endsWith("candle") || id.endsWith("carpet")) {
                    String b = at(v, x, y - 1, z);
                    if (!full(b) && !b.endsWith("_wall") && !b.contains("_wall[") && !b.contains("_fence") && !b.contains("half=top") && !b.contains("type=top")) why = "stands on " + b;
                } else if (id.endsWith("ladder") || id.endsWith("wall_torch")) {
                    int dx = s.contains("facing=east") ? -1 : s.contains("facing=west") ? 1 : 0, dz = s.contains("facing=south") ? -1 : s.contains("facing=north") ? 1 : 0;
                    if (!full(at(v, x + dx, y, z + dz))) why = "fixed to " + at(v, x + dx, y, z + dz);
                } else if (id.endsWith("_door") && s.contains("half=lower") && !full(at(v, x, y - 1, z))) why = "door on " + at(v, x, y - 1, z);
                if (why != null) bad.add(id + " at " + (x - v.originX) + " " + (y - v.originY) + " " + (z - v.originZ) + " " + why + "; " + p.encode());
            });
            int[] adrift = adrift(v);
            if (adrift != null) bad.add("floating " + adrift[3] + " blocks, " + v.get(adrift[0], adrift[1], adrift[2]) + " at " + (adrift[0] - v.originX) + " "
                    + (adrift[1] - v.originY) + " " + (adrift[2] - v.originZ) + "; " + p.encode());
        }
        assertTrue(bad.isEmpty(), bad.size() + ":\n" + String.join("\n", bad.subList(0, Math.min(40, bad.size()))));
    }

    private static String at(BlockVolume v, int x, int y, int z) {
        return x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length ? "minecraft:air" : v.get(x, y, z);
    }

    private static boolean full(String key) {
        int b = key.indexOf('[');
        java.util.Map<String, String> props = new java.util.LinkedHashMap<>();
        if (b >= 0) for (String kv : key.substring(b + 1, key.length() - 1).split(",")) props.put(kv.split("=")[0], kv.split("=")[1]);
        return !key.endsWith("air") && Blockstates.isFullCube(Blockstates.makeState(b < 0 ? key : key.substring(0, b), props));
    }

    /** What a hanging lantern can hang from. */
    private static boolean under(String s) {
        return full(s) || s.contains("chain") || s.contains("_fence[") || s.contains("_wall[") || s.contains("type=bottom");
    }

    /** The first block of a group joined to nothing else, by faces, with the group's size in the last place; null if all is one piece. */
    private static int[] adrift(BlockVolume v) {
        boolean[] seen = new boolean[v.data().length];
        int[] big = null, small = null;
        for (int i = 0; i < seen.length; i++) {
            int x = i % v.width, z = i / v.width % v.length, y = i / v.width / v.length;
            if (seen[i] || at(v, x, y, z).endsWith("air")) continue;
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{x, y, z});
            seen[i] = true;
            int n = 0;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                n++;
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int a = c[0] + d[0], b = c[1] + d[1], e = c[2] + d[2];
                    if (at(v, a, b, e).endsWith("air")) continue;
                    int k = (b * v.length + e) * v.width + a;
                    if (seen[k]) continue;
                    seen[k] = true;
                    q.add(new int[]{a, b, e});
                }
            }
            int[] group = {x, y, z, n};
            if (big == null || n > big[3]) {
                if (big != null) small = big;
                big = group;
            } else small = group;
        }
        return small;
    }

    /** No hole in a floor under a roof: bare ground, or a drop, where a flagstone was left out. */
    @Test
    void floorsHaveNoHoles() {
        List<String> bad = new ArrayList<>();
        for (BuildingType type : TYPES) for (BuildingParams p : spread(type, 20)) {
            Mason m = ChurchKit.of(p).m;
            int[] b = m.bounds();
            for (int x = b[0]; x <= b[3]; x++) for (int z = b[2]; z <= b[5]; z++) {
                if (!m.air(x, -1, z) || !m.air(x, 0, z)) continue;
                boolean roofed = false, below = false;
                for (int y = 1; y <= b[4]; y++) roofed |= !m.air(x, y, z);
                for (int y = b[1]; y < -1; y++) below |= !m.air(x, y, z);
                int n = 0;
                for (int[] d : ChurchKit.SIDES) for (int k = 1; k <= 3; k++) if (!m.air(x + d[0] * k, -1, z + d[1] * k)) {
                    n++;
                    break;
                }
                if (roofed && !below && n == 4) bad.add(type + " " + x + " " + z + " " + p.encode());
            }
        }
        assertTrue(bad.isEmpty(), bad.size() + ":\n" + String.join("\n", bad.subList(0, Math.min(20, bad.size()))));
    }

    @Test
    void statesAreLegalAndSettingsAndSeedsShow() {
        for (BuildingType type : TYPES) {
            int[] d = Params.defaultSize(type);
            BuildingParams base = sized(type, d[0], d[1], d[2], 3);
            for (Params.Stone stone : Params.Stone.values()) {
                Mason m = ChurchKit.of(base.copy().set(Params.STONE, stone)).m;
                int[] b = m.bounds();
                for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) for (int x = b[0]; x <= b[3]; x++) {
                    BlockState s = m.get(x, y, z);
                    if (s != null) assertTrue(Blockstates.domainViolations(s).isEmpty(), type + ": " + s.key());
                }
            }
            BlockVolume one = BuildingGenerator.generate(base, 0).volume();
            for (Param<?> param : Params.all()) {
                if (!Params.applies(param, type) || param == Params.TYPE) continue;
                BuildingParams other = base.copy();
                change(other, param, type);
                BlockVolume two = BuildingGenerator.generate(other, 0).volume();
                assertFalse(one.width == two.width && one.height == two.height && one.length == two.length && one.palette().equals(two.palette())
                        && Arrays.equals(one.data(), two.data()), type + ": " + param.key() + " changes nothing");
            }
            // The seed moves things about, not only the stones.
            Set<Integer> plans = new java.util.HashSet<>();
            for (int seed = 1; seed <= 8; seed++) plans.add(Arrays.hashCode(Arrays.stream(BuildingGenerator.generate(base.copy().seed(seed), 0).volume().data()).map(i -> i == 0 ? 0 : 1).toArray()));
            assertTrue(plans.size() >= 4, type + ": " + plans.size() + " layouts in eight seeds");
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void change(BuildingParams p, Param<T> param, BuildingType type) {
        Object v = switch (param) {
            case Param.Int n -> Params.range(n, type)[0];
            case Param.Bool b -> !p.bool(b);
            case Param.Choice<?> c -> {
                Object[] all = Params.choices((Param.Choice) c, type);
                yield all[0].equals(p.get(param)) ? all[1] : all[0];
            }
            case Param.Num n -> n.min();
        };
        p.set(param, (T) v);
    }

    /** Block for block what they were when last changed on purpose: a change meant for the other three must not reach these. */
    @Test
    void theFourSmallChurchesChangeOnlyOnPurpose() {
        List<Long> now = new ArrayList<>();
        for (String id : List.of("wayside", "chapel", "village", "parish")) for (int seed = 1; seed <= 3; seed++)
            now.add(print(BuildingGenerator.generate(Presets.get(id).params(seed), 0).volume()));
        assertEquals(Arrays.stream(OLD).boxed().toList(), now);
    }

    private static long print(BlockVolume v) {
        long[] h = {v.width * 31L + v.height * 17L + v.length};
        v.forEachBlock((x, y, z, s) -> h[0] = h[0] * 1_000_003 + (x * 73_856_093L ^ y * 19_349_663L ^ z * 83_492_791L ^ s.hashCode()));
        return h[0];
    }

    private static final long[] OLD = {5447979480059209825L, -5988187177006980293L, 2237396539989141955L, -6647209216434651211L, 6870300672633288195L, -3337956726657753395L, 9072184873466417221L, 4855376580940652115L, -6019677234300995229L, -6377219821805252371L, -3349589874862769116L, 2096631181390034612L};
}
