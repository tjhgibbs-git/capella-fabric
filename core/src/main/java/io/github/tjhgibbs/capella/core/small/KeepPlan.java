package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.List;

/**
 * What goes where in a square keep, worked out before a block is laid: the storeys and their purposes, the cross wall,
 * the bays of the faces and every step of every stair. West door at the origin, the keep running to +x; levels are
 * where feet stand, from 0 to the wall walk at {@link #h}.
 */
public final class KeepPlan {
    /** What a storey is for. A double one has a gallery round it half way up. */
    public enum Room { UNDERCROFT, HALL, SOLAR, ARMOURY, LIBRARY, CHAMBERS, KITCHEN, COUNCIL, STORES, GARRISON }

    /** {@code gallery} is the level of the walk round a double storey, or -1. */
    public record Storey(Room room, int floor, int top, int gallery) {
        public int tall() { return top - floor; }
    }

    /** One cell of a stair: {@code y} is the block stood on. A null facing is a flat cell. */
    public record Step(int x, int y, int z, String facing) {
        public boolean stair() { return facing != null; }
        /** Where feet are on it. */
        public int feet() { return stair() ? y : y + 1; }
    }

    /** A straight or dog-legged flight, two abreast, from one floor to the next; {@code side} is the half it is in, -1 or 1. */
    public record Flight(int floor, int top, int side, List<Step> steps) {}

    /** A newel stair in the corner turret at {@code cx, cz}; {@code ix, iz} point to the middle of the keep. */
    public record Newel(int cx, int cz, int ix, int iz, List<Step> steps) {}

    /** A window bay of a face: the cells at its centre, and how far it is clear to each side of them. */
    public record Bay(int a, int b, int half, boolean middle) {}

    public final int w, h, z0, z1;
    /** Wall thickness, and the radius of the corner turrets. */
    public final int t, r;
    /** First and last column of the clear inside. */
    public final int x0, x1, rz0, rz1;
    /** The cross wall's first and last column; equal to -1 when there is none. */
    public final int sa, sb;
    /** The two columns the middle falls on, across the front; the same one in an odd keep. */
    public final int ma, mb;
    public final List<Integer> floors;
    public final List<Storey> storeys;
    public final List<Bay> bays;
    public final List<Newel> newels;
    public final List<Flight> flights;
    public final int turretTop;
    /** A gallery in the thickness of the wall; otherwise a double storey has a timber one inside it. */
    public final boolean mural;
    /** A pitched roof inside the wall walk; otherwise the deck is flat. */
    public final boolean pitched;

    public KeepPlan(BuildingParams source) {
        BuildingParams p = source.copy();
        Params.clampSizes(p);
        w = p.integer(Params.WIDTH);
        h = p.integer(Params.HEIGHT);
        z0 = -w / 2;
        z1 = z0 + w - 1;
        t = w >= 21 ? 4 : w >= 17 ? 3 : 2;
        r = w >= 21 ? 3 : 2;
        mural = t == 4;
        pitched = w >= 17;
        x0 = t;
        x1 = w - 1 - t;
        rz0 = z0 + t;
        rz1 = z1 - t;
        int n = w - 2 * t;
        if (w >= 23) {
            int s = n % 2 == 0 ? 2 : 3;
            sa = t + (n - s) / 2;
            sb = sa + s - 1;
        } else sa = sb = -1;
        ma = z0 + (w - 1) / 2;
        mb = z0 + w / 2;
        turretTop = h + (w >= 21 ? 7 : 6);
        floors = levels(p);
        storeys = programme(p);
        bays = faceBays();
        Params.Access access = p.get(Params.ACCESS);
        newels = access.stairs() ? List.of(newel(true, false), newel(false, true)) : List.of();
        flights = access.stairs() ? mainStair() : List.of();
    }

    private static List<Integer> levels(BuildingParams p) {
        int h = p.integer(Params.HEIGHT), spacing = p.integer(Params.FLOOR_HEIGHT);
        int count = Math.max(1, Math.min(h / 5, (int) Math.round(h / (double) spacing)));
        int[] gaps = new int[count];
        for (int i = 0; i < count; i++) gaps[i] = h / count + (i < h % count ? 1 : 0);
        if (p.bool(Params.VARY_FLOORS)) for (int i = 0; i < count; i++) {
            int next = (i + 1) % count, more = 1 + (int) (Hash.hash(p.seed(), "floor-height", "SQUARE_KEEP", i) * 2);
            if (gaps[i] - more >= 5) {
                gaps[i] -= more;
                gaps[next] += more;
            }
        }
        List<Integer> out = new ArrayList<>(List.of(0));
        for (int g : gaps) out.add(out.getLast() + g);
        return List.copyOf(out);
    }

    /** The hall on the first floor over an undercroft, the lord above it, the garrison under the roof; taller keeps add rooms between. */
    private List<Storey> programme(BuildingParams p) {
        int n = floors.size() - 1;
        boolean wide = w >= 17;
        List<Room> rooms = new ArrayList<>();
        List<Integer> spans = new ArrayList<>();
        int left = n;
        if (n > 1) {
            rooms.add(Room.UNDERCROFT);
            spans.add(1);
            left--;
        }
        int hall = wide && left >= 2 ? 2 : 1;
        rooms.add(Room.HALL);
        spans.add(hall);
        left -= hall;
        if (left > 0) {
            rooms.add(Room.SOLAR);
            spans.add(1);
            left--;
        }
        Room[] more = {Room.ARMOURY, Room.LIBRARY, Room.CHAMBERS, Room.COUNCIL, Room.KITCHEN, Room.STORES};
        int at = (int) (Hash.hash(p.seed(), "keep-rooms") * more.length);
        while (left > 0) {
            Room room = left == 1 ? Room.GARRISON : more[at++ % more.length];
            int span = room == Room.COUNCIL && wide && left >= 3 ? 2 : 1;
            rooms.add(room);
            spans.add(span);
            left -= span;
        }
        List<Storey> out = new ArrayList<>();
        int i = 0;
        for (int k = 0; k < rooms.size(); k++) {
            int s = spans.get(k);
            out.add(new Storey(rooms.get(k), floors.get(i), floors.get(i + s), s == 2 ? floors.get(i + 1) : -1));
            i += s;
        }
        return List.copyOf(out);
    }

    /** One bay over the door and, on a broad face, one to each side between pilasters. Offsets along the face from 0 to w - 1. */
    private List<Bay> faceBays() {
        int c = (w - 1) / 2, d = w / 2, first = 2 + r, clear = w - 2 * first;
        List<Bay> out = new ArrayList<>();
        int half = clear >= 23 ? 3 : 2;
        out.add(new Bay(c, d, half, true));
        int from = d + half + pilaster() + 1, to = w - 1 - first;
        if (to - from + 1 >= 3) {
            int m = (from + to) / 2, side = Math.min(3, Math.min(m - from, to - m));
            out.add(new Bay(w - 1 - m, w - 1 - m, side, false));
            out.add(new Bay(m, m, side, false));
        }
        return List.copyOf(out);
    }

    public int pilaster() {
        return w - 2 * (2 + r) >= 19 ? 2 : 1;
    }

    public Storey storey(int feet) {
        for (Storey s : storeys) if (feet >= s.floor && feet < s.top) return s;
        return storeys.getLast();
    }

    /** The way inward from the turret at a corner: east or west, south or north. */
    public int[] corner(boolean east, boolean south) {
        return new int[]{east ? w - 2 : 1, south ? z1 - 1 : z0 + 1, east ? -1 : 1, south ? -1 : 1};
    }

    /**
     * Treads round a post, three cells square. Stairs on the four sides and as many corners as the storey needs; always at
     * least four rises to a turn, so there are three clear blocks over every tread, and flat where a door comes in.
     */
    private Newel newel(boolean east, boolean south) {
        int[] c = corner(east, south);
        int[][] ring = {{1, -1}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}, {0, 1}, {1, 1}, {1, 0}};
        int[] order = {1, 3, 5, 4, 2, 0, 6};
        List<Integer> stops = new ArrayList<>(floors);
        stops.add(turretTop);
        List<Step> out = new ArrayList<>();
        out.add(new Step(c[0] + c[2], -1, c[1], null));
        for (int i = 1; i < stops.size(); i++) {
            int feet = stops.get(i - 1), gap = stops.get(i) - feet, turns = gap / 4;
            for (int k = 0; k < turns; k++) {
                int rises = gap / turns + (k < gap % turns ? 1 : 0);
                for (int q = 0; q < 8; q++) {
                    boolean up = false;
                    for (int o = 0; o < rises; o++) up |= order[o] == q;
                    int[] a = ring[q], b = ring[(q + 7) % 8];
                    int x = c[0] + a[0] * c[2], z = c[1] + a[1] * c[3];
                    if (up) out.add(new Step(x, feet++, z, Mason.dir((a[0] - b[0]) * c[2], (a[1] - b[1]) * c[3])));
                    else out.add(new Step(x, feet - 1, z, null));
                }
            }
        }
        return new Newel(c[0], c[1], c[2], c[3], List.copyOf(out));
    }

    /**
     * The main stair: a flight against the back of the cross wall from every floor that can reach the next, first on one side of
     * the middle and then on the other, so that going up means crossing each floor. A long one turns along the side wall.
     */
    private List<Flight> mainStair() {
        List<Flight> out = new ArrayList<>();
        if (sa < 0) return out;
        int side = 1;
        for (Storey s : storeys) {
            if (s.gallery >= 0 || s.top == h) continue;
            Flight f = flight(s.floor, s.top, side);
            if (f == null) continue;
            out.add(f);
            side = -side;
        }
        return List.copyOf(out);
    }

    private Flight flight(int floor, int top, int side) {
        int rises = top - floor, bx = sb + 1;
        // Along the cross wall from beside the middle aisle, a landing in the corner, then along the side wall short of the turret's door.
        int near = side > 0 ? mb + 2 : ma - 2, wall = side > 0 ? rz1 : rz0;
        int runA = Math.abs(wall - near) + 1 - 2, runB = Math.max(0, x1 - 3 - (bx + 2) + 1);
        if (rises > runA + runB) return null;
        int b = Math.max(0, rises - runA), a = rises - b;
        List<Step> steps = new ArrayList<>();
        int feet = floor;
        String up = Mason.dir(0, side), on = Mason.dir(1, 0);
        for (int i = 0; i < a; i++, feet++) {
            int z = wall - side * (2 + a - 1 - i);
            for (int k = 0; k < 2; k++) steps.add(new Step(bx + k, feet, z, up));
        }
        for (int i = 1; i >= 0; i--) for (int k = 0; k < 2; k++) steps.add(new Step(bx + k, feet - 1, wall - side * i, null));
        for (int i = 0; i < b; i++, feet++)
            for (int k = 1; k >= 0; k--) steps.add(new Step(bx + 2 + i, feet, wall - side * k, on));
        return new Flight(floor, top, side, List.copyOf(steps));
    }
}
