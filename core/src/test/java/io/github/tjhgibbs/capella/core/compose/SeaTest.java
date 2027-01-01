package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Buildings in Compose take the water that is there, and stand on its bed when asked to. */
class SeaTest {
    private static final int LEVEL = 62, BED = 40;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};

    /** A shore at x = 0 with deep water to the east of it. */
    private static final Ground.Source COAST = (x0, z0, x1, z1) -> {
        Ground g = new Ground(x0, z0, x1, z1);
        for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            int bed = bed(x, z);
            g.set(x, z, bed, bed, "minecraft:sand", "minecraft:sand", "minecraft:stone");
            if (x >= 0) g.flood(x, z, LEVEL);
        }
        return g;
    };

    /** The same sea frozen over: the ground the game gives is the ice. */
    private static final Ground.Source ICE = (x0, z0, x1, z1) -> {
        Ground g = new Ground(x0, z0, x1, z1);
        for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            g.set(x, z, LEVEL, LEVEL, x < 0 ? "minecraft:sand" : "minecraft:ice", "minecraft:sand", "minecraft:stone");
            if (x >= 0) g.flood(x, z, LEVEL, bed(x, z));
        }
        return g;
    };

    private static int bed(int x, int z) {
        return x < 0 ? LEVEL : BED + Math.floorMod(x + z, 3);
    }

    private static Piece piece(String preset, int x, int y) {
        Piece p = Piece.of(preset, Presets.get(preset).params(3));
        p.x = x;
        p.y = y;
        p.autoY = false;
        p.fit = Piece.Fit.FLOAT;
        return p;
    }

    private static Cells compose(Piece... pieces) {
        return compose(COAST, pieces);
    }

    private static Cells compose(Ground.Source land, Piece... pieces) {
        Project p = new Project();
        for (Piece q : pieces) p.add(q);
        return new Composer().compose(p, land).cells();
    }

    private static boolean water(Cells c, int x, int y, int z) {
        int id = c.get(x, y, z);
        return id == 0 ? y <= LEVEL && y > bed(x, z) : StateIds.name(id).startsWith("minecraft:water");
    }

    private static boolean room(Cells c, int x, int y, int z) {
        int id = c.get(x, y, z);
        return id != 0 && StateIds.isAir(StateIds.name(id));
    }

    /** Wet where it touches the water, dry where it does not, and no water against the air of a room. */
    private static List<String> wrong(Cells c, String what) {
        List<String> out = new ArrayList<>();
        c.forEach((x, y, z, id) -> {
            String name = StateIds.name(id), at = what + ": " + name + " at " + x + " " + y + " " + z;
            BlockState s = Blockstates.parseState(name);
            boolean logged = "true".equals(s.prop("waterlogged")), beside = false, leaks = false, near = false;
            for (int[] d : SIDES) {
                boolean w = water(c, x + d[0], y + d[1], z + d[2]);
                beside |= w;
                leaks |= y + d[1] <= LEVEL && room(c, x + d[0], y + d[1], z + d[2]);
                int o = c.get(x + d[0], y + d[1], z + d[2]);
                near |= w || o != 0 && StateIds.name(o).contains("waterlogged=true");
            }
            if (logged && y > LEVEL) out.add("above the water " + at);
            if (logged && !near) out.add("no water near " + at);
            if (logged && leaks) out.add("leaks " + at);
            if (!logged && beside && !leaks && y <= LEVEL && Blockstates.isWaterloggable(s)) out.add("dry in the water " + at);
            if (Blockstates.isAir(s) && y <= LEVEL && water(c, x + 1, y, z) && c.prio(x, y, z) < Layer.room(0)) out.add("a hole in the water " + at);
        });
        return out.subList(0, Math.min(out.size(), 12));
    }

    @Test
    void shapedBlocksAreWetBelowTheSurfaceAndDryAboveIt() {
        for (String id : new String[]{"boathouse", "jetty", "berthedjetty", "quay", "slipway", "boathall", "cog"}) for (int y : new int[]{LEVEL - 2, LEVEL + 1, LEVEL + 4}) {
            assertEquals(List.of(), wrong(compose(piece(id, 0, y)), id + " at " + y));
        }
        for (String id : new String[]{"cottage", "fishercottage", "chapel", "roundwatchtower", "lighthouse"}) for (int y : new int[]{LEVEL - 3, LEVEL, LEVEL + 1}) {
            assertEquals(List.of(), wrong(compose(piece(id, 6, y)), id + " at " + y));
        }
    }

    @Test
    void aBuildingMadeForTheWaterIsDryOnLand() {
        for (String id : new String[]{"boathouse", "jetty", "cog"}) compose(piece(id, -200, LEVEL + 1)).forEach((x, y, z, b) -> assertFalse(StateIds.name(b).contains("waterlogged=true"), id + " " + StateIds.name(b)));
    }

    @Test
    void aSunkenHouseKeepsItsRoomsDry() {
        Cells c = compose(piece("cottage", 6, LEVEL - 2));
        // Just inside the door, which is at the placement point.
        for (int x = 7; x < 10; x++) for (int y = LEVEL - 2; y <= LEVEL; y++) assertTrue(room(c, x, y, 0) || !water(c, x, y, 0), "wet inside at " + x + " " + y);
        assertTrue(room(c, 7, LEVEL - 2, 0));
    }

    @Test
    void underIceItIsAsInOpenWater() {
        for (String id : new String[]{"jetty", "slipway", "boathouse"}) {
            Map<String, Integer> open = new TreeMap<>(), ice = new TreeMap<>();
            compose(piece(id, 0, LEVEL + 1)).forEach((x, y, z, b) -> open.merge(StateIds.name(b), 1, Integer::sum));
            compose(ICE, piece(id, 0, LEVEL + 1)).forEach((x, y, z, b) -> ice.merge(StateIds.name(b), 1, Integer::sum));
            assertEquals(open, ice, id);
        }
    }

    /** Every post ends under the floor or the foot of a wall: not under a window sill or a barrel beside the house. */
    @Test
    void postsStandUnderTheBuilding() {
        for (String id : new String[]{"cabin", "fishercottage", "cottage", "townhouse", "farmhouse", "manorhouse", "coachinginn", "stables", "chapel"}) {
            int floor = LEVEL + 4;
            Piece p = piece(id, 6, floor);
            Cells without = compose(p);
            p.stilts = true;
            Cells with = compose(p);
            int[] posts = {0};
            with.forEach((x, y, z, b) -> {
                if (y != floor - 3 || b <= StateIds.AIR || without.get(x, y, z) > StateIds.AIR) return;
                posts[0]++;
                String foot = StateIds.name(without.get(x, floor - 1, z));
                if (without.get(x, floor - 1, z) <= StateIds.AIR) foot = StateIds.name(without.get(x, floor, z));
                assertTrue(Sea.holds(foot) && !foot.contains("barrel") && !foot.contains("trapdoor"), id + " post under " + foot + " at " + x + " " + z);
            });
            assertTrue(posts[0] >= 4, id + " stands on " + posts[0]);
        }
    }

    /** The lowest block of the project in each column that reaches the bed. */
    private static Map<String, Integer> feet(Cells c) {
        Map<String, Integer> low = new TreeMap<>();
        c.forEach((x, y, z, id) -> {
            if (!StateIds.isAir(StateIds.name(id)) && !StateIds.name(id).contains("water[")) low.merge(x + " " + z, y, Math::min);
        });
        low.entrySet().removeIf(e -> {
            String[] at = e.getKey().split(" ");
            return e.getValue() != bed(Integer.parseInt(at[0]), Integer.parseInt(at[1])) + 1;
        });
        return low;
    }

    @Test
    void stiltsReachTheBedOnlyWhenAskedFor() {
        for (String id : new String[]{"boathouse", "jetty", "quay", "warehouse", "cottage", "chapel"}) {
            Piece p = piece(id, 6, LEVEL + 1);
            p.stilts = false;
            assertEquals(Map.of(), feet(compose(p)), id);
            p.stilts = true;
            Cells c = compose(p);
            Map<String, Integer> feet = feet(c);
            assertTrue(feet.size() >= 6, id + " stands on " + feet.size());
            // Without a break from the bed to the building.
            for (Map.Entry<String, Integer> e : feet.entrySet()) {
                String[] at = e.getKey().split(" ");
                for (int y = e.getValue(); y < LEVEL - 9; y++) assertTrue(c.get(Integer.parseInt(at[0]), y, Integer.parseInt(at[1])) > StateIds.AIR, id + " broken at " + at[0] + " " + y + " " + at[1]);
            }
            assertEquals(List.of(), wrong(c, id + " on stilts"));
        }
    }

    @Test
    void stiltsAreSavedAndOnForNewDocksOnly() {
        for (String id : new String[]{"jetty", "boathouse", "cog", "cottage"}) {
            Piece p = Piece.of(id, Presets.get(id).params(1));
            assertEquals(p.type().group == Params.Group.DOCKS || p.type().group == Params.Group.DOCKYARDS, p.stilts, id);
            assertEquals(p.stilts, p.copy().stilts);
            p.stilts = !p.stilts;
            assertEquals(p.stilts, p.copy().stilts);
        }
        // Projects from before there was a choice stand as they did.
        assertFalse(Piece.fromJson("{\"id\":1,\"params\":\"type=jetty\",\"fit\":\"FLOAT\"}").stilts);
    }
}
