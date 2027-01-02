package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.KeepPlan;
import io.github.tjhgibbs.capella.core.params.Presets;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Doorways walled up, moved and cut, on every building there is. */
@Execution(ExecutionMode.CONCURRENT)
class DoorsTest {
    /** Everything but the one that takes seconds to build and has nothing the others lack. */
    static Stream<String> presets() {
        return Presets.all().stream().map(Presets.Preset::id).filter(id -> !id.equals("colossal"));
    }

    private static Piece piece(String preset, int turns) {
        Piece p = Piece.of(preset, Presets.get(preset).params(1));
        p.turns = turns;
        return p;
    }

    private static Door wallUp(Piece p, Doors.Mark m) {
        Door d = new Door();
        d.was = m.was();
        return p.add(d);
    }

    private static Door cut(Piece p, Door.Spot at, Door.Kind kind) {
        Door d = new Door();
        d.at = at;
        d.kind = kind;
        return p.add(d);
    }

    private static boolean passable(BlockVolume v, int x, int y, int z) {
        x += v.originX;
        y += v.originY;
        z += v.originZ;
        return x < 0 || y < 0 || z < 0 || x >= v.width || y >= v.height || z >= v.length || Walker.clear(v.get(x, y, z)) || v.get(x, y, z).contains("structure_void");
    }

    /** The building standing on a level field. */
    private static Walker.World field(BlockVolume v) {
        return (x, y, z) -> {
            int vx = x + v.originX, vy = y + v.originY, vz = z + v.originZ;
            String s = vx < 0 || vy < 0 || vz < 0 || vx >= v.width || vy >= v.height || vz >= v.length ? BlockVolume.AIR : v.get(vx, vy, vz);
            return y < 0 && (s.endsWith("air") || s.contains("structure_void")) ? "minecraft:stone" : s.contains("structure_void") ? BlockVolume.AIR : s;
        };
    }

    /** Places for a door a few columns apart all round, at the foot of the wall. */
    private static List<Doors.Fit> places(Piece p, Composer.Shape s, Door.Kind kind, int apart) {
        Doors on = Doors.on(s, p);
        BlockVolume v = s.volume();
        List<Doors.Fit> out = new ArrayList<>();
        for (int[] d : Sockets.DIRS) {
            int span = d[0] != 0 ? v.length : v.width, reach = d[0] != 0 ? v.width : v.length;
            for (int c = apart / 2; c < span; c += apart) for (int i = 0; i < reach / 2; i++) {
                int x = (d[0] > 0 ? v.width - 1 - i : d[0] < 0 ? i : c) - v.originX, z = (d[1] > 0 ? v.length - 1 - i : d[1] < 0 ? i : c) - v.originZ;
                if (passable(v, x, 1, z)) continue;
                Doors.Fit f = on.fit(x, 1, z, d[0], d[1], kind);
                if (f.spot() != null) out.add(f);
                else assertFalse(f.problem().isEmpty());
                break;
            }
        }
        return out;
    }

    @ParameterizedTest
    @MethodSource("presets")
    void everyDoorwayCanBeWalledUp(String preset) {
        for (int turns = 0; turns < 2; turns++) {
            Piece plain = piece(preset, turns);
            Composer.Shape was = Composer.shape(plain);
            for (Doors.Mark m : was.doors()) {
                Piece p = plain.copy();
                Door d = wallUp(p, m);
                Composer.Shape now = Composer.shape(p);
                String at = preset + " turned " + turns + " " + m;
                assertEquals(was.doors().size(), now.doors().size(), at);
                assertEquals(1, now.doors().stream().filter(o -> o.gone() && o.id() == d.id && o.was().equals(m.was())).count(), at);
                // The way through is shut, not just narrower.
                assertFalse(passable(now.volume(), m.x(), m.y(), m.z()) && passable(now.volume(), m.x(), m.y() + 1, m.z()), at);
                // None is left where this one was; the far end of a gate's passage may count as one now.
                Doors on = Doors.on(now, p);
                assertTrue(on.holes().stream().map(h -> on.mark(h, 0, false)).noneMatch(o -> o.dx() == m.dx() && o.dz() == m.dz() && o.y() == m.y()
                        && Math.abs(o.x() - m.x()) + Math.abs(o.z() - m.z()) <= 1), at + " still open");
                assertTrue(now.sockets().size() <= was.sockets().size(), at);
                for (String s : now.gone()) assertTrue(now.sockets().stream().noneMatch(o -> o.id().equals(s)), at);
                assertTrue(near(was.volume(), now.volume(), m.x(), m.y(), m.z(), 14), at + " changed something far away");
            }
        }
    }

    private static boolean near(BlockVolume a, BlockVolume b, int x, int y, int z, int by) {
        for (int vy = 0; vy < a.height; vy++) for (int vz = 0; vz < a.length; vz++) for (int vx = 0; vx < a.width; vx++) {
            if (a.get(vx, vy, vz).equals(b.get(vx, vy, vz))) continue;
            if (Math.abs(vx - a.originX - x) > by || Math.abs(vz - a.originZ - z) > by || vy - a.originY < y - 1 || vy - a.originY > y + 18) return false;
        }
        return true;
    }

    @ParameterizedTest
    @MethodSource("presets")
    void aNewDoorwayLetsYouIn(String preset) {
        Piece plain = piece(preset, 0);
        Composer.Shape was = Composer.shape(plain);
        boolean road = plain.type().group == Params.Group.BRIDGES || plain.type().group == Params.Group.FOUNTAINS;
        int cut = 0, turn = 0;
        boolean large = was.volume().data().length > 200_000;
        for (Door.Kind kind : Door.Kind.values()) for (Doors.Fit f : places(plain, was, kind, large ? 17 : 7)) {
            if (large && turn++ % 3 != 0) continue;
            Piece p = plain.copy();
            Door d = cut(p, f.spot(), kind);
            Composer.Shape now = Composer.shape(p);
            String at = preset + " " + kind + " " + f;
            Doors.Mark m = now.doors().get(now.doors().size() - 1);
            assertEquals(d.id, m.id(), at);
            assertEquals("", m.problem(), at);
            assertEquals(List.of(f.x(), f.y(), f.z(), f.dx(), f.dz(), f.height()), List.of(m.x(), m.y(), m.z(), m.dx(), m.dz(), m.height()), "what was shown is what is built: " + at);
            Walker.World w = field(now.volume());
            // Straight in from the face until past the wall.
            int in = 0;
            for (int k = 0; k <= Doors.MAX_WALL + 7; k++) {
                int x = f.x() - f.dx() * k, z = f.z() - f.dz() * k;
                if (passable(was.volume(), x, f.y(), z) && passable(was.volume(), x, f.y() + 1, z) && k > 0) break;
                assertTrue(passable(now.volume(), x, f.y(), z) && passable(now.volume(), x, f.y() + 1, z), at + " blocked " + k + " in");
                assertFalse(Double.isNaN(Walker.stand(w, x, f.y(), z)), at + " no floor " + k + " in");
                in = k;
            }
            Set<Long> seen = Walker.walk(w, f.x(), f.y(), f.z(), 400);
            int bx = f.x() - f.dx() * (in + 1), bz = f.z() - f.dz() * (in + 1);
            // A floor of slabs is half a step down.
            assertTrue(seen.contains(Walker.key(bx, f.y(), bz)) || seen.contains(Walker.key(bx, f.y() - 1, bz)), at + " leads nowhere");
            assertTrue(near(was.volume(), now.volume(), f.x(), f.y(), f.z(), 14), at + " changed something far away");
            for (String s : now.volume().palette()) assertFalse(s.isEmpty() || !s.startsWith("minecraft:"), at + " " + s);
            cut++;
        }
        if (road) assertEquals(0, cut);
        else if (!preset.equals("flyingbuttresses")) assertTrue(cut >= 3, preset + " takes a door in only " + cut + " places");
    }

    @Test
    void doorsTurnWithTheBuilding() {
        for (String preset : new String[]{"parish", "greathall", "squarekeep", "cottage", "octagoncourt", "warehouse"}) {
            Piece plain = piece(preset, 0);
            Composer.Shape level = Composer.shape(plain);
            List<Door> doors = new ArrayList<>();
            for (Door.Kind kind : Door.Kind.values()) {
                List<Doors.Fit> f = places(plain, level, kind, 5);
                Doors.Fit one = f.get(kind.ordinal() * 3 % f.size());
                Piece q = plain.copy();
                doors.add(cut(q, one.spot(), kind));
                for (int turns = 0; turns < 4; turns++) {
                    Piece t = q.copy();
                    t.turns = turns;
                    BlockVolume a = Composer.shape(q).volume(), b = Composer.shape(t).volume();
                    int wrong = 0;
                    for (int y = -1; y < 14; y++) for (int z = -a.originZ; z < a.length - a.originZ; z++) for (int x = -a.originX; x < a.width - a.originX; x++) {
                        int tx = x, tz = z;
                        for (int k = 0; k < turns; k++) {
                            int o = tx;
                            tx = -tz;
                            tz = o;
                        }
                        if (passable(a, x, y, z) != passable(b, tx, y, tz)) wrong++;
                    }
                    assertEquals(0, wrong, preset + " " + kind + " turned " + turns);
                }
            }
            // The walled-up front door too.
            Doors.Mark front = level.doors().get(0);
            for (int turns = 0; turns < 4; turns++) {
                Piece t = plain.copy();
                t.turns = turns;
                wallUp(t, front);
                assertEquals(1, Composer.shape(t).doors().stream().filter(Doors.Mark::gone).count(), preset + " turned " + turns);
            }
        }
    }

    @Test
    void changesSurviveSavingAndNonsenseDoesNot() {
        Piece p = piece("chapel", 1);
        String before = p.toJson();
        assertFalse(before.contains("doors"), "a building as it comes is saved as it always was");
        Door moved = new Door();
        moved.was = new Door.Spot(0, 0, 0, -1, 0);
        moved.at = new Door.Spot(9, 0, -7, 0, -1);
        moved.kind = Door.Kind.ARCH;
        moved.balcony = true;
        p.add(moved);
        Door same = new Door();
        same.was = same.at = new Door.Spot(3, 0, 3, 0, 1);
        same.kind = null;
        same.balcony = true;
        p.add(same);
        wallUp(p, Composer.shape(piece("chapel", 1)).doors().get(1));
        Piece q = Piece.fromJson(p.toJson());
        assertEquals(p.toJson(), q.toJson());
        assertEquals(3, q.doors.size());
        assertTrue(q.doors.get(1).asBuilt() && q.doors.get(1).balcony);
        assertEquals(moved.at, q.doors.get(0).at);
        assertEquals(Door.Kind.ARCH, q.doors.get(0).kind);
        assertTrue(q.doors.get(0).balcony);
        assertEquals(p.toJson(), p.copy().toJson());
        String bad = before.substring(0, before.length() - 1) + ",\"doors\":[3,null,{\"id\":1},{\"id\":2,\"at\":[1,2]},{\"id\":3,\"at\":[1,2,3,1,1]},{\"id\":4,\"at\":[9e9,0,0,0,1],\"kind\":\"PORTHOLE\"},{\"id\":4,\"at\":[1,0,0,0,1]}]}";
        Piece r = Piece.fromJson(bad);
        assertEquals(1, r.doors.size(), "only what makes sense, and each id once");
        assertEquals(new Door.Spot(1024, 0, 0, 0, 1), r.doors.get(0).at);
        assertNotNull(Composer.shape(r), "a door a mile away is only a door that does not fit");
        assertFalse(Composer.shape(r).doors().stream().filter(m -> m.id() == 4).findFirst().orElseThrow().problem().isEmpty());
    }

    @Test
    void aDoorKeepsItsPlaceWhenTheBuildingGrows() {
        Piece p = piece("greathall", 0);
        Composer.Shape s = Composer.shape(p);
        // Into the hall itself, not through a window on to the stair behind it.
        Doors.Fit side = places(p, s, Door.Kind.ARCH, 5).stream().filter(f -> f.dz() > 0 && f.y() == 0).findFirst().orElseThrow();
        Door d = cut(p, side.spot(), Door.Kind.ARCH);
        wallUp(p, s.doors().get(0));
        BuildingParams b = p.building();
        for (int wide : new int[]{b.integer(Params.WIDTH) + 6, b.integer(Params.WIDTH) + 12, b.integer(Params.WIDTH) - 4}) {
            Piece q = p.copy();
            q.params = b.copy().set(Params.WIDTH, wide).encode();
            Composer.Shape now = Composer.shape(q);
            Doors.Mark m = now.doors().stream().filter(o -> o.id() == d.id).findFirst().orElseThrow();
            assertEquals("", m.problem(), "at width " + wide);
            assertEquals(1, m.dz());
            assertTrue(Math.abs(m.x() - side.x()) <= 8);
            assertEquals(1, now.doors().stream().filter(Doors.Mark::gone).count());
        }
    }

    private static Walker.World world(Composer.Result r, IntBinaryOperator land) {
        return (x, y, z) -> {
            int id = r.cells().get(x, y, z);
            if (id != 0) return StateIds.name(id);
            return y <= land.applyAsInt(x, z) ? "minecraft:stone" : "minecraft:air";
        };
    }

    @Test
    void stepsGoToTheDoorWhereItIsNow() {
        // Falling away to the south, so a side door needs a flight.
        IntBinaryOperator land = (x, z) -> 90 - Math.floorDiv(Math.max(0, z), 2);
        Piece plain = piece("greathall", 0);
        plain.y = 80;
        Composer.Shape s = Composer.shape(plain);
        Doors.Mark front = s.doors().get(0);
        Doors.Fit side = places(plain, s, Door.Kind.DOUBLE, 5).stream().filter(f -> f.dz() > 0).findFirst().orElseThrow();
        Project p = new Project();
        Piece q = plain.copy();
        Door d = wallUp(q, front);
        d.at = side.spot();
        d.kind = Door.Kind.DOUBLE;
        p.add(q);
        Composer.Result r = new Composer().compose(p, Ground.of(land));
        Composer.PieceInfo info = r.pieces().get(q.id);
        assertEquals(1, info.sockets().stream().filter(o -> o.kind() == Socket.Kind.DOOR).count());
        Socket at = info.sockets().stream().filter(o -> o.kind() == Socket.Kind.DOOR).findFirst().orElseThrow();
        assertEquals(1, at.dz(), "the only way in is at the side");
        assertTrue(info.notes().isEmpty(), info.notes().toString());
        Walker.World w = world(r, land);
        Set<Long> seen = Walker.walk(w, at.x(), at.y(), at.z(), 60_000);
        assertTrue(seen.contains(Walker.key(at.x(), at.y(), at.z() - 6)), "in");
        int far = at.z() + 34;
        boolean out = false;
        for (int x = at.x() - 20; x <= at.x() + 20 && !out; x++) out = seen.contains(Walker.key(x, land.applyAsInt(x, far) + 1, far));
        assertTrue(out, "and out, down to the land below");
    }

    @Test
    void aBridgeFollowsTheDoorItIsJoinedTo() {
        IntBinaryOperator flat = (x, z) -> 80;
        Project p = new Project();
        Piece a = p.add(piece("greathall", 2));
        Piece b = piece("greathall", 0);
        // Broad enough for a second door beside the first: in a narrower hall the stairs take the corners.
        b.params = b.building().set(Params.WIDTH, 27).encode();
        b.x = 60;
        p.add(b);
        // Front to front.
        Composer c = new Composer();
        Composer.Result r = c.compose(p, Ground.of(flat));
        Socket sa = r.pieces().get(a.id).sockets().stream().filter(s -> s.kind() == Socket.Kind.DOOR).findFirst().orElseThrow();
        Socket sb = r.pieces().get(b.id).sockets().stream().filter(s -> s.kind() == Socket.Kind.DOOR).findFirst().orElseThrow();
        Link k = new Link();
        k.kind = Link.Kind.PATH;
        k.width = 5;
        k.a = Link.End.socket(a.id, sa.id());
        k.b = Link.End.socket(b.id, sb.id());
        p.add(k);
        r = c.compose(p, Ground.of(flat));
        assertEquals("", r.links().get(k.id).problem());
        double[] end = r.links().get(k.id).b();

        // Moved: the path goes to where it is now.
        Composer.Shape s = Composer.shape(b);
        Doors.Mark front = s.doors().get(0);
        Piece moved = b.copy();
        Door d = wallUp(moved, front);
        Piece shut = moved.copy();
        shut.door(d.id).at = null;
        Doors.Fit to = Doors.on(Composer.shape(shut), shut).fit(front.x(), 1, front.z() + 5, front.dx(), front.dz(), Door.Kind.SINGLE);
        assertNotNull(to.spot(), to.problem());
        d.at = to.spot();
        p.replace(moved);
        r = c.compose(p, Ground.of(flat));
        assertEquals("", r.links().get(k.id).problem());
        assertEquals(b.z + to.z(), r.links().get(k.id).b()[2], "from " + end[2]);
        assertTrue(Math.abs(r.links().get(k.id).b()[2] - end[2]) >= 3);

        // Walled up: it has lost its end, and does not run off to some other floor.
        p.replace(shut);
        r = c.compose(p, Ground.of(flat));
        assertEquals("missing", r.links().get(k.id).problem());

        // And back as it was.
        p.replace(b);
        r = c.compose(p, Ground.of(flat));
        assertEquals("", r.links().get(k.id).problem());
        assertEquals(end[2], r.links().get(k.id).b()[2]);
    }

    /** A door on each upper floor of a tower: open to the air, joined to nothing below, and with a balcony if asked for. */
    @Test
    void doorsHighUpTheWall() {
        IntBinaryOperator flat = (x, z) -> 80;
        for (String preset : new String[]{"squarekeep", "roundwatchtower", "westtower", "granary", "townhouse", "cathedral"}) {
            Piece plain = piece(preset, 0);
            // The keep's outside stair is a way down from a balcony beside it.
            if (preset.equals("squarekeep")) plain.params = Presets.get(preset).params(1).set(Params.FOREBUILDING, false).encode();
            plain.autoY = false;
            plain.y = 81;
            Composer.Shape s = Composer.shape(plain);
            Doors on = Doors.on(s, plain);
            BlockVolume v = s.volume();
            Set<Integer> floors = new HashSet<>();
            for (int d = 0; d < 4; d++) for (int y = 5; y < Math.min(60, v.height - v.originY - 3); y += 3) {
                int[] dir = Sockets.DIRS[d];
                int mid = (dir[0] != 0 ? v.length : v.width) / 2, reach = (dir[0] != 0 ? v.width : v.length) / 2;
                Doors.Fit f = null;
                for (int i = 0; i < reach && f == null; i++) {
                    int x = (dir[0] > 0 ? v.width - 1 - i : dir[0] < 0 ? i : mid) - v.originX, z = (dir[1] > 0 ? v.length - 1 - i : dir[1] < 0 ? i : mid) - v.originZ;
                    if (!passable(v, x, y, z)) f = on.fit(x, y, z, dir[0], dir[1], Door.Kind.SINGLE);
                }
                if (f == null || f.spot() == null || f.y() < 4 || f.dx() != dir[0] || f.dz() != dir[1] || !floors.add(f.y() * 4 + d)) continue;
                String at = preset + " " + f;
                Project bare = new Project(), hung = new Project();
                Piece p = plain.copy(), q = plain.copy();
                cut(p, f.spot(), Door.Kind.SINGLE);
                cut(q, f.spot(), Door.Kind.SINGLE).balcony = true;
                bare.add(p);
                hung.add(q);
                Composer.Result a = new Composer().compose(bare, Ground.of(flat)), b = new Composer().compose(hung, Ground.of(flat)), none = new Composer().compose(only(plain), Ground.of(flat));
                Composer.PieceInfo info = a.pieces().get(p.id);
                Socket door = info.sockets().stream().filter(o -> o.id().contains(".d")).findFirst().orElseThrow(() -> new AssertionError(at + " has nothing to join to"));
                assertEquals(info.y() + f.y(), door.y(), at);
                assertEquals(none.pieces().get(1).notes(), info.notes(), "no steps are tried from up there: " + at);
                Walker.World w = world(a, flat);
                Set<Long> in = Walker.walk(w, door.x(), door.y(), door.z(), 300);
                assertTrue(in.size() > 3, at + " leads in");
                boolean room = true;
                for (int k = 1; k <= 3; k++) for (int h = 0; h < 2; h++) room &= passable(v, f.x() + f.dx() * k, f.y() + h, f.z() + f.dz() * k);
                if (!room) continue;
                // The balcony: two steps out to a rail that is there all round. Shut in from behind, there is nowhere else to go.
                Walker.World wb = world(b, flat), shut = (x, h, z) -> {
                    int out = (x - door.x()) * door.dx() + (z - door.z()) * door.dz(), side = Math.abs((x - door.x()) * door.dz()) + Math.abs((z - door.z()) * door.dx());
                    return out < (side == 0 ? 0 : -4) ? "minecraft:stone" : wb.at(x, h, z);
                };
                Set<Long> seen = Walker.walk(shut, door.x(), door.y(), door.z(), 2000);
                assertTrue(seen.contains(Walker.key(door.x() + door.dx() * 2, door.y(), door.z() + door.dz() * 2)), at + " out onto it");
                assertFalse(seen.contains(Walker.key(door.x() + door.dx() * 3, door.y(), door.z() + door.dz() * 3)), at + " and no further");
                assertFalse(wb.at(door.x() + door.dx() * 3, door.y(), door.z() + door.dz() * 3).endsWith("air"), at + " a rail");
                // Where the wall has no ledges of its own to climb out along.
                if (List.of("squarekeep", "roundwatchtower", "townhouse").contains(preset)) assertTrue(seen.size() < 40, at + " and nobody falls off");
            }
            assertTrue(floors.size() >= (preset.equals("townhouse") ? 1 : 4), preset + " has doors on only " + floors.size() + " upper floors");
        }
    }

    private static Project only(Piece p) {
        Project one = new Project();
        one.add(p.copy());
        return one;
    }

    @Test
    void aBalconyGivesWayToTheGroundAndToABridge() {
        IntBinaryOperator flat = (x, z) -> 80;
        Piece keep = piece("squarekeep", 0);
        Composer.Shape s = Composer.shape(keep);
        // The front door is on the ground: a balcony there is only a doorstep.
        Piece low = keep.copy();
        Door d = wallUp(low, s.doors().get(0));
        d.at = d.was;
        d.kind = null;
        assertTrue(d.asBuilt());
        assertEquals(blocks(new Composer().compose(only(keep), Ground.of(flat))), blocks(new Composer().compose(only(low), Ground.of(flat))), "left as built is left alone");
        d.balcony = true;
        assertEquals(blocks(new Composer().compose(only(keep), Ground.of(flat))), blocks(new Composer().compose(only(low), Ground.of(flat))));
        Composer.Shape same = Composer.shape(low);
        assertEquals(s.sockets(), same.sockets());
        assertEquals(d.id, same.doors().stream().filter(m -> m.was() != null && m.was().equals(d.was)).findFirst().orElseThrow().id());

        // High up on both of two keeps, facing each other, with a bridge between.
        BlockVolume v = s.volume();
        Doors on = Doors.on(s, keep);
        Doors.Fit east = null, west = null;
        for (int off = 0; off < 5 && (east == null || west == null); off++) {
            Doors.Fit e = on.fit(v.width - 1 - v.originX - 2, 14, off, 1, 0, Door.Kind.SINGLE), w = on.fit(2 - v.originX, 14, off, -1, 0, Door.Kind.SINGLE);
            if (east == null && e.spot() != null && e.dx() == 1) east = e;
            if (west == null && w.spot() != null && w.dx() == -1) west = w;
        }
        assertNotNull(east);
        assertNotNull(west);
        Project p = new Project();
        Piece a = p.add(keep.copy()), b = keep.copy();
        b.x = 70;
        p.add(b);
        cut(a, east.spot(), Door.Kind.SINGLE).balcony = true;
        cut(b, west.spot(), Door.Kind.SINGLE).balcony = true;
        Composer c = new Composer();
        int before = blocks(c.compose(p, Ground.of(flat)));
        Socket[] ends = Composer.pair(c.compose(p, Ground.of(flat)).pieces().get(a.id).sockets(), c.compose(p, Ground.of(flat)).pieces().get(b.id).sockets(), Link.Kind.TRESTLE);
        assertTrue(ends[0].id().contains(".d") && ends[1].id().contains(".d"), "the doors put there are what a bridge picks: " + ends[0] + " " + ends[1]);
        Link k = new Link();
        k.kind = Link.Kind.TRESTLE;
        k.width = 3;
        k.a = Link.End.socket(a.id, ends[0].id());
        k.b = Link.End.socket(b.id, ends[1].id());
        p.add(k);
        Composer.Result r = c.compose(p, Ground.of(flat));
        assertEquals("", r.links().get(k.id).problem());
        Set<Long> seen = Walker.walk(world(r, flat), ends[0].x(), ends[0].y(), ends[0].z(), 60_000);
        assertTrue(seen.contains(Walker.key(ends[1].x() + 1, ends[1].y(), ends[1].z())), "across, with no rail in the way");
        assertTrue(before != 0);

        // A floor up, the bridge goes up with it.
        Piece up = a.copy();
        Door door = up.doors.get(0);
        Piece without = a.copy();
        without.doors.clear();
        Doors.Fit higher = Doors.on(Composer.shape(without), without).fit(east.x(), east.y() + 7, east.z(), 1, 0, Door.Kind.SINGLE);
        assertNotNull(higher.spot(), higher.problem());
        assertTrue(higher.y() >= east.y() + 4);
        door.at = higher.spot();
        p.replace(up);
        r = c.compose(p, Ground.of(flat));
        assertEquals("", r.links().get(k.id).problem());
        assertEquals(r.pieces().get(a.id).y() + higher.y(), r.links().get(k.id).a()[1]);
        Socket top = Sockets.resolve(r.pieces().get(a.id).sockets(), k.a.socket);
        seen = Walker.walk(world(r, flat), top.x(), top.y(), top.z(), 60_000);
        assertTrue(seen.contains(Walker.key(ends[1].x() + 1, ends[1].y(), ends[1].z())), "across from a floor up");

        // Taken away, it has lost its end.
        p.replace(without);
        assertEquals("missing", c.compose(p, Ground.of(flat)).links().get(k.id).problem());
    }

    private static int blocks(Composer.Result r) {
        int[] hash = {0};
        r.cells().forEach((x, y, z, id) -> hash[0] += java.util.Objects.hash(x, y, z, StateIds.name(id)));
        return hash[0];
    }

    /** Every one of its own doors takes another look where it is, or says why it cannot. */
    @Test
    void anotherKindInTheSamePlace() {
        int done = 0, all = 0;
        for (String preset : new String[]{"parish", "chapel", "greathall", "squarekeep", "cottage", "farmhouse", "barracks", "townchurch", "westtower", "cloister", "abbey"}) {
            Piece plain = piece(preset, 0);
            for (Doors.Mark m : Composer.shape(plain).doors()) {
                Piece p = plain.copy();
                Door d = wallUp(p, m);
                d.at = m.was();
                d.kind = m.kind() == Door.Kind.SINGLE ? Door.Kind.DOUBLE : Door.Kind.SINGLE;
                Doors.Mark now = Composer.shape(p).doors().stream().filter(o -> o.id() == d.id).findFirst().orElseThrow();
                all++;
                if (!now.problem().isEmpty()) continue;
                done++;
                assertEquals(d.kind, now.kind());
                assertTrue(Math.abs(now.x() - m.x()) + Math.abs(now.z() - m.z()) <= 12, preset + " " + m + " became " + now);
            }
        }
        assertTrue(done * 10 >= all * 7, done + " of " + all);
    }

    @Test
    void aWallTakesAPosternAndABridgeNothing() {
        Piece p = piece("curtainwall", 0);
        Composer.Shape s = Composer.shape(p);
        Doors.Fit f = Doors.on(s, p).fit(12, 1, s.volume().length - s.volume().originZ - 2, 0, 1, Door.Kind.ARCH);
        assertNotNull(f.spot(), f.problem());
        cut(p, f.spot(), Door.Kind.ARCH);
        Composer.Shape now = Composer.shape(p);
        for (int z = -now.volume().originZ; z < now.volume().length - now.volume().originZ; z++) {
            assertTrue(passable(now.volume(), f.x(), 0, z) && passable(now.volume(), f.x(), 1, z), "right through, blocked at " + z);
        }
        Piece bridge = piece("gothicbridge", 0);
        assertEquals("bridge", Doors.on(Composer.shape(bridge), bridge).fit(0, 1, 0, -1, 0, Door.Kind.SINGLE).problem());
    }

    /** Any pile of changes to any building gives a building, the same one each time, and never harms the original. */
    @Test
    void anyNumberOfChanges() {
        List<String> all = presets().filter(id -> Presets.get(id).params(1).get(Params.TYPE).group != Params.Group.BRIDGES).toList();
        Random rng = new Random(7);
        for (int run = 0; run < 25; run++) {
            Piece p = piece(all.get(rng.nextInt(all.size())), rng.nextInt(4));
            Composer.Shape was = Composer.shape(p);
            int before = java.util.Arrays.hashCode(was.volume().data());
            List<Doors.Mark> own = new ArrayList<>(was.doors());
            for (int n = rng.nextInt(6); n >= 0; n--) {
                Door d = new Door();
                if (!own.isEmpty() && rng.nextBoolean()) d.was = own.remove(rng.nextInt(own.size())).was();
                d.kind = Door.Kind.values()[rng.nextInt(4)];
                if (d.was == null || rng.nextBoolean()) {
                    List<Doors.Fit> f = places(p, Composer.shape(p), d.kind, 9);
                    if (!f.isEmpty()) d.at = f.get(rng.nextInt(f.size())).spot();
                }
                if (d.was != null || d.at != null) p.add(d);
            }
            Composer.Shape now = Composer.shape(p);
            assertEquals(before, java.util.Arrays.hashCode(was.volume().data()), "the original is left alone");
            Set<Integer> ids = new HashSet<>();
            for (Doors.Mark m : now.doors()) assertTrue(m.id() == 0 || ids.add(m.id()));
            assertEquals(p.doors.size(), ids.size(), p.toJson());
            Set<String> sockets = new HashSet<>();
            for (Socket s : now.sockets()) assertTrue(sockets.add(s.id()), "one of each socket: " + s.id());
        }
    }

    static Stream<String> looked() {
        return Stream.of("squarekeep", "roundwatchtower", "gothicturret", "westtower", "cathedral", "townhouse", "parish", "granary", "abbeychurch");
    }

    /** What is pointed at from outside may be the side of a window's recess, or something indoors seen through it. */
    @ParameterizedTest
    @MethodSource("looked")
    void aDoorGoesInTheWallThatWasPointedAt(String preset) {
        Piece p = piece(preset, 1);
        // The keep's outside stair has walls of its own, with no room behind them.
        List<int[]> newels = new ArrayList<>();
        if (preset.equals("squarekeep")) {
            BuildingParams keep = Presets.get(preset).params(1).set(Params.FOREBUILDING, false);
            p.params = keep.encode();
            for (KeepPlan.Newel n : new KeepPlan(keep).newels) newels.add(new int[]{-n.cz(), n.cx()});
        }
        Composer.Shape s = Composer.shape(p);
        BlockVolume v = s.volume();
        Doors on = Doors.on(s, p);
        int hits = 0, found = 0, away = 0, far = 0;
        for (int[] d : Sockets.DIRS) for (double slant : new double[]{0, 0.3}) {
            double mx = v.width / 2.0 - v.originX, mz = v.length / 2.0 - v.originZ, back = Math.max(v.width, v.length) / 2.0 + 25;
            double[] eye = {mx + d[0] * back + d[1] * back * slant, 14, mz + d[1] * back + d[0] * back * slant};
            for (int a = -v.width / 2; a < v.width / 2; a += 2) for (int y = 1; y < Math.min(40, v.height - v.originY); y += 3) {
                double[] to = {mx + d[1] * a, y + 0.4, mz + d[0] * a};
                double dx = to[0] - eye[0], dy = to[1] - eye[1], dz = to[2] - eye[2], l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                int[] was = null;
                for (double t = 0; t < l + back; t += 0.02) {
                    int x = (int) Math.floor(eye[0] + dx / l * t), yy = (int) Math.floor(eye[1] + dy / l * t), z = (int) Math.floor(eye[2] + dz / l * t);
                    if (was != null && was[0] == x && was[1] == yy && was[2] == z) continue;
                    if (passable(v, x, yy, z)) {
                        was = new int[]{x, yy, z};
                        continue;
                    }
                    // Behind the wall of a stair turret are only treads.
                    if (newels.stream().anyMatch(n -> Math.abs(x - n[0]) <= 3 && Math.abs(z - n[1]) <= 3)) break;
                    double[] at = {eye[0] + dx / l * t, eye[1] + dy / l * t, eye[2] + dz / l * t};
                    hits++;
                    Doors.Fit f = on.aim(eye, at, x, yy, z, Integer.signum(was[0] - x), was[0] != x ? 0 : Integer.signum(was[2] - z), Door.Kind.SINGLE, (i, k) -> 0);
                    if (f.spot() == null) break;
                    found++;
                    if ((eye[0] - f.x() - 0.5) * f.dx() + (eye[2] - f.z() - 0.5) * f.dz() <= 0) away++;
                    double q = ((f.x() + 0.5 - eye[0]) * dx + (f.z() + 0.5 - eye[2]) * dz) / (dx * dx + dz * dz);
                    if (Math.hypot(eye[0] + dx * q - f.x() - 0.5, eye[2] + dz * q - f.z() - 0.5) > 4.5) far++;
                    break;
                }
            }
        }
        assertEquals(0, away, "a door on a side that cannot be seen");
        assertTrue(far * 100 <= found, far + " of " + found + " doors far from where was pointed");
        // Churches are high walls with nothing to stand on behind them, and roofs. A tower has a floor behind nearly every window.
        boolean tower = preset.equals("squarekeep") || preset.endsWith("watchtower") || preset.equals("granary");
        assertTrue(found * 100 >= hits * (tower ? 95 : 15), found + " doors for " + hits + " places pointed at");
    }

    /** A bridge that lost its door stays lost when another door is put in, also after saving. */
    @Test
    void aNewDoorIsNotAnOldOne() {
        Piece p = piece("squarekeep", 0);
        List<Doors.Fit> to = places(p, Composer.shape(p), Door.Kind.SINGLE, 5);
        Door first = cut(p, to.get(0).spot(), Door.Kind.SINGLE);
        int was = first.id;
        String socket = Composer.shape(p).sockets().stream().map(Socket::id).filter(s -> s.endsWith(".d" + was)).findFirst().orElseThrow();
        p.doors.remove(first);
        p = p.copy();
        Door second = cut(p, to.get(to.size() - 1).spot(), Door.Kind.SINGLE);
        assertTrue(second.id != was, "the same id twice");
        assertEquals(null, Sockets.resolve(Composer.shape(p).sockets(), socket));
        assertEquals(p.toJson(), p.copy().toJson());
        // Nothing extra is written for a building whose doors were never touched.
        assertEquals(piece("squarekeep", 0).toJson(), Piece.fromJson(piece("squarekeep", 0).toJson()).toJson());
        assertFalse(piece("squarekeep", 0).toJson().toLowerCase().contains("door"));
    }

    /** A new door takes the place of the connection point next to it, and a bridge that was joined there comes to the door. */
    @ParameterizedTest
    @MethodSource("looked")
    void aBridgeComesToADoorPutInWhereItArrives(String preset) {
        IntBinaryOperator flat = (x, z) -> 80;
        Piece plain = piece(preset, 0);
        Composer.Shape s = Composer.shape(plain);
        Doors on = Doors.on(s, plain);
        int tried = 0;
        for (Socket o : s.sockets()) {
            if (o.kind() == Socket.Kind.DOOR || tried >= 12) continue;
            for (int up = -1; up <= 1; up++) for (int off = -4; off <= 4; off += 2) {
                Doors.Fit f = on.fit(o.x() + (o.dx() == 0 ? off : 0), o.y() + up, o.z() + (o.dz() == 0 ? off : 0), o.dx(), o.dz(), Door.Kind.SINGLE);
                if (f.spot() == null) continue;
                Piece q = plain.copy();
                Door d = cut(q, f.spot(), Door.Kind.SINGLE);
                Composer.Shape now = Composer.shape(q);
                if (now.sockets().stream().anyMatch(k -> k.id().equals(o.id()))) continue;
                Socket door = now.sockets().stream().filter(k -> k.id().endsWith(".d" + d.id)).findFirst().orElseThrow();
                Project p = new Project();
                p.add(q);
                Link k = new Link();
                k.kind = Link.Kind.TRESTLE;
                k.a = Link.End.socket(q.id, o.id());
                k.b.x = o.x() + o.dx() * 40;
                k.b.y = 80;
                k.b.z = o.z() + o.dz() * 40;
                p.add(k);
                Composer.LinkInfo i = new Composer().compose(p, Ground.of(flat)).links().get(k.id);
                assertEquals((door.x() + door.dx()) + "," + (door.z() + door.dz()), (int) i.a()[0] + "," + (int) i.a()[2], "from " + o + " to " + door);
                tried++;
                off = up = 5;
            }
        }
        if (preset.equals("squarekeep")) assertTrue(tried > 3, "tried " + tried);
    }

    /** Settings from the full editor may make it another kind of building, which stands another way. */
    @Test
    void anotherKindOfBuildingStandsItsOwnWay() {
        for (String[] pair : new String[][]{{"quay", "parish"}, {"curtainwall", "parish"}, {"squarekeep", "parish"}, {"parish", "quay"}, {"parish", "curtainwall"}, {"minstergrid", "parish"}, {"cog", "squarekeep"}}) {
            Piece p = piece(pair[0], 1), fresh = piece(pair[1], 1);
            p.become(Presets.get(pair[1]).params(1));
            assertEquals(List.of(fresh.params, fresh.fit, fresh.autoY, fresh.steps, fresh.margin, fresh.base), List.of(p.params, p.fit, p.autoY, p.steps, p.margin, p.base), pair[0] + " to " + pair[1]);
        }
        // What was chosen by hand stays where both kinds would have started alike.
        Piece p = piece("squarekeep", 1);
        p.fit = Piece.Fit.TERRACE;
        p.margin = 9;
        p.steps = false;
        p.become(Presets.get("roundwatchtower").params(1));
        assertEquals(List.of(Piece.Fit.TERRACE, 9, false), List.of(p.fit, p.margin, p.steps));
    }
}
