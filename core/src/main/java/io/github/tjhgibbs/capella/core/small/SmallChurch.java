package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.blockstate.Blockstates;
import io.github.tjhgibbs.capella.core.raster.RasterPass;
import io.github.tjhgibbs.capella.core.detail.Detailer;
import io.github.tjhgibbs.capella.core.detail.Kits;
import io.github.tjhgibbs.capella.core.kit.TowerCap;
import io.github.tjhgibbs.capella.core.params.Params.Stone;
import io.github.tjhgibbs.capella.core.raster.Normalize;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Chapels, parish churches and free-standing towers, built block by block. Not part of the
 * Capella port: the cathedral solver works in 3-block walls and 8-block bays, which is too coarse
 * for a building 11 blocks wide. Here every wall is two thick so it has three depth planes
 * (buttress +1, face 0, glass -1), and detail comes from half-block parts (stairs, slabs, walls,
 * panes, trapdoors) rather than from size.
 *
 * <p>Frame: +x east along the nave, +z south, y up; floor blocks at y = -1 and the west door's
 * threshold at the origin.
 */
public final class SmallChurch {
    public enum Kind { CHAPEL, PARISH, TOWER }

    public enum Belfry { NONE, BELLCOTE, TOWER }

    /**
     * @param length overall, west face to east face (ignored for a tower)
     * @param width  the nave's outer width (a tower's side)
     * @param height eaves above the floor (a tower's height to its parapet)
     */
    public record Spec(Kind kind, int length, int width, int height, Belfry belfry, TowerCap cap, boolean tracery,
                       boolean porch, Stone stone, long seed) {
    }

    /** The legal size range for each kind: {min, max} of length, width, height. */
    public static int[][] ranges(Kind kind) {
        return switch (kind) {
            case CHAPEL -> new int[][]{{13, 45}, {9, 19}, {5, 14}};
            case PARISH -> new int[][]{{28, 80}, {11, 25}, {6, 16}};
            case TOWER -> new int[][]{{5, 13}, {5, 13}, {16, 48}};
        };
    }

    /** Built, normalised and turned; the volume's (0, 0, 0) is the door threshold. */
    public static Volume build(Spec spec, int turns) {
        SmallChurch b = of(spec);
        Volume plain = b.m.toVolume(turns);
        // The church dresses its own plinth, courses and cornices; the detailer adds the rest.
        // A compact chapel keeps to one moulding course: no drip moulds, shafts or carved panels.
        Volume v = Detailer.detail(plain, turns, Kits.small(spec.stone()), spec.seed(), 0, List.of(),
                new Detailer.Options(false, false, false, !b.compact, !b.compact, !b.compact, false, true));
        undress(v, plain, Math.floorMod(turns, 4));
        Normalize.normalizeVolume(v);
        // Explicit excavation cells survive sparse exports, which normally skip air.
        // Apply after masonry detail so negative-space cells cannot be mistaken for stone.
        for (int[] p : b.excavation) {
            int x = p[0], z = p[2];
            for (int i = 0; i < Math.floorMod(turns, 4); i++) { int nx = -z; z = x; x = nx; }
            if (v.isAirAt(x, p[1], z)) v.set(x, p[1], z, Blockstates.makeState("minecraft:cave_air"),
                    RasterPass.DECORATION);
        }
        return v;
    }

    /** Built, but not yet dressed, turned or normalised. */
    static SmallChurch of(Spec spec) {
        SmallChurch b = new SmallChurch(spec);
        b.build();
        return b;
    }

    /**
     * Takes the detailer's work off the walls inside: drip moulds keep off rain, and panels and shafts in a room this size leave
     * no plain wall for the timber and the furniture to stand against. Nor does it get the west front, which is drawn to match
     * on both sides of the door: panels cut wherever there is room for one would spoil that.
     */
    private static void undress(Volume v, Volume plain, int turns) {
        // The way west, turned as the church is.
        int wx = new int[]{-1, 0, 1, 0}[turns], wz = new int[]{0, -1, 0, 1}[turns];
        int sx = v.sizeX, sy = v.sizeY, sz = v.sizeZ;
        boolean[] out = new boolean[v.length()];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{v.minX - 1, v.minY, v.minZ});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            // Never down: the hatch in a flat roof would let it into the tower.
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2];
                if (!v.contains(x, y, z) || out[v.index(x, y, z)]) continue;
                if (plain.contains(x, y, z) && !plain.isAirAt(x, y, z)) continue;
                out[v.index(x, y, z)] = true;
                q.add(new int[]{x, y, z});
            }
        }
        for (int y = v.minY; y < v.minY + sy; y++) for (int z = v.minZ; z < v.minZ + sz; z++) for (int x = v.minX; x < v.minX + sx; x++) {
            if (!plain.contains(x, y, z)) continue;
            BlockState was = plain.isAirAt(x, y, z) ? null : plain.at(x, y, z), is = v.isAirAt(x, y, z) ? null : v.at(x, y, z);
            if (was == null ? is == null : is != null && was.key().equals(is.key())) continue;
            // On a face looking west: cut into it, or standing a block out from it.
            boolean west = was != null ? !plain.contains(x + wx, y, z + wz) || out[v.index(x + wx, y, z + wz)]
                    : out[v.index(x, y, z)] && plain.contains(x - wx, y, z - wz) && !plain.isAirAt(x - wx, y, z - wz);
            if (west) {
                if (was == null) v.setId(x, y, z, 0, RasterPass.NONE);
                else v.set(x, y, z, was, RasterPass.DECORATION);
                continue;
            }
            boolean open = false, room = was == null && !out[v.index(x, y, z)];
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (!v.contains(x + d[0], y, z + d[1])) open = true;
                else if (out[v.index(x + d[0], y, z + d[1])]) open = true;
                else if (!plain.contains(x + d[0], y, z + d[1]) || plain.isAirAt(x + d[0], y, z + d[1])) room = true;
            }
            if (out[v.index(x, y, z)] || !room || was != null && open) continue;
            if (was == null) v.setId(x, y, z, 0, RasterPass.NONE);
            else v.set(x, y, z, was, RasterPass.DECORATION);
        }
    }

    // ---- frames -------------------------------------------------------------------------------

    /** A local frame: u along a ridge, v across it; world = origin + u*U + v*V. */
    record F(int ox, int oz, int ux, int uz, int vx, int vz) {
        static final F CANON = new F(0, 0, 1, 0, 0, 1);

        int x(int u, int v) {
            return ox + u * ux + v * vx;
        }

        int z(int u, int v) {
            return oz + u * uz + v * vz;
        }

        String du(int s) {
            return Mason.dir(ux * s, uz * s);
        }

        String dv(int s) {
            return Mason.dir(vx * s, vz * s);
        }

        String axisU() {
            return ux != 0 ? "x" : "z";
        }

        String axisV() {
            return vx != 0 ? "x" : "z";
        }
    }

    /** A gabled, two-walled rectangle: nave, chancel, porch. */
    static final class Hall {
        final F f;
        final int u0, u1, hv, h;
        final double pitch;
        /** Coped gable walls at the low/high u end; false means another mass closes that end. */
        boolean gableLo = true, gableHi = true;
        /** Whether to build the end walls at all. */
        boolean wallLo = true, wallHi = true;
        final Set<Integer> trusses = new HashSet<>();
        List<Integer> bays = List.of();

        Hall(F f, int u0, int u1, int hv, int h, double pitch) {
            this.f = f;
            this.u0 = u0;
            this.u1 = u1;
            this.hv = hv;
            this.h = h;
            this.pitch = pitch;
        }

        /** Top of the roof skin in column i, counted in from the eaves overhang (i = 0). */
        int top(int i) {
            return h + (int) Math.floor(i * pitch + 1e-9);
        }

        /** Where column i's skin starts. */
        int low(int i) {
            return i == 0 ? h : top(i - 1);
        }

        int ridge() {
            return top(hv + 1);
        }

        int col(int v) {
            return hv + 1 - Math.abs(v);
        }
    }

    // ---- state --------------------------------------------------------------------------------

    private final Spec spec;
    final Style st;
    final Mason m;
    final double seed;
    /** The walls inside: the same stone with no moss and no odd light or dark block in it. */
    final Style.Mix calm;
    /** The outer walls: the palette, less moss and brick, which gather into patches that read as damage on a sound wall. */
    final Style.Mix outer;
    private final int interiorVariant, sanctuaryRise, porchSide, porchDepth, porchWidth;
    private final long layoutSeed;
    final List<int[]> excavation = new ArrayList<>();
    /** Ground cells of buttresses: the plinth runs along the walls and lets these rise through it. */
    private final Set<Long> buttressFeet = new HashSet<>();
    /** A building under eleven wide carries less dressing, so some plain wall is left. */
    private boolean compact;
    /** One glass for every nave light, so a wall's windows match. */
    String sideGlass;
    private final ChurchRooms rooms;
    /** Somewhere a visitor should be able to get to, for the tests. */
    final List<ChurchKit.Place> places = new ArrayList<>();

    void place(String name, int x, int y, int z) {
        places.add(new ChurchKit.Place(name, x, y, z));
    }

    private static long cell(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    private SmallChurch(Spec spec) {
        this.spec = spec;
        this.st = Style.of(spec.stone());
        this.seed = spec.seed();
        this.m = new Mason(spec.seed());
        this.outer = st.wall.without("mossy_stone_bricks", "mud_bricks");
        this.calm = st.wall.without("stone", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate");
        this.rooms = new ChurchRooms(this);
        Random layout = new Random(spec.seed() ^ 0x434150454c4c41L);
        interiorVariant = layout.nextInt(6);
        sanctuaryRise = 1 + layout.nextInt(3);
        porchSide = layout.nextBoolean() ? 1 : -1;
        porchDepth = 4 + layout.nextInt(3);
        porchWidth = 2 + layout.nextInt(2);
        layoutSeed = layout.nextLong();
    }

    private static int odd(int n) {
        return n % 2 == 0 ? n - 1 : n;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ---- materials ----------------------------------------------------------------------------

    /** Darker courses at the foot of a wall. */
    private static double grad(int y) {
        return y <= 0 ? 0.22 : y <= 2 ? 0.12 : y <= 4 ? 0.05 : 0;
    }

    void wall(int x, int y, int z) {
        m.set(x, y, z, outer.block(seed, x, y, z, grad(y)));
    }

    void innerWall(int x, int y, int z) {
        m.set(x, y, z, calm.block(seed, x, y, z, 0));
    }

    /** Dug out of the ground, and kept as air when pasted into it. */
    void dig(int x, int y, int z) {
        m.clear(x, y, z);
        excavation.add(new int[]{x, y, z});
    }

    boolean flatTop() {
        return spec.cap() == TowerCap.FLAT;
    }

    void trim(int x, int y, int z) {
        m.set(x, y, z, st.trim.block(seed, x, y, z, 0));
    }

    void trimStairs(int x, int y, int z, String facing, boolean top) {
        m.stairs(x, y, z, st.trim.stairs(seed, x, y, z, 0), facing, top);
    }

    void trimWall(int x, int y, int z) {
        m.set(x, y, z, st.trim.wall(seed, x, y, z, 0));
    }

    private void glass(int x, int y, int z, Style.Mix mix) {
        m.set(x, y, z, mix.block(seed, x, y, z, 0));
    }

    // ---- build --------------------------------------------------------------------------------

    private void build() {
        int[][] r = ranges(spec.kind());
        if (spec.kind() == Kind.TOWER) {
            int t = odd(clamp(spec.width(), r[1][0], r[1][1]));
            int ht = clamp(spec.height(), r[2][0], r[2][1]);
            tower(0, t, ht, true, 0, false);
            plinth();
            return;
        }
        int length = clamp(spec.length(), r[0][0], r[0][1]);
        int width = odd(clamp(spec.width(), r[1][0], r[1][1]));
        int height = clamp(spec.height(), r[2][0], r[2][1]);
        int hv = (width - 1) / 2;
        compact = width < 11;
        sideGlass = st.glassPlain.block(seed, 0, 0, 0, 0);
        boolean parish = spec.kind() == Kind.PARISH;
        double pitch = width <= 11 ? 2 : 1.5;

        boolean towered = spec.belfry() == Belfry.TOWER && width >= 11;
        int towerSide = towered ? clamp(odd((int) Math.round(width * 0.6)), 7, Math.min(11, width - 4)) : 0;
        int naveU0 = towered ? towerSide - 2 : 0;

        int chancelLen = parish ? clamp((int) Math.round(length * 0.3), 8, 22) : 0;
        int naveU1 = parish ? length - chancelLen + 1 : length - 1;
        if (naveU1 - naveU0 < 12) naveU1 = naveU0 + 12;

        Hall nave = new Hall(F.CANON, naveU0, naveU1, hv, height, pitch);
        nave.bays = bays(naveU0, naveU1);
        for (int i = 1; i < nave.bays.size() - 1; i++) nave.trusses.add(nave.bays.get(i));

        Hall chancel = null;
        boolean vestry = false;
        if (parish) {
            int hvc = hv - 2;
            chancel = new Hall(F.CANON, naveU1 - 1, Math.max(naveU1 + 6, length - 1), hvc, Math.max(5, height - 2), pitch);
            chancel.gableLo = false;
            chancel.wallLo = false;
            chancel.bays = bays(chancel.u0 + 1, chancel.u1);
            for (int i = 1; i < chancel.bays.size() - 1; i++) chancel.trusses.add(chancel.bays.get(i));
            hall(chancel);
            // In the angle of nave and chancel, across from the porch, wherever there is length and height for it.
            // Without the porch the sides are asked to be plain, and it goes too.
            vestry = spec.porch() && chancel.u1 - naveU1 >= 11 && ChurchRooms.vestryEaves(chancel) >= 2;
            Set<Integer> covered = new HashSet<>();
            if (vestry) for (int i = 0; i + 1 < chancel.bays.size(); i++)
                if (chancel.bays.get(i) <= naveU1 + ChurchRooms.VESTRY) covered.add(-porchSide * (i + 1));
            dressSides(chancel, covered);
            eastEnd(chancel);
            chancelInterior(chancel);
            if (!vestry && chancel.u1 - chancel.u0 >= 13) {
                // The plate has to be kept somewhere: behind the altar, out of sight.
                int x = chancel.u1 - 2, y = 1;
                while (!m.air(x, y, 0)) y++;
                m.set(x, y, 0, "minecraft:chest", "facing", "west", "type", "single");
            }
        }

        hall(nave);
        int porchBay = -1;
        // Without a chancel the sanctuary dais fills the last bay; a side door there opens onto it.
        if (spec.porch() && nave.bays.size() >= 3) {
            porchBay = new Random(layoutSeed).nextInt(nave.bays.size() - (chancel == null ? 2 : 1));
        }
        dressSides(nave, porchBay >= 0 ? Set.of(porchSide * (porchBay + 1)) : Set.of());
        if (chancel != null) {
            if (vestry) rooms.vestry(chancel, naveU1 + 1, -porchSide);
            chancelArch(nave, chancel);
            cross(nave.u1, nave.ridge() + 1);
        } else {
            eastEnd(nave);
        }
        if (!towered) westFront(nave);
        // A loft at the west end wherever there is height to stand on it, leading on to the ringers' floor if there is a tower.
        int loft = towered ? ChurchRooms.RINGING : 4;
        boolean gallery = height >= loft + 3 && hv >= 5 && naveU1 - naveU0 >= loft + 15;
        // A chapel with no lower end may have one under its altar.
        boolean crypt = chancel == null && !towered && hv >= 5 && interiorVariant != 1 && interiorVariant != 4
                && naveU1 - naveU0 - 3 >= ChurchRooms.CRYPT_LENGTH + (gallery ? 9 : 3);
        naveInterior(nave, chancel == null, gallery ? loft : 0, crypt);

        if (porchBay >= 0) porch(nave, porchBay);
        if (towered) {
            int ht = Math.max((int) Math.round(height * 2.4), nave.ridge() + 8);
            tower(0, towerSide, ht, false, nave.ridge(), gallery);
        } else if (spec.belfry() == Belfry.BELLCOTE) {
            bellcote(nave);
        }
        plinth();
    }

    /** Bay lines from u0 to u1, about six apart. */
    private static List<Integer> bays(int u0, int u1) {
        int n = Math.max(1, (int) Math.round((u1 - u0) / 6.0));
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i <= n; i++) out.add(u0 + (int) Math.round(i * (u1 - u0) / (double) n));
        return out;
    }

    // ---- halls --------------------------------------------------------------------------------

    private void hall(Hall h) {
        F f = h.f;
        for (int u = h.u0; u <= h.u1; u++) {
            for (int v = -h.hv; v <= h.hv; v++) {
                int x = f.x(u, v), z = f.z(u, v);
                m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                boolean lo = h.wallLo && (u == h.u0 || u == h.u0 + 1);
                boolean hi = h.wallHi && (u == h.u1 || u == h.u1 - 1);
                boolean side = Math.abs(v) >= h.hv - 1;
                if (!(lo || hi || side)) continue;
                boolean outer = Math.abs(v) == h.hv || h.wallLo && u == h.u0 || h.wallHi && u == h.u1;
                for (int y = 0; y < h.h; y++) if (outer) wall(x, y, z); else innerWall(x, y, z);
            }
        }
        if (h.gableLo) gable(h, h.u0, 1);
        if (h.gableHi) gable(h, h.u1, -1);
        roof(h);
        cornice(h);
    }

    /** The gable wall above the eaves, its outer layer standing one course proud of the roof with stone coping. */
    private void gable(Hall h, int ue, int inward) {
        F f = h.f;
        for (int v = -h.hv; v <= h.hv; v++) {
            int i = h.col(v);
            int x = f.x(ue, v), z = f.z(ue, v);
            for (int y = h.h; y <= h.top(i); y++) wall(x, y, z);
            if (v == 0) {
                trim(x, h.ridge() + 1, z);
            } else {
                trimStairs(x, h.top(i) + 1, z, f.dv(v > 0 ? -1 : 1), false);
            }
            int xi = f.x(ue + inward, v), zi = f.z(ue + inward, v);
            for (int y = h.h; y < h.low(i); y++) innerWall(xi, y, zi);
        }
        // Kneelers: the coping's foot, a block out over the corner.
        for (int s : new int[]{-1, 1}) trim(f.x(ue, s * h.hv), h.h, f.z(ue, s * h.hv));
    }

    private void roof(Hall h) {
        F f = h.f;
        int from = h.gableLo ? h.u0 + 1 : h.u0, to = h.gableHi ? h.u1 - 1 : h.u1;
        for (int u = from; u <= to; u++) {
            boolean truss = h.trusses.contains(u);
            for (int v = -(h.hv + 1); v <= h.hv + 1; v++) {
                int i = h.col(v);
                int x = f.x(u, v), z = f.z(u, v);
                double eaves = Math.max(0, 0.18 - i * 0.05);
                int skinTop = v == 0 ? h.ridge() - 1 : h.top(i) - 1;
                // Boarded up from the wall plate to the rafters, so the wall's head is no ledge.
                if (i == 2) for (int y = h.h; y < h.low(i); y++) m.set(x, y, z, truss || y == h.h ? st.timber : st.lining);
                for (int y = h.low(i); y <= skinTop; y++) {
                    boolean underside = y == h.low(i) && Math.abs(v) <= h.hv - 1 && i > 0;
                    if (underside) m.set(x, y, z, truss ? st.timber : st.lining);
                    else m.set(x, y, z, st.roof.block(seed, x, y, z, eaves));
                }
                if (v == 0) {
                    m.slab(x, h.ridge(), z, st.ridge.slab(seed, x, h.ridge(), z, 0), false);
                } else {
                    m.stairs(x, h.top(i), z, st.roof.stairs(seed, x, h.top(i), z, eaves), f.dv(v > 0 ? -1 : 1), false);
                }
            }
        }
    }

    /** A course of upside-down stairs under the eaves, and a corbel stop every other block below it. */
    private void cornice(Hall h) {
        F f = h.f;
        for (int s : new int[]{-1, 1}) {
            int v = s * (h.hv + 1);
            for (int u = h.u0; u <= h.u1; u++) {
                int x = f.x(u, v), z = f.z(u, v);
                trimStairs(x, h.h - 1, z, f.dv(-s), true);
                if (Math.floorMod(u - h.u0, 2) == 1 && h.h >= 7) {
                    m.setIfAir(x, h.h - 2, z, st.button, "face", "wall", "facing", f.dv(s));
                }
            }
        }
    }

    /** Buttresses, windows and the sill course along both long walls. {@code skip}: odd indices 2k+1 for bay k on the south. */
    private void dressSides(Hall h, Set<Integer> skip) {
        F f = h.f;
        List<Integer> b = h.bays;
        int ys = h.h >= 12 ? 3 : 2;
        int yh = Math.max(ys + 2, h.h - 4);
        for (int s : new int[]{-1, 1}) {
            int v = s * h.hv;
            // A compact chapel has corner buttresses only, and those on the long walls, so the
            // gable fronts keep clear wall beside the door and the east window.
            if (!compact) for (int i = 1; i < b.size() - 1; i++) {
                buttress(f.x(b.get(i), v), f.z(b.get(i), v), f.vx() * s, f.vz() * s, h.h);
            }
            if (h.gableHi) {
                buttress(f.x(h.u1, v), f.z(h.u1, v), f.vx() * s, f.vz() * s, h.h);
                if (!compact) buttress(f.x(h.u1, v), f.z(h.u1, v), f.ux(), f.uz(), h.h);
            }
            if (h.gableLo && h.wallLo) {
                buttress(f.x(h.u0, v), f.z(h.u0, v), f.vx() * s, f.vz() * s, h.h);
                if (!compact) buttress(f.x(h.u0, v), f.z(h.u0, v), -f.ux(), -f.uz(), h.h);
            }
            // One window form along the wall: the width the narrowest bay allows, in every bay.
            int narrow = Integer.MAX_VALUE;
            for (int i = 0; i + 1 < b.size(); i++) {
                int lo = i == 0 ? h.u0 + 2 : b.get(i) + 1;
                int hi = i == b.size() - 2 ? h.u1 - 2 : b.get(i + 1) - 1;
                narrow = Math.min(narrow, hi - lo + 1);
            }
            int w = narrow >= 5 && spec.tracery() ? 3 : narrow >= 4 ? 2 : 1;
            for (int i = 0; i + 1 < b.size(); i++) {
                if (skip.contains(s * (i + 1))) continue;
                int lo = i == 0 ? h.u0 + 2 : b.get(i) + 1;
                int hi = i == b.size() - 2 ? h.u1 - 2 : b.get(i + 1) - 1;
                int span = hi - lo + 1;
                if (span < w) continue;
                // An odd half block goes toward the middle of the wall, mirrored about it.
                boolean east = lo + hi > h.u0 + h.u1;
                int c0 = lo + (east ? (span - w) / 2 : (span - w + 1) / 2);
                Face face = new Face(f.x(0, v), f.z(0, v), f.ux(), f.uz(), f.vx() * s, f.vz() * s);
                window(face, c0, w, ys, yh, null, spec.tracery());
            }
            // Sill course: a weathered string course the windows sit on, stopping at the buttresses.
            for (int u = h.u0; u <= h.u1; u++) {
                int x = f.x(u, v + s), z = f.z(u, v + s);
                if (m.air(x, ys - 1, z)) trimStairs(x, ys - 1, z, f.dv(-s), false);
            }
        }
    }

    /** One buttress against the wall cell (x, z), projecting two blocks along (dx, dz), set back once. */
    private void buttress(int x, int z, int dx, int dz, int wallH) {
        int h1 = Math.max(2, (int) Math.round(wallH * 0.45));
        int h2 = wallH - 2;
        String in = Mason.dir(-dx, -dz);
        int x1 = x + dx, z1 = z + dz, x2 = x + 2 * dx, z2 = z + 2 * dz;
        for (int y = 0; y < h1; y++) {
            wall(x1, y, z1);
            wall(x2, y, z2);
        }
        trimStairs(x2, h1, z2, in, false);
        for (int y = h1; y < h2; y++) wall(x1, y, z1);
        trimStairs(x1, h2, z1, in, false);
        foot(x1, z1);
        foot(x2, z2);
    }

    /** A buttress rises straight from the ground through the plinth course, with no spread foot.
     * It stays in walling stone: a dressed foot makes the detailer read the stone above as the
     * head of an opening and hang drip moulds round it. */
    private void foot(int x, int z) {
        buttressFeet.add(cell(x, z));
        m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
    }

    /** A wall plane: outer layer at {@code base + t*along}, {@code out} pointing outside. */
    record Face(int x, int z, int ax, int az, int nx, int nz) {
        int ox(int t) {
            return x + t * ax;
        }

        int oz(int t) {
            return z + t * az;
        }

        String along(int s) {
            return Mason.dir(ax * s, az * s);
        }

        String inward() {
            return Mason.dir(-nx, -nz);
        }
    }

    /**
     * A recessed window: opening in the outer layer, panes in the inner, a lighter surround, a
     * pointed head of upside-down stairs, a mullion when three wide, and a hood mould.
     */
    private void window(Face fc, int c0, int w, int ys, int yh, Style.Mix glassMix, boolean tracery) {
        for (int t = c0; t < c0 + w; t++) {
            int x = fc.ox(t), z = fc.oz(t);
            for (int y = ys; y <= yh; y++) {
                m.clear(x, y, z);
                if (glassMix == null) m.set(x - fc.nx(), y, z - fc.nz(), sideGlass);
                else glass(x - fc.nx(), y, z - fc.nz(), glassMix);
            }
        }
        for (int y = ys; y <= yh + 1; y++) {
            surround(fc.ox(c0 - 1), y, fc.oz(c0 - 1));
            surround(fc.ox(c0 + w), y, fc.oz(c0 + w));
        }
        for (int t = c0; t < c0 + w; t++) surround(fc.ox(t), yh + 1, fc.oz(t));
        if (w >= 2) {
            trimStairs(fc.ox(c0), yh, fc.oz(c0), fc.along(-1), true);
            trimStairs(fc.ox(c0 + w - 1), yh, fc.oz(c0 + w - 1), fc.along(1), true);
        }
        if (w == 3 && tracery) {
            for (int y = ys; y < yh; y++) trimWall(fc.ox(c0 + 1), y, fc.oz(c0 + 1));
            trim(fc.ox(c0 + 1), yh, fc.oz(c0 + 1));
        }
        if (!compact) hood(fc, c0 - 1, c0 + w, yh + 1);
    }

    private void surround(int x, int y, int z) {
        if (!m.air(x, y, z)) trim(x, y, z);
    }

    /** Hood mould: upside-down stairs one block out, turned down at each end. */
    private void hood(Face fc, int t0, int t1, int y) {
        for (int t = t0; t <= t1; t++) {
            int x = fc.ox(t) + fc.nx(), z = fc.oz(t) + fc.nz();
            if (m.air(x, y, z)) trimStairs(x, y, z, fc.inward(), true);
        }
        for (int t : new int[]{t0, t1}) {
            int x = fc.ox(t) + fc.nx(), z = fc.oz(t) + fc.nz();
            if (m.air(x, y - 1, z)) trimStairs(x, y - 1, z, fc.inward(), true);
        }
    }

    // ---- ends ---------------------------------------------------------------------------------

    /** The east wall's great window, in the richer glass, and a cross on the gable. */
    private void eastEnd(Hall h) {
        F f = h.f;
        Face fc = new Face(f.x(h.u1, 0), f.z(h.u1, 0), f.vx(), f.vz(), f.ux(), f.uz());
        int w = h.hv >= 6 ? 5 : 3;
        int ys = h.h >= 9 ? 3 : 2;
        int yh = h.h + Math.max(1, (int) Math.round(h.pitch * 1.5));
        greatWindow(fc, w, ys, yh);
        cross(h.u1, h.ridge() + 1);
    }

    /** Three or five lights with stone mullions and Y tracery in the head. */
    private void greatWindow(Face fc, int w, int ys, int yh) {
        int c0 = -(w - 1) / 2;
        window(fc, c0, w, ys, yh, st.glassRich, true);
        if (w == 5) {
            for (int y = ys; y <= yh - 2; y++) {
                trimWall(fc.ox(-1), y, fc.oz(-1));
                trimWall(fc.ox(1), y, fc.oz(1));
                m.clear(fc.ox(0), y, fc.oz(0));
            }
            m.clear(fc.ox(0), yh - 1, fc.oz(0));
            m.clear(fc.ox(0), yh, fc.oz(0));
            trimStairs(fc.ox(-2), yh - 1, fc.oz(-2), fc.along(-1), true);
            trimStairs(fc.ox(2), yh - 1, fc.oz(2), fc.along(1), true);
            trim(fc.ox(-2), yh, fc.oz(-2));
            trim(fc.ox(2), yh, fc.oz(2));
            trimWall(fc.ox(-1), yh - 1, fc.oz(-1));
            trimWall(fc.ox(1), yh - 1, fc.oz(1));
            trimStairs(fc.ox(-1), yh, fc.oz(-1), fc.along(-1), true);
            trimStairs(fc.ox(1), yh, fc.oz(1), fc.along(1), true);
        }
    }

    /** A stone cross on a gable apex at (u, y) on the axis. */
    private void cross(int x, int y) {
        trimWall(x, y, 0);
        trimWall(x, y + 1, 0);
        trimWall(x, y + 2, 0);
        trimWall(x, y + 1, -1);
        trimWall(x, y + 1, 1);
    }

    /** The west front: a recessed portal with a gabled hood, a rose (or a great window) over it. */
    private void westFront(Hall h) {
        F f = h.f;
        Face fc = new Face(f.x(h.u0, 0), f.z(h.u0, 0), f.vx(), f.vz(), -f.ux(), -f.uz());
        int ph = h.h >= 9 ? 4 : 3;
        portal(fc, ph);
        // The eaves cornice carried across the front as a string course, so the gable reads as a zone of its own.
        if (!compact) for (int t = -h.hv + 1; t <= h.hv - 1; t++) {
            int x = fc.ox(t) + fc.nx(), z = fc.oz(t) + fc.nz();
            if (m.air(x, h.h - 1, z)) trimStairs(x, h.h - 1, z, fc.inward(), true);
        }
        // Shallow blind lancets beside the portal on a broad front: dressed stone a block back,
        // so the detailer does not carve dark slits there.
        if (!compact && h.hv >= 5 && h.h - 3 >= 4) {
            blindLancet(fc, -(h.hv - 2), 2, Math.min(ph + 1, h.h - 3));
            blindLancet(fc, h.hv - 2, 2, Math.min(ph + 1, h.h - 3));
        }
        // Lancets between the portal and the string course.
        int lo = ph + 4, hi = h.h - 3;
        if (hi - lo >= 2) {
            if (h.hv >= 5) {
                blindLancet(fc, -2, lo, hi);
                blindLancet(fc, 2, lo, hi);
            } else {
                window(fc, 0, 1, lo, hi, st.glassPlain, false);
            }
        }
        // A rose (or a lancet) in the gable.
        int rise = h.ridge() - h.h;
        if (h.hv >= 5 && rise >= 8) {
            int r = h.hv >= 8 && rise >= 11 ? 3 : 2;
            int yc = Math.min(h.ridge() - r - 4, h.h + r + 1);
            rose(fc, yc, r);
        } else if (rise >= 5) {
            window(fc, 0, 1, h.h + 1, h.h + rise - 3, st.glassRich, false);
        }
        if (spec.belfry() != Belfry.BELLCOTE) cross(h.u0, h.ridge() + 1);
    }

    /** A shallow blind lancet: the face cut back one block to dressed stone, never a dark slit. */
    private void blindLancet(Face fc, int t, int lo, int hi) {
        for (int y = lo; y <= hi; y++) {
            m.clear(fc.ox(t), y, fc.oz(t));
            trim(fc.ox(t) - fc.nx(), y, fc.oz(t) - fc.nz());
        }
        surround(fc.ox(t), hi + 1, fc.oz(t));
        surround(fc.ox(t), lo - 1, fc.oz(t));
    }

    /**
     * Two orders: a three-wide pointed opening in the face, the door in the inner layer under a
     * tympanum, colonnettes and a gabled hood standing a block proud.
     */
    private void portal(Face fc, int ph) {
        for (int t = -1; t <= 1; t++) {
            for (int y = 0; y <= ph; y++) m.clear(fc.ox(t), y, fc.oz(t));
        }
        trimStairs(fc.ox(-1), ph, fc.oz(-1), fc.along(-1), true);
        trimStairs(fc.ox(1), ph, fc.oz(1), fc.along(1), true);
        trim(fc.ox(0), ph + 1, fc.oz(0));
        for (int y = 0; y <= ph; y++) {
            trim(fc.ox(-2), y, fc.oz(-2));
            trim(fc.ox(2), y, fc.oz(2));
        }
        // Inner order: jambs, tympanum, door.
        int ix = -fc.nx(), iz = -fc.nz();
        for (int t = -1; t <= 1; t++) {
            for (int y = 0; y <= ph; y++) {
                int x = fc.ox(t) + ix, z = fc.oz(t) + iz;
                if (t == 0 && y <= 1) continue;
                trim(x, y, z);
            }
        }
        door(fc.ox(0) + ix, 0, fc.oz(0) + iz, fc.inward());
        // A compact front stops at the recessed order, leaving clear wall either side.
        if (compact) return;
        // Projecting frame: wall shafts each side and a gabled hood.
        for (int y = 0; y < ph; y++) {
            trimWall(fc.ox(-2) + fc.nx(), y, fc.oz(-2) + fc.nz());
            trimWall(fc.ox(2) + fc.nx(), y, fc.oz(2) + fc.nz());
        }
        int hx = fc.nx(), hz = fc.nz();
        trimStairs(fc.ox(-2) + hx, ph, fc.oz(-2) + hz, fc.along(1), false);
        trimStairs(fc.ox(2) + hx, ph, fc.oz(2) + hz, fc.along(-1), false);
        trimStairs(fc.ox(-1) + hx, ph + 1, fc.oz(-1) + hz, fc.along(1), false);
        trimStairs(fc.ox(1) + hx, ph + 1, fc.oz(1) + hz, fc.along(-1), false);
        m.slab(fc.ox(0) + hx, ph + 2, fc.oz(0) + hz, st.trim.slab(seed, 0, 0, 0, 0), false);
        trim(fc.ox(0) + hx, ph + 1, fc.oz(0) + hz);
    }

    void door(int x, int y, int z, String facing) {
        m.set(x, y, z, st.door, "facing", facing, "half", "lower", "hinge", "left", "open", "false");
        m.set(x, y + 1, z, st.door, "facing", facing, "half", "upper", "hinge", "left", "open", "false");
    }

    /** A wheel window of radius 2 or 3: spokes of stone walls, rich glass behind, a stone ring. */
    private void rose(Face fc, int yc, int r) {
        double in = (r + 0.5) * (r + 0.5), out = (r + 1.5) * (r + 1.5);
        for (int dt = -r - 1; dt <= r + 1; dt++) {
            for (int dy = -r - 1; dy <= r + 1; dy++) {
                double d = dt * dt + dy * dy;
                int x = fc.ox(dt), z = fc.oz(dt), y = yc + dy;
                if (d <= in) {
                    glass(x - fc.nx(), y, z - fc.nz(), st.glassRich);
                    // A small rose is an open round of glass about a boss; only the large one
                    // has room for spokes without reading as a barred square.
                    if (dt == 0 && dy == 0) trim(x, y, z);
                    else if (r >= 3 && (dt == 0 || dy == 0)) trimWall(x, y, z);
                    else m.clear(x, y, z);
                } else if (d <= out && !m.air(x, y, z)) {
                    trim(x, y, z);
                }
            }
        }
    }

    /**
     * A bellcote on the west apex: one thin gabled wall in the plane of the front, the bell in
     * its opening, the same from either side.
     */
    private void bellcote(Hall h) {
        int u = h.u0, r = h.ridge();
        for (int z = -1; z <= 1; z++) {
            for (int y = h.top(h.hv) + 1; y <= r + 3; y++) {
                if (z == 0 && y > r && y < r + 3) m.clear(u, y, z);
                else if (y == r + 3 || y == r) trim(u, y, z);
                else wall(u, y, z);
            }
        }
        m.set(u, r + 2, 0, "minecraft:bell", "attachment", "ceiling", "facing", "east");
        trimStairs(u, r + 4, -1, "south", false);
        trimStairs(u, r + 4, 1, "north", false);
        trim(u, r + 4, 0);
        cross(u, r + 5);
    }

    // ---- chancel ------------------------------------------------------------------------------

    /** The pointed arch from nave to chancel, its floor a step up. */
    private void chancelArch(Hall nave, Hall ch) {
        int half = ch.hv - 2;
        int ya = Math.max(4, ch.h - 2);
        for (int x = nave.u1 - 1; x <= nave.u1; x++) {
            for (int z = -half; z <= half; z++) {
                for (int y = 0; y <= ya; y++) m.clear(x, y, z);
                if (x < nave.u1) trimStairs(x, 0, z, "east", false);
                else m.set(x, 0, z, st.sanctuary.block(seed, x, 0, z, 0));
            }
            if (half >= 1) {
                trimStairs(x, ya, -half, "north", true);
                trimStairs(x, ya, half, "south", true);
            }
            for (int y = x < nave.u1 ? 0 : 1; y <= ya; y++) {
                trim(x, y, -half - 1);
                trim(x, y, half + 1);
            }
        }
        rooms.screen(nave.u1, half, ya);
    }

    /** One step up from the nave, and the altar up one or two more. */
    private void chancelInterior(Hall ch) {
        int iz = ch.hv - 2, x0 = ch.u0 + 2, x1 = ch.u1 - 2;
        int rise = 1 + Math.max(1, Math.min(Math.min(2, sanctuaryRise), ch.h - 6));
        int back = x1 - x0 >= 9 ? 4 : 2;
        rise = Math.max(2, Math.min(rise, x1 - back - x0));
        int dais = x1 - back - (rise - 1);
        for (int x = x0; x <= x1; x++) for (int z = -iz; z <= iz; z++) {
            int top = Math.max(1, Math.min(rise, x - dais + 2));
            boolean border = Math.abs(z) == iz || x == x0;
            for (int y = 0; y < top; y++) m.set(x, y, z, (top == 1 && border ? st.floorBorder : st.sanctuary).block(seed, x, y, z, 0));
            if (top > 1 && x - dais + 2 <= rise) trimStairs(x, top - 1, z, "east", false);
        }
        altar(x1 - (x1 - x0 >= 9 ? 1 : 0), rise, Math.min(1, iz - 1));
        // Choir stalls face each other; the way to the altar between them stays clear, and the way to the vestry door.
        if (iz >= 2) for (int x = x0 + 2; x < dais - 1; x++) for (int side : new int[]{-1, 1}) {
            m.stairs(x, 1, side * iz, st.timberStairs, side > 0 ? "south" : "north", false);
        }
        trusses(ch, rise);
        place("chancel", x0 + 1, 1, 0);
        if (x1 - x0 >= 4) place("altar step", x1 - (x1 - x0 >= 9 ? 2 : 1), rise, 0);
    }

    private void altar(int x, int y, int half) {
        for (int z = -half; z <= half; z++) trim(x, y, z);
        for (int z = -half; z <= half; z += Math.max(1, half * 2)) {
            m.set(x, y + 1, z, "minecraft:candle", "candles", "3", "lit", "true");
        }
        if (half >= 1) m.set(x, y + 1, 0, "minecraft:white_candle", "candles", "1", "lit", "true");
    }

    // ---- nave interior -------------------------------------------------------------------------

    /** @param loft the level of the west loft, or none */
    private void naveInterior(Hall h, boolean sanctuary, int loft, boolean crypt) {
        int iz = h.hv - 2, ix0 = h.u0 + 2, ix1 = h.u1 - 2;
        int aisle = iz >= 5 ? 1 : 0;
        boolean sunken = (interiorVariant == 1 || interiorVariant == 4) && iz >= 3 && ix1 - ix0 >= 12;
        boolean gallery = loft > 0;
        int depth = interiorVariant == 4 ? 3 : 2;
        int start = ix0 + (gallery ? 6 : 3), end = ix1 - (sanctuary ? 6 : 3);
        if (end - start < depth * 2 + 1) sunken = false;
        int pewEnd = sanctuary ? ix1 - 6 : ix1 - 2;
        int pewStart = ix0 + (gallery ? 6 : 2);
        int spacing = interiorVariant == 3 ? 3 : 2;
        for (int x = ix0; x <= ix1; x++) {
            int level = sunken ? -Math.max(0, Math.min(depth, Math.min(x - start + 1, end - x + 1))) : 0;
            for (int z = -iz; z <= iz; z++) {
                // A level walk along each side links every porch to the west door.
                int fy = Math.abs(z) == iz ? 0 : level;
                if (fy < 0) {
                    for (int y = fy; y <= 0; y++) {
                        m.clear(x, y, z);
                        excavation.add(new int[]{x, y, z});
                    }
                }
                String block = Math.abs(z) == iz || x == ix0 || x == ix1 ? st.floorBorder.block(seed, x, fy - 1, z, 0)
                        : Math.floorMod((interiorVariant == 3 ? x / 3 : x) + z, 2) == 0
                        ? st.floorField.block(seed, x, fy - 1, z, 0) : st.floorAccent.block(seed, x, fy - 1, z, 0);
                m.set(x, fy - 1, z, block);
                if (sunken && Math.abs(z) == iz) {
                    for (int y = -depth - 1; y < -1; y++) wall(x, y, z);
                }
                boolean step = fy < 0 && (x < start + depth || x > end - depth);
                if (step) trimStairs(x, fy, z, x < start + depth ? "west" : "east", false);
                boolean pew = x >= pewStart && x <= pewEnd && (x - pewStart) % spacing == 0
                        && Math.abs(z) > aisle && Math.abs(z) < iz && !step;
                if (pew) m.stairs(x, fy, z, st.timberStairs, interiorVariant == 3 ? (z > 0 ? "south" : "north") : "west", false);
                if (z == 0 && !step && x <= pewEnd + 1) m.set(x, fy, z, st.carpet);
            }
        }
        if (sanctuary) {
            int rise = Math.min(sanctuaryRise, Math.max(1, h.h - 4));
            int from = ix1 - 4;
            for (int x = from; x <= ix1; x++) {
                int top = Math.min(rise, x - from + 1) - 1;
                for (int z = -iz; z <= iz; z++) {
                    for (int y = 0; y <= top; y++) m.set(x, y, z, st.sanctuary.block(seed, x, y, z, 0));
                    if (x - from < rise) trimStairs(x, top, z, "east", false);
                }
            }
            altar(ix1 - 1, rise, Math.min(1, iz - 1));
            // With no crypt and no vestry to keep it in, the plate is out of sight behind the altar.
            if (!crypt && iz >= 2) m.set(ix1, rise, 0, "minecraft:chest", "facing", "west", "type", "single");
        }
        if (crypt) rooms.crypt(ix1, iz, -porchSide);
        if (gallery) {
            rooms.loft(ix0, iz, loft, -porchSide, h.h >= loft + 5 && interiorVariant % 2 == 0);
            place("loft", ix0 + 2, loft, 0);
        }
        // The font by the door, on a stone stem, and across from it a bookstand.
        int fx = ix0 + 1, fz = porchSide * (iz - 1);
        if (iz >= 3) {
            m.set(fx, 0, fz, st.plinth.block(seed, fx, 0, fz, 0));
            m.set(fx, 1, fz, "minecraft:water_cauldron", "level", "3");
            m.set(fx, 0, -fz, "minecraft:lectern", "facing", "east");
        } else m.set(fx, 0, fz, "minecraft:water_cauldron", "level", "3");
        if (iz >= 4 && !sunken && ix1 - ix0 >= 16) pulpit(ix1 - (sanctuary ? 8 : 4), porchSide * (iz - 1));
        trusses(h, 0);
        place("nave", ix0 + (gallery ? 9 : 3), sunken && !gallery ? -1 : sunken ? -depth : 0, 1);
    }

    /** A tub of oak on a stem, with two steps up to it from the east. */
    private void pulpit(int x, int z) {
        for (int i = -1; i <= 3; i++) for (int y = 0; y <= 4; y++) m.clear(x + i, y, z);
        m.set(x, 0, z, st.timberLog, "axis", "y");
        m.set(x, 1, z, st.timber);
        m.set(x + 1, 0, z, st.timber);
        m.stairs(x + 1, 1, z, st.timberStairs, "west", false);
        m.stairs(x + 2, 0, z, st.timberStairs, "west", false);
        int in = -Integer.signum(z);
        m.set(x - 1, 2, z, st.timberTrapdoor, "facing", "west", "open", "true", "half", "bottom");
        m.stairs(x - 1, 1, z, st.timberStairs, "east", true);
        m.set(x, 2, z + in, st.timberTrapdoor, "facing", Mason.dir(0, in), "open", "true", "half", "bottom");
        m.stairs(x, 1, z + in, st.timberStairs, Mason.dir(0, -in), true);
        place("pulpit", x, 2, z);
    }

    /** Tie beam and king post at every truss, with a lantern under the beam where it clears heads. */
    private void trusses(Hall h, int floor) {
        int iz = h.hv - 2;
        int q = iz >= 7 ? (int) Math.round(iz * 0.55) : 0;
        for (int x : h.trusses) {
            // On a post against each wall, standing on a corbel between the windows, with a brace up to the beam.
            int foot = Math.max(floor + 3, h.h - 4);
            if (foot <= h.h - 3) for (int s : new int[]{-1, 1}) {
                for (int y = foot; y <= h.h - 2; y++) m.setIfAir(x, y, s * iz, st.timberLog, "axis", "y");
                if (m.air(x, foot - 1, s * iz)) trimStairs(x, foot - 1, s * iz, Mason.dir(0, s), true);
                if (iz >= 3 && m.air(x, h.h - 2, s * (iz - 1))) m.stairs(x, h.h - 2, s * (iz - 1), st.timberStairs, Mason.dir(0, s), true);
            }
            // A broad one is a timber hall with aisles: no beam crosses twenty blocks without a post under it.
            if (q > 0) for (int s : new int[]{-1, 1}) {
                int z = s * q, y = h.h - 2;
                for (; m.air(x, y, z) || m.is(x, y, z, st.timberStairs); y--) m.set(x, y, z, st.timberLog, "axis", "y");
                trim(x, y + 1, z);
                for (int d : new int[]{-1, 1}) {
                    if (m.air(x, h.h - 2, z + d)) m.stairs(x, h.h - 2, z + d, st.timberStairs, Mason.dir(0, -d), true);
                    if (m.air(x + d, h.h - 2, z)) m.stairs(x + d, h.h - 2, z, st.timberStairs, Mason.dir(-d, 0), true);
                }
                for (y = h.h; m.air(x, y, z); y++) m.set(x, y, z, st.timberLog, "axis", "y");
            }
            for (int z = -iz; z <= iz; z++) m.set(x, h.h - 1, z, st.timberLog, "axis", "z");
            int ridgeLow = h.low(h.hv + 1);
            for (int y = h.h; y < ridgeLow; y++) m.set(x, y, 0, st.timberLog, "axis", "y");
            // Nothing hangs below the wall plate but a lantern directly under the tie beam, and
            // that only where there is headroom to walk beneath it.
            if (h.h - 2 >= floor + 3) m.set(x, h.h - 2, 0, "minecraft:lantern", "hanging", "true");
        }
    }

    // ---- porch --------------------------------------------------------------------------------

    private void porch(Hall nave, int bay) {
        int c = (nave.bays.get(bay) + nave.bays.get(bay + 1)) / 2;
        int hvp = porchWidth;
        // The ridge stays near two-thirds of the nave's eaves, so the porch reads as a porch.
        int hp = clamp((int) Math.round(nave.h * 2 / 3.0) - (hvp + 1), 3, 6);
        int arch = Math.max(2, hp - 2);
        F f = new F(c, porchSide * nave.hv, 0, porchSide, 1, 0);
        for (int u = 1; u <= porchDepth; u++) {
            for (int v = -hvp; v <= hvp; v++) m.set(f.x(u, v), -1, f.z(u, v), st.plinth.block(seed, u, -1, v, 0));
        }
        // Build only into air so the porch tucks under the nave's eaves.
        Hall body = new Hall(f, 1, porchDepth, hvp, hp, 1);
        body.gableLo = false;
        body.wallLo = false;
        hall(body);
        dressSidesPorch(body);
        // The nave's courses run along the wall before the porch is there; none may be left across the way in.
        for (int u = 1; u <= porchDepth; u++) for (int v = -hvp + 2; v <= hvp - 2; v++) for (int y = 0; y <= 2; y++) m.clear(f.x(u, v), y, f.z(u, v));
        for (int u = 1; u <= porchDepth + 1; u++) place("porch", f.x(u, 0), 0, f.z(u, 0));
        // Open archway in the gable end.
        Face front = new Face(f.x(porchDepth, 0), f.z(porchDepth, 0), f.vx(), f.vz(), f.ux(), f.uz());
        for (int t = -1; t <= 1; t++) {
            for (int y = 0; y <= arch; y++) {
                m.clear(front.ox(t), y, front.oz(t));
                m.clear(front.ox(t) - front.nx(), y, front.oz(t) - front.nz());
            }
        }
        trimStairs(front.ox(-1), arch, front.oz(-1), front.along(-1), true);
        trimStairs(front.ox(1), arch, front.oz(1), front.along(1), true);
        // A single finial block: the crosses belong to the main gables.
        trimWall(front.ox(0), body.ridge() + 1, front.oz(0));
        // The side door into the nave.
        for (int y = 0; y <= 2; y++) m.clear(c, y, porchSide * nave.hv);
        trimStairs(c, 2, porchSide * nave.hv, f.du(1), true);
        door(c, 0, porchSide * (nave.hv - 1), f.du(-1));
        m.clear(c, 2, porchSide * (nave.hv - 1));
        // Stone benches along the porch walls.
        for (int u = 2; u < porchDepth; u++) {
            m.stairs(f.x(u, -hvp + 1), 0, f.z(u, -hvp + 1), st.trim.stairs(seed, u, 0, -2, 0), "west", false);
            m.stairs(f.x(u, hvp - 1), 0, f.z(u, hvp - 1), st.trim.stairs(seed, u, 0, 2, 0), "east", false);
        }
    }

    private void dressSidesPorch(Hall p) {
        F f = p.f;
        // A low porch has no height for a set-off; it stands plain.
        if (p.h < 5) return;
        buttress(f.x(p.u1, -p.hv), f.z(p.u1, -p.hv), f.ux(), f.uz(), p.h);
        buttress(f.x(p.u1, p.hv), f.z(p.u1, p.hv), f.ux(), f.uz(), p.h);
    }

    // ---- tower --------------------------------------------------------------------------------

    /** The course a tower's bell floor is laid in. */
    static int bellFloor(int ht) {
        return Math.max((int) Math.round(ht * 0.4) + 4, ht - Math.max(6, (int) Math.round(ht * 0.26)));
    }

    /**
     * A west tower (or a free-standing one): two-thick walls in three stages divided by string
     * courses, angle buttresses, a louvred belfry with a bell, and a spire, pyramid or parapet.
     */
    private void tower(int x0, int t, int ht, boolean free, int naveRidge, boolean loft) {
        int th = (t - 1) / 2;
        int x1 = x0 + t - 1;
        int s1 = (int) Math.round(ht * 0.4);
        int s2 = bellFloor(ht);
        if (!free) s2 = Math.max(s2, naveRidge + 1);
        for (int x = x0; x <= x1; x++) {
            for (int z = -th; z <= th; z++) {
                m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                boolean shell = x <= x0 + 1 || x >= x1 - 1 || Math.abs(z) >= th - 1;
                for (int y = 0; y < ht; y++) {
                    if (shell) wall(x, y, z);
                    else m.clear(x, y, z);
                }
                if (shell && x > x0 && x < x1 && Math.abs(z) < th) for (int y = 0; y < ht; y++) innerWall(x, y, z);
                if (!shell) {
                    for (int y : new int[]{s1, s2}) m.set(x, y, z, st.timber);
                    // The tower's roof, laid in the roofing stone under the parapet or the spire.
                    m.set(x, ht - 1, z, st.roof.block(seed, x, ht - 1, z, 0));
                }
            }
        }
        // A low tower has no height for the storeys a church tower is given, and keeps its ladder from floor to floor.
        boolean low = s1 < ChurchRooms.RINGING + 4;
        if (low) ladder(x0, th, ht, s2);
        // Angle buttresses at the corners that stand free.
        for (int sz : new int[]{-1, 1}) {
            towerButtress(x0, sz * th, -1, 0, s1, s2);
            towerButtress(x0, sz * th, 0, sz, s1, s2);
            if (free) {
                towerButtress(x1, sz * th, 1, 0, s1, s2);
                towerButtress(x1, sz * th, 0, sz, s1, s2);
            }
        }
        // String courses at the stage lines and a cornice at the top.
        for (int y : new int[]{s1, s2}) ring(x0, x1, th, y, false);
        ring(x0, x1, th, ht - 1, true);

        List<Face> faces = new ArrayList<>();
        faces.add(new Face(x0, 0, 0, 1, -1, 0));
        faces.add(new Face(x0 + th, -th, 1, 0, 0, -1));
        faces.add(new Face(x0 + th, th, 1, 0, 0, 1));
        faces.add(new Face(x1, 0, 0, 1, 1, 0));
        int ph = 4;
        portal(faces.get(0), ph);
        if (!free) {
            // The tower arch into the nave.
            for (int x = x1 - 1; x <= x1; x++) {
                for (int z = -1; z <= 1; z++) for (int y = 0; y <= 3; y++) m.clear(x, y, z);
                trimStairs(x, 3, -1, "north", true);
                trimStairs(x, 3, 1, "south", true);
            }
        }
        for (int i = 0; i < 4; i++) {
            Face fc = faces.get(i);
            boolean east = i == 3;
            // Stage two: a single lancet on the faces the nave does not hide.
            int lo = i == 0 ? ph + 4 : s1 + 2;
            int hi = (i == 0 ? s1 : s2) - 2;
            // A broad west tower tells the time over its door.
            boolean clock = !low && i == 0 && th >= 4 && s2 - s1 >= 10;
            if (clock) rooms.dial(fc, s2 - 5);
            if (i == 0 && hi - lo >= 2) window(fc, 0, 1, lo, hi, st.glassPlain, false);
            // In the smallest tower the ladder goes up the middle of the north wall, so that one stays blind.
            if ((!east || free) && !(i == 1 && th < 3)) {
                int top = clock ? s2 - 10 : s2 - 2;
                if (top - (s1 + 2) >= (clock ? 1 : 2)) window(fc, 0, 1, s1 + 2, top, st.glassPlain, false);
            }
            belfryOpenings(fc, th, s2 + 2, ht - 3);
        }
        // The bell, hung from a beam; a broad west tower has a frame of its own for two.
        int bx = x0 + th;
        if (low || th < 4) for (int x = x0 + 2; x <= x1 - 2; x++) m.set(x, s2 + 4, 0, st.timberLog, "axis", "x");
        if (low || th < 4) m.set(bx, s2 + 3, 0, "minecraft:bell", "attachment", "ceiling", "facing", "north");

        switch (spec.cap() == null ? TowerCap.SPIRE : spec.cap()) {
            case FLAT -> parapet(x0, x1, th, ht);
            case SPIRE -> {
                // A broach spire over the whole tower: square at the eaves, the corners dying
                // into the octagon within a few courses.
                spire(x0 + th, th, ht, clamp((int) Math.round(ht * 0.6), th * 4, th * 7), true);
            }
            case SADDLEBACK -> saddleback(x0, x1, th, ht);
            default -> spire(x0 + th, th, ht, th * 2 + 2, false);
        }
        if (low) {
            rooms.lowTower(th, ht, s1, s2);
            return;
        }
        rooms.tower(th, ht, s1, s2, loft);
        place("ringing chamber", th, ChurchRooms.RINGING, th > 3 ? 1 : 0);
        place("clock chamber", th + 1, s1 + 1, 0);
        place("belfry", th, s2 + 1, th > 3 ? th - 3 : 0);
        place("tower top", th, ht, th > 3 ? 2 : 1);
    }

    /**
     * The ladder on the north inner wall, through a hatch in every floor and out under the sky or into the roof. It climbs in
     * the corner as far as the bells; there, in a small tower, the corner is an opening with nothing to fix a ladder to, so the
     * last one goes up the solid pier between the two lights.
     */
    void ladder(int x0, int th, int ht, int bells) {
        int corner = x0 + 2, pier = th < 5 ? x0 + th : corner, z = -(th - 2);
        for (int y = 0; y <= bells; y++) m.set(corner, y, z, "minecraft:ladder", "facing", "south");
        // The smallest tower has room for the ladder or the bell over it, not both.
        for (int y = bells + 1; y < (th < 3 ? bells + 3 : ht); y++) m.set(pier, y, z, "minecraft:ladder", "facing", "south");
    }

    /** A saddleback: a steep little gabled roof on the tower, its gables east and west with a cross on each. */
    private void saddleback(int x0, int x1, int th, int ht) {
        for (int k = 0; k <= th; k++) {
            int y = ht + k, zs = th - k;
            for (int x = x0; x <= x1; x++) {
                boolean gable = x == x0 || x == x1;
                if (zs == 0) {
                    if (gable) trim(x, y, 0);
                    else m.slab(x, y, 0, st.ridge.slab(seed, x, y, 0, 0), false);
                    continue;
                }
                for (int z : new int[]{-zs, zs}) {
                    if (gable) trimStairs(x, y, z, z > 0 ? "north" : "south", false);
                    else m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), z > 0 ? "north" : "south", false);
                }
                if (gable) for (int z = -zs + 1; z <= zs - 1; z++) wall(x, y, z);
            }
        }
        cross(x0, ht + th + 1);
        cross(x1, ht + th + 1);
    }

    private void towerButtress(int x, int z, int dx, int dz, int s1, int s2) {
        String in = Mason.dir(-dx, -dz);
        int x1 = x + dx, z1 = z + dz, x2 = x + 2 * dx, z2 = z + 2 * dz;
        for (int y = 0; y < s1; y++) {
            wall(x1, y, z1);
            wall(x2, y, z2);
        }
        trimStairs(x2, s1, z2, in, false);
        for (int y = s1; y < s2; y++) wall(x1, y, z1);
        trimStairs(x1, s2, z1, in, false);
        foot(x1, z1);
        foot(x2, z2);
    }

    /** A course of stairs round the tower at y: weathered (bottom) or a cornice (top). */
    private void ring(int x0, int x1, int th, int y, boolean cornice) {
        for (int x = x0; x <= x1; x++) {
            for (int s : new int[]{-1, 1}) {
                int z = s * (th + 1);
                if (m.air(x, y, z)) trimStairs(x, y, z, s < 0 ? "south" : "north", cornice);
            }
        }
        for (int z = -th; z <= th; z++) {
            if (m.air(x0 - 1, y, z)) trimStairs(x0 - 1, y, z, "east", cornice);
            if (m.air(x1 + 1, y, z)) trimStairs(x1 + 1, y, z, "west", cornice);
        }
    }

    /** Paired lights with a mullion, louvred with trapdoors, under a hood. */
    private void belfryOpenings(Face fc, int th, int lo, int hi) {
        if (hi - lo < 2) return;
        int[] ts = th >= 4 ? new int[]{-2, -1, 1, 2} : new int[]{-1, 1};
        for (int t : ts) {
            for (int y = lo; y <= hi; y++) {
                m.clear(fc.ox(t), y, fc.oz(t));
                m.set(fc.ox(t) - fc.nx(), y, fc.oz(t) - fc.nz(), st.timberTrapdoor, "facing", fc.inward(), "half", "top", "open", "false");
            }
        }
        if (th >= 4) {
            trimStairs(fc.ox(-2), hi, fc.oz(-2), fc.along(-1), true);
            trimStairs(fc.ox(-1), hi, fc.oz(-1), fc.along(1), true);
            trimStairs(fc.ox(1), hi, fc.oz(1), fc.along(-1), true);
            trimStairs(fc.ox(2), hi, fc.oz(2), fc.along(1), true);
        }
        for (int y = lo; y <= hi; y++) trimWall(fc.ox(0), y, fc.oz(0));
        int edge = th >= 4 ? 3 : 2;
        for (int y = lo; y <= hi + 1; y++) {
            surround(fc.ox(-edge), y, fc.oz(-edge));
            surround(fc.ox(edge), y, fc.oz(edge));
        }
        hood(fc, -edge, edge, hi + 1);
        for (int t = -edge; t <= edge; t++) {
            int x = fc.ox(t) + fc.nx(), z = fc.oz(t) + fc.nz();
            if (m.air(x, lo - 1, z)) trimStairs(x, lo - 1, z, fc.inward(), false);
        }
    }

    /**
     * The tower's parapet: battlements counted in from the corners, so every face mirrors about
     * its centre and all four corners are alike, with a short stepped pinnacle on each corner
     * of a tower broad enough to carry one.
     */
    private void parapet(int x0, int x1, int th, int ht) {
        int t = x1 - x0 + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = -th; z <= th; z++) {
                boolean edge = x == x0 || x == x1 || Math.abs(z) == th;
                if (!edge) continue;
                boolean xFace = Math.abs(z) == th;
                int along = xFace ? x - x0 : z + th;
                int in = Math.min(along, t - 1 - along);
                boolean corner = (x == x0 || x == x1) && Math.abs(z) == th;
                wall(x, ht, z);
                if (corner || in % 3 != 2) trim(x, ht + 1, z);
            }
        }
        if (t < 9) return;
        for (int x : new int[]{x0, x1}) {
            for (int z : new int[]{-th, th}) {
                trim(x, ht + 2, z);
                trimWall(x, ht + 3, z);
            }
        }
    }

    /**
     * An octagonal broach spire (or a square pyramid): a hollow shell that narrows one block every
     * few courses, its steps finished in stairs, and a cross on the needle.
     */
    private void spire(int cx, int th, int base, int height, boolean octagon) {
        int broach = octagon ? th + 1 : 0;
        for (int k = 0; k < height; k++) {
            int y = base + k;
            for (int dx = -th; dx <= th; dx++) {
                for (int dz = -th; dz <= th; dz++) {
                    if (!inSpire(dx, dz, k, th, height, broach, octagon)) continue;
                    boolean shell = !inSpire(dx + 1, dz, k, th, height, broach, octagon) || !inSpire(dx - 1, dz, k, th, height, broach, octagon)
                            || !inSpire(dx, dz + 1, k, th, height, broach, octagon) || !inSpire(dx, dz - 1, k, th, height, broach, octagon);
                    // And whatever carries the next, narrower course, so that every ring rests on the one below.
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) shell |= !inSpire(dx + d[0], dz + d[1], k + 1, th, height, broach, octagon);
                    if (!shell) continue;
                    int x = cx + dx, z = dz;
                    if (!inSpire(dx, dz, k + 1, th, height, broach, octagon)) {
                        String facing = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                        if (dx == 0 && dz == 0) m.set(x, y, z, st.roof.block(seed, x, y, z, 0));
                        else m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), facing, false);
                    } else {
                        m.set(x, y, z, st.roof.block(seed, x, y, z, 0));
                    }
                }
            }
        }
        cross(cx, base + height);
    }

    private static boolean inSpire(int dx, int dz, int k, int th, int height, int broach, boolean octagon) {
        if (k >= height) return dx == 0 && dz == 0 && k == height - 1;
        int a = Math.abs(dx), b = Math.abs(dz);
        if (!octagon) {
            double r = (th + 0.49) * (1 - k / (double) height);
            return a <= r && b <= r;
        }
        // The octagon keeps some body to the top: it thins to a single block only in its last
        // courses, not for the upper third. Below the broach line the corners fill out square.
        double r = 0.6 + (th - 0.11) * (1 - k / (double) height);
        if (a > r || b > r) return false;
        return a + b <= r * 1.42 + Math.max(0, broach - k);
    }

    // ---- plinth -------------------------------------------------------------------------------

    /**
     * The base course round everything that stands on the ground: one block out at floor level and
     * a weathered stair on it. Found by flooding the outside at y = 0, so courtyards and the inside
     * are left alone.
     */
    private void plinth() {
        int minX = -40, maxX = 140, minZ = -60, maxZ = 60;
        int sx = maxX - minX + 1, sz = maxZ - minZ + 1;
        boolean[] solid = new boolean[sx * sz];
        boolean[] outside = new boolean[sx * sz];
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) solid[(x - minX) * sz + (z - minZ)] = !m.air(x, 0, z);
        }
        // The water table follows the walls only; buttresses rise through it.
        boolean[] walled = new boolean[sx * sz];
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int i = (x - minX) * sz + (z - minZ);
                walled[i] = solid[i] && !buttressFeet.contains(cell(x, z));
            }
        }
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{minX, minZ});
        outside[0] = true;
        while (!q.isEmpty()) {
            int[] p = q.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = p[0] + d[0], z = p[1] + d[1];
                if (x < minX || x > maxX || z < minZ || z > maxZ) continue;
                int i = (x - minX) * sz + (z - minZ);
                if (outside[i] || solid[i]) continue;
                outside[i] = true;
                q.add(new int[]{x, z});
            }
        }
        for (int x = minX + 1; x < maxX; x++) {
            for (int z = minZ + 1; z < maxZ; z++) {
                int i = (x - minX) * sz + (z - minZ);
                if (solid[i]) {
                    if (m.air(x, -1, z)) m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                    continue;
                }
                // Paved ground (a porch floor) is not where a water table goes.
                if (!outside[i] || !m.air(x, -1, z)) continue;
                String facing = null;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    if (walled[(x + d[0] - minX) * sz + (z + d[1] - minZ)]) {
                        facing = Mason.dir(d[0], d[1]);
                        break;
                    }
                }
                if (facing == null) {
                    for (int[] d : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                        if (walled[(x + d[0] - minX) * sz + (z + d[1] - minZ)]) {
                            facing = Mason.dir(d[0], 0);
                            break;
                        }
                    }
                }
                if (facing == null) {
                    // Beside a buttress only: the ground course is paved flush round its foot,
                    // with no water table of its own.
                    boolean beside = false;
                    for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                        beside |= solid[(x + dx - minX) * sz + (z + dz - minZ)];
                    if (beside) m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                    continue;
                }
                m.set(x, -1, z, st.plinth.block(seed, x, -1, z, 0));
                m.stairs(x, 0, z, st.plinth.stairs(seed, x, 0, z, 0), facing, false);
            }
        }
    }
}
