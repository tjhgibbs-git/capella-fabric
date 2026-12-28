package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Turns a {@link Project} into blocks. It always works out the whole project, but keeps each piece and link it
 * has built, so changing one thing costs only that thing and what is joined to it. The land it works from is
 * the land as it was before the project, so nothing here depends on what was built last time.
 */
public final class Composer {
    /** @param y the feet level it ended up at */
    public record PieceInfo(int id, int y, int[] min, int[] max, List<Socket> sockets, List<String> notes) {
    }

    /** @param problem why it was not built, or empty */
    public record LinkInfo(int id, String problem, int length, int rise, double[] a, double[] b) {
    }

    public record Result(Cells cells, Map<Integer, PieceInfo> pieces, Map<Integer, LinkInfo> links) {
    }

    public record Shape(BlockVolume volume, List<Socket> sockets) {
    }

    private record Built(String key, Object result, Ground ground) {
    }

    /** Buildings by settings and turn, shared by every project. */
    private static final Map<String, Shape> SHAPES = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Shape> e) {
            return size() > 24;
        }
    });

    private final Map<Integer, Built> pieces = new HashMap<>(), links = new HashMap<>();

    public static Shape shape(String params, int turns) {
        return SHAPES.computeIfAbsent(turns + "|" + params, k -> {
            BlockVolume v = BuildingGenerator.generate(io.github.tjhgibbs.capella.core.params.BuildingParams.decode(params), turns).volume();
            return new Shape(v, Sockets.find(v));
        });
    }

    /** Forgets what was built, for when the land itself has been resampled. */
    public synchronized void clear() {
        pieces.clear();
        links.clear();
    }

    public synchronized Result compose(Project p, Ground.Source source) {
        Map<Integer, PieceBuilder.Result> built = new LinkedHashMap<>();
        Map<Integer, PieceInfo> info = new LinkedHashMap<>();
        List<Ground> grounds = new ArrayList<>();
        Cells all = new Cells();
        for (Piece piece : p.pieces) {
            Shape shape = shape(piece.params, piece.turns);
            Set<String> used = new TreeSet<>();
            for (Link k : p.links) {
                for (Link.End e : new Link.End[]{k.a, k.b}) {
                    if (e.piece != piece.id) continue;
                    Socket s = Sockets.resolve(shape.sockets, e.socket);
                    if (s != null) used.add(s.id());
                }
            }
            // The name is not part of what is built.
            Piece plain = piece.copy();
            plain.name = "";
            plain.locked = false;
            String key = plain.toJson() + used;
            Built had = pieces.get(piece.id);
            if (had == null || !had.key.equals(key)) {
                Ground[] seen = new Ground[1];
                PieceBuilder.Result r = PieceBuilder.build(piece, shape.volume, shape.sockets, watch(source, seen), used);
                had = new Built(key, r, seen[0]);
                pieces.put(piece.id, had);
            }
            PieceBuilder.Result r = (PieceBuilder.Result) had.result;
            grounds.add(had.ground);
            built.put(piece.id, r);
            info.put(piece.id, new PieceInfo(piece.id, r.y(), r.min(), r.max(), r.sockets(), r.notes()));
            all.merge(r.cells());
        }
        Map<Integer, LinkInfo> linkInfo = new LinkedHashMap<>();
        for (Link k : p.links) {
            LinkBuilder.Point a = point(k.a, built), b = point(k.b, built);
            if (a == null || b == null) {
                linkInfo.put(k.id, new LinkInfo(k.id, "missing", 0, 0, new double[3], new double[3]));
                continue;
            }
            String key = k.toJson() + a + b;
            Built had = links.get(k.id);
            if (had == null || !had.key.equals(key)) {
                Ground[] seen = new Ground[1];
                had = new Built(key, LinkBuilder.build(k, a, b, watch(source, seen)), seen[0]);
                links.put(k.id, had);
            }
            LinkBuilder.Result r = (LinkBuilder.Result) had.result;
            if (had.ground != null) grounds.add(had.ground);
            all.merge(r.cells());
            linkInfo.put(k.id, new LinkInfo(k.id, r.problem(), r.length(), r.rise(), new double[]{a.x(), a.y(), a.z()}, new double[]{b.x(), b.y(), b.z()}));
        }
        pieces.keySet().removeIf(id -> p.piece(id) == null);
        links.keySet().removeIf(id -> p.link(id) == null);
        fell(all, grounds);
        connect(all);
        return new Result(all, info, linkInfo);
    }

    private static Ground.Source watch(Ground.Source source, Ground[] seen) {
        return (x0, z0, x1, z1) -> seen[0] = source.sample(x0, z0, x1, z1);
    }

    private static LinkBuilder.Point point(Link.End e, Map<Integer, PieceBuilder.Result> built) {
        if (e.piece == 0) return new LinkBuilder.Point(e.x, e.y, e.z, 0, 0, null, 0);
        PieceBuilder.Result r = built.get(e.piece);
        if (r == null) return null;
        // Match on the building's own ids; the placed list is in the same order and already in world space.
        Socket s = Sockets.resolve(r.sockets(), e.socket);
        return s == null ? null : LinkBuilder.Point.of(s, e.piece);
    }

    /** Whether, and with which sockets, two built pieces can be joined. Null if no pair works. */
    public static Socket[] pair(List<Socket> from, List<Socket> to, Link.Kind kind) {
        return LinkBuilder.pair(from, to, kind);
    }

    /** Why a link between these would fail, or empty. A null socket means the open-ground point given instead. */
    public static String problem(Link.Kind kind, Socket a, int[] ga, Socket b, int[] gb) {
        return LinkBuilder.problem(kind, a != null ? LinkBuilder.Point.of(a, 1) : new LinkBuilder.Point(ga[0], ga[1], ga[2], 0, 0, null, 0),
                b != null ? LinkBuilder.Point.of(b, 2) : new LinkBuilder.Point(gb[0], gb[1], gb[2], 0, 0, null, 0));
    }

    // ---- Trees ---------------------------------------------------------------------------------

    /** A tree that loses any of its trunk comes down whole, leaves and all, rather than leaving a floating half. */
    private static void fell(Cells all, List<Ground> grounds) {
        Map<Long, Byte> trees = new HashMap<>();
        for (Ground g : grounds) if (g != null) trees.putAll(g.trees);
        if (trees.isEmpty()) return;
        ArrayDeque<long[]> q = new ArrayDeque<>();
        Set<Long> felled = new HashSet<>();
        for (Map.Entry<Long, Byte> e : trees.entrySet()) {
            long c = e.getKey();
            if (e.getValue() == Ground.LOG && all.get(cx(c), cy(c), cz(c)) != 0 && felled.add(c)) q.add(new long[]{c, 0});
        }
        while (!q.isEmpty()) {
            long c = q.poll()[0];
            for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                long n = Ground.cell(cx(c) + dx, cy(c) + dy, cz(c) + dz);
                if (Objects.equals(trees.get(n), Ground.LOG) && felled.add(n)) q.add(new long[]{n, 0});
            }
        }
        // Each leaf goes the way of its nearest trunk.
        Map<Long, Boolean> owner = new HashMap<>();
        for (Map.Entry<Long, Byte> e : trees.entrySet()) if (e.getValue() == Ground.LOG) {
            owner.put(e.getKey(), felled.contains(e.getKey()));
            q.add(new long[]{e.getKey(), 0});
        }
        while (!q.isEmpty()) {
            long[] at = q.poll();
            if (at[1] >= 6) continue;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                long n = Ground.cell(cx(at[0]) + d[0], cy(at[0]) + d[1], cz(at[0]) + d[2]);
                if (!Objects.equals(trees.get(n), Ground.LEAVES) || owner.containsKey(n)) continue;
                owner.put(n, owner.get(at[0]));
                q.add(new long[]{n, at[1] + 1});
            }
        }
        for (Map.Entry<Long, Boolean> e : owner.entrySet()) {
            long c = e.getKey();
            if (e.getValue()) all.put(cx(c), cy(c), cz(c), StateIds.AIR, Layer.CUT);
        }
    }

    static int cx(long c) {
        return (int) (c >> 38);
    }

    static int cz(long c) {
        return (int) (c << 26 >> 38);
    }

    static int cy(long c) {
        return (int) (c << 52 >> 52);
    }

    // ---- Joining shapes ------------------------------------------------------------------------

    /** Stair corners and wall, fence and pane arms, worked out from what finally stands next to them. */
    private static void connect(Cells all) {
        Map<Integer, BlockState> states = new HashMap<>();
        Map<Integer, Boolean> shaped = new HashMap<>();
        record Change(int x, int y, int z, int id) {
        }
        List<Change> changes = new ArrayList<>();
        all.forEach((x, y, z, id) -> {
            if (id <= StateIds.AIR || !shaped.computeIfAbsent(id, i -> {
                BlockState s = states.computeIfAbsent(i, Composer::parse);
                return Blockstates.isStairs(s) || Blockstates.hasConnections(s);
            })) return;
            BlockState s = states.get(id);
            Blockstates.StateLookup around = (dx, dy, dz) -> {
                int o = all.get(x + dx, y + dy, z + dz);
                return o <= StateIds.AIR ? Blockstates.AIR : states.computeIfAbsent(o, Composer::parse);
            };
            BlockState next = Blockstates.isStairs(s) ? Blockstates.normaliseStair(s, around) : Blockstates.connectionState(s, around);
            if (next != s && !next.equals(s)) changes.add(new Change(x, y, z, StateIds.of(next.key())));
        });
        for (Change c : changes) all.put(c.x, c.y, c.z, c.id, 127);
    }

    private static BlockState parse(int id) {
        return Blockstates.parseState(StateIds.name(id));
    }
}
