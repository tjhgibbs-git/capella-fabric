package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Mooring;
import io.github.tjhgibbs.capella.core.params.Params.Sailcloth;
import io.github.tjhgibbs.capella.core.params.Params.Sails;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipTest {
    private static final BuildingType[] DECKED = {BuildingType.COG, BuildingType.CARAVEL, BuildingType.CARRACK};

    private static BuildingParams ship(BuildingType type, int l, int w, int h) {
        return new BuildingParams().seed(7).set(Params.TYPE, type).set(Params.LENGTH, l).set(Params.WIDTH, w).set(Params.HEIGHT, h);
    }

    private static Walker.World world(Mason m) {
        return (x, y, z) -> {
            BlockState s = m.get(x, y, z);
            return s == null ? "" : s.key();
        };
    }

    /** Smallest, default, largest, the odd corners between them, and the presets. */
    private static List<BuildingParams> fleet() {
        List<BuildingParams> out = new ArrayList<>();
        for (BuildingType t : DECKED) {
            int[] l = Params.range(Params.LENGTH, t), w = Params.range(Params.WIDTH, t), h = Params.range(Params.HEIGHT, t), d = Params.defaultSize(t);
            out.add(ship(t, l[0], w[0], h[0]));
            out.add(ship(t, l[0], w[1], h[1]));
            out.add(ship(t, d[0], d[1], d[2]));
            out.add(ship(t, l[1], w[0], h[0]));
            out.add(ship(t, l[1], w[1], h[1]));
            for (int i = 1; i < 12; i++) {
                int a = l[0] + (l[1] - l[0]) * i / 12, b = w[0] + (w[1] - w[0]) * (i * 5 % 12) / 12, c = h[0] + (h[1] - h[0]) * (i * 7 % 12) / 12;
                out.add(ship(t, a, b, c));
            }
        }
        for (Presets.Preset p : Presets.all()) {
            BuildingParams q = p.params(3);
            for (BuildingType t : DECKED) if (q.get(Params.TYPE) == t) out.add(q);
        }
        return out;
    }

    @Test
    void everyDeckIsReachedFromTheQuay() {
        int turn = 0;
        List<String> wrong = new ArrayList<>();
        for (BuildingParams p : fleet()) {
            boolean port = turn++ % 2 == 0;
            int quay = 1 + turn * 5 % 9;
            p.set(Params.MOORING, port ? Mooring.PORT : Mooring.STARBOARD).set(Params.QUAY_HEIGHT, quay);
            Ship s = new Ship(p);
            Mason m = Harbour.blocks(p);
            Walker.World w = world(m);
            int z = port ? -1 : 1;
            while (Double.isNaN(Walker.stand(w, s.port, quay, z)) || Math.abs(z) <= s.side(s.port)) {
                z += port ? -1 : 1;
                assertTrue(Math.abs(z) < 60, "no foot to the plank: " + p.encode());
            }
            while (!Double.isNaN(Walker.stand(w, s.port, quay, z + (port ? -1 : 1)))) z += port ? -1 : 1;
            int clear = Math.abs(z) - s.side(s.port);
            assertTrue(clear >= 3 && clear <= 11, "plank " + clear + " long: " + p.encode());
            Set<Long> seen = Walker.walk(w, s.port, quay, z, 1 << 20);
            List<Integer> levels = new ArrayList<>();
            for (int y : s.decks) levels.add(y);
            for (int i = 1; i <= Math.max(s.aft.length, s.fore.length); i++) levels.add(s.weather + i * s.storey);
            for (int y : levels) for (int half = 0; half < 2; half++) {
                int all = 0, got = 0;
                for (int x = half == 0 ? -8 : s.l / 2; x < (half == 0 ? s.l / 2 : s.l + 9); x++) for (int q = -s.b; q <= s.b; q++) {
                    if (y > s.weather && s.deckAt(x) < y || Double.isNaN(Walker.stand(w, x, y, q)) || m.air(x, y - 1, q) || !m.get(x, y - 1, q).name.endsWith("_planks")) continue;
                    all++;
                    if (seen.contains(Walker.key(x, y, q))) got++;
                }
                if (y < s.weather && got == 0 && s.b < 5 && laddered(m, s, y)) continue;
                if (all > 5 && got < all * 0.7) wrong.add("deck " + y + " half " + half + ": " + got + " of " + all + " at " + s.l + "x" + (2 * s.b + 1) + "x" + s.top + " " + s.type);
            }
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    /** The narrowest holds have no room for a stair. */
    private static boolean laddered(Mason m, Ship s, int y) {
        for (int x = 0; x < s.l; x++) if (m.is(x, y, 0, "minecraft:ladder") && m.is(x, s.weather - 1, 0, "minecraft:ladder")) return true;
        return false;
    }

    @Test
    void biggerShipsHaveTwoStairsBetweenDecks() {
        for (String id : new String[]{"carrack", "greatship"}) {
            Ship s = new Ship(Presets.get(id).params(1));
            Mason m = Harbour.blocks(Presets.get(id).params(1));
            for (int i = 0; i + 1 < s.decks.length; i++) {
                int fore = 0, aft = 0;
                for (int x = 0; x < s.l; x++) for (int z = -s.b; z <= s.b; z++) {
                    BlockState b = m.get(x, s.decks[i], z);
                    if (b == null || !b.name.equals(s.t.deckStairs())) continue;
                    if (x < s.l / 2) aft++;
                    else fore++;
                }
                assertTrue(fore > 0 && aft > 0, id + ": deck " + s.decks[i]);
            }
        }
    }

    @Test
    void topsAreClimbedToByLadder() {
        for (BuildingParams p : fleet()) {
            Ship s = new Ship(p);
            Mason m = Harbour.blocks(p);
            Walker.World w = world(m);
            for (Ship.Mast a : s.masts()) {
                if (a.crow() == 0) continue;
                int x = a.x() - a.r() - 1;
                for (int y = a.foot(); y < a.crow(); y++) assertTrue(m.is(x, y, 0, "minecraft:ladder"), y + " " + p.encode());
                assertTrue(m.air(x, a.crow(), 0) && m.air(x, a.crow() + 1, 0), p.encode());
                assertFalse(Double.isNaN(Walker.stand(w, x, a.crow(), 1)) && Double.isNaN(Walker.stand(w, x, a.crow(), -1))
                        && Double.isNaN(Walker.stand(w, x - 1, a.crow(), 0)), "nowhere to step off: " + p.encode());
                assertFalse(Double.isNaN(Walker.stand(w, x - 1, a.foot(), 0)), "nowhere to start: " + p.encode());
            }
        }
    }

    @Test
    void sailsChangeWithTheirSettings() {
        for (BuildingType t : BuildingType.values()) {
            if (t.group != Params.Group.SHIPS) continue;
            int[] d = Params.defaultSize(t);
            Set<Integer> sizes = new HashSet<>();
            for (Sails v : Sails.values()) sizes.add(Harbour.blocks(ship(t, d[0], d[1], d[2]).set(Params.SAILS, v)).size());
            assertEquals(3, sizes.size(), t.name());
            Set<Integer> red = new HashSet<>();
            for (Sailcloth c : Sailcloth.values()) red.add(count(Harbour.blocks(ship(t, d[0], d[1], d[2]).set(Params.SAILCLOTH, c)), "red_wool"));
            assertEquals(4, red.size(), t.name() + red);
            assertNotEquals(0, count(Harbour.blocks(ship(t, d[0], d[1], d[2])), "white_wool"));
        }
    }

    private static int count(Mason m, String name) {
        int[] b = m.bounds();
        int n = 0;
        for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) if (m.is(x, y, z, "minecraft:" + name)) n++;
        return n;
    }

    /** Everything hangs together, face to face, from the keel to the last pennant. */
    @Test
    void nothingFloats() {
        List<BuildingParams> all = fleet();
        for (int l = 9; l <= 19; l += 2) all.add(ship(BuildingType.SAILBOAT, l, 3 + l % 5, 8 + l % 7 * 2));
        int turn = 0;
        List<String> wrong = new ArrayList<>();
        for (BuildingParams p : all) {
            p.set(Params.SAILS, Sails.values()[turn++ % 3]);
            Mason m = Harbour.blocks(p);
            int[] b = m.bounds();
            Set<Long> seen = new HashSet<>();
            ArrayDeque<int[]> q = new ArrayDeque<>();
            int[] keel = {(b[0] + b[3]) / 2, b[1], 0};
            assertFalse(m.air(keel[0], keel[1], keel[2]), p.encode());
            q.add(keel);
            while (!q.isEmpty()) {
                int[] c = q.poll();
                // A stair is carried by the ones before and after it.
                if (m.get(c[0], c[1], c[2]).name.endsWith("_stairs")) for (int dy = -1; dy <= 1; dy += 2) for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + d[0], y = c[1] + dy, z = c[2] + d[1];
                    if (!m.air(x, y, z) && m.get(x, y, z).name.endsWith("_stairs") && seen.add(Walker.key(x, y, z))) q.add(new int[]{x, y, z});
                }
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                    if (!m.air(x, y, z) && !m.is(x, y, z, Tide.DRY) && seen.add(Walker.key(x, y, z))) q.add(new int[]{x, y, z});
                }
            }
            int loose = 0;
            String first = "";
            for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
                if (m.air(x, y, z) || m.is(x, y, z, Tide.DRY) || seen.contains(Walker.key(x, y, z))) continue;
                if (loose++ == 0) first = m.get(x, y, z).key() + " at " + x + " " + y + " " + z;
            }
            if (loose > 0) wrong.add(loose + " loose: " + first + " in " + p.encode());
        }
        assertTrue(wrong.isEmpty(), String.join("\n", wrong));
    }

    @Test
    void aBoatCanBeWalkedFromEndToEnd() {
        for (int l = 9; l <= 19; l++) for (int w = 3; w <= 7; w += 2) {
            Mason m = Harbour.blocks(ship(BuildingType.SAILBOAT, l, w, 13));
            Walker.World at = world(m);
            Set<Long> seen = new HashSet<>();
            for (int x = l / 2 - 1; x > 0 && seen.isEmpty(); x--) seen = Walker.walk(at, x, 0, 0, 2000);
            int lo = l, hi = 0;
            for (int x = 0; x < l; x++) for (int z = -3; z <= 3; z++) if (seen.contains(Walker.key(x, 0, z))) {
                lo = Math.min(lo, x);
                hi = Math.max(hi, x);
            }
            assertTrue(hi - lo + 1 >= l * 0.45, l + "x" + w + ": " + lo + ".." + hi);
        }
    }

    /** Ladders, lanterns, carpets and doors have what they need to stay up when a neighbour changes. */
    @Test
    void fittingsAreHeldUp() {
        for (BuildingParams p : fleet()) {
            Ship s = new Ship(p);
            Mason m = Harbour.blocks(p);
            int[] b = m.bounds();
            for (int x = b[0]; x <= b[3]; x++) for (int y = b[1]; y <= b[4]; y++) for (int z = b[2]; z <= b[5]; z++) {
                BlockState c = m.get(x, y, z);
                if (c == null) continue;
                String at = c.key() + " at " + x + " " + y + " " + z + " in " + p.encode();
                if (c.name.endsWith("ladder")) {
                    String f = c.prop("facing");
                    BlockState behind = m.get(x + (f.equals("west") ? 1 : f.equals("east") ? -1 : 0), y, z + (f.equals("south") ? -1 : f.equals("north") ? 1 : 0));
                    assertTrue(behind != null && Tide.holds(behind) && !behind.name.endsWith("pane"), at);
                } else if (c.name.endsWith("lantern")) assertFalse(m.air(x, y + ("true".equals(c.prop("hanging")) ? 1 : -1), z), at);
                else if (c.name.endsWith("carpet") || c.name.endsWith("_door") && "lower".equals(c.prop("half")) || c.name.endsWith("candle")) assertFalse(m.air(x, y - 1, z), at);
                else if (c.name.endsWith("_bed")) assertTrue(s.full(x, y - 1, z) || m.is(x, y - 1, z, s.t.deck()) || !m.air(x, y - 1, z), at);
            }
        }
    }

    @Test
    void everySettingShows() {
        for (BuildingType t : DECKED) for (int size = 0; size < 2; size++) {
            int[] l = Params.range(Params.LENGTH, t), w = Params.range(Params.WIDTH, t), h = Params.range(Params.HEIGHT, t), d = Params.defaultSize(t);
            BuildingParams p = size == 0 ? ship(t, l[0], w[0], h[0]) : ship(t, d[0], d[1], d[2]);
            assertTrue(count(Harbour.blocks(p), "glass_pane") > 0, t + ": no windows");
            Mason bare = Harbour.blocks(p.copy().set(Params.FURNISHINGS, false));
            assertTrue(count(bare, "barrel") == 0 && count(bare, "red_carpet") == 0, t + ": not bare");
            assertTrue(count(Harbour.blocks(p), "barrel") > 0, t + ": nothing aboard");
            Set<String> sides = new HashSet<>();
            for (Mooring v : Mooring.values()) sides.add(java.util.Arrays.toString(plank(p.copy().set(Params.MOORING, v))));
            assertEquals(3, sides.size(), t.name());
            Set<Integer> woods = new HashSet<>();
            for (Params.ShipTimber v : Params.ShipTimber.values()) woods.add(count(Harbour.blocks(p.copy().set(Params.SHIP_TIMBER, v)), "dark_oak_planks"));
            assertTrue(woods.size() >= 2, t.name());
        }
    }

    /** Blocks beyond each side of the hull at the entry port, at deck level and below. */
    private static int[] plank(BuildingParams p) {
        Ship s = new Ship(p);
        Mason m = Harbour.blocks(p);
        int[] n = new int[2];
        for (int y = 0; y <= 10; y++) for (int z = s.b + 2; z < s.b + 12; z++) {
            if (!m.air(s.port, y, -z) && !m.get(s.port, y, -z).name.contains("wool")) n[0]++;
            if (!m.air(s.port, y, z) && !m.get(s.port, y, z).name.contains("wool")) n[1]++;
        }
        return n;
    }
}
