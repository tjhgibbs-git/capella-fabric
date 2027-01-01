package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Townhouse, cottage, farmhouse, cabin, fisherman's cottage, manor house, coaching inn, boathouse and lighthouses: each can be lived in, and nothing in it hangs in the air. */
class NewHousesTest {
    /** Standing level of the uppermost floor of each house with everything else at its default. */
    private static final Map<String, Integer> UPPER = Map.of("townhouse", 5, "cottage", 4, "farmhouse", 5, "cabin", 4, "fishercottage", 5, "manorhouse", 5, "coachinginn", 5, "boathouse", 7);
    /** Standing level of the floor under the roof, where it is not the upper floor itself; the farmhouse's goes up with its storeys. */
    private static final Map<String, Integer> ATTIC = Map.of("townhouse", 10, "farmhouse", 9, "fishercottage", 9, "manorhouse", 10, "coachinginn", 10);
    private static final List<String> FAMILY = List.of("townhouse", "cottage", "farmhouse");
    private static final List<String> LIGHTS = List.of("lighthouse", "timberlighthouse", "pharos");
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    private record Built(BuildingParams p, BlockVolume v, int turn) {
        static Built of(BuildingParams p, int turn) {
            return new Built(p, BuildingGenerator.generate(p, turn).volume(), turn);
        }

        /** The block there before turning; firm ground all round below the threshold, or the sea. */
        String at(int x, int y, int z) {
            for (int i = 0; i < turn; i++) {
                int was = x;
                x = -z;
                z = was;
            }
            int gx = v.originX + x, gy = v.originY + y, gz = v.originZ + z;
            String s = gx < 0 || gy < 0 || gz < 0 || gx >= v.width || gy >= v.height || gz >= v.length ? BlockVolume.AIR : v.get(gx, gy, gz);
            return s.equals(BlockVolume.AIR) ? y < 0 && !p.get(Params.TYPE).harbour() && Math.abs(x) < 60 && Math.abs(z) < 60 ? "minecraft:stone" : "" : s;
        }

        /** What one can walk to from the landward door, and by any ladder met on the way. */
        Set<Long> walk() {
            boolean sea = p.get(Params.TYPE).harbour();
            Walker.World w = (x, y, z) -> {
                String s = at(x, y, z);
                // The half doors of the stables are there to be opened.
                if (p.get(Params.TYPE) == BuildingType.COACHING_INN && y == 0 && z == 14 && s.contains("_trapdoor")) return "";
                return sea && s.isEmpty() && y < 0 && x < 0 && x > -20 && Math.abs(z) < 20 ? "minecraft:stone" : s;
            };
            Set<Long> seen = Walker.walk(w, sea ? -p.integer(Params.QUAY_HEIGHT) - 1 : -2, 0, 0, 1_000_000);
            for (boolean more = true; more; ) {
                more = false;
                for (long k : List.copyOf(seen)) {
                    int x = (int) (k >> 40) - 4096, y = (int) (k >> 20 & 0xFFFFF) - 512, z = (int) (k & 0xFFFFF) - 4096;
                    for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        int top = y;
                        while (at(x + d[0], top, z + d[1]).contains("ladder")) top++;
                        if (top == y) continue;
                        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            if (seen.contains(Walker.key(x + d[0] + o[0], top, z + d[1] + o[1]))) continue;
                            more |= seen.addAll(Walker.walk(w, x + d[0] + o[0], top, z + d[1] + o[1], 1_000_000));
                        }
                    }
                }
            }
            return seen;
        }

        int reached(Set<Long> seen, int y) {
            int n = 0;
            for (long k : seen) if ((int) (k >> 20 & 0xFFFFF) - 512 == y && covered(k)) n++;
            return n;
        }

        private boolean covered(long k) {
            int x = (int) (k >> 40) - 4096, y = (int) (k >> 20 & 0xFFFFF) - 512, z = (int) (k & 0xFFFFF) - 4096;
            for (int u = y + 2; u < y + 14; u++) if (!at(x, u, z).isEmpty()) return true;
            return false;
        }

        /** Roofed floor at this level that the walk never came to, more than a gap behind the furniture. */
        List<String> cutOff(Set<Long> seen, int y, String floor) {
            Set<Long> done = new HashSet<>();
            List<String> out = new ArrayList<>();
            int reach = Math.max(v.width, v.length);
            for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) {
                int n = 0;
                ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{x, z}));
                while (!q.isEmpty()) {
                    int[] c = q.poll();
                    long k = Walker.key(c[0], y, c[1]);
                    if (Double.isNaN(Walker.stand(this::at, c[0], y, c[1])) || !at(c[0], y - 1, c[1]).contains(floor) || seen.contains(k) || !covered(k) || !done.add(k)) continue;
                    n++;
                    for (int i = 0; i < 4; i++) q.add(new int[]{c[0] + SIDES[i][0], c[1] + SIDES[i][2]});
                }
                if (n > 4) out.add(n + " cells at " + x + " " + y + " " + z);
            }
            return out;
        }
    }

    private static List<BuildingParams> variants(String id) {
        List<BuildingParams> out = new ArrayList<>();
        for (boolean furnished : new boolean[]{true, false}) {
            BuildingParams base = Presets.get(id).params(7).set(Params.FURNISHINGS, furnished).set(Params.FUNCTIONAL_BLOCKS, furnished);
            if (LIGHTS.contains(id)) {
                if (!id.equals("lighthouse")) out.add(base);
                else for (var paint : Params.LighthousePaint.values()) out.add(base.copy().set(Params.LIGHTHOUSE_PAINT, paint));
                for (int[] size : new int[][]{{11, 18}, {13, 53}, {15, 27}, {21, 18}, {25, 60}, {11, 80}, {33, 96}})
                    out.add(base.copy().set(Params.WIDTH, size[0]).set(Params.LENGTH, size[0]).set(Params.HEIGHT, size[1]).set(Params.KEEPERS_HOUSE, size[1] != 27));
            } else for (var roof : Params.HouseRoof.values()) {
                if (!FAMILY.contains(id)) out.add(base.copy().set(Params.HOUSE_ROOF, roof));
                else for (var plan : Params.HouseLayout.values()) for (int storeys = 2; storeys <= (id.equals("farmhouse") ? 4 : 2); storeys++)
                    out.add(base.copy().set(Params.HOUSE_ROOF, roof).set(Params.HOUSE_LAYOUT, plan).set(Params.HOUSE_STOREYS, storeys));
            }
            if (id.equals("boathouse")) for (int l : new int[]{15, 17, 22, 31}) for (int w : new int[]{11, 15, 17})
                out.add(base.copy().set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.QUAY_HEIGHT, 1 + (l + w) % 9));
        }
        out.forEach(Params::clampSizes);
        return out;
    }

    @Test
    void everyFloorIsReachedFromTheDoor() {
        List<String> wrong = new ArrayList<>();
        for (String id : UPPER.keySet()) for (BuildingParams p : variants(id)) {
            Built b = Built.of(p, 0);
            int ground = id.equals("boathouse") ? p.integer(Params.QUAY_HEIGHT) : 0, upper = ground == 0 ? UPPER.get(id) : ground + 5;
            Set<Long> seen = b.walk();
            List<Integer> levels = new ArrayList<>(List.of(ground, upper));
            if (id.equals("farmhouse")) for (int k = 2; k < p.get(Params.HOUSE_STOREYS); k++) levels.add(5 * k);
            if (ATTIC.containsKey(id)) levels.add(attic(id, p));
            for (int y : levels) {
                int least = y == ground || !List.of("cabin", "cottage").contains(id) && y != ATTIC.getOrDefault(id, -1) ? 20 : 6;
                if (b.reached(seen, y) < least) wrong.add(id + " " + p.encode() + ": " + b.reached(seen, y) + " places at " + y);
                for (String gap : b.cutOff(seen, y, "_planks")) wrong.add(id + " " + p.encode() + ": shut off, " + gap);
            }
        }
        assertEquals(List.of(), wrong);
    }

    private static int attic(String id, BuildingParams p) {
        return ATTIC.get(id) + (id.equals("farmhouse") ? 5 * (p.get(Params.HOUSE_STOREYS) - 2) : 0);
    }

    /** With doors and shutters closed, nothing that is loose in the sky gets in under a roof. */
    @Test
    void noRoofLetsTheSkyIn() {
        List<String> wrong = new ArrayList<>();
        for (String id : ATTIC.keySet()) for (BuildingParams p : variants(id)) {
            Built b = Built.of(p, 0);
            int w = b.v.width, h = b.v.height, l = b.v.length, feet = attic(id, p) + b.v.originY;
            boolean[][][] seen = new boolean[w + 2][h + 2][l + 2];
            ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{0, h + 1, 0}));
            seen[0][h + 1][0] = true;
            int holes = 0;
            while (!q.isEmpty()) {
                int[] c = q.poll();
                for (int[] s : SIDES) {
                    int x = c[0] + s[0], y = c[1] + s[1], z = c[2] + s[2];
                    if (x < 0 || y < 1 || z < 0 || x > w + 1 || y > h + 1 || z > l + 1 || seen[x][y][z]) continue;
                    boolean inside = x > 0 && z > 0 && x <= w && z <= l && y <= h;
                    if (inside && !b.v.get(x - 1, y - 1, z - 1).equals(BlockVolume.AIR)) continue;
                    seen[x][y][z] = true;
                    q.add(new int[]{x, y, z});
                    if (inside && y - 1 == feet && y > 1 && b.v.get(x - 1, y - 2, z - 1).contains("spruce_planks")) holes++;
                }
            }
            if (holes > 0) wrong.add(p.encode() + ": " + holes + " places under the roof are open to the sky");
        }
        assertEquals(List.of(), wrong);
    }

    /** Every fire has a flue over it, all the way up to the sky. */
    @Test
    void everyHearthHasItsChimney() {
        List<String> wrong = new ArrayList<>();
        for (String id : UPPER.keySet()) for (BuildingParams p : variants(id)) if (p.bool(Params.FUNCTIONAL_BLOCKS)) {
            Built b = Built.of(p, 0);
            int[] fires = {0};
            b.v.forEachBlock((gx, gy, gz, s) -> {
                if (!s.contains("campfire")) return;
                fires[0]++;
                int x = gx - b.v.originX, y = gy - b.v.originY, z = gz - b.v.originZ, roof = b.v.height - b.v.originY;
                boolean flue = false;
                // Masonry straight up, or beside it in the thickness of a breast outside the wall.
                for (int[] d : new int[][]{{0, 0}, {1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                    int top = y + 2;
                    while (top < roof && !b.at(x + d[0], top, z + d[1]).isEmpty()) top++;
                    flue |= top > y + 6 && b.at(x + d[0], top - 1, z + d[1]).matches(".*(_wall|_slab).*") && !b.at(x + d[0], top - 1, z + d[1]).matches(".*(oak|tile|mosaic|prismarine).*");
                }
                if (!b.at(x, y + 1, z).isEmpty()) wrong.add(p.encode() + ": the hearth is walled up at " + x + " " + y + " " + z);
                if (!flue) wrong.add(p.encode() + ": no flue over " + x + " " + y + " " + z);
            });
            if (fires[0] == 0 && !id.equals("boathouse")) wrong.add(id + ": no fire");
        }
        assertEquals(List.of(), wrong);
    }

    @Test
    void theLampOfEveryLighthouseIsReached() {
        List<String> wrong = new ArrayList<>();
        for (String id : LIGHTS) for (BuildingParams p : variants(id)) {
            Built b = Built.of(p, 0);
            int cx = p.integer(Params.WIDTH) / 2 + 2, deck = p.integer(Params.HEIGHT);
            Set<Long> seen = b.walk();
            if (!seen.contains(Walker.key(cx - 2, deck, 0))) wrong.add("no way to the lamp: " + p.encode());
            if (!seen.contains(Walker.key(cx - 4, deck, 0))) wrong.add("no way to the gallery: " + p.encode());
            // And out on the battlemented stage of a pharos, where it is wide enough to walk.
            if (id.equals("pharos") && p.integer(Params.WIDTH) >= 21) {
                int foot = p.integer(Params.WIDTH) / 2;
                boolean out = false;
                for (int y = 4; y < deck - 4; y++) out |= seen.contains(Walker.key(cx + foot - 2, y, foot - 2));
                if (!out) wrong.add("no way to the terrace: " + p.encode());
            }
            // No floor of the tower is missed on the way, and the keeper has a bedroom.
            for (int y = 0; y < deck - 4; y++) for (String gap : b.cutOff(seen, y, id.equals("pharos") ? "acacia_planks" : "spruce_planks")) wrong.add(p.encode() + ": shut off, " + gap);
        }
        assertEquals(List.of(), wrong);
    }

    /** Rooms of a lighthouse: none like the one below, none with the paint of the outside on its walls, and doors to the second gallery of a tall one. */
    @Test
    void theRoomsOfALighthouseDifferAndKeepTheirPlaster() {
        List<String> wrong = new ArrayList<>();
        for (String id : LIGHTS) for (BuildingParams p : variants(id)) {
            if (!p.bool(Params.FURNISHINGS)) continue;
            Built b = Built.of(p, 0);
            int foot = p.integer(Params.WIDTH) / 2, cx = foot + 2, deck = p.integer(Params.HEIGHT), in = foot >= 7 ? 3 : 2;
            Set<Long> seen = b.walk();
            String below = "";
            boolean out = false;
            for (int y = 0; y < deck - 4; y++) {
                Map<String, Integer> things = new java.util.TreeMap<>();
                int floor = 0;
                for (int dx = -foot; dx <= foot; dx++) for (int dz = -foot; dz <= foot; dz++) {
                    String s = b.at(cx + dx, y, dz);
                    boolean shaft = Math.abs(dx) <= in && Math.abs(dz) <= in;
                    if (shaft && b.at(cx + dx, y - 1, dz).contains("_planks")) floor++;
                    if (!s.isEmpty() && !s.contains("_stairs") && !s.contains("_trapdoor")) things.merge(s, 1, Integer::sum);
                    out |= !shaft && y > 20 && seen.contains(Walker.key(cx + dx, y, dz)) && (b.at(cx + dx, y - 1, dz).contains("polished_deepslate") || timber(p) && !b.covered(Walker.key(cx + dx, y, dz)));
                    if (!shaft || !seen.contains(Walker.key(cx + dx, y, dz))) continue;
                    for (int i = 0; i < 4; i++) for (int h = 0; h < 2; h++) {
                        String side = b.at(cx + dx + SIDES[i][0], y + h, dz + SIDES[i][2]);
                        if (side.contains("red_concrete") || side.contains("black_concrete")) wrong.add(p.encode() + ": paint inside at " + (cx + dx) + " " + (y + h) + " " + dz);
                    }
                }
                if (floor < in * in * 2) continue;
                if (things.toString().equals(below)) wrong.add(p.encode() + ": two rooms alike at " + y);
                below = things.toString();
            }
            if (!id.equals("pharos") && deck >= 54 && !out) wrong.add(p.encode() + ": no way to the second gallery");
        }
        assertEquals(List.of(), wrong);
    }

    private static boolean timber(BuildingParams p) {
        return p.get(Params.TYPE) == BuildingType.TIMBER_LIGHTHOUSE;
    }

    /** The keeper's low house does not drag the tower down with it when it falls. */
    @Test
    void aRuinedLighthouseIsStillATower() {
        for (String id : List.of("lighthouse", "timberlighthouse")) for (int seed = 1; seed <= 4; seed++) for (boolean house : new boolean[]{true, false}) {
            BuildingParams p = Presets.get(id).params(seed).set(Params.RUINATION, Params.Ruination.RUINED).set(Params.KEEPERS_HOUSE, house);
            BlockVolume v = BuildingGenerator.generate(p, 0).volume();
            int[] top = new int[1];
            v.forEachBlock((x, y, z, s) -> {
                if (!s.equals(BlockVolume.AIR)) top[0] = Math.max(top[0], y - v.originY);
            });
            assertTrue(top[0] > p.integer(Params.HEIGHT) * 0.4, p.encode() + " stands " + top[0]);
        }
    }

    /** Walls, lamps, beds and doors hold together, in every form. */
    @Test
    void nothingHangsInTheAir() {
        Set<String> wrong = new java.util.LinkedHashSet<>();
        for (String id : List.of("townhouse", "cottage", "farmhouse", "cabin", "fishercottage", "manorhouse", "coachinginn", "boathouse", "lighthouse", "timberlighthouse", "pharos")) for (BuildingParams p : variants(id)) {
            BlockVolume v = BuildingGenerator.generate(p, 0).volume();
            String what = id + " " + p.encode() + ": ";
            Map<Long, String> all = new java.util.HashMap<>();
            v.forEachBlock((x, y, z, s) -> {
                if (!s.equals(BlockVolume.AIR) && !s.startsWith("minecraft:water")) all.put(Walker.key(x, y, z), s);
            });
            long first = all.keySet().stream().min(java.util.Comparator.comparingLong(k -> k >> 20 & 0xFFFFF)).orElseThrow();
            Set<Long> body = new HashSet<>(Set.of(first));
            ArrayDeque<Long> q = new ArrayDeque<>(body);
            while (!q.isEmpty()) {
                long k = q.poll();
                for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                    long n = k + ((long) dx << 40) + ((long) dy << 20) + dz;
                    if (all.containsKey(n) && body.add(n)) q.add(n);
                }
            }
            all.forEach((k, s) -> {
                int x = (int) (k >> 40) - 4096, y = (int) (k >> 20 & 0xFFFFF) - 512, z = (int) (k & 0xFFFFF) - 4096;
                String place = s + " at " + (x - v.originX) + " " + (y - v.originY) + " " + (z - v.originZ);
                // The boat is afloat, and the piles of a pier stand on the bottom, apart.
                if (!body.contains(k) && y != v.originY && !(id.equals("boathouse") && y - v.originY <= 1)) wrong.add(what + "loose " + place);
                BlockState b = Blockstates.parseState(s);
                if (!Blockstates.domainViolations(b).isEmpty()) wrong.add(what + "no such state " + place);
                String above = all.getOrDefault(k + (1L << 20), ""), below = all.getOrDefault(k - (1L << 20), "");
                if (s.contains("lantern[") && (s.contains("hanging=true") ? above : below).isEmpty()) wrong.add(what + "unheld " + place);
                if ((s.contains("carpet") || s.contains("candle") || s.contains("_door[") && s.contains("half=lower")) && below.isEmpty()) wrong.add(what + "unheld " + place);
                if (s.contains("_door[") && s.contains("half=lower") && !above.contains("half=upper")) wrong.add(what + "half a door " + place);
                if (s.contains("ladder[") || s.contains("wall_torch[")) {
                    int[] d = Map.of("north", new int[]{0, 1}, "south", new int[]{0, -1}, "east", new int[]{-1, 0}, "west", new int[]{1, 0}).get(b.prop("facing"));
                    if (!all.containsKey(Walker.key(x + d[0], y, z + d[1]))) wrong.add(what + "unheld " + place);
                }
            });
            long feet = all.values().stream().filter(s -> s.contains("_bed[") && s.contains("part=foot")).count(), heads = all.values().stream().filter(s -> s.contains("_bed[") && s.contains("part=head")).count();
            assertEquals(feet, heads, what + "beds");
            // The narrowest shafts with no house beside them do not always have room for one.
            boolean narrow = id.equals("pharos") && p.integer(Params.WIDTH) < 15;
            if (!narrow || !p.bool(Params.FURNISHINGS)) assertEquals(p.bool(Params.FURNISHINGS), feet > 0, what + "beds");
            assertTrue(all.values().stream().noneMatch(s -> s.contains("fence")), what + "fences");
        }
        assertEquals(List.of(), List.copyOf(wrong));
    }

    /** Turned about, it is the same building. */
    @Test
    void theDoorIsWhereItShouldBeWhicheverWayItFaces() {
        for (String id : UPPER.keySet()) for (int turn = 0; turn < 4; turn++) {
            Built b = Built.of(Presets.get(id).params(3), turn), straight = Built.of(Presets.get(id).params(3), 0);
            int y = id.equals("boathouse") ? 2 : 0;
            assertTrue(b.at(0, y, 0).contains("half=lower"), id + " " + turn);
            assertTrue(b.at(0, y + 1, 0).contains("half=upper"), id + " " + turn);
            int[] n = new int[2];
            b.v.forEachBlock((x, h, z, s) -> n[0]++);
            straight.v.forEachBlock((x, h, z, s) -> n[1]++);
            assertEquals(n[1], n[0], id + " " + turn);
        }
    }

    @Test
    void paintsAndRoofsDiffer() {
        Set<String> paints = new HashSet<>();
        for (var paint : Params.LighthousePaint.values()) {
            Map<String, Integer> c = new java.util.TreeMap<>();
            Built.of(Presets.get("lighthouse").params(1).set(Params.LIGHTHOUSE_PAINT, paint), 0).v.forEachBlock((x, y, z, s) -> c.merge(s, 1, Integer::sum));
            assertTrue(paints.add(c.toString()), paint.name());
            assertEquals(paint == Params.LighthousePaint.RED_BANDS || paint == Params.LighthousePaint.SPIRAL, c.getOrDefault("minecraft:red_concrete", 0) > 200, paint + " " + c);
        }
        for (String id : UPPER.keySet()) {
            Set<Integer> heights = new HashSet<>();
            for (var roof : Params.HouseRoof.values()) heights.add(Built.of(Presets.get(id).params(1).set(Params.HOUSE_ROOF, roof), 0).v.height);
            assertNotEquals(1, heights.size(), id);
        }
        // The lighthouse is as tall as it is asked to be, with a lantern and its dome over the gallery.
        for (String id : LIGHTS) for (int h : new int[]{24, 42, 48}) assertTrue(Built.of(Presets.get(id).params(1).set(Params.HEIGHT, h), 0).v.height >= h + 10);
        assertTrue(Params.applies(Params.HOUSE_ROOF, BuildingType.BOATHOUSE));
    }
}
