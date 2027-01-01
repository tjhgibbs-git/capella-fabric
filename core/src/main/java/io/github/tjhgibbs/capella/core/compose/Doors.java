package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.Style;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walls up, moves and cuts doorways in a finished building. Like {@link Sockets} it works from the blocks alone,
 * so it serves every kind of building: a doorway is a hole in a wall with the open air on one side, and a new one
 * can go wherever there is a floor behind a wall.
 */
public final class Doors {
    /** Thickest wall a doorway is cut through. */
    static final int MAX_WALL = 8;
    /** Thickest wall a way is cut right through, out at the other side: the walls of a castle are not rooms. */
    private static final int MAX_THROUGH = 14;
    /** A hole larger than this is not a doorway but a missing wall. */
    private static final int MAX_WIDE = 13, MAX_HIGH = 18;
    /** How far a doorway is looked for from where it was, along the wall, when the building has changed. */
    private static final int DRIFT = 8;

    /**
     * A doorway as it is now, or a change to one that no longer fits the building.
     *
     * @param id      of the {@link Door} it comes from; 0 for one of the building's own, untouched
     * @param was     the building's own doorway it is or was, for a {@link Door} to name; null for an extra one
     * @param x       with {@code y} (feet level) and {@code z}: its middle, on the outer face
     * @param gone    walled up
     * @param problem why it could not be made, as a message key suffix, or empty
     */
    public record Mark(int id, Door.Spot was, int x, int y, int z, int dx, int dz, int width, int height, Door.Kind kind, boolean gone, String problem) {
        Mark at(int ox, int oy, int oz) {
            return new Mark(id, was, x + ox, y + oy, z + oz, dx, dz, width, height, kind, gone, problem);
        }

        public String toJson() {
            JsonOut o = new JsonOut().put("id", id).put("x", x).put("y", y).put("z", z).put("dx", dx).put("dz", dz)
                    .put("width", width).put("height", height).put("kind", kind.name()).put("gone", gone).put("problem", problem);
            if (was != null) o.raw("was", was.toJson());
            return o.toString();
        }

        public static Mark read(Map<String, Object> o) {
            return new Mark(JsonOut.integer(o, "id", 0), Door.Spot.read(o.get("was")), JsonOut.integer(o, "x", 0), JsonOut.integer(o, "y", 0),
                    JsonOut.integer(o, "z", 0), JsonOut.integer(o, "dx", 0), JsonOut.integer(o, "dz", 0), JsonOut.integer(o, "width", 1),
                    JsonOut.integer(o, "height", 2), JsonOut.choice(o, "kind", Door.Kind.class, Door.Kind.SINGLE), JsonOut.bool(o, "gone", false),
                    JsonOut.string(o, "problem", ""));
        }
    }

    /** Where a new doorway would go. {@code spot} is null if it cannot, and {@code problem} then says why. */
    public record Fit(Door.Spot spot, int x, int y, int z, int dx, int dz, int height, String problem) {
    }

    /**
     * A balcony, block by block, relative to the placement point.
     *
     * @param socket what a bridge joined to its door is joined to: the bridge is there instead
     * @param x      with {@code y} (feet level) and {@code z}: the middle of its door, on the face
     */
    public record Balcony(String socket, int x, int y, int z, int dx, int dz, List<Hung> blocks) {
        record Hung(int x, int y, int z, String state) {
        }
    }

    /** How far a balcony stands out, its rail included, and how much wider it is than its door on each side. */
    public static final int BALCONY_OUT = 3, BALCONY_SIDE = 2;

    /** A doorway found in a building: the hole in its wall, plane by plane. */
    record Hole(int d, int c, int y, int i, int width, int height, boolean leaf, int[] cells) {
    }

    /** A doorway to cut: columns {@code c0..c0+width-1} through planes {@code face..in-1}. */
    private record Cut(int d, int c0, int y, int face, int in, int high, Door.Kind kind) {
    }

    private final BlockVolume v;
    private final int[] floors;
    private final Params.BuildingType type;
    private final Style style;
    private final long seed;
    private final int turns;
    /** {@link Sockets#kinds} of every block. */
    private byte[] g;
    private boolean[] outdoors;
    private String door;
    /** The full blocks the building's stone is laid in. */
    private final Set<String> dressed = new HashSet<>();

    private Doors(BlockVolume v, int[] floors, BuildingParams params, int turns) {
        this.v = v;
        this.floors = floors;
        this.turns = turns;
        type = params.get(Params.TYPE);
        style = Style.of(params.get(Params.STONE));
        seed = params.seed();
        g = Sockets.kinds(v);
        for (Style.Mix m : new Style.Mix[]{style.wall, style.trim, style.plinth}) dressed.addAll(m.blocks());
    }

    /** The building with its door changes made. {@code own} is the building without them and is not altered. */
    static Composer.Shape apply(Composer.Shape own, BuildingParams params, int turns, List<Door> changes) {
        List<Hole> holes = new Doors(own.volume(), own.floors(), params, turns).holes();
        Doors d = new Doors(changes.isEmpty() ? own.volume() : own.volume().copy(), own.floors(), params, turns);
        return d.run(own, holes, changes);
    }

    private Composer.Shape run(Composer.Shape own, List<Hole> holes, List<Door> changes) {
        List<Mark> marks = new ArrayList<>();
        List<Socket> sockets = new ArrayList<>(own.sockets());
        Set<String> gone = new HashSet<>();
        Map<String, String> replaced = new HashMap<>();
        Map<Door, String> kept = new HashMap<>();
        Map<Door, Hole> from = new HashMap<>();
        // Everything that goes, goes first, so a doorway can move by less than its own width.
        for (Door c : changes) {
            if (c.was == null) continue;
            Hole h = nearest(holes, c.was);
            if (h == null) continue;
            holes.remove(h);
            from.put(c, h);
            if (c.asBuilt()) continue;
            for (Socket s : own.sockets()) if (leadsTo(s, h)) {
                sockets.remove(s);
                if (c.at != null) kept.putIfAbsent(c, s.id());
                if (!s.id().equals(kept.get(c))) gone.add(s.id());
            }
            wallUp(h);
        }
        for (Hole h : holes) marks.add(mark(h, 0, false));
        List<Balcony> balconies = new ArrayList<>();
        for (Door c : changes) {
            Hole h = from.get(c);
            if (c.asBuilt()) {
                if (h == null) continue;
                marks.add(mark(h, c.id, false));
                if (c.balcony) {
                    String socket = "";
                    for (Socket s : own.sockets()) if (socket.isEmpty() && leadsTo(s, h)) socket = s.id();
                    int w = Math.min(h.width, 7), c0 = h.c - w / 2;
                    balconies.add(balcony(new Frame(leaves(), stone(h.d, c0, w, h.y, h.i), alongX(h.d) ? "z" : "x"), h.d, c0, w, h.c, h.y, h.i, socket));
                }
                continue;
            }
            Door.Kind kind = c.kind != null ? c.kind : h != null ? Door.Kind.like(h.width, h.leaf) : Door.Kind.SINGLE;
            if (c.at == null) {
                // A doorway the building no longer has needs no walling up; it is only kept in case it comes back.
                if (h != null) marks.add(mark(h, c.id, true));
                continue;
            }
            Door.Spot s = c.at.turned(turns);
            int side = side(s.dx(), s.dz());
            Object at = resolve(side, across(side, s.x() + v.originX, s.z() + v.originZ), s.y(), inward(side, s.x() + v.originX, s.z() + v.originZ), kind, DRIFT, true);
            if (at instanceof Cut cut) {
                boolean outward = faces(cut) > 0 || through(side, mid(cut), cut.y, cut.in);
                cut(cut);
                int mid = mid(cut), x = x(side, mid, cut.face), z = z(side, mid, cut.face);
                marks.add(new Mark(c.id, c.was, x - v.originX, cut.y - v.originY, z - v.originZ, s.dx(), s.dz(), kind.width, cut.high, kind, false, ""));
                // Only a way in from outside is somewhere to join a bridge to, or to look out from.
                if (!outward) continue;
                Socket n = new Socket(kept.getOrDefault(c, Sockets.NAMES[side] + (cut.y - v.originY) + ".d" + c.id), Socket.Kind.DOOR,
                        x - v.originX, cut.y - v.originY, z - v.originZ, s.dx(), s.dz(), kind.width, 0);
                // One place to connect to in the same stretch of wall, not two. What is joined to the other one comes to the door.
                sockets.removeIf(o -> {
                    int ox = o.x() - n.x(), oz = o.z() - n.z();
                    boolean same = o.kind() != Socket.Kind.DOOR && o.dx() == n.dx() && o.dz() == n.dz() && Math.abs(o.y() - n.y()) <= 1
                            && Math.abs(ox * n.dx() + oz * n.dz()) <= 2 && Math.abs(ox * n.dz() - oz * n.dx()) < 7;
                    if (same) replaced.put(o.id(), n.id());
                    return same;
                });
                sockets.add(0, n);
                if (c.balcony) balconies.add(balcony(frame(cut), side, cut.c0, kind.width, mid, cut.y, cut.face, n.id()));
            } else {
                if (kept.containsKey(c)) gone.add(kept.get(c));
                marks.add(new Mark(c.id, c.was, s.x(), s.y(), s.z(), s.dx(), s.dz(), kind.width, kind.height, kind, false, (String) at));
            }
        }
        return new Composer.Shape(v, List.copyOf(sockets), floors, own.y(), List.copyOf(marks), Set.copyOf(gone), Map.copyOf(replaced), List.copyOf(balconies), own.levels());
    }

    /** For asking {@link #fit} of one building over and over, as the mouse moves. */
    public static Doors on(Composer.Shape shape, Piece p) {
        Doors d = new Doors(shape.volume(), shape.floors(), p.building(), p.turns);
        d.shut(d.holes());
        return d;
    }

    /**
     * Where a doorway of this kind would go in the wall at a block of the building.
     *
     * @param x  with {@code y} and {@code z}: the block pointed at, relative to the placement point
     * @param dx with {@code dz}: the side of the block that was pointed at
     */
    public Fit fit(int x, int y, int z, int dx, int dz, Door.Kind kind) {
        // What carries a road has no indoors.
        if (type.group == Params.Group.BRIDGES) return new Fit(null, x, y, z, dx, dz, kind.height, "bridge");
        if (type.group == Params.Group.FOUNTAINS) return new Fit(null, x, y, z, dx, dz, kind.height, "fountain");
        int vx = x + v.originX, vy = y + v.originY, vz = z + v.originZ, side = side(dx, dz);
        Object at = resolve(side, across(side, vx, vz), vy, inward(side, vx, vz), kind, 3, false);
        // Pointed at from indoors, the wall's outside is the far side.
        if (!(at instanceof Cut c) || faces(c) < 1) {
            int back = (side + 2) % 4;
            Object other = resolve(back, across(back, vx, vz), vy, inward(back, vx, vz), kind, 3, false);
            if (other instanceof Cut o && (!(at instanceof Cut c) || faces(o) > faces(c))) {
                at = other;
                side = back;
            }
        }
        if (at instanceof Cut c && faces(c) < 0) at = "narrow";
        int ox = Sockets.DIRS[side][0], oz = Sockets.DIRS[side][1];
        if (!(at instanceof Cut c)) return new Fit(null, x, y, z, ox, oz, kind.height, (String) at);
        int mid = mid(c), fx = x(side, mid, c.face) - v.originX, fz = z(side, mid, c.face) - v.originZ, fy = c.y - v.originY;
        Door.Spot spot = new Door.Spot(fx, fy - floor(side, mid, c.in), fz, ox, oz).turned(-turns);
        return new Fit(spot, fx, fy, fz, ox, oz, c.high, "");
    }

    /** How far a column of the building was let down to meet the land. */
    public interface Levels {
        int at(int x, int z);
    }

    /**
     * Where the doorway goes that is meant by pointing at the building. The block that was hit is not always in the
     * wall that was meant: it may be the side of a window's recess, or something seen through the window.
     * Points are relative to the placement point, before any letting down.
     *
     * @param eye  where it is looked at from
     * @param hit  the point that was hit, on block {@code x y z}
     * @param dx   with {@code dz}: the side of the block that was hit; both 0 for its top or bottom
     */
    public Fit aim(double[] eye, double[] hit, int x, int y, int z, int dx, int dz, Door.Kind kind, Levels levels) {
        double ax = eye[0] - hit[0], az = eye[2] - hit[2];
        int[] towardX = {ax < 0 ? -1 : 1, 0}, towardZ = {0, az < 0 ? -1 : 1};
        boolean moreX = Math.abs(ax) > Math.abs(az);
        int[] main = moreX ? towardX : towardZ, other = moreX ? towardZ : towardX;
        Fit first = null, best = null;
        double least = Double.MAX_VALUE;
        for (int[] s : new int[][]{{dx, dz}, main, other}) {
            if (s[0] == 0 && s[1] == 0 || s == other && Math.min(Math.abs(ax), Math.abs(az)) < 0.35 * Math.hypot(ax, az)) continue;
            Fit f = fit(x, y - levels.at(x, z), z, s[0], s[1], kind);
            if (first == null) first = f;
            if (f.spot() == null) continue;
            double cost = off(f, hit) + (toward(f, eye) ? 0 : 6);
            if (cost < least) {
                least = cost;
                best = f;
            }
        }
        if (first.problem().equals("bridge")) return first;
        if (best != null && least <= 2.5) return best;
        // Nothing near that faces the eye: back out along the line of sight, to the wall it came in through.
        double far = Math.sqrt(ax * ax + (eye[1] - hit[1]) * (eye[1] - hit[1]) + az * az);
        Fit wall = null;
        for (int k = 1; k <= 24 && k < far; k++) {
            double[] at = {hit[0] + ax * k / far, hit[1] + (eye[1] - hit[1]) * k / far, hit[2] + az * k / far};
            int bx = (int) Math.floor(at[0]), by = (int) Math.floor(at[1]), bz = (int) Math.floor(at[2]);
            if (!within(bx + v.originX, Math.max(0, by - levels.at(bx, bz) + v.originY), bz + v.originZ)) break;
            Fit f = fit(bx, by - levels.at(bx, bz), bz, main[0], main[1], kind);
            if (f.spot() != null && toward(f, eye) && off(f, at) <= 1.5) wall = f;
        }
        if (wall != null) return wall;
        // From indoors, a door in an outer wall faces away. From outdoors it would be one that cannot be seen.
        boolean in = !outside((int) Math.floor(eye[0]) + v.originX, (int) Math.floor(eye[1]) + v.originY, (int) Math.floor(eye[2]) + v.originZ);
        if (best != null && in && least <= 8.5) return best;
        return first.spot() == null ? first : new Fit(null, x, y - levels.at(x, z), z, main[0], main[1], kind.height, "wall");
    }

    private static boolean toward(Fit f, double[] eye) {
        return (eye[0] - f.x() - 0.5) * f.dx() + (eye[2] - f.z() - 0.5) * f.dz() > 0;
    }

    /** How far a point is from a doorway, on the ground plan: past its sides, and off the wall. */
    private static double off(Fit f, double[] at) {
        double ox = at[0] - f.x() - 0.5, oz = at[2] - f.z() - 0.5;
        double out = Math.abs(ox * f.dx() + oz * f.dz()), along = Math.abs(ox * f.dz() - oz * f.dx());
        return Math.max(0, along - 3) + Math.max(0, out - 1.5);
    }

    // ---- Looking at it from one side -------------------------------------------------------------

    private static int side(int dx, int dz) {
        for (int d = 0; d < 4; d++) if (Sockets.DIRS[d][0] == dx && Sockets.DIRS[d][1] == dz) return d;
        throw new IllegalArgumentException("Not a side: " + dx + "," + dz);
    }

    private static boolean alongX(int d) {
        return Sockets.DIRS[d][0] != 0;
    }

    private static int across(int d, int x, int z) {
        return alongX(d) ? z : x;
    }

    /** Planes in from that side of the building's box. */
    private int inward(int d, int x, int z) {
        return switch (d) {
            case 0 -> z;
            case 1 -> v.width - 1 - x;
            case 2 -> v.length - 1 - z;
            default -> x;
        };
    }

    private int x(int d, int c, int i) {
        return d == 1 ? v.width - 1 - i : d == 3 ? i : c;
    }

    private int z(int d, int c, int i) {
        return d == 2 ? v.length - 1 - i : d == 0 ? i : c;
    }

    private int span(int d) {
        return alongX(d) ? v.length : v.width;
    }

    private int reach(int d) {
        return alongX(d) ? v.width : v.length;
    }

    private boolean within(int x, int y, int z) {
        return x >= 0 && z >= 0 && y >= 0 && x < v.width && z < v.length && y < v.height;
    }

    private byte at(int d, int c, int y, int i) {
        int x = x(d, c, i), z = z(d, c, i);
        return within(x, y, z) ? g[v.index(x, y, z)] : 0;
    }

    private static boolean passable(byte k) {
        return k == 0 || k == 2;
    }

    private boolean clear(int d, int c, int y, int i) {
        return passable(at(d, c, y, i)) && passable(at(d, c, y + 1, i));
    }

    /** Columns to the right as you go in, which is what a second leaf is. It turns with the building; "+1" would not. */
    private static int right(int d) {
        return alongX(d) ? -Sockets.DIRS[d][0] : Sockets.DIRS[d][1];
    }

    /** The lowest coordinate along the wall that a doorway takes up, from its middle's. */
    public static int first(int dx, int dz, int middle, int width) {
        return width % 2 == 0 && right(side(dx, dz)) > 0 ? middle - width / 2 + 1 : middle - width / 2;
    }

    /** The column a doorway is known by. */
    private int mid(Cut c) {
        int w = c.kind.width;
        return w % 2 == 1 ? c.c0 + w / 2 : right(c.d) > 0 ? c.c0 + w / 2 - 1 : c.c0 + w / 2;
    }

    /** The floor of the building there, relative to its placement level. */
    private int floor(int d, int c, int i) {
        if (floors == null) return 0;
        int x = Math.clamp(x(d, c, i), 0, v.width - 1), z = Math.clamp(z(d, c, i), 0, v.length - 1), f = floors[z * v.width + x];
        return f == Integer.MIN_VALUE ? 0 : f;
    }

    /** Shuts the open ways in as well as those with leaves, so that indoors is indoors in a hall with an open arch too. */
    private void shut(List<Hole> holes) {
        byte[] open = g;
        g = g.clone();
        for (Hole h : holes) for (int i : h.cells) if (g[i] == 0) g[i] = 2;
        outdoors = null;
        outdoors();
        g = open;
    }

    /** The air outside: all that can be reached from the edge of the building's box without opening a door. */
    private boolean[] outdoors() {
        if (outdoors != null) return outdoors;
        outdoors = new boolean[g.length];
        int[] queue = new int[g.length];
        int n = 0, layer = v.width * v.length;
        for (int y = 0; y < v.height; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (x > 0 && z > 0 && x < v.width - 1 && z < v.length - 1 && y < v.height - 1) continue;
            int i = v.index(x, y, z);
            if (g[i] == 0) {
                outdoors[i] = true;
                queue[n++] = i;
            }
        }
        for (int at = 0; at < n; at++) {
            int i = queue[at], x = i % v.width, z = i % layer / v.width, y = i / layer;
            for (int k = 0; k < 6; k++) {
                int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = y + (k == 2 ? 1 : k == 3 ? -1 : 0), nz = z + (k == 4 ? 1 : k == 5 ? -1 : 0);
                if (!within(nx, ny, nz)) continue;
                int j = v.index(nx, ny, nz);
                if (outdoors[j] || g[j] != 0) continue;
                outdoors[j] = true;
                queue[n++] = j;
            }
        }
        return outdoors;
    }

    private boolean outside(int x, int y, int z) {
        return !within(x, y, z) || outdoors()[v.index(x, y, z)];
    }

    /** 1 if a doorway looks out from indoors, -1 if it is inside out, 0 if both sides of the wall are alike. */
    private int faces(Cut c) {
        int m = mid(c);
        boolean front = outside(x(c.d, m, c.face - 1), c.y, z(c.d, m, c.face - 1)), back = outside(x(c.d, m, c.in), c.y, z(c.d, m, c.in));
        if (front != back) return front ? 1 : -1;
        if (!front) return 0;
        // Air gets in through a belfry too: then the side with more sky over it is the outside. On a roof, it is the side with the drop.
        int more = Integer.compare(sky(c.d, m, c.y, c.face - 1, -1), sky(c.d, m, c.y, c.in, 1));
        return more != 0 ? more : Integer.compare(drop(c.d, m, c.y, c.face - 1), drop(c.d, m, c.y, c.in));
    }

    private int drop(int d, int c, int y, int i) {
        int n = 0;
        while (n < 4 && at(d, c, y - 1 - n, i) != 1) n++;
        return n;
    }

    /** How many of the four cells from a plane on are open to the sky. */
    private int sky(int d, int c, int y, int i, int way) {
        int n = 0;
        for (int k = 0; k < 4; k++) {
            int x = x(d, c, i + k * way), z = z(d, c, i + k * way);
            boolean open = true;
            if (within(x, 0, z)) for (int yy = y; yy < v.height && open; yy++) open = g[v.index(x, yy, z)] == 0;
            if (open) n++;
        }
        return n;
    }

    // ---- The doorways it has -------------------------------------------------------------------

    /** Every way in from outside: door leaves with the open air on one side, and open arches through a wall. */
    List<Hole> holes() {
        List<Hole> out = new ArrayList<>();
        Set<Integer> seen = new HashSet<>();
        for (int y = 0; y < v.height - 1; y++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (g[v.index(x, y, z)] != 2 || seen.contains(v.index(x, y, z))) continue;
            String s = v.get(x, y, z);
            if (!s.contains("half=lower")) continue;
            boolean ew = s.contains("facing=east") || s.contains("facing=west");
            int a = ew ? 3 : 0, b = ew ? 1 : 2;
            boolean outA = lies(a, x, y, z), outB = lies(b, x, y, z);
            if (outA == outB) {
                outA = straightOut(a, x, y, z);
                outB = straightOut(b, x, y, z);
                if (outA == outB) continue;
            }
            int d = outA ? a : b;
            Hole h = hole(d, across(d, x, z), y, inward(d, x, z), true);
            if (h == null) continue;
            for (int i : h.cells) seen.add(i);
            out.add(h);
        }
        // Side by side as the building was drawn, so that it finds the same ones whichever way it is turned.
        for (int side = 0; side < 4; side++) for (int d = (side + turns) % 4, c = 0; c < span(d); c++) {
            Hole h = arch(d, c);
            if (h == null || comesOut(h, out)) continue;
            boolean known = false;
            for (int i : h.cells) known |= !seen.add(i);
            if (!known) out.add(h);
        }
        return out;
    }

    /** Whether a gate in a castle's wall is the far end of one found from the other side. */
    private boolean comesOut(Hole h, List<Hole> found) {
        if (type.group != Params.Group.WALLS) return false;
        for (Hole o : found) {
            if (o.leaf || o.d != (h.d + 2) % 4 || o.y != h.y || Math.abs(o.c - h.c) > 1) continue;
            int far = reach(h.d) - 1 - o.i;
            boolean clear = far - h.i <= MAX_THROUGH;
            for (int i = h.i; i <= far && clear; i++) clear = clear(h.d, h.c, h.y, i);
            if (clear) return true;
        }
        return false;
    }

    private boolean lies(int d, int x, int y, int z) {
        return outside(x + Sockets.DIRS[d][0], y, z + Sockets.DIRS[d][1]);
    }

    private boolean straightOut(int d, int x, int y, int z) {
        int c = across(d, x, z);
        for (int i = inward(d, x, z) - 1; i >= 0; i--) if (!clear(d, c, y, i) || at(d, c, y, i) == 2) return false;
        return true;
    }

    /** An open way in along column {@code c} at ground level, or null. */
    private Hole arch(int d, int c) {
        int y = v.originY, reach = reach(d);
        if (floors != null) {
            // The floor of whatever stands nearest on this side.
            for (int i = 0; i < reach; i++) {
                int f = floors[z(d, c, i) * v.width + x(d, c, i)];
                if (f == Integer.MIN_VALUE) continue;
                y += f;
                break;
            }
        }
        Hole best = null;
        int first = -1;
        for (int i = 0; i < reach; i++) {
            if (!clear(d, c, y, i) || at(d, c, y, i) == 2) return null;
            Hole h = first >= 0 && i - first > 24 ? null : hole(d, c, y, i, false);
            if (h == null) {
                if (first < 0) continue;
                // Through the wall. Somewhere to stand, or a way out at the other side.
                return best;
            }
            if (first < 0) first = i;
            if (best == null || h.cells.length < best.cells.length) best = h;
        }
        return best;
    }

    /** The hole in plane {@code i} that a column at feet level {@code y} goes through, if walls hold it on both sides. */
    private Hole hole(int d, int c, int y, int i, boolean leaf) {
        if (!passable(at(d, c, y, i))) return null;
        int a = c, b = c;
        while (passable(at(d, a - 1, y, i))) if (c - --a > MAX_WIDE) return null;
        while (passable(at(d, b + 1, y, i))) if (++b - c > MAX_WIDE) return null;
        if (b - a >= MAX_WIDE) return null;
        // One post is not a wall.
        if (!leaf) for (int k = 1; k <= 2; k++) if (at(d, a - k, y, i) != 1 || at(d, b + k, y, i) != 1) return null;
        ArrayDeque<int[]> q = new ArrayDeque<>();
        Set<Integer> cells = new HashSet<>();
        q.add(new int[]{c, y});
        cells.add(v.index(x(d, c, i), y, z(d, c, i)));
        int top = y;
        while (!q.isEmpty()) {
            int[] p = q.poll();
            top = Math.max(top, p[1]);
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nc = p[0] + o[0], ny = p[1] + o[1], x = x(d, nc, i), z = z(d, nc, i);
                if (!passable(at(d, nc, ny, i))) continue;
                if (!within(x, ny, z) || Math.abs(nc - c) > MAX_WIDE || ny - y > MAX_HIGH || ny < y - 1) return null;
                if (cells.add(v.index(x, ny, z))) q.add(new int[]{nc, ny});
            }
        }
        if (!leaf && cells.size() > (b - a + 1) * (top - y + 1) + 6) return null;
        return new Hole(d, right(d) > 0 ? Math.floorDiv(a + b, 2) : Math.ceilDiv(a + b, 2), y, i, b - a + 1, top - y + 1, leaf, cells.stream().mapToInt(k -> k).sorted().toArray());
    }

    Mark mark(Hole h, int id, boolean gone) {
        int x = x(h.d, h.c, h.i) - v.originX, z = z(h.d, h.c, h.i) - v.originZ, y = h.y - v.originY, dx = Sockets.DIRS[h.d][0], dz = Sockets.DIRS[h.d][1];
        Door.Spot key = new Door.Spot(x, y - floor(h.d, h.c, h.i), z, dx, dz).turned(-turns);
        return new Mark(id, key, x, y, z, dx, dz, h.width, Math.min(h.height, 12), Door.Kind.like(h.width, h.leaf), gone, "");
    }

    /** The doorway a change was made to, or the likeliest one now that the building is another size. */
    private Hole nearest(List<Hole> holes, Door.Spot was) {
        Door.Spot s = was.turned(turns);
        Hole best = null;
        double least = Double.MAX_VALUE;
        for (Hole h : holes) {
            if (Sockets.DIRS[h.d][0] != s.dx() || Sockets.DIRS[h.d][1] != s.dz()) continue;
            int up = Math.abs(h.y - v.originY - floor(h.d, h.c, h.i) - s.y());
            int along = Math.abs(h.c - across(h.d, s.x() + v.originX, s.z() + v.originZ));
            int in = Math.abs(h.i - inward(h.d, s.x() + v.originX, s.z() + v.originZ));
            if (up > 2 || along > DRIFT) continue;
            double cost = along + up * 3 + in * 0.5;
            if (cost < least) {
                least = cost;
                best = h;
            }
        }
        return best;
    }

    /** Whether a socket is this doorway seen from outside: straight in front of it or in it. */
    private boolean leadsTo(Socket s, Hole h) {
        if (s.kind() != Socket.Kind.DOOR || s.dx() != Sockets.DIRS[h.d][0] || s.dz() != Sockets.DIRS[h.d][1] || Math.abs(s.y() + v.originY - h.y) > 1) return false;
        int c = across(h.d, s.x() + v.originX, s.z() + v.originZ), i = inward(h.d, s.x() + v.originX, s.z() + v.originZ);
        return Math.abs(c - h.c) <= (Math.max(h.width, s.width()) + 1) / 2 && i - h.i <= 40 && h.i - i <= 16;
    }

    // ---- Walling up ----------------------------------------------------------------------------

    /** Fills a doorway with the wall it is in. A deep portal keeps its outer orders, as a blind arch. */
    private void wallUp(Hole h) {
        List<int[]> planes = new ArrayList<>(List.of(h.cells));
        // Two thick, where the way through is as narrow behind: no light through the joints, and no thin skin.
        Hole behind = hole(h.d, h.c, h.y, h.i + 1, h.leaf);
        if (behind != null && behind.cells.length <= h.cells.length * 3 / 2 + 1) planes.add(behind.cells);
        boolean stone = stone(h.d, h.c - h.width / 2, h.width, h.y, h.i);
        int[] all = planes.stream().flatMapToInt(Arrays::stream).toArray();
        Map<Integer, String> put = new HashMap<>();
        for (int k = 0; k < planes.size(); k++) {
            Map<String, Integer> usual = wallAround(h, h.i + k, stone);
            for (int cell : planes.get(k)) put.put(cell, stone ? like(h, h.i + k, cell, usual) : usual(usual, cell));
        }
        put.forEach(this::set);
        for (int cell : all) loose(cell, h.d);
    }

    /** The full blocks of the wall beside a doorway, by how much they count. */
    private Map<String, Integer> wallAround(Hole h, int i, boolean stone) {
        Map<String, Integer> n = new HashMap<>();
        for (int side = -1; side <= 1; side += 2) for (int k = 1; k <= 7; k++) for (int y = h.y; y < h.y + Math.max(4, h.height); y++) {
            String s = whole(h.d, h.c + side * (h.width / 2 + k), y, i);
            // Right beside a doorway in stone is its frame; in a timbered house, the panel it is in.
            if (s != null) n.merge(s, k <= 2 == stone ? 1 : 4, Integer::sum);
        }
        return n;
    }

    /** What the wall would have here: the block at the same height a little way along it, or its commonest. */
    private String like(Hole h, int i, int cell, Map<String, Integer> usual) {
        int layer = v.width * v.length, x = cell % v.width, z = cell % layer / v.width, y = cell / layer, c = across(h.d, x, z);
        int total = usual.values().stream().mapToInt(n -> n).sum();
        boolean flip = Hash.hash(seed, "walled", x, y, z) < 0.5;
        for (int k = h.width + 2; k <= h.width + 7; k++) for (int way = 0; way < 2; way++) {
            String s = whole(h.d, c + (way == 0 == flip ? k : -k), y, i);
            if (s != null && dressed.contains(s) && usual.getOrDefault(s, 0) * 8 >= total) return s;
        }
        Map<String, Integer> laid = new HashMap<>(usual);
        laid.keySet().retainAll(dressed);
        return usual(laid.isEmpty() ? usual : laid, cell);
    }

    private String usual(Map<String, Integer> usual, int cell) {
        int layer = v.width * v.length;
        String most = null;
        for (Map.Entry<String, Integer> e : usual.entrySet()) {
            if (most == null || e.getValue() > usual.get(most) || e.getValue().equals(usual.get(most)) && e.getKey().compareTo(most) < 0) most = e.getKey();
        }
        return most != null ? most : style.wall.block(seed, cell % v.width, cell / layer, cell % layer / v.width, 0);
    }

    /** The block there if it is a plain full one, else null. */
    private String whole(int d, int c, int y, int i) {
        int x = x(d, c, i), z = z(d, c, i);
        if (!within(x, y, z) || g[v.index(x, y, z)] != 1) return null;
        String s = v.get(x, y, z);
        return full(s) ? s : null;
    }

    private static boolean full(String s) {
        int b = s.indexOf('[');
        String n = b < 0 ? s : s.substring(0, b);
        for (String not : new String[]{"glass", "_slab", "water", "leaves", "campfire", "chest", "barrel", "bookshelf", "crafting", "furnace", "smoker", "loom", "cauldron",
                "composter", "lectern", "anvil", "bell", "grindstone", "stonecutter", "_head", "_skull", "pot", "candle", "froglight", "shroomlight", "sea_lantern", "glowstone",
                "redstone_lamp", "copper_bulb", "hay_block", "table", "cake", "_bed", "sign", "rail", "farmland", "dirt_path", "grass_block", "snow", "beacon", "spawner"}) {
            if (n.contains(not)) return false;
        }
        return true;
    }

    // ---- Finding room for one --------------------------------------------------------------------

    /**
     * The best place for a doorway near a column and level: a {@link Cut}, or the message key of what is wrong
     * with the place asked for.
     *
     * @param y      feet level: relative to the floor there if {@code onFloor}, else a block's own level in the volume
     * @param i      a plane at or near the wall
     * @param slack  columns to look to each side
     */
    private Object resolve(int d, int c, int y, int i, Door.Kind kind, int slack, boolean onFloor) {
        Object best = null;
        double least = Double.MAX_VALUE;
        String why = null;
        for (int off = 0; off <= slack; off++) for (int way = 1; way >= (off == 0 ? 1 : -1); way -= 2) {
            int at = c + off * way;
            // A wall is pointed at anywhere up its height, and at its foot below the floor.
            for (int up = onFloor ? 0 : 2; up >= (onFloor ? 0 : -7); up--) {
                double cost = off * 1.5 + (up > 0 ? up * 1.2 : -up);
                if (cost >= least) continue;
                int feet = onFloor ? v.originY + y + floor(d, at, i + 1) : y + up;
                Object r = place(d, at, feet, i, kind);
                if (r instanceof Cut) {
                    best = r;
                    least = cost;
                } else if (off == 0 && (why == null || rank((String) r) > rank(why))) why = (String) r;
            }
        }
        return best != null ? best : why == null ? "wall" : why;
    }

    /** The more telling of two reasons is the one that got further. */
    private static int rank(String problem) {
        return List.of("wall", "water", "floor", "thick", "narrow", "low", "stairs", "door").indexOf(problem);
    }

    /** Works out one doorway with its middle at column {@code c}, or says why not. */
    private Object place(int d, int c, int y, int near, Door.Kind kind) {
        if (y < 1 || y + 2 >= v.height) return "wall";
        // Level 0 of a harbour is the first above the water.
        if (type.harbour() && y < v.originY) return "water";
        int w = kind.width, c0 = first(Sockets.DIRS[d][0], Sockets.DIRS[d][1], c, w);
        int[] own = wall(d, c, y, near);
        if (own == null) return "wall";
        boolean through = through(d, c, y, own[1]);
        // Not into the cellar: outside it is earth.
        if (y < v.originY + floor(d, c, own[1])) return "floor";
        int depth = own[1] - own[0];
        if (depth > (through ? MAX_THROUGH : MAX_WALL)) return "thick";
        if (!through && !stands(d, c, y, own[1])) return "floor";
        int face = own[0], in = own[1];
        for (int k = c0; k < c0 + w; k++) {
            if (k == c) continue;
            int[] o = wall(d, k, y, own[0]);
            if (o == null || Math.abs(o[0] - own[0]) > 2 || Math.abs(o[1] - own[1]) > 2) return "narrow";
            if (!through && !stands(d, k, y, o[1])) return "narrow";
            face = Math.min(face, o[0]);
            in = Math.max(in, o[1]);
        }
        // Something to hang it on, either side.
        for (int side : new int[]{c0 - 1, c0 + w}) {
            boolean held = false;
            for (int i = face; i < in; i++) held |= at(d, side, y, i) == 1 && at(d, side, y + 1, i) == 1;
            if (!held) return "narrow";
        }
        int high = kind.height;
        for (int k = c0; k < c0 + w; k++) {
            int room = 0;
            while (room < high && !blocked(at(d, k, y + room, in))) room++;
            // The shoulders of an arch are lower than its middle.
            if (k == c) high = Math.min(high, room);
            else if (room < Math.min(high, 2)) return "low";
        }
        // Under the eaves of a house, not through them.
        if (!stone(d, c0, w, y, face)) {
            for (int up = 2; up < high; up++) for (int k = c0; k < c0 + w; k++) for (int i = Math.max(0, face - 1); i < in; i++) if (sloped(d, k, y + up, i)) high = Math.min(high, up);
        }
        if (high < (kind == Door.Kind.SINGLE ? 2 : kind == Door.Kind.GREAT ? 4 : 3)) return "low";
        for (int i = face; i < in; i++) for (int k = c0 - 1; k <= c0 + w; k++) for (int up = 0; up <= high; up++) {
            byte b = at(d, k, y + up, i);
            boolean edge = k < c0 || k == c0 + w || up == high;
            if (b == 2) return "door";
            if (!edge && b == Sockets.STEP && i > face && !passable(at(d, k, y + up + 1, i)) && at(d, k, y + up + 1, i) != 1) return "stairs";
        }
        // Never into a doorway that is already there: its frame would be cut away.
        for (int i = face; i < in; i++) for (int side : new int[]{c0 - 1, c0 + w}) if (clear(d, side, y, i) && clear(d, side, y, face - 1) && clear(d, side, y, in)) return "door";
        return new Cut(d, c0, y, face, in, high, kind);
    }

    /** The wall in a column at or near a plane: its outermost plane and the first clear one behind; null if none is near. */
    private int[] wall(int d, int c, int y, int near) {
        if (c < 1 || c >= span(d) - 1) return null;
        int at = -1;
        for (int off = 0; off <= MAX_WALL && at < 0; off++) {
            if (blockedAt(d, c, y, near + off)) at = near + off;
            else if (blockedAt(d, c, y, near - off)) at = near - off;
        }
        if (at < 0) return null;
        int face = at, in = at;
        while (face > 0 && blockedAt(d, c, y, face - 1)) face--;
        while (in < reach(d) && blockedAt(d, c, y, in)) in++;
        return new int[]{face, in};
    }

    private boolean blockedAt(int d, int c, int y, int i) {
        return i >= 0 && i < reach(d) && (blocked(at(d, c, y, i)) || blocked(at(d, c, y + 1, i)));
    }

    private boolean sloped(int d, int c, int y, int i) {
        int x = x(d, c, i), z = z(d, c, i);
        return within(x, y, z) && (v.get(x, y, z).contains("_stairs") || v.get(x, y, z).contains("_slab"));
    }

    private static boolean blocked(byte k) {
        return !passable(k);
    }

    /** Whether there is a floor to step on to behind the wall, and not a hearth. */
    private boolean stands(int d, int c, int y, int in) {
        return in < reach(d) && clear(d, c, y, in) && !v.get(x(d, c, in), y, z(d, c, in)).contains("candle") && at(d, c, y - 1, in) == 1 && (at(d, c, y - 1, in + 1) == 1 || at(d, c, y, in + 1) != 0);
    }

    /** Whether a way through a castle's wall would come out in the open at the far side. */
    private boolean through(int d, int c, int y, int in) {
        if (type.group != Params.Group.WALLS || y != v.originY) return false;
        for (int i = in; i < reach(d); i++) if (!clear(d, c, y, i)) return false;
        return true;
    }

    // ---- Cutting one ---------------------------------------------------------------------------

    /** Whether column {@code k} (from the middle, in half blocks) is open at height {@code h}. 2: a sloping shoulder. */
    private static int open(Door.Kind kind, int high, int c, int h, boolean inner) {
        int w = inner ? 3 : kind.width, top = inner ? Math.max(3, high - 1) : high;
        int off = Math.abs(2 * c - (w - 1));
        if (c < 0 || c >= w || h < 0 || h >= top) return 0;
        if (kind == Door.Kind.SINGLE) return 1;
        if (w == 5) return h == top - 1 ? off == 4 ? 0 : off == 2 ? 2 : 1 : h == top - 2 && off == 4 ? 2 : 1;
        return h == top - 1 && off == w - 1 ? 2 : 1;
    }

    private void cut(Cut k) {
        Frame f = frame(k);
        int d = k.d, w = k.kind.width, deep = k.in - k.face;
        // The leaves stand back from the face where there is wall enough to stand back in.
        int leaf = k.kind.leaves() ? k.face + (deep >= 2 ? 1 : 0) : -1;
        int step = k.kind == Door.Kind.GREAT && deep >= 3 ? k.face + 2 : Integer.MAX_VALUE;
        for (int i = k.face; i < k.in; i++) {
            // A frame stands whole or not at all: one that is mostly in a plinth goes on up in front of the wall above.
            int held = 0, all = 0;
            for (int c = -1; c <= w; c++) for (int h = 0; h <= k.high; h++) if (open(k.kind, k.high, c, h, false) == 0 && ring(k, c, h, false)) {
                all++;
                if (at(d, k.c0 + c, k.y + h, i) != 0) held++;
            }
            boolean framed = held * 2 >= all;
            for (int c = -1; c <= w; c++) for (int h = -1; h <= k.high; h++) {
                boolean inner = i >= step;
                int col = k.c0 + c, x = x(d, col, i), y = k.y + h, z = z(d, col, i), o = open(k.kind, k.high, inner ? c - 1 : c, h, inner);
                if (!within(x, y, z)) continue;
                int cell = v.index(x, y, z);
                boolean wide = c >= 0 && c < w;
                if (h < 0) {
                    // The threshold; what is under a floor already stays.
                    if (wide && (g[cell] != 1 || i == k.face)) set(cell, f.block(x, y, z, false));
                } else if (o == 1) {
                    if (i == leaf && h < 2) set(cell, leaf(f, d, c, w, h));
                    else if (i == leaf) set(cell, f.block(x, y, z, false));
                    else set(cell, BlockVolume.AIR);
                } else if (o == 2) {
                    if (i == leaf) set(cell, f.block(x, y, z, false));
                    else if (!framed) set(cell, BlockVolume.AIR);
                    else set(cell, f.shoulder(x, y, z, PieceBuilder.toward(alongX(d) ? 0 : 2 * c < w - 1 ? -1 : 1, alongX(d) ? 2 * c < w - 1 ? -1 : 1 : 0)));
                } else if (ring(k, c, h, inner) && (i == k.face || i == k.in - 1 || i == leaf || i == step || wide)) {
                    if (framed && (f.stone || !sloped(d, col, y, i))) set(cell, f.block(x, y, z, c < 0 || c == w));
                    else if (!framed && wide && h == k.high) unhang(d, col, y, i);
                }
            }
        }
        for (int c = 0; c < w; c++) for (int h = 0; h < k.high; h++) {
            if (open(k.kind, k.high, c, h, false) != 1) continue;
            for (int i : new int[]{k.face - 1, k.in}) unhang(d, k.c0 + c, k.y + h, i);
        }
        // Out of the way of whoever comes in: a pew, not a pier.
        for (int c = 0; c < w; c++) for (int i = k.face - 1; i < k.in + 2; i++) {
            int x = x(d, k.c0 + c, i), z = z(d, k.c0 + c, i);
            if (within(x, k.y, z) && v.get(x, k.y, z).contains("candle")) set(v.index(x, k.y, z), BlockVolume.AIR);
            if (i < k.in) continue;
            if (within(x, k.y, z) && blocked(g[v.index(x, k.y, z)]) && furniture(v.get(x, k.y, z)) && passable(at(d, k.c0 + c, k.y + 1, i))) set(v.index(x, k.y, z), BlockVolume.AIR);
        }
        outdoors = null;
    }

    // ---- Balconies -------------------------------------------------------------------------------

    /** A floor on brackets with a rail round it. It hangs on the finished building, so it only takes cells that are air. */
    private Balcony balcony(Frame f, int d, int c0, int w, int mid, int y, int face, String socket) {
        List<Balcony.Hung> out = new ArrayList<>();
        int from = c0 - BALCONY_SIDE, wide = w + 2 * BALCONY_SIDE;
        // The wall can stand back beside the door, as a round tower's does: the floor goes on to meet it, and where it
        // is out of reach, as far as the floor beside it does, so that the rail has no gap.
        int[] meets = new int[wide];
        for (int k = 0; k < wide; k++) {
            meets[k] = face;
            boolean door = k >= BALCONY_SIDE && k < BALCONY_SIDE + w;
            // The wall, not the ledge at its floors that one could walk away along.
            while (!door && meets[k] < face + 4 && !blocked(at(d, from + k, y, meets[k]))) meets[k]++;
        }
        for (int k = 0; k < wide; k++) {
            int c = from + k, in = meets[k];
            boolean wall = in < face + 4;
            for (int o = k; in == face + 4 && o != c0 - from; o += k < BALCONY_SIDE ? 1 : -1) in = meets[o];
            boolean end = k == 0 || k == wide - 1;
            for (int i = face - BALCONY_OUT; i < in; i++) {
                hang(out, d, c, y - 1, i, f.stone ? style.trim.block(seed, x(d, c, i), y - 1, z(d, c, i), 0) : f.wood + "_planks");
                if (end || i == face - BALCONY_OUT) hang(out, d, c, y, i, rail(f, x(d, c, i), y, z(d, c, i)));
            }
            // A bracket every second block, the same from both ends.
            if (!wall || Math.min(k, wide - 1 - k) % 2 != 0) continue;
            String toWall = PieceBuilder.toward(-Sockets.DIRS[d][0], -Sockets.DIRS[d][1]);
            for (int i = in - 1; i >= face - 1; i--) hang(out, d, c, y - 2, i, f.block(x(d, c, i), y - 2, z(d, c, i), false));
            hang(out, d, c, y - 2, face - 2, f.shoulder(x(d, c, face - 2), y - 2, z(d, c, face - 2), toWall));
            if (at(d, c, y - 3, in) == 1) hang(out, d, c, y - 3, in - 1, f.shoulder(x(d, c, in - 1), y - 3, z(d, c, in - 1), toWall));
        }
        return new Balcony(socket, x(d, mid, face) - v.originX, y - v.originY, z(d, mid, face) - v.originZ, Sockets.DIRS[d][0], Sockets.DIRS[d][1], List.copyOf(out));
    }

    private void hang(List<Balcony.Hung> out, int d, int c, int y, int i, String state) {
        if (at(d, c, y, i) != 0) return;
        out.add(new Balcony.Hung(x(d, c, i) - v.originX, y - v.originY, z(d, c, i) - v.originZ, state));
    }

    private String rail(Frame f, int x, int y, int z) {
        if (!f.stone) return f.wood + "_fence[east=false,north=false,south=false,waterlogged=false,west=false]";
        Style.Mix mix = style.trim.hasWall() ? style.trim : style.wall;
        return mix.hasWall() ? mix.wall(seed, x, y, z, 0) : style.trim.block(seed, x, y, z, 0);
    }

    /** Whether a cell of the wall borders the opening. */
    private static boolean ring(Cut k, int c, int h, boolean inner) {
        int in = inner ? 1 : 0;
        for (int dc = -1; dc <= 1; dc++) for (int dh = -1; dh <= 1; dh++) if (open(k.kind, k.high, c + dc - in, h + dh, inner) != 0) return true;
        return false;
    }

    private static boolean furniture(String s) {
        for (String n : new String[]{"_stairs", "_slab", "_trapdoor", "_fence", "barrel", "hay_block", "_carpet", "pot", "composter", "crafting_table", "chest", "lectern"}) if (s.contains(n)) return true;
        return false;
    }

    /** Takes down what hung on wall that is not there now. */
    private void unhang(int d, int c, int y, int i) {
        int x = x(d, c, i), z = z(d, c, i);
        if (!within(x, y, z)) return;
        String s = v.get(x, y, z);
        for (String n : new String[]{"torch", "_button", "ladder", "_banner", "vine", "lantern", "_trapdoor", "_sign", "lever"}) if (s.contains(n)) set(v.index(x, y, z), BlockVolume.AIR);
    }

    /** A doorway that is wall now has nothing hanging in front of it that needs the air. */
    private void loose(int cell, int d) {
        int layer = v.width * v.length, x = cell % v.width, z = cell % layer / v.width, y = cell / layer;
        for (int s = -1; s <= 1; s += 2) {
            int nx = x + s * Sockets.DIRS[d][0], nz = z + s * Sockets.DIRS[d][1];
            if (within(nx, y, nz) && v.get(nx, y, nz).contains("pressure_plate")) set(v.index(nx, y, nz), BlockVolume.AIR);
        }
    }

    private String leaf(Frame f, int d, int c, int w, int h) {
        int fromLeft = right(d) > 0 ? c : w - 1 - c;
        return f.door + "[facing=" + PieceBuilder.toward(-Sockets.DIRS[d][0], -Sockets.DIRS[d][1]) + ",half=" + (h == 0 ? "lower" : "upper")
                + ",hinge=" + (w == 1 || fromLeft < w / 2 ? "left" : "right") + ",open=false,powered=false]";
    }

    private void set(int cell, String state) {
        int layer = v.width * v.length;
        v.set(cell % v.width, cell / layer, cell % layer / v.width, state);
        g[cell] = Sockets.kind(state);
    }

    /** What a doorway is framed in: the building's own dressed stone, or timber in a wall that is not stone. */
    private final class Frame {
        final String door;
        final boolean stone;
        final String wood;
        final String across;

        Frame(String door, boolean stone, String across) {
            this.door = door;
            this.stone = stone;
            this.across = across;
            wood = door.substring(0, door.length() - "_door".length());
        }

        String block(int x, int y, int z, boolean post) {
            if (stone) return style.trim.block(seed, x, y, z, 0);
            String log = wood.endsWith("crimson") || wood.endsWith("warped") ? "_stem" : wood.endsWith("bamboo") ? "_block" : "_log";
            return "minecraft:stripped_" + wood.substring("minecraft:".length()) + log + "[axis=" + (post ? "y" : across) + "]";
        }

        String shoulder(int x, int y, int z, String facing) {
            return PieceBuilder.stair(stone ? style.trim.stairs(seed, x, y, z, 0) : wood + "_stairs", facing).replace("half=bottom", "half=top");
        }
    }

    /** The leaf most of the building's own doors have. */
    private String leaves() {
        Map<Integer, Integer> n = new HashMap<>();
        for (int id : v.data()) if (id != 0) n.merge(id, 1, Integer::sum);
        Map<String, Integer> doors = new HashMap<>();
        for (Map.Entry<Integer, Integer> e : n.entrySet()) {
            String s = v.palette().get(e.getKey());
            if (s.contains("_door[") && !s.contains("iron")) doors.merge(s.substring(0, s.indexOf('[')), e.getValue(), Integer::sum);
        }
        String door = style.door;
        for (Map.Entry<String, Integer> e : doors.entrySet()) {
            int most = doors.getOrDefault(door, 0);
            if (e.getValue() > most || e.getValue() == most && e.getKey().compareTo(door) < 0) door = e.getKey();
        }
        return door;
    }

    private Frame frame(Cut k) {
        if (door == null) door = leaves();
        return new Frame(door, stone(k.d, k.c0, k.kind.width, k.y, k.face), alongX(k.d) ? "z" : "x");
    }

    /** Whether the wall round a place is laid in the building's stone. */
    private boolean stone(int d, int c0, int width, int y, int i) {
        int own = 0, other = 0;
        for (int c = -3; c < width + 3; c++) for (int h = 0; h < 4; h++) {
            String s = whole(d, c0 + c, y + h, i);
            if (s == null) continue;
            if (dressed.contains(s)) own++;
            else other++;
        }
        return own >= other;
    }
}
