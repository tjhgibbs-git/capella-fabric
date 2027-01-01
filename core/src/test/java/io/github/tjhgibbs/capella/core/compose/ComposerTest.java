package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Presets;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComposerTest {
    private static final IntBinaryOperator SLOPE = (x, z) -> 80 + Math.floorDiv(x, 2) + (int) Math.round(3 * Math.sin(z * 0.1));

    private static Piece piece(Project p, String preset, int x, int z, int turns) {
        Piece q = Piece.of(preset, Presets.get(preset).params(1));
        q.x = x;
        q.z = z;
        q.turns = turns;
        return p.add(q);
    }

    private static Walker.World world(Composer.Result r, IntBinaryOperator land) {
        return (x, y, z) -> {
            int id = r.cells().get(x, y, z);
            if (id != 0) return StateIds.name(id);
            return y <= land.applyAsInt(x, z) ? "minecraft:stone" : "minecraft:air";
        };
    }

    private static Map<Long, Integer> blocks(Cells c) {
        Map<Long, Integer> out = new HashMap<>();
        c.forEach((x, y, z, id) -> out.put(Ground.cell(x, y, z), id));
        return out;
    }

    private static Link join(Project p, Composer.Result r, Piece a, Piece b, Link.Kind kind) {
        Socket[] s = Composer.pair(r.pieces().get(a.id).sockets(), r.pieces().get(b.id).sockets(), kind);
        assertNotNull(s, "a way to join " + a.preset + " and " + b.preset + " by " + kind);
        Link k = new Link();
        k.kind = kind;
        k.width = kind.defaultWidth();
        k.a = Link.End.socket(a.id, s[0].id());
        k.b = Link.End.socket(b.id, s[1].id());
        return p.add(k);
    }

    @Test
    void projectsSurviveSaving() {
        Project p = new Project();
        p.id = "x";
        p.name = "Castle \"one\" \\ é";
        Piece a = piece(p, "chapel", 3, -4, 1);
        a.fit = Piece.Fit.FOUNDATION;
        Link k = new Link();
        k.kind = Link.Kind.ROPE;
        k.a = Link.End.socket(a.id, "n12.2");
        k.b = Link.End.ground(5, 70, -9);
        p.add(k);
        assertEquals(p.toJson(), Project.fromJson(p.toJson()).toJson());
        assertEquals(p.name, Project.fromJson(p.toJson()).name);
        assertTrue(p.copy().remove(a.id));
        Project q = p.copy();
        q.remove(a.id);
        assertTrue(q.links.isEmpty(), "a link goes with its building");
    }

    @Test
    void sectionKeysRoundTrip() {
        for (int[] c : new int[][]{{0, 0, 0}, {-1, -4, -1}, {1874999, 19, -1874999}, {-1875000, -4, 3}}) {
            long k = Cells.key(c[0], c[1], c[2]);
            assertEquals(List.of(c[0], c[1], c[2]), List.of(Cells.keyX(k), Cells.keyY(k), Cells.keyZ(k)));
        }
        long c = Ground.cell(-29_999_999, -64, 29_999_999);
        assertEquals(List.of(-29_999_999, -64, 29_999_999), List.of(Composer.cx(c), Composer.cy(c), Composer.cz(c)));
    }

    @Test
    void buildingsAreHeldUpAndDugIn() {
        for (String preset : new String[]{"parish", "squarekeep", "cloister", "octagoncourt", "cathedral", "farmhouse"}) {
            for (Piece.Fit fit : new Piece.Fit[]{Piece.Fit.TERRACE, Piece.Fit.FOUNDATION}) for (int turns = 0; turns < 2; turns++) {
                Project p = new Project();
                Piece a = piece(p, preset, 0, 0, turns);
                a.fit = fit;
                Composer.Result r = new Composer().compose(p, Ground.of(SLOPE));
                Walker.World w = world(r, SLOPE);
                var v = Composer.shape(a.params, turns).volume();
                int y = r.pieces().get(a.id).y(), held = 0;
                for (int x = 0; x < v.width; x++) for (int z = 0; z < v.length; z++) {
                    int low = -1;
                    for (int yy = 0; yy <= v.originY && low < 0; yy++) if (!StateIds.isAir(v.get(x, yy, z))) low = yy;
                    if (low < 0) continue;
                    int wx = x - v.originX, wz = z - v.originZ, top = y - v.originY + low;
                    // Blind arches hollow the face, but nothing hangs: there is always a block right beneath.
                    assertFalse(StateIds.isAir(w.at(wx, top - 1, wz)), preset + " " + fit + " hangs at " + wx + "," + wz);
                    held++;
                    // The hill never comes up through the floor.
                    for (int yy = low; yy < Math.min(v.height, low + 12); yy++) {
                        String own = v.get(x, yy, z), got = w.at(wx, y - v.originY + yy, wz);
                        if (yy > v.originY && StateIds.isAir(own)) assertFalse(got.equals("minecraft:stone") && !own.equals(got), preset + " buried at " + wx + "," + yy + "," + wz);
                    }
                }
                assertTrue(held > 50);
            }
        }
    }

    @Test
    void floatLeavesTheLandAlone() {
        Project p = new Project();
        Piece a = piece(p, "chapel", 0, 0, 0);
        a.fit = Piece.Fit.FLOAT;
        a.autoY = false;
        a.y = 200;
        Composer.Result r = new Composer().compose(p, Ground.of(SLOPE));
        // It hangs from its own footings, a crypt's floor six below the threshold at most, and far above the slope.
        r.cells().forEach((x, y, z, id) -> assertTrue(y >= 194, "touched the land at " + y));
    }

    @Test
    void everyKindOfLinkCanBeWalkedFromOneBuildingIntoTheOther() {
        IntBinaryOperator valley = (x, z) -> 100 - Math.max(0, 34 - Math.abs(x - 50));
        for (Link.Kind kind : Link.Kind.values()) for (int skew : new int[]{0, 17}) {
            if (kind == Link.Kind.STEPS) continue;
            Project p = new Project();
            Piece a = piece(p, "squarekeep", 0, 0, 2), b = piece(p, "squarekeep", 90, skew, 0);
            Composer c = new Composer();
            Composer.Result r = c.compose(p, Ground.of(valley));
            Link k = join(p, r, a, b, kind);
            r = c.compose(p, Ground.of(valley));
            assertEquals("", r.links().get(k.id).problem(), kind.name());
            Walker.World w = world(r, valley);
            Socket s = Sockets.resolve(r.pieces().get(a.id).sockets(), k.a.socket), e = Sockets.resolve(r.pieces().get(b.id).sockets(), k.b.socket);
            int in = s.depth() + 1, out = e.depth() + 1;
            Set<Long> seen = Walker.walk(w, s.x() - s.dx() * in, s.y(), s.z() - s.dz() * in, 400_000);
            assertTrue(seen.contains(Walker.key(e.x() - e.dx() * out, e.y(), e.z() - e.dz() * out)), kind + " skew " + skew + ": walked " + seen.size() + " from " + s + " to " + e);
        }
    }

    @Test
    void stepsClimbFromTheGroundToADoor() {
        IntBinaryOperator hill = (x, z) -> x < -12 ? 70 : 80;
        Project p = new Project();
        Piece a = piece(p, "chapel", 0, 0, 0);
        a.steps = false;
        a.fit = Piece.Fit.FOUNDATION;
        Composer c = new Composer();
        Composer.Result r = c.compose(p, Ground.of(hill));
        Socket door = r.pieces().get(a.id).sockets().stream().filter(s -> s.kind() == Socket.Kind.DOOR && s.dx() == -1).findFirst().orElseThrow();
        Link k = new Link();
        k.kind = Link.Kind.STEPS;
        k.a = Link.End.ground(-22, 71, 6);
        k.b = Link.End.socket(a.id, door.id());
        p.add(k);
        r = c.compose(p, Ground.of(hill));
        assertEquals("", r.links().get(k.id).problem());
        Set<Long> seen = Walker.walk(world(r, hill), -24, 71, 7, 200_000);
        assertTrue(seen.contains(Walker.key(door.x() - door.dx() * 3, door.y(), door.z())), "walked " + seen.size() + " to " + door);
    }

    @Test
    void linksSayWhyTheyCannotBeBuilt() {
        Socket east = new Socket("e0", Socket.Kind.FLOOR, 0, 100, 0, 1, 0, 5, 1);
        assertEquals("steep", Composer.problem(Link.Kind.ARCADE, east, null, null, new int[]{20, 140, 0}));
        assertEquals("angle", Composer.problem(Link.Kind.ARCADE, east, null, null, new int[]{-40, 100, 0}));
        assertEquals("long", Composer.problem(Link.Kind.FLYING, east, null, null, new int[]{200, 100, 0}));
        assertEquals("short", Composer.problem(Link.Kind.ARCADE, east, null, null, new int[]{4, 100, 0}));
        assertEquals("", Composer.problem(Link.Kind.ARCADE, east, null, null, new int[]{40, 100, 0}));
    }

    @Test
    void editingGivesTheSameBlocksAsStartingAfresh() {
        Project p = new Project();
        Composer kept = new Composer();
        Ground.Source land = Ground.of(SLOPE);
        Piece a = piece(p, "squarekeep", 0, 0, 0), b = piece(p, "squarekeep", 5, 70, 0);
        Composer.Result r = kept.compose(p, land);
        join(p, r, a, b, Link.Kind.TRESTLE);
        kept.compose(p, land);
        Piece moved = b.copy();
        moved.x += 9;
        moved.turns = 1;
        p.replace(moved);
        assertEquals(blocks(new Composer().compose(p, land).cells()), blocks(kept.compose(p, land).cells()));
        p.remove(moved.id);
        Project only = new Project();
        piece(only, "squarekeep", 0, 0, 0);
        assertEquals(blocks(new Composer().compose(only, land).cells()), blocks(kept.compose(p, land).cells()));
    }

    @Test
    void treesComeDownWhole() {
        Ground.Source flat = Ground.of((x, z) -> 70);
        Ground.Source wood = (x0, z0, x1, z1) -> {
            Ground g = flat.sample(x0, z0, x1, z1);
            for (int tx : new int[]{-3, -30}) {
                for (int y = 71; y < 77; y++) g.trees.put(Ground.cell(tx, y, 0), Ground.LOG);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (dx != 0 || dz != 0) g.trees.put(Ground.cell(tx + dx, 76, dz), Ground.LEAVES);
                if (g.covers(tx, 0, tx, 0)) g.set(tx, 0, 70, 76, "minecraft:grass_block", "minecraft:dirt", "minecraft:stone");
            }
            return g;
        };
        Project p = new Project();
        Piece a = piece(p, "chapel", 0, 0, 0);
        a.steps = false;
        Cells cells = new Composer().compose(p, wood).cells();
        assertEquals(StateIds.AIR, cells.get(-3, 73, 0));
        assertEquals(StateIds.AIR, cells.get(-5, 76, 2));
        assertEquals(StateIds.NONE, cells.get(-30, 73, 0));
        assertEquals(StateIds.NONE, cells.get(-32, 76, 2));
    }

    @Test
    void everyBuildingOffersSomewhereToConnect() {
        for (Presets.Preset preset : Presets.all()) {
            if (preset.id().equals("colossal")) continue;
            Piece q = Piece.of(preset.id(), preset.params(1));
            List<Socket> s = Composer.shape(q.params, 0).sockets();
            // A wall without a walk has nowhere to stand.
            if (q.type().bridge() || q.type().wall() && !q.building().bool(io.github.tjhgibbs.capella.core.params.Params.WALKABLE)) continue;
            // Nor has a row of buttresses: it leans on a wall and has no way in.
            if (q.type() == io.github.tjhgibbs.capella.core.params.Params.BuildingType.BUTTRESS_ROW) {
                assertTrue(s.isEmpty(), preset.id());
                continue;
            }
            // Nor has an open boat: it is stepped into over the side, and a bridge would sit on its gunwale.
            if (q.type() == io.github.tjhgibbs.capella.core.params.Params.BuildingType.SAILBOAT) continue;
            assertFalse(s.isEmpty(), preset.id());
            assertEquals(s.size(), s.stream().map(Socket::id).distinct().count(), preset.id() + " ids are unique");
        }
    }

    private static LinkBuilder.Result link(Link.Kind kind, double[] a, double[] b, int width, Site site) {
        Link k = new Link();
        k.kind = kind;
        k.width = width;
        Ground.Source flat = Ground.of((x, z) -> 63);
        return LinkBuilder.build(k, new LinkBuilder.Point(a[0], (int) a[1], a[2], 0, 0, null, 0), new LinkBuilder.Point(b[0], (int) b[1], b[2], 0, 0, null, 0), site, site.over(flat));
    }

    /** A bridge over a building spans it, and one over a path or another bridge leaves that open. */
    @Test
    void piersKeepOffBuildingsAndOtherWays() {
        int[] box = {30, -20, 52, 20}, roof = new int[23 * 41];
        java.util.Arrays.fill(roof, 80);
        Ground land = Ground.of((x, z) -> 63).sample(25, -25, 57, 25);
        int[] finished = new int[land.w * land.l];
        java.util.Arrays.fill(finished, 63);
        Site over = new Site(List.of(new Site.Plot(9, 25, -25, land.w, land.l, land, finished, box, roof)), List.of(new Site.Way(68, 64, -30, 68, 64, 30, 3)));
        for (int high : new int[]{95, 110, 140}) for (Link.Kind kind : new Link.Kind[]{Link.Kind.GALLERY, Link.Kind.ARCADE}) {
            Cells c = link(kind, new double[]{0, high, 0}, new double[]{90, high, 3}, 7, over).cells();
            int[] met = {0, 0};
            c.forEach((x, y, z, id) -> {
                if (id <= StateIds.AIR) return;
                if (x >= box[0] && x <= box[2] && y <= 80) met[0]++;
                if (Math.abs(x - 68) <= 3 && y <= 68) met[1]++;
            });
            assertEquals(0, met[0], kind + " at " + high + " stands in the building");
            assertEquals(0, met[1], kind + " at " + high + " stands in the way");
        }
    }

    /** At any angle and slope the roof of a gallery has no gap between one column and the next. */
    @Test
    void galleryRoofsAreClosed() {
        for (double[] to : new double[][]{{50, 100, 0}, {50, 88, 0}, {40, 108, 40}, {45, 94, 20}, {-20, 106, 48}}) for (int width : new int[]{5, 7, 9}) {
            Cells c = link(Link.Kind.GALLERY, new double[]{0, 100, 0}, to, width, Site.EMPTY).cells();
            Map<Long, Integer> top = new HashMap<>();
            c.forEach((x, y, z, id) -> {
                if (id > StateIds.AIR) top.merge(Ground.cell(x, 0, z), y, Math::max);
            });
            for (Map.Entry<Long, Integer> e : top.entrySet()) {
                int x = Composer.cx(e.getKey()), z = Composer.cz(e.getKey());
                double t = (x * to[0] + z * to[2]) / Math.hypot(to[0], to[2]);
                if (t < 1 || t > Math.hypot(to[0], to[2]) - 1) continue;
                for (int[] d : Sockets.DIRS) {
                    Integer o = top.get(Ground.cell(x + d[0], 0, z + d[1]));
                    if (o == null || o < 90 || e.getValue() < 90) continue;
                    // Lower than this are the open lights under the eaves.
                    for (int y = Math.max(o, e.getValue() - 1); y <= e.getValue(); y++) assertTrue(c.get(x, y, z) > StateIds.AIR, "gap at " + x + "," + y + "," + z + " to " + to[0] + "," + to[1] + "," + to[2] + " width " + width);
                }
            }
        }
    }

    /** On a slope the side walls stand on the deck with no slit under them. */
    @Test
    void parapetsStandOnTheirDeck() {
        for (Link.Kind kind : new Link.Kind[]{Link.Kind.GALLERY, Link.Kind.ARCADE}) for (double[] to : new double[][]{{50, 112, 0}, {40, 90, 40}}) {
            Cells c = link(kind, new double[]{0, 100, 0}, to, 5, Site.EMPTY).cells();
            c.forEach((x, y, z, id) -> {
                String s = StateIds.name(id);
                if (!s.contains("_slab[") || !s.contains("type=bottom")) return;
                int over = c.get(x, y + 1, z);
                assertTrue(over <= StateIds.AIR || StateIds.name(over).contains("["), "a slit under " + x + "," + (y + 1) + "," + z + " " + StateIds.name(over));
            });
        }
    }

    /** Lamps stand singly, on both sides, however the way slants. */
    @Test
    void lampsStandSingly() {
        for (Link.Kind kind : new Link.Kind[]{Link.Kind.PATH, Link.Kind.STEPS}) for (double[] to : new double[][]{{50, 72, 0}, {40, 72, 40}, {45, 72, 17}, {-20, 72, 48}}) for (int width : new int[]{5, 7}) {
            Cells c = link(kind, new double[]{0, 64, 0}, to, width, Site.EMPTY).cells();
            int[] n = {0};
            c.forEach((x, y, z, id) -> {
                if (!StateIds.name(id).startsWith("minecraft:lantern")) return;
                n[0]++;
                for (int[] d : Sockets.DIRS) for (int up = -1; up <= 1; up++) {
                    assertFalse(StateIds.name(c.get(x + d[0], y + up, z + d[1])).startsWith("minecraft:lantern"), kind + " two lamps at " + x + "," + z);
                }
            });
            assertTrue(n[0] >= 2 * (int) (Math.hypot(to[0], to[2]) / 9) - 2, kind + " to " + to[0] + "," + to[2] + " width " + width + " has " + n[0]);
        }
    }

    /** Steps down from a walled yard go through its edge in the open, not under it. */
    @Test
    void stepsOpenTheYardTheyLeave() {
        IntBinaryOperator land = (x, z) -> 64;
        Project p = new Project();
        Piece hall = piece(p, "greathall", 0, 0, 0);
        hall.autoY = false;
        hall.y = 84;
        hall.margin = 8;
        hall.edge = Piece.Edge.WALL;
        Composer composer = new Composer();
        Socket s = composer.compose(p, Ground.of(land)).pieces().get(hall.id).sockets().stream().filter(q -> q.kind() == Socket.Kind.DOOR && q.y() == 84).findFirst().orElseThrow();
        Link k = new Link();
        k.kind = Link.Kind.STEPS;
        k.width = 5;
        k.a = Link.End.socket(hall.id, s.id());
        int bx = s.x() + s.dx() * 50, bz = s.z() + s.dz() * 50;
        k.b = Link.End.ground(bx, 65, bz);
        p.add(k);
        Composer.Result r = composer.compose(p, Ground.of(land));
        assertEquals("", r.links().get(k.id).problem());
        Walker.World w = world(r, land);
        Set<Long> reached = Walker.walk(w, bx, 65, bz, 200_000);
        assertTrue(reached.contains(Walker.key(s.x() + s.dx() * 2, 84, s.z() + s.dz() * 2)), "climbed");
        int last = 200;
        for (int i = 3; i < 48; i++) {
            int x = s.x() + s.dx() * i, z = s.z() + s.dz() * i, solid = 0;
            for (int y = 64; y < 100; y++) if (r.cells().get(x, y, z) > StateIds.AIR) solid = y;
            assertTrue(solid <= last, "nothing overhead at " + i);
            last = solid;
        }
    }

    /** The fill behind a tall retaining wall never shows, not even at the sides of its arches. */
    @Test
    void retainingWallsHideTheirFill() {
        // Land of a kind no wall is built from.
        Ground.Source land = (x0, z0, x1, z1) -> {
            Ground g = new Ground(x0, z0, x1, z1);
            for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) g.set(x, z, 64, 64, "minecraft:mycelium", "minecraft:clay", "minecraft:netherrack");
            return g;
        };
        for (String id : new String[]{"greathall", "statelytower"}) for (Piece.Base base : Piece.Base.values()) for (int high : new int[]{78, 100}) {
            Project p = new Project();
            Piece q = piece(p, id, 0, 0, 0);
            q.autoY = false;
            q.y = high;
            q.margin = 6;
            q.edge = Piece.Edge.WALL;
            q.base = base;
            Cells c = new Composer().compose(p, land).cells();
            c.forEach((x, y, z, b) -> {
                String s = StateIds.name(b);
                if (y <= 65 || y >= high - 1 || !s.equals("minecraft:clay") && !s.equals("minecraft:netherrack")) return;
                for (int[] d : Sockets.DIRS) {
                    assertTrue(c.get(x + d[0], y, z + d[1]) > StateIds.AIR, id + " " + base + " at " + high + ": " + s + " shows at " + x + "," + y + "," + z);
                }
            });
        }
    }

    private static double noise(double x, double z, int s) {
        int xi = (int) Math.floor(x), zi = (int) Math.floor(z);
        double fx = x - xi, fz = z - zi;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        return (Hash.hash(s, "n", xi, 0, zi) * (1 - fx) + Hash.hash(s, "n", xi + 1, 0, zi) * fx) * (1 - fz)
                + (Hash.hash(s, "n", xi, 0, zi + 1) * (1 - fx) + Hash.hash(s, "n", xi + 1, 0, zi + 1) * fx) * fz;
    }

    static final Map<String, IntBinaryOperator> LANDS = Map.of(
            "flat", (x, z) -> 70,
            "gentle", (x, z) -> (int) (66 + 9 * noise(x / 30.0, z / 30.0, 1)),
            "cliff", (x, z) -> (int) (70 + 5 * noise(x / 20.0, z / 20.0, 2) + (x > 8 * noise(z / 20.0, 0, 3) ? 44 : 0)),
            "canyon", (x, z) -> {
                double e = Math.abs(x - 6 + 12 * Math.sin(z / 30.0));
                return (int) (110 + 6 * noise(x / 20.0, z / 20.0, 4) - (e < 16 ? 52 : e < 24 ? (24 - e) * 6.5 : 0));
            },
            "ridge", (x, z) -> (int) (60 + 6 * noise(x / 20.0, z / 20.0, 5) + 75 * Math.exp(-Math.pow((z + 0.25 * x) / 22, 2))),
            "mesa", (x, z) -> (int) (64 + Math.floor(noise(x / 30.0, z / 30.0, 6) * 5) * 14 + 3 * noise(x / 9.0, z / 9.0, 7)),
            "rough", (x, z) -> (int) (60 + 90 * Math.pow(noise(x / 50.0, z / 50.0, 8), 1.6) + 26 * noise(x / 22.0, z / 22.0, 9)),
            "spikes", (x, z) -> (int) (70 + (noise(x / 6.0, z / 6.0, 10) > 0.72 ? 30 : 0)));

    /** Every building kind, on every sort of land, both ways of meeting it: held up, dug in, and no raw earth cliffs left behind. */
    @Test
    void everySortOfLandIsMetProperly() {
        for (Map.Entry<String, IntBinaryOperator> land : LANDS.entrySet()) for (String preset : new String[]{"parish", "squarekeep", "roundcourt", "abbeychurch", "barracks"}) {
            for (Piece.Fit fit : new Piece.Fit[]{Piece.Fit.TERRACE, Piece.Fit.FOUNDATION}) for (Piece.Edge edge : fit == Piece.Fit.TERRACE ? Piece.Edge.values() : new Piece.Edge[]{Piece.Edge.AUTO}) {
                String tag = preset + " on " + land.getKey() + " " + fit + " " + edge;
                Project p = new Project();
                Piece a = piece(p, preset, -12, 0, 0);
                a.fit = fit;
                a.edge = edge;
                a.steps = false;
                IntBinaryOperator h = land.getValue();
                Composer.Result r = new Composer().compose(p, Ground.of(h));
                Walker.World w = world(r, h);
                var v = Composer.shape(a.params, 0).volume();
                int y = r.pieces().get(a.id).y();
                for (int x = 0; x < v.width; x++) for (int z = 0; z < v.length; z++) {
                    int low = -1;
                    for (int yy = 0; yy <= v.originY && low < 0; yy++) if (!StateIds.isAir(v.get(x, yy, z))) low = yy;
                    if (low < 0) continue;
                    int wx = a.x + x - v.originX, wz = z - v.originZ, top = y - v.originY + low;
                    assertFalse(StateIds.isAir(w.at(wx, top - 1, wz)), tag + " hangs at " + wx + "," + wz);
                    for (int yy = v.originY + 1; yy < Math.min(v.height, v.originY + 12); yy++) {
                        if (StateIds.isAir(v.get(x, yy, z))) assertFalse(w.at(wx, y - v.originY + yy, wz).equals("minecraft:stone"), tag + " buried at " + wx + "," + yy + "," + wz);
                    }
                }
                // Earth the project moved never ends in a drop the land did not have.
                r.cells().forEach((x, yy, z, id) -> {
                    if (!StateIds.name(id).equals("minecraft:grass_block")) return;
                    for (int[] d : Sockets.DIRS) {
                        int nx = x + d[0], nz = z + d[1], drop = 0;
                        while (drop < 9 && StateIds.isAir(w.at(nx, yy - drop, nz))) drop++;
                        int natural = h.applyAsInt(x, z) - h.applyAsInt(nx, nz);
                        assertTrue(drop <= Math.max(5, natural + 5), tag + ": bank drops " + drop + " at " + x + "," + yy + "," + z);
                    }
                });
            }
        }
    }

    /** Where a hill is cut away, what is left of it is faced with masonry, not left as a cliff of bare earth. */
    @Test
    void cutsAreHeldBackByAWall() {
        for (String on : new String[]{"cliff", "ridge", "rough", "mesa"}) for (String preset : new String[]{"parish", "squarekeep", "greathall"}) {
            for (Piece.Fit fit : new Piece.Fit[]{Piece.Fit.TERRACE, Piece.Fit.FOUNDATION}) for (int lift : new int[]{0, -12}) {
                IntBinaryOperator land = LANDS.get(on);
                Project p = new Project();
                Piece q = piece(p, preset, 0, 0, 0);
                q.fit = fit;
                q.lift = lift;
                Cells cells = new Composer().compose(p, Ground.of(land)).cells();
                int[] raw = {0, 0};
                cells.forEach((x, y, z, id) -> {
                    if (id != StateIds.AIR || y > land.applyAsInt(x, z)) return;
                    for (int[] d : Sockets.DIRS) {
                        int nx = x + d[0], nz = z + d[1], top = land.applyAsInt(nx, nz);
                        // Bare for four blocks together: more than a step in a bank.
                        boolean bare = y + 3 <= top;
                        for (int k = 0; k < 4 && bare; k++) bare = cells.get(nx, y + k, nz) == 0 && cells.get(x, y + k, z) == StateIds.AIR;
                        if (bare) raw[0]++;
                    }
                    raw[1]++;
                });
                assertTrue(raw[0] <= 4, preset + " on " + on + " " + fit + " lift " + lift + ": " + raw[0] + " bare of " + raw[1] + " dug");
            }
        }
    }

    /** A terrace over a drop has stores behind its arches that can be walked down to, and one crossed by a link does without. */
    @Test
    void aTallTerraceHidesAnUndercroft() {
        IntBinaryOperator drop = (x, z) -> 60;
        Project p = new Project();
        Piece a = piece(p, "greathall", 0, 0, 0);
        a.params = a.building().set(Params.LENGTH, 31).set(Params.WIDTH, 31).encode();
        a.fit = Piece.Fit.TERRACE;
        a.edge = Piece.Edge.WALL;
        a.base = Piece.Base.ARCADED;
        a.margin = 6;
        a.autoY = false;
        a.y = 90;
        a.steps = false;
        Composer.Result r = new Composer().compose(p, Ground.of(drop));
        Socket door = r.pieces().get(a.id).sockets().stream().filter(s -> s.kind() == Socket.Kind.DOOR).findFirst().orElseThrow();
        Set<Long> seen = Walker.walk(world(r, drop), door.x() + door.dx(), door.y(), door.z() + door.dz(), 400_000);
        int[] low = r.pieces().get(a.id).min(), high = r.pieces().get(a.id).max();
        int below = 0;
        for (int x = low[0] - 8; x <= high[0] + 8; x++) for (int z = low[2] - 8; z <= high[2] + 8; z++) if (seen.contains(Walker.key(x, 80, z))) below++;
        assertTrue(below > 150, "walked on " + below + " blocks of undercroft");
    }

    @Test
    void aPathIsLitAndNeverSteeperThanASlab() {
        Project p = new Project();
        Link k = new Link();
        k.kind = Link.Kind.PATH;
        k.width = 5;
        IntBinaryOperator hills = LANDS.get("gentle");
        k.a = Link.End.ground(0, hills.applyAsInt(0, 0) + 1, 0);
        k.b = Link.End.ground(70, hills.applyAsInt(70, 25) + 1, 25);
        p.add(k);
        Composer.Result r = new Composer().compose(p, Ground.of(hills));
        assertEquals("", r.links().get(k.id).problem());
        Set<Long> seen = Walker.walk(world(r, hills), 0, k.a.y, 0, 400_000);
        assertTrue(seen.contains(Walker.key(70, k.b.y, 25)) || seen.contains(Walker.key(69, k.b.y, 25)), "the far end is reached");
        int[] lamps = {0};
        r.cells().forEach((x, y, z, id) -> { if (StateIds.name(id).startsWith("minecraft:lantern")) lamps[0]++; });
        assertTrue(lamps[0] >= 12, lamps[0] + " lamps");
    }

    @Test
    void aTowerThatComesUnlitIsLit() {
        for (Params.Lighting lighting : Params.Lighting.values()) {
            Project p = new Project();
            Piece a = piece(p, "roundwatchtower", 0, 0, 0);
            a.params = a.building().set(Params.LIGHTING, lighting).encode();
            int[] lamps = {0};
            new Composer().compose(p, Ground.of((x, z) -> 70)).cells().forEach((x, y, z, id) -> { if (StateIds.name(id).contains("lantern")) lamps[0]++; });
            assertEquals(lighting != Params.Lighting.NONE, lamps[0] >= 4, lighting + ": " + lamps[0]);
        }
    }
}
