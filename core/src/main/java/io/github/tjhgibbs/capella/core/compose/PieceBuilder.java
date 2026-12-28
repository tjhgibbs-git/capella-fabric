package io.github.tjhgibbs.capella.core.compose;

import io.github.tjhgibbs.capella.core.detail.Floodlight;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.Style;
import io.github.tjhgibbs.capella.core.voxel.BlockVolume;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Stands one finished building on real land: its blocks, the earth and masonry under it, what is dug away round
 * it, and the steps up to its doors. The building itself is never altered, only (for a draped wall) shifted
 * up or down in slices; every generator puts its floor at local y = -1, which is all this relies on.
 */
final class PieceBuilder {
    /** Widest earth bank; past it the slope is left as cut. */
    private static final int BANK = 14;
    /** Tallest drop an {@code AUTO} edge banks rather than walls. */
    private static final int AUTO_BANK = 4;
    /** Exposed masonry shorter than this stays plain. */
    private static final int DRESSED = 6;
    private static final int STEPS_MAX = 28;
    /** A cut this deep or deeper is faced with a wall rather than left as bare earth. */
    static final int CUT_FACE = 3;
    /** Blocks along a draped wall that share a level. */
    private static final int SLICE = 4;

    record Result(Cells cells, int y, List<Socket> sockets, int[] min, int[] max, List<String> notes) {
    }

    private final Piece p;
    private final BlockVolume v;
    private final Ground.Source source;
    private final Cells out = new Cells();
    private final List<String> notes = new ArrayList<>();
    private final Style style;
    private final long seed;
    private final int rank, ox, oz;
    private final int[] low, high;
    private final boolean[] contact;
    private final boolean[] solidId;
    /** Each column's own ground floor, relative to the building's; for buildings that step up a hill. */
    private final int[] floors;
    private int[] shift;
    private int y;
    // The worked region: the building's box and room round it for earthworks.
    private int rx0, rz0, rw, rl;
    private Ground ground;
    private int[] finished;

    private PieceBuilder(Piece p, BlockVolume v, int[] floors, Ground.Source source) {
        this.floors = floors;
        this.p = p;
        this.v = v;
        this.source = source;
        BuildingParams params = p.building();
        style = Style.of(params.get(Params.STONE));
        seed = params.seed();
        rank = Piece.rank(params.get(Params.TYPE));
        ox = p.x - v.originX;
        oz = p.z - v.originZ;
        int n = v.width * v.length;
        low = new int[n];
        high = new int[n];
        contact = new boolean[n];
        solidId = new boolean[v.palette().size()];
        for (int i = 1; i < solidId.length; i++) {
            String s = v.palette().get(i);
            solidId[i] = !StateIds.isAir(s) && !s.equals("minecraft:structure_void") && !s.startsWith("minecraft:light[");
        }
        Arrays.fill(low, Integer.MAX_VALUE);
        Arrays.fill(high, -1);
        for (int yy = 0; yy < v.height; yy++) for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (!solidId[v.idAt(x, yy, z)]) continue;
            int i = z * v.width + x;
            low[i] = Math.min(low[i], yy);
            high[i] = yy;
        }
        for (int i = 0; i < n; i++) contact[i] = floors == null ? low[i] <= v.originY : floors[i] != Integer.MIN_VALUE && low[i] <= v.originY + floors[i];
    }

    static Result build(Piece p, Composer.Shape shape, Ground.Source source, Set<String> linked) {
        return new PieceBuilder(p, shape.volume(), shape.floors(), source).run(shape, linked);
    }

    private Result run(Composer.Shape shape, Set<String> linked) {
        List<Socket> local = shape.sockets();
        int margin = p.fit == Piece.Fit.TERRACE ? p.margin : 1;
        int room = p.fit == Piece.Fit.FLOAT ? 1 : margin + (p.fit == Piece.Fit.TERRACE ? BANK : 0) + 3;
        int steps = p.steps && p.fit != Piece.Fit.FLOAT ? STEPS_MAX : 0;
        rx0 = ox - Math.max(room, steps);
        rz0 = oz - Math.max(room, steps);
        rw = v.width + 2 * Math.max(room, steps);
        rl = v.length + 2 * Math.max(room, steps);
        ground = source.sample(rx0, rz0, rx0 + rw - 1, rz0 + rl - 1);
        finished = new int[rw * rl];
        for (int z = 0; z < rl; z++) for (int x = 0; x < rw; x++) finished[z * rw + x] = ground.y(rx0 + x, rz0 + z);

        boolean drape = p.fit == Piece.Fit.DRAPE && Piece.isWall(p.type());
        y = p.y;
        if (p.autoY) y = (floors != null ? shape.y() : level(drape) + 1) + p.lift;
        shift = new int[v.width * v.length];
        if (drape) drape();

        emit();
        if (p.fit != Piece.Fit.FLOAT) earthworks(margin);
        List<Socket> sockets = new ArrayList<>();
        for (Socket s : local) sockets.add(s.at(p.x, y + shiftAt(s.x() + v.originX, s.z() + v.originZ), p.z));
        if (steps > 0) {
            for (Socket s : sockets) {
                if (s.kind() == Socket.Kind.DOOR && Math.abs(s.y() - y - floorAt(s.x() - ox, s.z() - oz)) <= 1 && !linked.contains(s.id())) approach(s);
            }
        }
        int lift = 0, drop = 0;
        for (int s : shift) {
            lift = Math.max(lift, s);
            drop = Math.min(drop, s);
        }
        return new Result(out, y, sockets, new int[]{ox, y - v.originY + drop, oz},
                new int[]{ox + v.width - 1, y - v.originY + v.height - 1 + lift, oz + v.length - 1}, notes);
    }

    private int shiftAt(int x, int z) {
        return shift[Math.clamp(z, 0, v.length - 1) * v.width + Math.clamp(x, 0, v.width - 1)];
    }

    private int floorAt(int x, int z) {
        if (floors == null) return 0;
        int f = floors[Math.clamp(z, 0, v.length - 1) * v.width + Math.clamp(x, 0, v.width - 1)];
        return f == Integer.MIN_VALUE ? 0 : f;
    }

    /** The level the ground asks for: high in the footprint for a foundation (it stands proud), nearer the middle for a yard. */
    private int level(boolean drape) {
        int[] h = new int[contact.length];
        int n = 0;
        for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            if (contact[z * v.width + x]) h[n++] = ground.y(ox + x, oz + z);
        }
        if (n == 0) return p.y - 1;
        Arrays.sort(h, 0, n);
        double q = drape ? 0.5 : switch (p.fit) {
            case FOUNDATION -> 0.85;
            case TERRACE -> 0.6;
            default -> 0.5;
        };
        return h[(int) ((n - 1) * q)];
    }

    // ---- Draped walls --------------------------------------------------------------------------

    /** Slices along the run each take their own level; a slice never climbs more than two from the last. */
    private void drape() {
        boolean alongX = p.turns % 2 == 0;
        int run = alongX ? v.width : v.length, across = alongX ? v.length : v.width;
        int n = (run + SLICE - 1) / SLICE;
        int[] want = new int[n], tall = new int[n];
        for (int s = 0; s < n; s++) {
            int best = Integer.MIN_VALUE;
            for (int u = s * SLICE; u < Math.min(run, (s + 1) * SLICE); u++) for (int c = 0; c < across; c++) {
                int i = alongX ? c * v.width + u : u * v.width + c;
                tall[s] = Math.max(tall[s], high[i]);
                if (contact[i]) best = Math.max(best, alongX ? ground.y(ox + u, oz + c) : ground.y(ox + c, oz + u));
            }
            want[s] = best;
        }
        // A gatehouse rises above the wall it stands in: all its slices, and one each side, keep one level.
        int[] sorted = tall.clone();
        Arrays.sort(sorted);
        int usual = sorted[n / 4];
        boolean[] rigid = new boolean[n];
        for (int s = 0; s < n; s++) if (tall[s] > usual + 1) for (int k = -1; k <= 1; k++) if (s + k >= 0 && s + k < n) rigid[s + k] = true;
        for (int pass = 0; pass < n + 2; pass++) {
            for (int s = 0; s < n; s++) {
                if (s > 0) want[s] = Math.max(want[s], want[s - 1] - (rigid[s] && rigid[s - 1] ? 0 : 2));
                if (s < n - 1) want[s] = Math.max(want[s], want[s + 1] - (rigid[s] && rigid[s + 1] ? 0 : 2));
            }
        }
        int base = y - 1 - p.lift;
        for (int i = 0; i < shift.length; i++) shift[i] = want[(alongX ? i % v.width : i / v.width) / SLICE] - base;
    }

    /** Stairs on a draped wall-walk where one slice steps up to the next. */
    private String walkStair(int x, int yy, int z) {
        boolean alongX = p.turns % 2 == 0;
        for (int dir : new int[]{-1, 1}) {
            for (int far = 1; far <= 2; far++) {
                int nx = alongX ? x + dir * far : x, nz = alongX ? z : z + dir * far;
                if (nx < 0 || nz < 0 || nx >= v.width || nz >= v.length) break;
                int rise = shiftAt(nx, nz) - shiftAt(x, z);
                if (rise == 0) continue;
                // Far = 1: next to the step. Two up needs a full block here and a stair one back.
                if (rise < far) break;
                boolean top = rise == 1 && far == 1 || rise >= 2 && far == 2;
                if (rise >= 2 && far == 1) return yy == 0 ? "full" : yy == 1 ? facing(alongX, dir) : null;
                return top && yy == 0 ? facing(alongX, dir) : null;
            }
        }
        return null;
    }

    private static String facing(boolean alongX, int dir) {
        return alongX ? dir > 0 ? "east" : "west" : dir > 0 ? "south" : "north";
    }

    // ---- The building's own blocks -------------------------------------------------------------

    private void emit() {
        int body = Layer.body(rank), room = Layer.room(rank);
        int[] ids = new int[v.palette().size()];
        for (int i = 1; i < ids.length; i++) {
            String s = v.palette().get(i);
            ids[i] = s.equals("minecraft:structure_void") ? 0 : StateIds.of(s);
        }
        boolean[] enclosed = new boolean[v.width * v.length];
        int voidId = v.palette().indexOf("minecraft:structure_void");
        for (int yy = 0; yy < v.height; yy++) {
            if (yy >= v.originY || floors != null) enclosed(yy, enclosed);
            for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
                int id = v.idAt(x, yy, z), i = z * v.width + x;
                if (id == voidId && voidId > 0) continue;
                int wy = y - v.originY + yy + shift[i];
                if (id != 0) {
                    out.put(ox + x, wy, oz + z, ids[id] != 0 ? ids[id] : StateIds.AIR, solidId[id] ? body : lit(id) ? Layer.LINK_AIR : room);
                } else if (floors != null && floors[i] == Integer.MIN_VALUE) {
                    // A court: the hillside is left alone.
                } else if (yy >= v.originY + (floors == null ? 0 : floors[i]) && high[i] >= 0) {
                    out.put(ox + x, wy, oz + z, StateIds.AIR, yy < high[i] && enclosed[i] ? room : Layer.CUT);
                }
            }
        }
        if (p.fit == Piece.Fit.DRAPE) walkSteps(body);
    }

    /** A lamp nobody can see gives way to anything built where it is. */
    private boolean lit(int id) {
        return v.palette().get(id).startsWith("minecraft:light[");
    }

    private void walkSteps(int body) {
        for (int z = 0; z < v.length; z++) for (int x = 0; x < v.width; x++) {
            // The walk: open sky over a full block with a parapet or its kerb beside it, not a merlon's top.
            int top = high[z * v.width + x];
            if (top < v.originY + 2 || !walk(x, z, top)) continue;
            for (int up = 0; up < 2; up++) {
                String s = walkStair(x, up, z);
                if (s == null) continue;
                int wy = y - v.originY + top + 1 + up + shiftAt(x, z), wx = ox + x, wz = oz + z;
                if (s.equals("full")) out.put(wx, wy, wz, style.trim.block(seed, wx, wy, wz, 0), body);
                else out.put(wx, wy, wz, stair(style.trim.stairs(seed, wx, wy, wz, 0), s), body);
            }
        }
    }

    private boolean walk(int x, int z, int top) {
        String s = v.get(x, top, z);
        if (s.contains("_slab") || s.contains("_stairs") || s.contains("_wall") || s.contains("lantern")) return false;
        boolean alongX = p.turns % 2 == 0;
        // Same height a couple of blocks both ways along the run: a walk, not a crenellation.
        for (int k : new int[]{-3, -1, 1, 3}) {
            int nx = Math.clamp(alongX ? x + k : x, 0, v.width - 1), nz = Math.clamp(alongX ? z : z + k, 0, v.length - 1);
            if (high[nz * v.width + nx] != top) return false;
        }
        return true;
    }

    /** Air with building on all four sides of it at this level: inside, rather than under an eave. */
    private void enclosed(int yy, boolean[] to) {
        int w = v.width, l = v.length;
        byte[] sides = new byte[w * l];
        for (int z = 0; z < l; z++) {
            boolean seen = false;
            for (int x = 0; x < w; x++) {
                if (seen) sides[z * w + x]++;
                seen |= solidId[v.idAt(x, yy, z)];
            }
            seen = false;
            for (int x = w - 1; x >= 0; x--) {
                if (seen) sides[z * w + x]++;
                seen |= solidId[v.idAt(x, yy, z)];
            }
        }
        for (int x = 0; x < w; x++) {
            boolean seen = false;
            for (int z = 0; z < l; z++) {
                if (seen) sides[z * w + x]++;
                seen |= solidId[v.idAt(x, yy, z)];
            }
            seen = false;
            for (int z = l - 1; z >= 0; z--) {
                if (seen) sides[z * w + x]++;
                seen |= solidId[v.idAt(x, yy, z)];
            }
        }
        for (int i = 0; i < to.length; i++) to[i] = sides[i] == 4;
    }

    // ---- Ground --------------------------------------------------------------------------------

    private boolean contactAt(int rx, int rz) {
        int x = rx + rx0 - ox, z = rz + rz0 - oz;
        return x >= 0 && z >= 0 && x < v.width && z < v.length && contact[z * v.width + x];
    }

    /** Finished floor level (top solid block) that the ground round a contact column is made to meet. */
    private int datum(int rx, int rz) {
        return y - 1 + shiftAt(rx + rx0 - ox, rz + rz0 - oz) + floorAt(rx + rx0 - ox, rz + rz0 - oz);
    }

    private record Node(double d, int x, int z, int sx, int sz) {
    }

    private void earthworks(int margin) {
        int reach = p.fit == Piece.Fit.TERRACE ? margin + BANK : margin;
        double[] dist = new double[rw * rl];
        int[] from = new int[rw * rl];
        Arrays.fill(dist, Double.MAX_VALUE);
        Arrays.fill(from, -1);
        PriorityQueue<Node> q = new PriorityQueue<>((a, b) -> Double.compare(a.d, b.d));
        for (int z = 0; z < rl; z++) for (int x = 0; x < rw; x++) if (contactAt(x, z)) {
            dist[z * rw + x] = 0;
            from[z * rw + x] = z * rw + x;
            q.add(new Node(0, x, z, x, z));
        }
        while (!q.isEmpty()) {
            Node n = q.poll();
            if (n.d > dist[n.z * rw + n.x]) continue;
            for (int az = -1; az <= 1; az++) for (int ax = -1; ax <= 1; ax++) {
                int nx = n.x + ax, nz = n.z + az;
                if (nx < 0 || nz < 0 || nx >= rw || nz >= rl) continue;
                double d = Math.hypot(nx - n.sx, nz - n.sz);
                if (d > reach + 1.5 || d >= dist[nz * rw + nx] - 1e-9) continue;
                dist[nz * rw + nx] = d;
                from[nz * rw + nx] = n.sz * rw + n.sx;
                q.add(new Node(d, nx, nz, n.sx, n.sz));
            }
        }
        boolean terrace = p.fit == Piece.Fit.TERRACE;
        // How far out each stretch of edge banks before it meets the land; where it never would, a wall holds it.
        double[] meets = new double[rw * rl];
        Arrays.fill(meets, Double.MAX_VALUE);
        if (terrace) for (int i = 0; i < dist.length; i++) {
            double k = dist[i] - margin;
            if (from[i] < 0 || k <= 0 || k > BANK) continue;
            int off = Math.abs(ground.y(rx0 + i % rw, rz0 + i / rw) - datum(from[i] % rw, from[i] / rw));
            if (off <= Math.ceil(k)) meets[from[i]] = Math.min(meets[from[i]], k);
        }
        boolean[] retained = terrace ? retained(dist, from, margin, meets) : new boolean[rw * rl];
        int[] bank = new int[rw * rl];
        // Settling a bank against its neighbours can show it has nowhere to go; that stretch becomes wall instead.
        for (int round = 0; terrace && round < 4; round++) {
            settle(bank, dist, from, margin, meets, retained);
            boolean[] more = new boolean[rw * rl];
            boolean any = false;
            for (int i = 0; i < dist.length; i++) {
                if (from[i] < 0 || dist[i] <= margin || dist[i] > margin + 1.5 || retained[from[i]]) continue;
                if (Math.abs(bank[i] - datum(from[i] % rw, from[i] / rw)) > AUTO_BANK) any = more[from[i]] = true;
            }
            if (!any) break;
            boolean[] wide = smooth(more);
            for (int i = 0; i < wide.length; i++) retained[i] |= wide[i];
            if (round == 3) settle(bank, dist, from, margin, meets, retained);
        }
        // Masonry that shows: the building's own footprint, or the whole yard where a wall holds it.
        boolean[] mass = new boolean[rw * rl];
        int[] massTop = new int[rw * rl];
        for (int i = 0; i < dist.length; i++) {
            if (from[i] < 0) continue;
            int datum = datum(from[i] % rw, from[i] / rw);
            if (dist[i] == 0 || terrace && retained[from[i]] && dist[i] <= margin + 1.0) {
                mass[i] = true;
                massTop[i] = datum;
            }
        }
        for (int rz = 0; rz < rl; rz++) for (int rx = 0; rx < rw; rx++) {
            int i = rz * rw + rx;
            if (from[i] < 0 || dist[i] > reach) {
                if (!(mass[i])) continue;
            }
            int x = rx0 + rx, z = rz0 + rz, land = ground.y(x, z), datum = datum(from[i] % rw, from[i] / rw);
            double k = dist[i] - margin;
            if (dist[i] == 0) {
                int floor = y - v.originY + low[(z - oz) * v.width + x - ox] + shiftAt(x - ox, z - oz);
                clear(x, z, floor, Math.max(land, ground.top(x, z)));
                for (int yy = Math.min(land - 1, floor - 1); yy < floor; yy++) {
                    out.put(x, yy, z, style.plinth.block(seed, x, yy, z, 0), Layer.MASONRY);
                }
                finished[i] = floor;
            } else if (k <= 0) {
                if (terrace || land > datum) level(i, x, z, land, datum, mass[i]);
                else clear(x, z, land, ground.top(x, z));
            } else if (mass[i]) {
                // The retaining wall itself: up to the yard on the low side, holding the hill back on the high one.
                int top = Math.max(land, datum);
                clear(x, z, top, ground.top(x, z));
                for (int yy = Math.min(land, datum) - 1; yy <= top; yy++) {
                    out.put(x, yy, z, (yy == top ? style.trim : style.plinth).block(seed, x, yy, z, 0), Layer.MASONRY);
                }
                if (datum - land >= 3) out.put(x, datum + 1, z, slab(style.trim.slab(seed, x, datum + 1, z, 0)), Layer.MASONRY);
                finished[i] = top;
            } else if (terrace && bank[i] != land) {
                level(i, x, z, land, bank[i], false);
            }
        }
        if (p.base != Piece.Base.PLAIN) dress(mass, massTop);
        holdBack();
        light(mass, massTop);
    }

    /** Faces every cut into the hill with masonry, as high as the land behind it, with a coping and piers where there is room. */
    private void holdBack() {
        boolean[] cut = new boolean[rw * rl];
        for (int i = 0; i < cut.length; i++) cut[i] = finished[i] < ground.y(rx0 + i % rw, rz0 + i / rw);
        for (int rz = 1; rz < rl - 1; rz++) for (int rx = 1; rx < rw - 1; rx++) {
            int i = rz * rw + rx, top = finished[i], low = top;
            if (contactAt(rx, rz)) continue;
            for (int az = -1; az <= 1; az++) for (int ax = -1; ax <= 1; ax++) {
                int o = i + az * rw + ax;
                if (cut[o]) low = Math.min(low, finished[o]);
            }
            if (top - low < CUT_FACE) continue;
            int x = rx0 + rx, z = rz0 + rz;
            for (int yy = low; yy <= top; yy++) {
                out.put(x, yy, z, (yy == top ? style.trim : yy <= low + 1 ? style.plinth : style.wall).block(seed, x, yy, z, 0), Layer.MASONRY);
            }
            if (ground.top(x, z) <= top) out.put(x, top + 1, z, slab(style.trim.slab(seed, x, top + 1, z, 0)), Layer.MASONRY);
            if (p.base == Piece.Base.PLAIN || top - low < DRESSED) continue;
            for (int[] d : Sockets.DIRS) {
                int fx = rx + d[0], fz = rz + d[1], o = fz * rw + fx;
                // A pier needs a yard to stand in, not the gap beside a wall.
                if (!cut[o] || finished[o] > low + 1 || Math.floorMod(d[0] != 0 ? z : x, 6) != 0) continue;
                boolean room = true;
                for (int k = 1; k <= 3 && room; k++) {
                    int nx = Math.clamp(rx + d[0] * k, 0, rw - 1), nz = Math.clamp(rz + d[1] * k, 0, rl - 1);
                    room = !contactAt(nx, nz) && finished[nz * rw + nx] <= low + 1;
                }
                if (!room) continue;
                int wx = x + d[0], wz = z + d[1];
                for (int yy = finished[o] + 1; yy < top - 1; yy++) out.put(wx, yy, wz, style.wall.block(seed, wx, yy, wz, 0), Layer.MASONRY);
                out.put(wx, top - 1, wz, stair(style.trim.stairs(seed, wx, top - 1, wz, 0), toward(-d[0], -d[1])), Layer.MASONRY);
            }
        }
    }

    /** Lamps along the foot of tall masonry and up it, when the building is lit outside. */
    private void light(boolean[] mass, int[] top) {
        Params.Floodlights kind = p.building().get(Params.FLOODLIGHTS);
        String lamp = Floodlight.state(kind);
        if (lamp == null) return;
        List<int[]> put = new ArrayList<>();
        for (int[] d : Sockets.DIRS) for (int rz = 1; rz < rl - 1; rz++) for (int rx = 1; rx < rw - 1; rx++) {
            if (!face(mass, top, rx, rz, d[0], d[1])) continue;
            // Clear of the buttresses.
            int x = rx0 + rx + d[0], z = rz0 + rz + d[1], land = ground.y(x, z);
            boolean near = false;
            for (int[] o : put) near |= Math.abs(o[0] - x) + Math.abs(o[1] - z) < Floodlight.APART;
            if (near || out.get(x, land + 1, z) > StateIds.AIR) continue;
            put.add(new int[]{x, z});
            for (int yy = land + 1; yy < top[rz * rw + rx] - 3; yy += Floodlight.STOREY) {
                if (out.get(x, yy, z) <= StateIds.AIR) out.put(x, yy, z, lamp, Layer.LINK_AIR);
                if (kind == Params.Floodlights.LANTERNS) break;
            }
        }
    }

    /** Finished heights with the banks in: a level or two at a time from the yard, and never a sheer step in raw earth. */
    private void settle(int[] bank, double[] dist, int[] from, int margin, double[] meets, boolean[] retained) {
        boolean[] free = new boolean[bank.length];
        for (int i = 0; i < bank.length; i++) {
            int land = ground.y(rx0 + i % rw, rz0 + i / rw);
            bank[i] = land;
            if (from[i] < 0) continue;
            int datum = datum(from[i] % rw, from[i] / rw);
            double k = dist[i] - margin;
            if (k <= 0) bank[i] = datum;
            else if (retained[from[i]]) bank[i] = k <= 1 ? Math.max(land, datum) : land;
            else if (k <= BANK && k <= meets[from[i]] + 0.75) {
                int give = (int) Math.ceil(k);
                bank[i] = Math.clamp(land, datum - give, datum + give);
                free[i] = bank[i] != land;
            }
        }
        for (int pass = 0; pass < BANK * 3; pass++) {
            boolean moved = false;
            for (int i = 0; i < bank.length; i++) {
                int x = i % rw, z = i / rw;
                if (!free[i] || x == 0 || z == 0 || x == rw - 1 || z == rl - 1) continue;
                int land = ground.y(rx0 + x, rz0 + z), low = Math.min(Math.min(bank[i - 1], bank[i + 1]), Math.min(bank[i - rw], bank[i + rw]));
                int high = Math.max(Math.max(bank[i - 1], bank[i + 1]), Math.max(bank[i - rw], bank[i + rw]));
                int to = bank[i] > land ? Math.max(land, Math.min(bank[i], low + 2)) : Math.min(land, Math.max(bank[i], high - 2));
                if (to != bank[i]) {
                    bank[i] = to;
                    moved = true;
                }
                if (bank[i] == land) free[i] = false;
            }
            if (!moved) break;
        }
    }

    /** Which directions out from the building end in a retaining wall, evened out so the wall has no gaps. */
    private boolean[] retained(double[] dist, int[] from, int margin, double[] meets) {
        boolean[] raw = new boolean[rw * rl];
        // Only edges that anything lies beyond: most of the footprint is nearest to nothing outside.
        for (int i = 0; i < dist.length; i++) {
            if (from[i] >= 0 && dist[i] > margin && dist[i] <= margin + 2 && meets[from[i]] == Double.MAX_VALUE) raw[from[i]] = true;
        }
        if (p.edge == Piece.Edge.BANK) return smooth(raw);
        int limit = p.edge == Piece.Edge.WALL ? 0 : AUTO_BANK;
        for (int i = 0; i < dist.length; i++) {
            if (from[i] < 0 || dist[i] <= margin || dist[i] > margin + 2) continue;
            int off = Math.abs(ground.y(rx0 + i % rw, rz0 + i / rw) - datum(from[i] % rw, from[i] / rw));
            if (off > limit) raw[from[i]] = true;
        }
        return smooth(raw);
    }

    private boolean[] smooth(boolean[] raw) {
        boolean[] smooth = new boolean[rw * rl];
        for (int z = 0; z < rl; z++) for (int x = 0; x < rw; x++) {
            if (!raw[z * rw + x]) continue;
            for (int az = -3; az <= 3; az++) for (int ax = -3; ax <= 3; ax++) {
                int nx = x + ax, nz = z + az;
                if (nx >= 0 && nz >= 0 && nx < rw && nz < rl) smooth[nz * rw + nx] = true;
            }
        }
        return smooth;
    }

    private void clear(int x, int z, int above, int to) {
        for (int yy = above + 1; yy <= to; yy++) out.put(x, yy, z, StateIds.AIR, Layer.CUT);
    }

    /** Cuts or fills one column to {@code target}, keeping the land's own surface on top. */
    private void level(int i, int x, int z, int land, int target, boolean masonry) {
        String skin = ground.surface(x, z);
        clear(x, z, target, Math.max(land, ground.top(x, z)));
        if (land != target) {
            for (int yy = Math.min(land, target - 2); yy < target; yy++) {
                if (yy < land && land > target) continue;
                out.put(x, yy, z, masonry && target - yy > 3 ? ground.rock(x, z) : ground.soil(x, z), Layer.FILL);
            }
            out.put(x, target, z, skin, Layer.FILL);
        }
        finished[i] = target;
    }

    private static String slab(String name) {
        return name + "[type=bottom,waterlogged=false]";
    }

    static String stair(String name, String facing) {
        return name + "[facing=" + facing + ",half=bottom,shape=straight,waterlogged=false]";
    }

    /**
     * Buttresses or blind arches on masonry standing clear of the land. Set out face by face: each straight run
     * of wall is divided into whole bays between piers, so both ends finish on a pier.
     */
    private void dress(boolean[] mass, int[] top) {
        for (int d = 0; d < 4; d++) {
            int dx = Sockets.DIRS[d][0], dz = Sockets.DIRS[d][1];
            int ax = dz != 0 ? 1 : 0, az = dx != 0 ? 1 : 0;
            for (int rz = 1; rz < rl - 1; rz++) for (int rx = 1; rx < rw - 1; rx++) {
                if (!face(mass, top, rx, rz, dx, dz) || face(mass, top, rx - ax, rz - az, dx, dz)) continue;
                int n = 0;
                while (face(mass, top, rx + ax * n, rz + az * n, dx, dz)) n++;
                if (n >= 7) dressRun(mass, top, rx, rz, ax, az, dx, dz, n);
            }
        }
    }

    private boolean face(boolean[] mass, int[] top, int rx, int rz, int dx, int dz) {
        if (rx < 1 || rz < 1 || rx >= rw - 1 || rz >= rl - 1 || !mass[rz * rw + rx]) return false;
        int o = (rz + dz) * rw + rx + dx;
        return !mass[o] && top[rz * rw + rx] - ground.y(rx0 + rx + dx, rz0 + rz + dz) >= DRESSED;
    }

    private void dressRun(boolean[] mass, int[] top, int rx, int rz, int ax, int az, int dx, int dz, int n) {
        boolean arches = p.base == Piece.Base.ARCADED;
        int bays = Math.max(1, (int) Math.round((n - 1) / (arches ? 7.0 : 6.0)));
        double step = (n - 1) / (double) bays;
        for (int u = 0; u < n; u++) {
            int cx = rx + ax * u, cz = rz + az * u, i = cz * rw + cx, datum = top[i];
            int x = rx0 + cx, z = rz0 + cz, land = ground.y(x + dx, z + dz);
            double near = u / step, off = Math.abs(near - Math.rint(near)) * step;
            boolean pier = off < 1.0;
            if (pier) {
                // A stepped buttress: one block out, two at the foot of a tall one.
                int height = datum - land, reach = height >= 18 ? 2 : 1;
                for (int r = 1; r <= reach; r++) {
                    int bx = x + dx * r, bz = z + dz * r, foot = ground.y(bx, bz);
                    int head = r == 1 ? datum - 3 : datum - 3 - height / 2;
                    for (int yy = foot - 1; yy < head; yy++) {
                        out.put(bx, yy, bz, style.wall.block(seed, bx, yy, bz, 0), Layer.MASONRY);
                    }
                    if (head > foot) out.put(bx, head, bz, stair(style.trim.stairs(seed, bx, head, bz, 0), toward(-dx, -dz)), Layer.MASONRY);
                    clear(bx, bz, Math.max(foot, head), ground.top(bx, bz));
                }
            } else if (arches) {
                double half = (step - 1.0) / 2, across = Math.abs(near - Math.floor(near) - 0.5) * step;
                int crown = datum - 3, spring = crown - (int) Math.round(half * 1.5);
                double rise = Math.sqrt(Math.max(0, 4 * half * half - (across + half) * (across + half)));
                int soffit = Math.min(crown, spring + (int) Math.round(rise * 0.87));
                int deep = datum - land >= 12 && mass[(cz - 2 * dz) * rw + cx - 2 * dx] ? 2 : 1;
                for (int r = 0; r < deep; r++) {
                    int bx = x - dx * r, bz = z - dz * r;
                    int foot = Math.max(land, ground.y(bx, bz));
                    for (int yy = foot + 1; yy <= soffit; yy++) out.put(bx, yy, bz, StateIds.AIR, Layer.MASONRY);
                }
                if (soffit + 1 < datum) out.put(x, soffit + 1, z, style.trim.block(seed, x, soffit + 1, z, 0), Layer.MASONRY);
                int bx = x - dx * deep, bz = z - dz * deep;
                for (int yy = Math.min(land, ground.y(bx, bz)); yy <= soffit; yy++) {
                    out.put(bx, yy, bz, style.wall.block(seed, bx, yy, bz, 0.2), Layer.MASONRY);
                }
            }
            if (!p.fit.equals(Piece.Fit.TERRACE)) out.put(x, datum - 1, z, style.trim.block(seed, x, datum - 1, z, 0), Layer.MASONRY);
        }
    }

    static String toward(int dx, int dz) {
        return dx > 0 ? "east" : dx < 0 ? "west" : dz > 0 ? "south" : "north";
    }

    // ---- Steps to the doors --------------------------------------------------------------------

    /** A flight straight out from a door until it meets the finished ground; none if the drop is too deep. */
    private void approach(Socket s) {
        int half = Math.clamp((s.width() - 1) / 2 + 1, 1, 3), cur = s.y() - 1;
        ArrayDeque<int[]> flight = new ArrayDeque<>();
        boolean met = false;
        int clearFrom = 0;
        for (int k = 1; k < STEPS_MAX; k++) {
            int land = finishedAt(s.x() + s.dx() * k, s.z() + s.dz() * k);
            if (land == cur) {
                // On the level: carry on across a yard, in case it ends in a wall and a drop.
                int next = finishedAt(s.x() + s.dx() * (k + 1), s.z() + s.dz() * (k + 1));
                if (k > (p.fit == Piece.Fit.TERRACE ? p.margin + 1 : 1) && Math.abs(next - cur) <= 1) {
                    met = true;
                    break;
                }
                flight.add(new int[]{k, cur, 0});
            } else if (k == 1) {
                flight.add(new int[]{k, cur, 0});
            } else if (land < cur) {
                flight.add(new int[]{k, cur, -1});
                cur--;
            } else {
                cur++;
                flight.add(new int[]{k, cur, 1});
            }
            clearFrom = k;
        }
        if (!met) {
            if (clearFrom > 1) notes.add("door:" + s.id());
            return;
        }
        for (int[] f : flight) for (int c = -half - 1; c <= half + 1; c += 2 * half + 2) {
            // A flight that goes up through a bank is walled on both sides like any other cut.
            int x = s.x() + s.dx() * f[0] + (s.dz() != 0 ? c : 0), z = s.z() + s.dz() * f[0] + (s.dx() != 0 ? c : 0), land = finishedAt(x, z);
            if (land - f[1] < CUT_FACE || contactAt(x - rx0, z - rz0)) continue;
            for (int yy = f[1]; yy <= land; yy++) out.put(x, yy, z, (yy == land ? style.trim : style.wall).block(seed, x, yy, z, 0), Layer.MASONRY);
        }
        for (int[] f : flight) {
            for (int c = -half; c <= half; c++) {
                int x = s.x() + s.dx() * f[0] + (s.dz() != 0 ? c : 0), z = s.z() + s.dz() * f[0] + (s.dx() != 0 ? c : 0);
                int land = finishedAt(x, z), top = f[1];
                if (f[2] == 0 && land == top) {
                    for (int yy = top + 1; yy <= top + 3; yy++) out.put(x, yy, z, StateIds.AIR, Layer.STEPS_AIR);
                    continue;
                }
                for (int yy = Math.min(land, top); yy < top; yy++) out.put(x, yy, z, style.plinth.block(seed, x, yy, z, 0), Layer.STEPS);
                String tread = f[2] == 0 ? style.trim.block(seed, x, top, z, 0)
                        : stair(style.trim.stairs(seed, x, top, z, 0), f[2] < 0 ? toward(-s.dx(), -s.dz()) : toward(s.dx(), s.dz()));
                out.put(x, top, z, tread, Layer.STEPS);
                for (int yy = top + 1; yy <= Math.max(top + 4, Math.min(land, top + 12)); yy++) out.put(x, yy, z, StateIds.AIR, Layer.STEPS_AIR);
            }
        }
    }

    private int finishedAt(int x, int z) {
        int rx = Math.clamp(x - rx0, 0, rw - 1), rz = Math.clamp(z - rz0, 0, rl - 1);
        return finished[rz * rw + rx];
    }
}
