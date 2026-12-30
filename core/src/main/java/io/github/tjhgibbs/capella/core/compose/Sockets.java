package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Finds where a finished building can be connected to, by looking at its blocks: from each side, at each level,
 * the stretches of outer face with a proper floor close behind them. It works on any building because it asks
 * only "could you stand there, and how much wall is in the way?", so generators need no knowledge of links.
 */
public final class Sockets {
    /** Thickest wall a doorway is cut through. */
    private static final int MAX_WALL = 6;
    private static final int MAX_PORCH = 14;
    /** Floor wanted behind the wall, along and across. */
    private static final int PAD = 3;
    private static final int PER_SIDE = 10;
    static final int[][] DIRS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
    static final String[] NAMES = {"n", "e", "s", "w"};

    private Sockets() {
    }

    /** Sockets relative to the building's placement point. */
    public static List<Socket> find(BlockVolume v) {
        return find(v, null);
    }

    /** @param floors the ground floor of each column relative to the building's own; null if it is level */
    static List<Socket> find(BlockVolume v, int[] floors) {
        byte[] grid = kinds(v);
        List<Socket> out = new ArrayList<>();
        for (int d = 0; d < 4; d++) out.addAll(side(v, grid, d, floors));
        return out;
    }

    /** Every block as 0 passable, 1 solid, 2 door, 3 fixture (stands in the way but is not a floor) or {@link #STEP}. */
    static byte[] kinds(BlockVolume v) {
        byte[] kinds = new byte[v.palette().size()];
        for (int i = 0; i < kinds.length; i++) kinds[i] = kind(v.palette().get(i));
        byte[] grid = new byte[v.data().length];
        for (int i = 0; i < grid.length; i++) grid[i] = kinds[v.data()[i]];
        return grid;
    }

    /** A stair the right way up: in the way like any fixture, but behind a wall it leads somewhere and must not be cut. */
    static final byte STEP = 4;

    static byte kind(String state) {
        if (StateIds.isAir(state) || state.equals("minecraft:structure_void")) return 0;
        int b = state.indexOf('[');
        String n = b < 0 ? state : state.substring(0, b);
        if (n.endsWith("_door")) return 2;
        if (n.endsWith("carpet") || n.endsWith("_button") || n.endsWith("torch") || n.endsWith("pressure_plate")
                || n.endsWith("candle") || n.endsWith("ladder") || n.endsWith("_chain") || n.equals("minecraft:light") || n.endsWith("vine") || n.endsWith("_banner")) return 0;
        if (n.endsWith("_stairs") && state.contains("half=bottom")) return STEP;
        if (n.endsWith("lantern") || n.endsWith("_fence") || n.endsWith("_wall") || n.endsWith("_pane") || n.endsWith("bars")
                || n.endsWith("trapdoor") || n.endsWith("_bed") || n.endsWith("_stairs")) return 3;
        return 1;
    }

    private record Hit(int across, int face, int depth, Socket.Kind kind) {
    }

    private static List<Socket> side(BlockVolume v, byte[] g, int d, int[] floors) {
        int dx = DIRS[d][0], dz = DIRS[d][1];
        boolean alongX = dx != 0;
        int span = alongX ? v.length : v.width, reach = alongX ? v.width : v.length;
        List<Socket> found = new ArrayList<>();
        int lowest = 0;
        if (floors != null) for (int f : floors) if (f != Integer.MIN_VALUE) lowest = Math.min(lowest, f);
        for (int y = Math.max(1, v.originY + lowest - 1); y < v.height - 1; y++) {
            List<Hit> run = new ArrayList<>();
            List<List<Hit>> runs = new ArrayList<>();
            for (int c = 0; c <= span; c++) {
                Hit h = c == span ? null : probe(v, g, dx, dz, c, y, reach, floors);
                boolean joins = h != null && !run.isEmpty() && Math.abs(run.get(run.size() - 1).face - h.face) <= 1
                        && run.get(run.size() - 1).kind == h.kind;
                if (!joins && !run.isEmpty()) {
                    runs.add(run);
                    run = new ArrayList<>();
                }
                if (h != null) run.add(h);
            }
            for (List<Hit> r : runs) {
                boolean door = r.get(0).kind == Socket.Kind.DOOR;
                if (r.size() < (door ? 1 : PAD)) continue;
                if (!door && y <= v.originY && r.get(0).kind != Socket.Kind.DECK && hasDoor(runs)) continue;
                // A long face offers its middle and both quarters; a short one its middle.
                int[] at = r.size() > 30 ? new int[]{r.size() / 2, r.size() / 5, r.size() - 1 - r.size() / 5} : new int[]{r.size() / 2};
                for (int k : at) {
                    Hit h = r.get(door ? k : centred(v, g, dx, dz, r, k, y));
                    int x = alongX ? (dx > 0 ? v.width - 1 - h.face : h.face) : h.across;
                    int z = alongX ? h.across : (dz > 0 ? v.length - 1 - h.face : h.face);
                    found.add(new Socket("", h.kind, x - v.originX, y - v.originY, z - v.originZ, dx, dz,
                            Math.min(r.size(), 15), h.depth));
                }
            }
        }
        // Keep the best few a side: doors, then decks, then wide floors near the middle.
        double middle = (span - 1) / 2.0;
        found.sort(Comparator.comparingDouble((Socket s) -> {
            double off = Math.abs((alongX ? s.z() + v.originZ : s.x() + v.originX) - middle) / Math.max(1, span);
            return (s.kind() == Socket.Kind.DOOR ? -4 : s.kind() == Socket.Kind.DECK ? -2 : 0) + off * 2 + s.depth() * 0.1 - s.width() * 0.05;
        }));
        List<Socket> kept = new ArrayList<>();
        for (Socket s : found) {
            if (kept.size() >= PER_SIDE) break;
            // Two floors a block apart are one place to connect to.
            boolean near = false;
            for (Socket k : kept) near |= Math.abs(k.y() - s.y()) <= 1 && Math.abs(k.x() - s.x()) + Math.abs(k.z() - s.z()) < 7;
            if (!near) kept.add(s);
        }
        Map<Integer, Integer> perLevel = new HashMap<>();
        List<Socket> named = new ArrayList<>();
        for (Socket s : kept) {
            int n = perLevel.merge(s.y(), 1, Integer::sum);
            named.add(new Socket(NAMES[d] + s.y() + (n > 1 ? "." + n : ""), s.kind(), s.x(), s.y(), s.z(), dx, dz, s.width(), s.depth()));
        }
        return named;
    }

    /** The place within two blocks of {@code k} where the wall is most alike to both sides: the middle of a window or bay. */
    private static int centred(BlockVolume v, byte[] g, int dx, int dz, List<Hit> run, int k, int y) {
        int best = k;
        double least = Double.MAX_VALUE;
        for (int o = -2; o <= 2; o++) {
            if (k + o < 1 || k + o >= run.size() - 1) continue;
            Hit h = run.get(k + o);
            double unlike = Math.abs(o) * 0.5;
            for (int n = 1; n <= 5; n++) for (int up = 0; up <= 6; up++) for (int in = -1; in <= 1; in++) {
                if (solid(at(v, g, dx, dz, h.across - n, y + up, h.face + in)) != solid(at(v, g, dx, dz, h.across + n, y + up, h.face + in))) unlike++;
            }
            if (unlike < least) {
                least = unlike;
                best = k + o;
            }
        }
        return best;
    }

    private static boolean solid(byte kind) {
        return kind == 1;
    }

    private static boolean hasDoor(List<List<Hit>> runs) {
        for (List<Hit> r : runs) if (r.get(0).kind == Socket.Kind.DOOR) return true;
        return false;
    }

    /** Walks in from outside along column {@code c} at feet level {@code y}. */
    private static Hit probe(BlockVolume v, byte[] g, int dx, int dz, int c, int y, int reach, int[] floors) {
        int face = -1, walls = 0;
        boolean door = false;
        for (int i = 0; i < reach; i++) {
            byte feet = at(v, g, dx, dz, c, y, i), head = at(v, g, dx, dz, c, y + 1, i), below = at(v, g, dx, dz, c, y - 1, i);
            boolean clear = (feet == 0 || feet == 2) && (head == 0 || head == 2);
            boolean floor = below == 1;
            if (face < 0) {
                if (clear && !floor) continue;
                face = i;
            }
            door |= feet == 2;
            if (walls > 0 && (feet == STEP || head == STEP)) return null;
            if (!clear) walls++;
            // Wall is only cut so deep; a way already open can be a long porch.
            if (i - face > (walls == 0 ? MAX_PORCH : MAX_WALL)) return null;
            if (!clear || !floor || feet == 2) continue;
            boolean room = true, sky = true;
            for (int k = 1; k < PAD && room; k++) {
                room = at(v, g, dx, dz, c, y, i + k) == 0 && at(v, g, dx, dz, c, y + 1, i + k) == 0 && at(v, g, dx, dz, c, y - 1, i + k) == 1;
            }
            if (!room) {
                if (walls == 0) continue;
                return null;
            }
            for (int up = y + 2; up < v.height && sky; up++) sky = at(v, g, dx, dz, c, up, i + 1) == 0;
            int depth = i - face, own = v.originY;
            if (floors != null) {
                int x = dx > 0 ? v.width - 1 - i : dx < 0 ? i : c, z = dz > 0 ? v.length - 1 - i : dz < 0 ? i : c;
                own += Math.max(-v.originY, floors[z * v.width + x]);
            }
            if (walls == 0 && (door || !sky || y > own)) {
                // High up, a way out is an open arch or a deck's edge rather than somewhere people come in.
                return new Hit(c, face, 0, y <= own + 1 && !sky || door ? Socket.Kind.DOOR : sky ? Socket.Kind.DECK : Socket.Kind.FLOOR);
            }
            // Open paving at ground level leads nowhere in particular.
            if (walls == 0) return null;
            return new Hit(c, face, depth, sky ? Socket.Kind.DECK : Socket.Kind.FLOOR);
        }
        return null;
    }

    private static byte at(BlockVolume v, byte[] g, int dx, int dz, int c, int y, int in) {
        int x = dx > 0 ? v.width - 1 - in : dx < 0 ? in : c;
        int z = dz > 0 ? v.length - 1 - in : dz < 0 ? in : c;
        if (x < 0 || z < 0 || y < 0 || x >= v.width || z >= v.length || y >= v.height) return 0;
        return g[(y * v.length + z) * v.width + x];
    }

    /** The socket with this id, or the closest thing to it on the same side now; null if that side has none. */
    public static Socket resolve(List<Socket> all, String id) {
        if (id.isEmpty()) return null;
        for (Socket s : all) if (s.id().equals(id)) return s;
        int level, dot = id.indexOf('.');
        // A door that was put in is the same door on another floor or another side, and nothing else will do for it.
        if (id.startsWith(".d", dot)) {
            for (Socket s : all) if (s.id().endsWith(id.substring(dot))) return s;
            return null;
        }
        try {
            level = Integer.parseInt(dot < 0 ? id.substring(1) : id.substring(1, dot));
        } catch (NumberFormatException e) {
            return null;
        }
        Socket best = null;
        int bestOff = Integer.MAX_VALUE;
        for (Socket s : all) {
            if (s.id().charAt(0) != id.charAt(0)) continue;
            int own = Integer.parseInt(s.id().substring(1).split("\\.")[0]);
            if (Math.abs(own - level) < bestOff) {
                bestOff = Math.abs(own - level);
                best = s;
            }
        }
        return best;
    }
}
