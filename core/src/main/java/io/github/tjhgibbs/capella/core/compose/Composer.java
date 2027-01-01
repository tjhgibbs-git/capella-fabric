package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.Grid;
import io.github.tjhgibbs.capella.core.BuildingGenerator;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * Turns a {@link Project} into blocks. It always works out the whole project, but keeps each piece and link it
 * has built, so changing one thing costs only that thing and what is joined to it. The land it works from is
 * the land as it was before the project, so nothing here depends on what was built last time.
 */
public final class Composer {
    /**
     * @param y      the feet level it ended up at
     * @param levels how a building that steps with the land took its steps, for {@link Composer#shape(Piece, int[])}; empty if it is level
     * @param drape  how far each slice of a draped wall is shifted from {@code y}; empty if it is not draped
     */
    public record PieceInfo(int id, int y, int[] min, int[] max, List<Socket> sockets, List<String> notes, List<Doors.Mark> doors,
                            int[] levels, int[] drape) {
    }

    /** @param problem why it was not built, or empty */
    public record LinkInfo(int id, String problem, int length, int rise, double[] a, double[] b) {
    }

    public record Result(Cells cells, Map<Integer, PieceInfo> pieces, Map<Integer, LinkInfo> links) {
    }

    /**
     * @param floors where the building steps with the land, each column's floor relative to placement level
     *               ({@code Integer.MIN_VALUE} where it has none); null when level
     * @param y      the level that puts it on that land
     * @param doors  the ways in, and what has been done to them
     * @param gone   ids of sockets that were doorways, now walled up: what was joined there is joined to nothing
     * @param replaced sockets a new door has taken the place of, and that door's
     * @param levels as in {@link PieceInfo}
     * @param balconies to hang in front of doors, where the land leaves room under them
     */
    public record Shape(BlockVolume volume, List<Socket> sockets, int[] floors, int y, List<Doors.Mark> doors, Set<String> gone,
                        Map<String, String> replaced, List<Doors.Balcony> balconies, int[] levels) {
        /** The one a link joined to {@code id} ends at now, from this building's sockets or the same ones where they were built; null if it has none. */
        Socket end(List<Socket> sockets, String id) {
            return gone.contains(id) ? null : Sockets.resolve(sockets, replaced.getOrDefault(id, id));
        }
    }

    private static final int[] LEVEL = {};

    /** How far a building's blocks in one column, relative to its placement point, stand from its own level. */
    public static int drape(int[] drape, Piece p, BlockVolume v, int x, int z) {
        return PieceBuilder.slice(drape, p.turns, x + v.originX, z + v.originZ);
    }

    private record Built(String key, Object result, Ground ground) {
    }

    /** Blocks of buildings to keep, four bytes each: two dozen great churches, or seven of the very largest. */
    private static final long KEEP = 64_000_000;

    /** Buildings by settings and turn, shared by every project. The last used is last. */
    private static final Map<String, CompletableFuture<Shape>> SHAPES = new LinkedHashMap<>(16, 0.75f, true);

    /** Lets go of the longest unused, past two dozen or past {@link #KEEP}. */
    private static void trim(CompletableFuture<Shape> but) {
        long cells = 0;
        for (CompletableFuture<Shape> f : SHAPES.values()) cells += cells(f);
        for (Iterator<CompletableFuture<Shape>> i = SHAPES.values().iterator(); i.hasNext() && (SHAPES.size() > 24 || cells > KEEP); ) {
            CompletableFuture<Shape> f = i.next();
            if (f == but || !f.isDone()) continue;
            cells -= cells(f);
            i.remove();
        }
    }

    private static long cells(CompletableFuture<Shape> f) {
        if (!f.isDone() || f.isCompletedExceptionally()) return 0;
        BlockVolume v = f.join().volume;
        return (long) v.width * v.height * v.length;
    }

    /** One kept, or worked out now. Whoever else wants the same one waits for it; whoever wants another does not. */
    private static Shape kept(String key, Supplier<Shape> make) {
        CompletableFuture<Shape> mine = new CompletableFuture<>(), other;
        synchronized (SHAPES) {
            other = SHAPES.putIfAbsent(key, mine);
        }
        if (other != null) return other.join();
        try {
            Shape s = make.get();
            mine.complete(s);
            synchronized (SHAPES) {
                trim(mine);
            }
            return s;
        } catch (RuntimeException | Error e) {
            synchronized (SHAPES) {
                SHAPES.remove(key, mine);
            }
            mine.completeExceptionally(e);
            throw e;
        }
    }

    private final Map<Integer, Built> pieces = new HashMap<>(), links = new HashMap<>();

    public static Shape shape(String params, int turns) {
        return kept(turns + "|" + params, () -> {
            BuildingParams decoded = BuildingParams.decode(params);
            BlockVolume v = BuildingGenerator.generate(decoded, turns).volume();
            return Doors.apply(new Shape(v, Sockets.find(v), null, 0, List.of(), Set.of(), Map.of(), List.of(), LEVEL), decoded, turns, List.of());
        });
    }

    /** A building as it stands on level ground, with its doors where they have been put. */
    public static Shape shape(Piece p) {
        return doored(p, shape(p.params, p.turns), "");
    }

    /** The same where the land has made it step: {@code levels} are the ones in its {@link PieceInfo}. */
    public static Shape shape(Piece p, int[] levels) {
        return levels.length == 0 ? shape(p) : stepped(p, levels);
    }

    private static Shape doored(Piece p, Shape own, String key) {
        if (p.doors.isEmpty()) return own;
        return kept(key + p.look(), () -> Doors.apply(own, p.building(), p.turns, p.doors));
    }

    /** A grid of crossings fitted to the land under it. */
    private static Shape stepped(Piece piece, Ground.Source source) {
        BuildingParams params = piece.building();
        BlockVolume flat = shape(piece.params, piece.turns).volume;
        int ox = piece.x - flat.originX, oz = piece.z - flat.originZ;
        Ground ground = source.sample(ox, oz, ox + flat.width - 1, oz + flat.length - 1);
        Grid grid = new Grid(params);
        int[] level = grid.levels((x, z) -> ground.y(piece.x + x, piece.z + z), piece.turns, 0), sorted = level.clone();
        Arrays.sort(sorted);
        int middle = sorted[sorted.length / 2];
        for (int i = 0; i < level.length; i++) level[i] -= middle;
        Shape s = stepped(piece, level);
        return new Shape(s.volume, s.sockets, s.floors, middle, s.doors, s.gone, s.replaced, s.balconies, s.levels);
    }

    private static Shape stepped(Piece piece, int[] level) {
        BuildingParams params = piece.building();
        Grid grid = new Grid(params);
        Shape s = kept(piece.turns + Arrays.toString(level) + piece.params, () -> {
            BlockVolume v = BuildingGenerator.generate(params, piece.turns, level).volume();
            int[] floors = new int[v.width * v.length];
            for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
                floors[z * v.width + x] = grid.floor(x - v.originX, z - v.originZ, piece.turns, level);
            }
            return Doors.apply(new Shape(v, Sockets.find(v, floors), floors, 0, List.of(), Set.of(), Map.of(), List.of(), level), params, piece.turns, List.of());
        });
        return doored(piece, s, Arrays.toString(level));
    }

    private static boolean steps(Piece piece) {
        return piece.fit == Piece.Fit.DRAPE && piece.type() == Params.BuildingType.CROSSING_GRID;
    }

    /** Forgets what was built, for when the land itself has been resampled. */
    public synchronized void clear() {
        pieces.clear();
        links.clear();
    }

    public synchronized Result compose(Project p, Ground.Source source) {
        Map<Integer, PieceBuilder.Result> built = new LinkedHashMap<>();
        Map<Integer, PieceInfo> info = new LinkedHashMap<>();
        Map<Integer, Shape> shapes = new HashMap<>();
        List<Ground> grounds = new ArrayList<>();
        Cells all = new Cells();
        for (Piece piece : p.pieces) {
            Shape shape = steps(piece) ? stepped(piece, source) : shape(piece);
            shapes.put(piece.id, shape);
            Set<String> used = new TreeSet<>();
            for (Link k : p.links) {
                for (Link.End e : new Link.End[]{k.a, k.b}) {
                    if (e.piece != piece.id) continue;
                    Socket s = shape.end(shape.sockets, e.socket);
                    if (s != null) used.add(s.id());
                }
            }
            // The name is not part of what is built.
            Piece plain = piece.copy();
            plain.name = "";
            plain.locked = false;
            String key = plain.toJson() + used + shape.y + (shape.floors == null ? "" : Arrays.hashCode(shape.floors));
            Built had = pieces.get(piece.id);
            if (had == null || !had.key.equals(key)) {
                Ground[] seen = new Ground[1];
                PieceBuilder.Result r = PieceBuilder.build(piece, shape, watch(source, seen), used);
                had = new Built(key, r, seen[0]);
                pieces.put(piece.id, had);
            }
            PieceBuilder.Result r = (PieceBuilder.Result) had.result;
            grounds.add(had.ground);
            built.put(piece.id, r);
            info.put(piece.id, new PieceInfo(piece.id, r.y(), r.min(), r.max(), r.sockets(), r.notes(), r.doors(), shape.levels, r.drape()));
            all.merge(r.cells());
        }
        Map<Integer, LinkInfo> linkInfo = new LinkedHashMap<>();
        List<Cells> joined = new ArrayList<>();
        for (Link k : p.links) {
            LinkBuilder.Point a = point(k.a, built, shapes), b = point(k.b, built, shapes);
            if (a == null || b == null) {
                linkInfo.put(k.id, new LinkInfo(k.id, "missing", 0, 0, new double[3], new double[3]));
                continue;
            }
            // A link stands on the ground as the pieces near it leave it, so it is theirs to change too.
            int[] area = LinkBuilder.area(k, a, b);
            List<Site.Plot> near = new ArrayList<>();
            StringBuilder made = new StringBuilder();
            for (Map.Entry<Integer, PieceBuilder.Result> e : built.entrySet()) {
                Site.Plot plot = e.getValue().plot();
                if (plot.x0() > area[2] || plot.z0() > area[3] || plot.x0() + plot.w() <= area[0] || plot.z0() + plot.l() <= area[1]) continue;
                near.add(plot);
                made.append('|').append(e.getKey()).append(pieces.get(e.getKey()).key);
            }
            List<Site.Way> ways = new ArrayList<>();
            for (Link o : p.links) {
                if (o.id == k.id) continue;
                LinkBuilder.Point oa = point(o.a, built, shapes), ob = point(o.b, built, shapes);
                if (oa == null || ob == null || !LinkBuilder.problem(o.kind, oa, ob).isEmpty()) continue;
                int[] its = LinkBuilder.area(o, oa, ob);
                if (its[0] > area[2] || its[1] > area[3] || its[2] < area[0] || its[3] < area[1]) continue;
                ways.add(new Site.Way(oa.x(), oa.y(), oa.z(), ob.x(), ob.y(), ob.z(), o.width / 2 + 1));
            }
            Site site = new Site(near, ways);
            String key = k.toJson() + a + b + made + ways;
            Built had = links.get(k.id);
            if (had == null || !had.key.equals(key)) {
                Ground[] seen = new Ground[1];
                had = new Built(key, LinkBuilder.build(k, a, b, site, site.over(watch(source, seen))), seen[0]);
                links.put(k.id, had);
            }
            LinkBuilder.Result r = (LinkBuilder.Result) had.result;
            if (had.ground != null) grounds.add(had.ground);
            all.merge(r.cells());
            joined.add(r.cells());
            linkInfo.put(k.id, new LinkInfo(k.id, r.problem(), r.length(), r.rise(), new double[]{a.x(), a.y(), a.z()}, new double[]{b.x(), b.y(), b.z()}));
        }
        pieces.keySet().removeIf(id -> p.piece(id) == null);
        links.keySet().removeIf(id -> p.link(id) == null);
        lookouts(all, built, joined);
        fell(all, grounds);
        List<Cells> afloat = new ArrayList<>();
        for (Piece piece : p.pieces) if (piece.type().harbour()) afloat.add(built.get(piece.id).cells());
        Sea.settle(all, grounds, afloat);
        connect(all);
        return new Result(all, info, linkInfo);
    }

    /** Adds the corner look-outs that have room: clear of every other piece, of the links, and of each other. */
    private static void lookouts(Cells all, Map<Integer, PieceBuilder.Result> built, List<Cells> links) {
        List<PieceBuilder.Lookout> kept = new ArrayList<>();
        built.forEach((id, r) -> {
            for (PieceBuilder.Lookout o : r.lookouts()) {
                boolean clear = true;
                for (PieceBuilder.Lookout k : kept) clear &= Math.max(Math.abs(k.x() - o.x()), Math.abs(k.z() - o.z())) > 9;
                if (!clear) continue;
                boolean[] hit = {false};
                o.cells().forEach((x, y, z, b) -> {
                    for (Cells l : links) hit[0] |= l.get(x, y, z) != 0;
                    for (Map.Entry<Integer, PieceBuilder.Result> e : built.entrySet()) hit[0] |= !e.getKey().equals(id) && e.getValue().cells().get(x, y, z) > StateIds.AIR;
                });
                if (hit[0]) continue;
                kept.add(o);
                all.merge(o.cells());
            }
        });
    }

    private static Ground.Source watch(Ground.Source source, Ground[] seen) {
        return (x0, z0, x1, z1) -> seen[0] = source.sample(x0, z0, x1, z1);
    }

    private static LinkBuilder.Point point(Link.End e, Map<Integer, PieceBuilder.Result> built, Map<Integer, Shape> shapes) {
        if (e.piece == 0) return new LinkBuilder.Point(e.x, e.y, e.z, 0, 0, null, 0);
        PieceBuilder.Result r = built.get(e.piece);
        if (r == null) return null;
        // Match on the building's own ids; the placed list is in the same order and already in world space.
        Socket s = shapes.get(e.piece).end(r.sockets(), e.socket);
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
