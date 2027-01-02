package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.small.TowerRoom.Use;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The rooms of a lighthouse. The stair winds up a square shaft and leans on solid wall all the way; where it is on the
 * other side of the shaft, the room is opened out into the thickness of the wall, so that no two floors have the same
 * shape and the lower ones are the broadest. Each has its use: oil and stores below, where they are carried in, then
 * the workshop and the kitchen, the keepers' beds, and books and signals near the top.
 */
final class LighthouseRooms {
    /** What the rooms are cut from. */
    interface Shell {
        /** Within the outer face by at least {@code inset} at this height; offsets are from the middle. */
        boolean within(int dx, int dz, int y, double inset);

        /** The outermost cells of the wall, which keep their paint. */
        boolean face(int dx, int dz, int y);
    }

    /** @param rough wall of the stores, {@code plain} of other rooms, with {@code dado} at the foot of it, {@code tiled} in the kitchen; {@code beam} over an opening, a log or not; {@code framed} where the building is of timber */
    record Lining(String rough, String plain, String dado, String tiled, String beam, boolean logs, boolean framed) {
    }

    private static final Use[] ORDER = {Use.OIL, Use.STORE, Use.LOFT, Use.ARMOURY, Use.STORE, Use.WORKSHOP, Use.GAOL, Use.GUARD, Use.KITCHEN, Use.BUNKS,
            Use.CHAPEL, Use.BUNKS, Use.MUNIMENT, Use.GALLERY, Use.SIGNALS};
    /** How many rooms there must be before each of these is one of them. */
    private static final int[] FROM = {1, 4, 15, 9, 13, 6, 14, 8, 3, 2, 10, 11, 5, 12, 7};
    /** How far a room may go into the wall. */
    private static final int DEEPEST = 6;

    private final Mason m;
    private final Style s;
    private final Shell shell;
    private final Lining lining;
    private final SquareStair stair;
    private final int cx, in, top;
    private final int[] floors;
    private final List<Use> uses = new ArrayList<>();
    private final List<List<int[]>> cells = new ArrayList<>(), ways = new ArrayList<>();

    /** @param top the block that is the ceiling of the last room */
    LighthouseRooms(Mason m, Style s, Shell shell, Lining lining, SquareStair stair, int cx, int in, int[] floors, int top) {
        this.m = m;
        this.s = s;
        this.shell = shell;
        this.lining = lining;
        this.stair = stair;
        this.cx = cx;
        this.in = in;
        this.floors = floors;
        this.top = top;
        for (int i = 0; i < ORDER.length; i++) if (FROM[i] < floors.length) uses.add(ORDER[i]);
        while (uses.size() < floors.length - 1) uses.add(uses.size() - 1, Use.BUNKS);
        uses.add(Use.LAMP);
        for (int i = 0; i < floors.length; i++) {
            cells.add(new ArrayList<>());
            ways.add(new ArrayList<>(List.of(stair.landing(i))));
        }
    }

    Use use(int i) {
        return uses.get(i);
    }

    private int ceiling(int i) {
        return i + 1 < floors.length ? floors[i + 1] - 1 : top;
    }

    /** Whether the stair keeps clear of this cell of the shaft for the whole height of the room. */
    boolean free(int i, int dx, int dz) {
        return !stair.crosses(cx + dx, dz, floors[i] - 1, ceiling(i));
    }

    void way(int i, int x, int z) {
        ways.get(i).add(new int[]{x, z});
    }

    /**
     * Opens room {@code i} into the wall, which is left {@code wall} thick.
     *
     * @param kept sides (0 west, 1 south, 2 east, 3 north) where a passage goes through and the wall stays
     */
    void open(int i, double wall, Set<Integer> kept) {
        int y0 = floors[i], y1 = ceiling(i);
        List<int[]> floor = cells.get(i);
        for (int dx = -in; dx <= in; dx++) for (int dz = -in; dz <= in; dz++) floor.add(new int[]{cx + dx, dz});
        Set<Long> cut = new HashSet<>();
        int reach = in + DEEPEST;
        for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++) {
            int ax = Math.clamp(dx, -in, in), az = Math.clamp(dz, -in, in);
            if (ax == dx && az == dz || !free(i, ax, az)) continue;
            if (kept.contains(0) && dx < -in || kept.contains(1) && dz > in || kept.contains(2) && dx > in || kept.contains(3) && dz < -in) continue;
            boolean deep = true;
            for (int y = y0 - 1; y <= y1; y++) deep &= shell.within(dx, dz, y, wall);
            if (deep) cut.add(TowerRoom.key(cx + dx, dz));
        }
        // A cell in the corner is no part of the room unless one can get to it along the wall.
        for (boolean more = true; more; ) {
            int before = cut.size();
            cut.removeIf(k -> {
                int x = (int) (k >> 20) - 4096, z = (int) (k & 0xFFFFF) - 4096, n = 0;
                for (int side = 0; side < 4; side++) {
                    int nx = x + ux(side), nz = z + uz(side);
                    if (cut.contains(TowerRoom.key(nx, nz)) || Math.abs(nx - cx) <= in && Math.abs(nz) <= in) n++;
                }
                return n == 0;
            });
            more = cut.size() < before;
        }
        for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++) {
            int x = cx + dx;
            if (!cut.contains(TowerRoom.key(x, dz))) continue;
            floor.add(new int[]{x, dz});
            m.set(x, y0 - 1, dz, y0 == 0 ? m.get(x, -1, dz).name : s.timber);
            for (int y = y0; y < y1 - 1; y++) m.clear(x, y, dz);
            // A beam along the opening, and boards behind it.
            boolean along = Math.abs(dx) == in + 1 && Math.abs(dz) <= in, across = Math.abs(dz) == in + 1 && Math.abs(dx) <= in;
            if (lining.logs && (along || across)) m.set(x, y1 - 1, dz, lining.beam, "axis", along ? "z" : "x");
            else m.set(x, y1 - 1, dz, lining.logs ? s.timber : lining.beam);
        }
    }

    static int ux(int side) {
        return side == 0 ? -1 : side == 2 ? 1 : 0;
    }

    static int uz(int side) {
        return side == 1 ? 1 : side == 3 ? -1 : 0;
    }

    /** Faces the walls of a room: nothing of the paint outside is to be seen from within. */
    void line(int i) {
        int y0 = floors[i], y1 = ceiling(i);
        Use use = uses.get(i);
        boolean rough = switch (use) {
            case OIL, STORE, LOFT, GAOL, ARMOURY, WORKSHOP -> true;
            default -> false;
        };
        for (int[] c : cells.get(i)) for (int side = 0; side < 4; side++) {
            int x = c[0] + ux(side), z = c[1] + uz(side);
            if (Math.abs(x - cx) <= in && Math.abs(z) <= in) continue;
            for (int y = y0; y <= y1; y++) {
                if (m.air(x, y, z) || shell.face(x - cx, z, y) || y == y1 - 1 && !m.air(c[0], y, c[1])) continue;
                int up = y - y0;
                boolean cut = !(Math.abs(c[0] - cx) <= in && Math.abs(c[1]) <= in);
                if (cut && y >= y1 - 1) continue;
                // Another room's opening, or its beam.
                if (m.get(x, y, z).name.equals(s.timber) || lining.logs && m.get(x, y, z).name.endsWith(lining.beam)) continue;
                m.set(x, y, z, rough ? lining.rough : use == Use.KITCHEN && up <= 2 ? lining.tiled : up == 0 ? lining.dado : lining.plain);
            }
        }
    }

    void furnish(int i) {
        room(i).furnish(uses.get(i));
    }

    /** A lantern or two, for a tower left bare. */
    void light(int i) {
        room(i).lamps();
    }

    private TowerRoom room(int i) {
        // The last treads of the flight below are level with the floor, and stay clear.
        for (int[] c : cells.get(i)) if (stair.crosses(c[0], c[1], floors[i], floors[i] + 1)) way(i, c[0], c[1]);
        TowerRoom room = new TowerRoom(m, s, cx, 0, i, floors[i], stair.headroom(), cells.get(i), ways.get(i));
        return lining.framed && i > 0 ? room.framed() : room;
    }
}
