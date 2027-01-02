package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.geom.Dir;
import io.github.tjhgibbs.capella.core.params.*;
import io.github.tjhgibbs.capella.core.params.Params.BridgeArch;
import io.github.tjhgibbs.capella.core.params.Params.BridgeParapet;
import io.github.tjhgibbs.capella.core.params.Params.BridgeWalkways;
import io.github.tjhgibbs.capella.core.params.Params.Cutwaters;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.List;

/**
 * A Gothic arcade bridge in the bridge frame: +x along the span, the walking datum y=0 at the
 * start landing, supports down to y=-height.
 *
 * <p>Each tier is an arcade of struck arches whose crowns sit level under the tier top. Arches are
 * true concentric curves, so the face order (one block larger), the soffit and the projecting
 * ribs (one block smaller) are exact offsets of one another. Upper tiers stand on the lower piers
 * and may split each lower bay into a smaller arcade. A tier below the deck can carry a gallery
 * walk that tunnels through the piers above it; stair turrets at both ends join every walk.
 */
final class GothicBridge {
    final BuildingParams p;
    private final Mason m;
    final Style s;
    /** The wall stone without its odd blocks: a bridge is all broad surfaces. */
    final Style.Mix wall;
    final double seed;
    final int l, w, h, z0, z1, slope;
    private final BridgeArch form;
    private final BridgeWalkways walk;
    private final BridgeParapet parapet;
    private final Cutwaters cut;
    private final int abut, pierW, span;
    final Params.BridgeBuildings buildings;
    /** The stone viaduct: half-round arches on slim piers with flat buttresses. */
    private final boolean round;
    final List<Tier> tiers = new ArrayList<>();
    /** Piers made broad for what stands on them, {first, last} along the bridge; empty without buildings. */
    final List<int[]> broad = new ArrayList<>();

    record Arch(int x0, int x1, int spring) {
        double xc() { return (x0 + x1) / 2.0; }
        double a() { return (x1 - x0 + 1) / 2.0; }
        int width() { return x1 - x0 + 1; }
    }

    static final class Tier {
        int base, top, crown;
        boolean gallery;
        List<Arch> arches = new ArrayList<>();
        /** Pier ranges between arches, abutments excluded; main piers stand over the lowest tier's piers. */
        List<int[]> piers = new ArrayList<>();
    }

    GothicBridge(BuildingParams source) {
        p = source;
        l = p.integer(Params.LENGTH); w = p.integer(Params.WIDTH); h = p.integer(Params.HEIGHT);
        z0 = -w / 2; z1 = z0 + w - 1;
        slope = p.integer(Params.BRIDGE_SLOPE);
        seed = p.seed();
        m = new Mason(seed);
        s = Style.of(p.get(Params.STONE));
        wall = s.wall.without("stone", "mossy_stone_bricks", "mud_bricks", "chiseled_sandstone", "diorite", "packed_ice_bricks", "cobbled_deepslate");
        round = p.get(Params.TYPE) == Params.BuildingType.STONE_VIADUCT;
        form = p.get(Params.BRIDGE_ARCH);
        walk = round ? BridgeWalkways.DECK : p.get(Params.BRIDGE_WALKWAYS);
        parapet = round ? BridgeParapet.SOLID : p.get(Params.BRIDGE_PARAPET);
        cut = round ? Cutwaters.CAPPED : p.get(Params.CUTWATERS);
        buildings = round ? Params.BridgeBuildings.NONE : p.get(Params.BRIDGE_BUILDINGS);
        span = round ? 11 : p.integer(Params.BRIDGE_SPAN);
        pierW = !round && span >= 8 ? 5 : 3;
        layoutTiers();
        abut = tiers.size() > 1 && walk.galleries() ? 5 : 3;
        layoutBroad();
        layoutArches();
    }

    static Volume build(BuildingParams p, int heading) {
        GothicBridge b = new GothicBridge(p);
        b.build();
        // Buildings stand level on a deck that climbs, so they are raised after the grade is in.
        Mason level = b.m.offsetColumns(b::deckBase);
        boolean square = Math.floorMod(heading, 4) == 0;
        List<BridgeTower> towers = new ArrayList<>();
        for (int i = 0; i < b.broad.size(); i++) {
            int[] at = b.broad.get(i);
            if (b.buildings == Params.BridgeBuildings.GATE_TOWERS) towers.add(new BridgeTower(b, level, at[0], at[1], i, square));
            else new BridgeHouses(b, level, at[0], at[1], i, square).raise();
        }
        for (BridgeTower t : towers) t.raise();
        Mason world = level.rotatedHeading(heading);
        b.turrets(world, heading, towers);
        if (!square) b.settle(level, world, heading);
        return world.toVolume(0);
    }

    /** What stands on the bridge: {first column, last column, floors...} each, in the bridge's frame with the grade in. */
    static List<int[]> buildings(BuildingParams p) {
        GothicBridge b = new GothicBridge(p);
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i < b.broad.size(); i++) {
            int[] at = b.broad.get(i);
            out.add(b.buildings == Params.BridgeBuildings.HOUSES ? new BridgeHouses(b, b.m, at[0], at[1], i, true).plan()
                    : new BridgeTower(b, b.m, at[0], at[1], i, true).plan());
        }
        return out;
    }

    /** Off the grid, things of more than one block may come apart and hung ones lose their hold: puts that right. */
    private void settle(Mason level, Mason world, int heading) {
        // The turn takes each new cell from the nearest old one, and can pass a lone lamp by: hang those again.
        double a = Math.floorMod(heading, 16) * Math.PI / 8, c = Math.cos(a), sn = Math.sin(a);
        int[] was = level.bounds();
        for (int x = was[0]; x <= was[3]; x++) for (int y = was[1]; y <= was[4]; y++) for (int z = was[2]; z <= was[5]; z++) {
            BlockState lamp = level.get(x, y, z);
            if (lamp == null || !lamp.name.endsWith("lantern")) continue;
            int wx = (int) Math.round(c * x - sn * z), wz = (int) Math.round(sn * x + c * z);
            if (world.air(wx, y, wz) && !world.air(wx, y + ("true".equals(lamp.prop("hanging")) ? 1 : -1), wz)) world.put(wx, y, wz, lamp);
        }
        int[] at = world.bounds();
        for (int x = at[0]; x <= at[3]; x++) for (int y = at[1]; y <= at[4]; y++) for (int z = at[2]; z <= at[5]; z++) {
            BlockState here = world.get(x, y, z);
            if (here == null || !here.name.endsWith("_bed")) continue;
            Dir d = Dir.of(here.prop("facing"));
            int k = "head".equals(here.prop("part")) ? -1 : 1;
            BlockState other = world.get(x + k * d.dx, y, z + k * d.dz);
            if (other == null || !other.name.equals(here.name) || here.prop("part").equals(other.prop("part"))) world.slab(x, y, z, s.timberSlab, false);
        }
        Loose.drop(world);
    }

    /** Gallery walking surfaces (bridge frame, before the grade), lowest first; for tests. */
    static int[] galleryLevels(BuildingParams p) {
        GothicBridge b = new GothicBridge(p);
        return b.tiers.stream().filter(t -> t.gallery).mapToInt(t -> t.top).toArray();
    }

    /** The top of each arcade (bridge frame, before the grade), lowest first; the last is the deck. */
    static int[] tierTops(BuildingParams p) {
        return new GothicBridge(p).tiers.stream().mapToInt(t -> t.top).toArray();
    }

    // ---- Grade (shared with Bridge) ------------------------------------------------------------

    int halfRise(int x) {
        return (int) Math.round(2.0 * Math.clamp(x, 0, l - 1) * slope / 100.0);
    }

    int deckBase(int x) { return Math.floorDiv(halfRise(x), 2); }

    // ---- Layout --------------------------------------------------------------------------------

    private void layoutTiers() {
        int n = round ? 1 : Math.clamp(p.integer(Params.BRIDGE_TIERS), 1, 3);
        // Upper tiers take the chosen height each; the lowest keeps at least eight blocks.
        while (n > 1 && h - 7 * (n - 1) < 8) n--;
        int upper = n == 1 ? 0 : Math.clamp(p.integer(Params.BRIDGE_TIER_HEIGHT), 7, (h - 8) / (n - 1));
        int base = -h;
        for (int i = 0; i < n; i++) {
            Tier t = new Tier();
            t.base = base;
            t.top = i == n - 1 ? 0 : -(n - 1 - i) * upper;
            int c = t.top - t.base >= 10 ? 3 : 2;
            t.crown = t.top - 1 - c;
            t.gallery = i < n - 1 && walk.galleries();
            tiers.add(t);
            base = t.top;
        }
    }

    /** Places the piers that carry buildings, evenly along the bridge and alike from both ends. */
    private void layoutBroad() {
        boolean towers = buildings == Params.BridgeBuildings.GATE_TOWERS;
        if (buildings == Params.BridgeBuildings.NONE) return;
        int n = towers ? (l < 45 ? 1 : l < 97 ? 2 : 3) : Math.clamp(Math.round((l - 8) / 27.0), 1, 5);
        int wide = l < 21 ? 5 : !towers || l < 27 ? 7 : 9;
        for (int i = 0; i < n; i++) {
            if (2 * i + 1 == n) {
                int mid = wide + (l - wide) % 2;
                broad.add(new int[]{(l - mid) / 2, (l - mid) / 2 + mid - 1});
                continue;
            }
            int k = Math.min(i, n - 1 - i), x = (int) Math.round((k + 0.5) * l / n - wide / 2.0);
            broad.add(k == i ? new int[]{x, x + wide - 1} : new int[]{l - x - wide, l - 1 - x});
        }
    }

    boolean onBroad(int x) {
        for (int[] b : broad) if (x >= b[0] && x <= b[1]) return true;
        return false;
    }

    /** The lowest arches over one stretch between abutments and broad piers; none where there is no room for any. */
    private List<Arch> stretch(int from, int to, Tier t) {
        int n = Math.max(1, (int) Math.round((to - from + 1 + pierW) / (double) (span + pierW)));
        while (n > 1 && split(from, to, n, pierW, t) == null) n--;
        List<Arch> best = List.of();
        for (; ; n++) {
            List<Arch> arches = split(from, to, n, pierW, t);
            if (arches == null) return best;
            best = arches;
            if (fits(t, arches, 1)) return best;
        }
    }

    private void layoutArches() {
        Tier bottom = tiers.get(0);
        List<Arch> best = new ArrayList<>();
        int from = abut;
        for (int[] b : broad) {
            best.addAll(stretch(from, b[0] - 1, bottom));
            from = b[1] + 1;
        }
        best.addAll(stretch(from, l - abut - 1, bottom));
        bottom.arches = best;
        bottom.piers = gaps(best);
        bottom.piers.removeIf(pier -> onBroad((pier[0] + pier[1]) / 2));
        int[] prevK = new int[best.size()];
        java.util.Arrays.fill(prevK, 1);
        for (int i = 1; i < tiers.size(); i++) {
            Tier t = tiers.get(i);
            int minPier = tiers.get(i - 1).gallery ? 3 : 1;
            boolean small = i == tiers.size() - 1;
            List<Arch> done = new ArrayList<>();
            int[] used = new int[bottom.arches.size()];
            for (int b = 0; b < used.length; b++) {
                Arch bay = bottom.arches.get(b);
                // The top arcade is always finer than the tier it stands on.
                int k = small && bay.width() >= 9 ? Math.max(2, prevK[b] + 1) : 1;
                if (split(bay.x0, bay.x1, k, 1, t) == null) k = Math.max(1, prevK[b]);
                List<Arch> sub = split(bay.x0, bay.x1, k, 1, t);
                while (!fits(t, sub, minPier)) {
                    List<Arch> finer = split(bay.x0, bay.x1, ++k, 1, t);
                    if (finer == null) { k--; break; }
                    sub = finer;
                }
                done.addAll(sub);
                used[b] = k;
            }
            prevK = used;
            t.arches = done;
            t.piers = gaps(done);
        }
    }

    private List<int[]> gaps(List<Arch> arches) {
        List<int[]> out = new ArrayList<>();
        for (int i = 0; i + 1 < arches.size(); i++) out.add(new int[]{arches.get(i).x1 + 1, arches.get(i + 1).x0 - 1});
        return out;
    }

    /** n arches over [from, to] with piers between, extra blocks given symmetrically about the centre. */
    private List<Arch> split(int from, int to, int n, int pier, Tier t) {
        int clear = to - from + 1 - (n - 1) * pier;
        if (n < 1 || clear < 3 * n) return null;
        int[] spans = new int[n];
        java.util.Arrays.fill(spans, clear / n);
        int r = clear % n, centrePier = 0;
        if (n % 2 == 1 && r % 2 == 1) { spans[n / 2]++; r--; }
        for (int j = 0; r >= 2; j++) {
            int a = n % 2 == 1 ? n / 2 - 1 - j : n / 2 - 1 - j, b = n - 1 - a;
            spans[a]++; spans[b]++; r -= 2;
        }
        if (r == 1) centrePier = 1;
        List<Arch> out = new ArrayList<>();
        int x = from;
        for (int i = 0; i < n; i++) {
            int x1 = x + spans[i] - 1;
            out.add(new Arch(x, x1, springFor(t, spans[i])));
            x = x1 + 1 + pier + (n % 2 == 0 && i == n / 2 - 1 ? centrePier : 0);
        }
        return out;
    }

    private int springFor(Tier t, int width) {
        double a = width / 2.0, dx = width % 2 == 1 ? 0 : 0.5;
        return t.crown - (int) Math.floor(rise(dx, a, 0) - 0.5);
    }

    private boolean fits(Tier t, List<Arch> arches, int minPier) {
        if (arches == null) return false;
        for (Arch a : arches) if (a.spring < t.base + minPier) return false;
        return true;
    }

    // ---- Arch geometry -------------------------------------------------------------------------

    /**
     * Height of the intrados above the springing line at {@code dx} from the arch centre, for a
     * half-span {@code a} and a concentric offset {@code o} (positive: a larger, outer order).
     * Negative where the column is outside the arch.
     */
    double rise(double dx, double a, double o) {
        if (round) {
            double q = (a + o) * (a + o) - dx * dx;
            return q < 0 ? -1 : Math.sqrt(q);
        }
        if (form == BridgeArch.FOUR_CENTRED) {
            double r1 = 0.45 * a, r2 = 2.0 * a, th = Math.toRadians(50), cs = Math.cos(th), sn = Math.sin(th);
            double c1 = a - r1;
            if (dx >= c1 + (r1 + o) * cs) {
                double q = (r1 + o) * (r1 + o) - (dx - c1) * (dx - c1);
                return q < 0 ? -1 : Math.sqrt(q);
            }
            double c2x = c1 - (r2 - r1) * cs, c2y = -(r2 - r1) * sn;
            double q = (r2 + o) * (r2 + o) - (dx - c2x) * (dx - c2x);
            return q < 0 ? -1 : c2y + Math.sqrt(q);
        }
        // Two-centred: each side is struck from a centre (k-1) half-spans beyond the far springer.
        double k = switch (form) {
            case LANCET -> 3.0;
            case DROP -> 1.4;
            default -> 2.0;
        };
        double e = (k - 1) * a, rad = k * a + o, q = rad * rad - (dx + e) * (dx + e);
        return q < 0 ? -1 : Math.sqrt(q);
    }

    /** Whether cell (x, y) is inside arch {@code ar}'s opening, for a slice with order offset {@code o}. */
    private boolean open(Arch ar, Tier t, int x, int y, int o) {
        if (y < t.base) return false;
        double dx = Math.abs(x - ar.xc());
        // Ribs spring from the impost: below it every slice keeps the plain jamb.
        int jamb = y < ar.spring ? Math.max(o, 0) : o;
        if (dx >= ar.a() + jamb) return false;
        if (y < ar.spring) return true;
        if (y > t.crown + Math.max(o, 0)) return false;
        return y - ar.spring + 0.5 <= rise(dx, ar.a(), o);
    }

    /** Order offset for slice z: faces one larger where there is room, ribs one smaller. */
    private int order(Tier t, Arch ar, int z) {
        // A larger order is cut out of the piers beside it: a slender one would be gone, and the arches left hanging.
        boolean slender = t.piers.stream().anyMatch(pier -> pier[1] - pier[0] < 2);
        if (z == z0 || z == z1) return t.top - t.crown >= 4 && !slender ? 1 : 0;
        if (round) return 0;
        int d = Math.min(z - z0, z1 - z);
        return ar.width() >= 7 && d >= 2 && (d - 2) % 3 == 0 ? -1 : 0;
    }

    // ---- Building ------------------------------------------------------------------------------

    private void stone(int x, int y, int z, boolean trim) {
        m.set(x, y, z, (trim ? s.trim : wall).block(seed, x, y, z, 0));
    }

    private void build() {
        for (Tier t : tiers) arcade(t);
        if (round) buttresses();
        else cutwaters();
        Tier top = tiers.get(tiers.size() - 1);
        deck();
        broadPiers();
        for (Tier t : tiers) if (t.gallery) gallery(t);
        deckFeatures(top);
    }

    private void arcade(Tier t) {
        boolean bottom = t == tiers.get(0);
        for (int x = 0; x < l; x++) for (int z = z0; z <= z1; z++) for (int y = t.base; y < t.top; y++) {
            boolean plinth = bottom && y == t.base;
            m.set(x, y, z, (plinth ? s.plinth : wall).block(seed, x, y, z, 0));
        }
        // The ledge under a gallery or the deck reads as a dressed course.
        for (int x = 0; x < l; x++) for (int z = z0; z <= z1; z++) stone(x, t.top - 1, z, true);
        for (Arch ar : t.arches) for (int z = z0; z <= z1; z++) {
            int o = order(t, ar, z);
            boolean dressed = o != 0 || z == z0 || z == z1;
            int xa = ar.x0 - 2, xb = ar.x1 + 2;
            for (int x = xa; x <= xb; x++) for (int y = t.base; y <= t.crown + 1; y++)
                if (open(ar, t, x, y, o)) m.clear(x, y, z);
            // Voussoirs: the solid band one block round the opening, in dressed stone on the
            // faces and ribs; smoothed with upturned stairs wherever the intrados steps.
            for (int x = xa; x <= xb; x++) for (int y = ar.spring; y <= t.crown + 2 && y < t.top - 1; y++) {
                if (x < 0 || x >= l || open(ar, t, x, y, o)) continue;
                boolean ring = false;
                for (int dx = -1; dx <= 1 && !ring; dx++) for (int dy = -1; dy <= 1; dy++)
                    if (open(ar, t, x + dx, y + dy, o)) { ring = true; break; }
                if (!ring) continue;
                int side = x > ar.xc() ? 1 : -1;
                boolean step = open(ar, t, x, y - 1, o) && open(ar, t, x - side, y, o);
                Style.Mix mix = dressed ? s.trim : wall;
                if (step) m.stairs(x, y, z, s.trim.stairs(seed, x, y, z, 0), side > 0 ? "east" : "west", true);
                else m.set(x, y, z, mix.block(seed, x, y, z, 0));
            }
        }
        // String course at each ledge.
        if (t.top < 0) for (int x = 0; x < l; x++) {
            m.stairs(x, t.top - 1, z0 - 1, s.trim.stairs(seed, x, t.top - 1, z0 - 1, 0), "south", true);
            m.stairs(x, t.top - 1, z1 + 1, s.trim.stairs(seed, x, t.top - 1, z1 + 1, 0), "north", true);
        }
    }

    /** Rows of a cutwater's triangular plan, k = 1..depth out from the face. */
    private int depth(int[] pier) { return (pier[1] - pier[0] + 2) / 2; }

    /** Where the deck feature sits on a main pier: refuges need room for a recess. */
    private Cutwaters feature(int[] pier) {
        if (cut == Cutwaters.REFUGES && pier[1] - pier[0] + 1 < 5) return Cutwaters.PINNACLES;
        return cut;
    }

    private void cutwaters() {
        Tier bottom = tiers.get(0);
        boolean single = tiers.size() == 1;
        for (int[] pier : bottom.piers) {
            int dep = depth(pier);
            Cutwaters f = feature(pier);
            int springLow = Integer.MAX_VALUE;
            for (Arch a : bottom.arches) if (a.x1 + 1 == pier[0] || a.x0 - 1 == pier[1]) springLow = Math.min(springLow, a.spring);
            // A cutwater runs to the deck under a refuge or pinnacle; otherwise it is weathered off.
            int full = single && f != Cutwaters.CAPPED ? -2 : Math.min(springLow + 1, bottom.top - 2 - dep);
            for (int side : new int[]{-1, 1}) cutwater(pier, side < 0 ? z0 : z1, side, dep, full, full != -2);
        }
    }

    /** A pointed pier end {@code dep} rows out from the face at {@code zFace}, up to {@code full} and weathered off above it if {@code capped}. */
    private void cutwater(int[] pier, int zFace, int side, int dep, int full, boolean capped) {
        for (int k = 1; k <= dep; k++) for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++) for (int y = -h; y <= full; y++) {
            int zz = zFace + side * k;
            m.set(x, y, zz, (y == -h ? s.plinth : wall).block(seed, x, y, zz, 0));
        }
        if (!capped) return;
        // Stepped weathering: each course drops the outermost row to a stair.
        for (int j = 1; j <= dep; j++) for (int k = 1; k <= dep - j + 1; k++) {
            int y = full + j, zz = zFace + side * k;
            for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++) {
                if (k == dep - j + 1) m.stairs(x, y, zz, s.trim.stairs(seed, x, y, zz, 0), side < 0 ? "south" : "north", false);
                else stone(x, y, zz, true);
            }
        }
    }

    /**
     * The viaduct's piers: dressed imposts where the arches spring, and a flat buttress up each face to the cornice,
     * a row deeper below the springing and, on a tall pier, deeper again at the foot.
     */
    private void buttresses() {
        Tier t = tiers.get(0);
        List<int[]> piers = new ArrayList<>(t.piers);
        piers.add(new int[]{0, abut - 1});
        piers.add(new int[]{l - abut, l - 1});
        int spring = t.crown;
        for (Arch a : t.arches) spring = Math.min(spring, a.spring);
        int low = -h + (spring + h) * 2 / 5;
        for (int[] pier : piers) {
            for (int x = pier[0]; x <= pier[1]; x++) for (int side : new int[]{-1, 1}) {
                int z = side < 0 ? z0 : z1;
                String back = side < 0 ? "south" : "north";
                for (int y = -h; y <= -2; y++) m.set(x, y, z + side, (y == -h ? s.plinth : y == spring - 1 ? s.trim : wall).block(seed, x, y, z + side, 0));
                int tall = spring + h >= 8 ? 3 : 2;
                for (int k = 2; k <= tall; k++) {
                    int top = k == 2 ? spring - 2 : low;
                    if (top <= -h) continue;
                    for (int y = -h; y < top; y++) m.set(x, y, z + k * side, (y == -h ? s.plinth : wall).block(seed, x, y, z + k * side, 0));
                    m.stairs(x, top, z + k * side, s.trim.stairs(seed, x, top, z + k * side, 0), back, false);
                }
            }
            for (int x = pier[0]; x <= pier[1]; x++) for (int z = z0; z <= z1; z++) if (!m.air(x, spring - 1, z)) stone(x, spring - 1, z, true);
        }
        // Along the span too, a tall pier is broader at the foot.
        if (spring + h >= 8) for (int[] pier : t.piers) for (int z = z0 - 2; z <= z1 + 2; z++) for (int end : new int[]{-1, 1}) {
            int x = end < 0 ? pier[0] - 1 : pier[1] + 1;
            for (int y = -h; y < low; y++) m.set(x, y, z, (y == -h ? s.plinth : wall).block(seed, x, y, z, 0));
            m.stairs(x, low, z, s.trim.stairs(seed, x, low, z, 0), end < 0 ? "east" : "west", false);
        }
    }

    /** What carries a building stands on the river bed too: the pier comes out past the bridge's faces by as much as the building does. */
    private void broadPiers() {
        boolean houses = buildings == Params.BridgeBuildings.HOUSES;
        int out = houses ? BridgeHouses.overhang(w) - 1 : 1;
        for (int[] b : broad) for (int side : new int[]{-1, 1}) {
            int face = side < 0 ? z0 : z1;
            for (int k = 1; k <= out; k++) for (int x = b[0]; x <= b[1]; x++) for (int y = -h; y <= (houses ? -3 : -1); y++) {
                boolean edge = x == b[0] || x == b[1];
                int z = face + side * k;
                m.set(x, y, z, (y == -h ? s.plinth : edge ? s.trim : wall).block(seed, x, y, z, 0));
            }
            if (houses) cutwater(b, face + side * out, side, (b[1] - b[0] + 2) / 2, Math.max(-h, -4 - (b[1] - b[0] + 2) / 2), true);
        }
    }

    private boolean footway(int z) {
        if (!walk.footways() || w < 9) return false;
        int fw = w >= 13 ? 2 : 1;
        return z > z0 && z < z1 && (z <= z0 + fw || z >= z1 - fw);
    }

    /**
     * Flush dressed rows in the carriageway: a kerb inside each parapet where there is no raised
     * footway, and a centre strip on an odd carriageway seven or more wide.
     */
    private boolean dressedStrip(int z) {
        if (z <= z0 || z >= z1 || footway(z)) return false;
        boolean kerb = !walk.footways() || w < 9;
        if (kerb && w >= 5 && (z == z0 + 1 || z == z1 - 1)) return true;
        return w >= 7 && w % 2 == 1 && z == z0 + w / 2;
    }

    private void deck() {
        for (int x = -1; x <= l; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = z == z0 || z == z1 || footway(z) || x < 0 || x >= l || dressedStrip(z);
            m.set(x, -1, z, (edge ? s.trim : s.plinth).block(seed, x, -1, z, 0));
        }
        // Half-block terraces: slabs on the carriageway, a half-block kerb on footways.
        for (int x = -1; x <= l; x++) {
            boolean odd = Math.floorMod(halfRise(x), 2) == 1;
            for (int z = z0 + 1; z < z1; z++) {
                if (footway(z)) {
                    if (odd) stone(x, 0, z, true);
                    else m.slab(x, 0, z, s.trim.slab(seed, x, 0, z, 0), false);
                } else if (odd) m.slab(x, 0, z, (dressedStrip(z) ? s.trim : s.plinth).slab(seed, x, 0, z, 0), false);
            }
        }
        for (int x = -1; x <= l; x++) for (int z : new int[]{z0, z1}) parapet(x, z);
        // Cornice under the parapets.
        for (int x = 0; x < l; x++) {
            m.stairs(x, -1, z0 - 1, s.trim.stairs(seed, x, -1, z0 - 1, 0), "south", true);
            m.stairs(x, -1, z1 + 1, s.trim.stairs(seed, x, -1, z1 + 1, 0), "north", true);
        }
        // End piers, the lamp set straight on the cap (no shaft between).
        for (int x : new int[]{-1, l}) for (int z : new int[]{z0, z1}) {
            stone(x, 0, z, true); stone(x, 1, z, true);
            m.set(x, 2, z, "minecraft:lantern", "hanging", "false");
        }
        // Abutment ends are dressed to ground.
        for (int x : new int[]{0, l - 1}) for (int z = z0; z <= z1; z++)
            for (int y = -h; y < -1; y++) if (!m.air(x, y, z)) stone(x, y, z, y == -h || z == z0 || z == z1);
        abutmentFaces();
    }

    /**
     * The landing faces under the deck: a battered course at the foot and, where the face is
     * broad and tall enough, a pointed blind panel recessed one block between dressed margins.
     */
    private void abutmentFaces() {
        boolean galleries = tiers.stream().anyMatch(t -> t.gallery);
        for (int end : new int[]{-1, 1}) {
            int face = end < 0 ? 0 : l - 1, out = face + end;
            String back = end < 0 ? "east" : "west";
            for (int z = z0; z <= z1; z++)
                if (!m.air(face, -h, z)) m.stairs(out, -h, z, s.trim.stairs(seed, out, -h, z, 0), back, false);
            int pw = w - 4, lo = -h + 2, hi = -3;
            if (galleries || pw < 3 || hi - lo < pw / 2 + 3) continue;
            int za = z0 + 2, zb = z1 - 2;
            // Full width to the springing, then each course narrows by one a side under
            // upturned stairs, closing in a point (odd widths) or a two-wide head (even).
            int steps = (pw - 1) / 2, spring = hi - steps;
            for (int y = lo; y <= hi; y++) {
                int in = Math.max(0, y - spring + 1);
                if (za + in > zb - in) break;
                for (int z = za + in; z <= zb - in; z++) {
                    m.clear(face, y, z);
                    stone(face + (end < 0 ? 1 : -1), y, z, false);
                }
                if (in > 0) {
                    m.stairs(face, y, za + in - 1, s.trim.stairs(seed, face, y, za + in - 1, 0), "north", true);
                    m.stairs(face, y, zb - in + 1, s.trim.stairs(seed, face, y, zb - in + 1, 0), "south", true);
                }
            }
            // A dressed sill under the panel.
            for (int z = za; z <= zb; z++) stone(face, lo - 1, z, true);
        }
    }

    /** Distance in from the nearer landing post, so patterns mirror about mid-span. */
    private int fromEnd(int x) { return Math.min(x + 1, l - x); }

    private void parapet(int x, int z) {
        int e = fromEnd(x);
        boolean firstHalf = x + 1 < l - x;
        switch (parapet) {
            case SOLID -> {
                stone(x, 0, z, false);
                m.slab(x, 1, z, s.trim.slab(seed, x, 1, z, 0), false);
            }
            case PIERCED -> {
                // An arcaded course over a solid kerb: pier, upturned stair, open light, upturned
                // stair. The stairs' backs bear on the piers, so each light is a stepped arch two
                // wide at the sill and one wide at the head, too low to climb through.
                stone(x, 0, z, false);
                int r = e % 4;
                if (r == 0) stone(x, 1, z, true);
                else if (r != 2) {
                    boolean towardEnd = r == 1;
                    String face = towardEnd == firstHalf ? "west" : "east";
                    m.stairs(x, 1, z, s.trim.stairs(seed, x, 1, z, 0), face, true);
                }
                m.slab(x, 2, z, s.trim.slab(seed, x, 2, z, 0), false);
            }
            case BATTLEMENTED -> {
                stone(x, 0, z, false);
                if (e % 3 != 2) {
                    stone(x, 1, z, false);
                    m.slab(x, 2, z, s.trim.slab(seed, x, 2, z, 0), false);
                } else m.slab(x, 1, z, s.trim.slab(seed, x, 1, z, 0), false);
            }
        }
    }

    /** Refuges or pinnacles at the deck over each main pier. */
    private void deckFeatures(Tier top) {
        boolean single = tiers.size() == 1;
        Tier bottom = tiers.get(0);
        for (int[] pier : bottom.piers) {
            Cutwaters f = feature(pier);
            if (round) for (int z : new int[]{z0, z1}) {
                // A pedestal in the parapet over each pier, a lamp on every one.
                int mid = (pier[0] + pier[1]) / 2;
                for (int x = pier[0]; x <= pier[1]; x++) {
                    stone(x, -1, z + (z == z0 ? -1 : 1), true);
                    stone(x, 1, z, true);
                }
                stone(mid, 0, z, true);
                m.set(mid, 2, z, "minecraft:lantern", "hanging", "false");
            }
            if (f == Cutwaters.CAPPED) continue;
            int dep = depth(pier), mid = (pier[0] + pier[1]) / 2;
            for (int side : new int[]{-1, 1}) {
                int zFace = side < 0 ? z0 : z1;
                String out = side < 0 ? "north" : "south", in = side < 0 ? "south" : "north";
                if (!single) {
                    // Above the lowest tier a buttress strip climbs each face to the deck, and
                    // the projection is corbelled out from it.
                    for (int y = bottom.top; y <= -2; y++)
                        for (int x = pier[0] + 1; x <= pier[1] - 1; x++) stone(x, y, zFace + side, false);
                    for (int k = 2; k <= dep; k++) {
                        int zz = zFace + side * k;
                        for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++)
                            m.stairs(x, -2, zz, s.trim.stairs(seed, x, -2, zz, 0), in, true);
                    }
                }
                for (int k = 1; k <= dep; k++) {
                    int zz = zFace + side * k;
                    for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++) stone(x, -1, zz, true);
                }
                if (f == Cutwaters.REFUGES) {
                    // A pointed refuge: open the parapet and wall round the projection's edge.
                    for (int x = pier[0] + 1; x <= pier[1] - 1; x++) {
                        m.clear(x, 0, zFace); m.clear(x, 1, zFace); m.clear(x, 2, zFace);
                        if (Math.floorMod(halfRise(x), 2) == 1) m.slab(x, 0, zFace, s.plinth.slab(seed, x, 0, zFace, 0), false);
                    }
                    for (int k = 1; k <= dep; k++) {
                        int zz = zFace + side * k;
                        for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++) {
                            boolean inside = k == 1 && x > pier[0] && x < pier[1];
                            if (inside) {
                                if (Math.floorMod(halfRise(x), 2) == 1) m.slab(x, 0, zz, s.plinth.slab(seed, x, 0, zz, 0), false);
                                continue;
                            }
                            // Refuge walls rise to the parapet's own coping height.
                            int cap = parapet == BridgeParapet.SOLID ? 1 : 2;
                            for (int y = 0; y < cap; y++) stone(x, y, zz, false);
                            m.slab(x, cap, zz, s.trim.slab(seed, x, cap, zz, 0), false);
                        }
                    }
                    int tip = zFace + side * dep;
                    m.set(mid, parapet == BridgeParapet.SOLID ? 2 : 3, tip, "minecraft:lantern", "hanging", "false");
                } else {
                    // A pinnacle: a stepped pedestal and a slender shaft over the cutwater point.
                    for (int k = 1; k <= dep; k++) {
                        int zz = zFace + side * k;
                        for (int x = pier[0] + k - 1; x <= pier[1] - k + 1; x++) {
                            boolean centre = x == mid && k <= 2;
                            if (centre) stone(x, 0, zz, true);
                            else m.stairs(x, 0, zz, s.trim.stairs(seed, x, 0, zz, 0), in, false);
                        }
                    }
                    int zz = zFace + side;
                    stone(mid, 1, zz, true);
                    stone(mid, 2, zz, true);
                    m.set(mid, 3, zz, s.trim.wall(seed, mid, 3, zz, 0));
                    m.set(mid, 4, zz, "minecraft:lantern", "hanging", "false");
                }
            }
        }
    }

    /** A walk along the top of tier {@code t}, through the piers of the tier above. */
    private void gallery(Tier t) {
        int g = t.top;
        Tier above = tiers.get(tiers.indexOf(t) + 1);
        List<int[]> tunnels = new ArrayList<>(above.piers);
        if (above.arches.isEmpty()) tunnels.add(new int[]{1, l - 2});
        else {
            tunnels.add(new int[]{1, above.arches.getFirst().x0 - 1});
            tunnels.add(new int[]{above.arches.getLast().x1 + 1, l - 2});
        }
        for (int[] r : tunnels) for (int x = r[0]; x <= r[1]; x++) for (int z = z0 + 1; z < z1; z++) {
            // Four courses: a half-block terrace still leaves two clear blocks under the corner stairs.
            for (int y = g; y <= g + 3; y++) m.clear(x, y, z);
            if (w > 5 && (z == z0 + 1 || z == z1 - 1))
                m.stairs(x, g + 3, z, s.trim.stairs(seed, x, g + 3, z, 0), z == z0 + 1 ? "north" : "south", true);
        }
        for (int[] r : tunnels) if (r[1] - r[0] >= 2) {
            // A lamp under the crown of every passage through a pier.
            m.set((r[0] + r[1]) / 2, g + 3, z0 + w / 2, "minecraft:lantern", "hanging", "true");
        }
        if (p.bool(Params.FURNISHINGS)) watch(t, tunnels);
        for (int x = 1; x <= l - 2; x++) {
            boolean odd = Math.floorMod(halfRise(x), 2) == 1;
            for (int z = z0 + 1; z < z1; z++) if (odd && m.air(x, g, z)) m.slab(x, g, z, s.trim.slab(seed, x, g, z, 0), false);
            for (int z : new int[]{z0, z1}) if (m.air(x, g, z)) {
                stone(x, g, z, false);
                m.slab(x, g + 1, z, s.trim.slab(seed, x, g + 1, z, 0), false);
            }
        }
    }

    /** What the watch keeps along a gallery: stores in the lee of the main piers on turn about sides, each walk starting on its own. */
    private void watch(Tier t, List<int[]> tunnels) {
        int k = tiers.indexOf(t);
        for (int[] r : tunnels) {
            if (r[1] - r[0] < 2 || w < 7 || r[0] == 1 || r[1] == l - 2) continue;
            k++;
            int z = k % 2 == 0 ? z0 + 1 : z1 - 1, in = k % 2 == 0 ? 1 : -1, mid = (r[0] + r[1]) / 2;
            for (int x = mid - 1; x <= mid + 1; x++) {
                int y = t.top + Math.floorMod(halfRise(x), 2);
                if (y > t.top) stone(x, t.top, z, true);
                switch (k % 3) {
                    case 0 -> m.set(x, y, z, "minecraft:barrel", "facing", "up");
                    case 1 -> m.stairs(x, y, z, s.timberStairs, in > 0 ? "north" : "south", false);
                    default -> m.set(x, y, z, x == mid ? "minecraft:fletching_table" : s.lining);
                }
            }
            if (k % 3 == 0) m.set(mid, t.top + Math.floorMod(halfRise(mid), 2) + 1, z, "minecraft:barrel", "facing", "up");
        }
    }

    // ---- Stair turrets -------------------------------------------------------------------------

    /** Ring cells round the newel, clockwise, starting at the bridge-side corner (canonical frame, bridge at -v). */
    private static final int[][] RING = {{-1, -1}, {0, -1}, {1, -1}, {1, 0}, {1, 1}, {0, 1}, {-1, 1}, {-1, 0}};

    /**
     * Spiral stairs at both ends on the downstream face. They are built after the bridge is turned,
     * square to the world grid, so the one-wide ring survives every heading; a short passage runs
     * from the ring through the turret wall and the bridge face to each walk.
     */
    private void turrets(Mason world, int heading, List<BridgeTower> towers) {
        double a = Math.floorMod(heading, 16) * Math.PI / 8, c = Math.cos(a), sn = Math.sin(a);
        List<Landing> walks = new ArrayList<>();
        for (Tier t : tiers) if (t.gallery) walks.add(new Landing(t.top, true));
        walks.add(new Landing(0, true));
        if (walks.size() > 1) for (int xc : new int[]{2, l - 3}) turret(world, c, sn, xc, xc, 3, 1, z1, walks);
        // A gate tower has one on either flank, its own way up and a second for whoever comes round behind.
        for (BridgeTower t : towers) for (int side : new int[]{-1, 1}) {
            // Off the grid its doors slant away from it: it stands where most of them still open inside the tower.
            int face = side < 0 ? z0 - 1 : z1 + 1, best = t.middle(), most = -1;
            for (int k : new int[]{0, -1, 1, -2, 2, -3, 3}) {
                int open = 0;
                for (Passage way : ways(c, sn, t.middle() + k, t.middle(), t.reach(), side, face)) if (way != null) open++;
                if (open > most) { most = open; best = t.middle() + k; }
            }
            turret(world, c, sn, best, t.middle(), t.reach(), side, face, t.landings(walks));
        }
    }

    /** A floor a turret stair opens on: level, or climbing with the bridge. */
    record Landing(int y, boolean graded) {}

    private int half(Landing at, int x) { return 2 * at.y + (at.graded ? halfRise(x) : 0); }

    private record Passage(List<int[]> cells, int lx) {}

    private Passage passage(int[] from, int[] d, double c, double sn, int to, int reach, int side) {
        List<int[]> cells = new ArrayList<>();
        int x = from[0], z = from[1];
        for (int step = 0; step < 8; step++) {
            x += d[0]; z += d[1];
            int lx = (int) Math.floor(c * x + sn * z + 0.5), lz = (int) Math.floor(-sn * x + c * z + 0.5);
            if (side > 0 ? lz <= z1 - 1 : lz >= z0 + 1) return Math.abs(lx - to) <= reach ? new Passage(cells, lx) : null;
            cells.add(new int[]{x, z, lz});
        }
        return null;
    }

    /** Where a turret stands: its middle, the way to the bridge, and its ring of steps in world cells. */
    private record Foot(int cx, int cz, int[] d, int[][] ring) {}

    private Foot foot(double c, double sn, int xc, int side, int face) {
        int zl = face + 3 * side;
        int cx = (int) Math.round(c * xc - sn * zl), cz = (int) Math.round(sn * xc + c * zl);
        // The bridge lies toward local -z (+z for a turret on the near side): snap that to a grid axis and turn the ring to face it.
        double nx = side * sn, nz = -side * c;
        int[] d = Math.abs(nx) > Math.abs(nz) + 1e-9 ? new int[]{(int) Math.signum(nx), 0} : new int[]{0, (int) Math.signum(nz)};
        int q = d[1] == -1 ? 0 : d[0] == 1 ? 1 : d[1] == 1 ? 2 : 3;
        int[][] ring = new int[8][];
        for (int i = 0; i < 8; i++) {
            int u = RING[i][0], v = RING[i][1];
            for (int k = 0; k < q; k++) { int nu = -v; v = u; u = nu; }
            ring[i] = new int[]{cx + u, cz + v};
        }
        return new Foot(cx, cz, d, ring);
    }

    private Passage[] ways(double c, double sn, int xc, int to, int reach, int side, int face) {
        Foot at = foot(c, sn, xc, side, face);
        Passage[] ways = new Passage[3];
        for (int i = 0; i < 3; i++) ways[i] = passage(at.ring[i], at.d, c, sn, to, reach, side);
        return ways;
    }

    /** @param to doors open within {@code reach} of this column of the bridge */
    private void turret(Mason world, double c, double sn, int xc, int to, int reach, int side, int face, List<Landing> levels) {
        Foot at = foot(c, sn, xc, side, face);
        int cx = at.cx, cz = at.cz;
        int[] d = at.d;
        int[][] ring = at.ring;
        Passage[] ways = ways(c, sn, xc, to, reach, side, face);
        int[][] target = new int[levels.size()][3];
        for (int li = 0; li < levels.size(); li++) for (int i = 0; i < 3; i++)
            target[li][i] = ways[i] == null ? Integer.MIN_VALUE : half(levels.get(li), ways[i].lx);
        int start = ways[1] != null ? 1 : ways[0] != null ? 0 : 2;
        if (ways[start] == null) return;
        int base = Integer.MAX_VALUE;
        for (int x = xc - 3; x <= xc + 3; x++) base = Math.min(base, -h + deckBase(x));
        // Walk the ring: one half-block per cell, with evenly spread flat cells so each door
        // lands on a bridge-side cell. At least 6 half-blocks per turn keeps full headroom.
        List<int[]> path = new ArrayList<>();
        List<int[]> doors = new ArrayList<>();
        int idx = start, hh = target[0][start];
        path.add(new int[]{idx, hh});
        doors.add(new int[]{idx, hh});
        for (int li = 1; li < levels.size(); li++) {
            int[] chosen = null;
            for (int mm = 1; mm < 400 && chosen == null; mm++) {
                int ni = (idx + mm) % 8;
                if (ni > 2 || ways[ni] == null) continue;
                int tg = target[li][ni];
                for (int r : new int[]{tg - hh, tg - hh - 1, tg - hh + 1})
                    if (r >= 0 && r <= mm && 4 * (mm - r) <= mm) { chosen = new int[]{mm, r, tg}; break; }
            }
            if (chosen == null) throw new IllegalStateException("no stair fit");
            int mm = chosen[0], r = chosen[1];
            for (int j = 1; j <= mm; j++) path.add(new int[]{(idx + j) % 8, hh + (int) Math.floor(j * (double) r / mm)});
            idx = (idx + mm) % 8;
            hh += r;
            doors.add(new int[]{idx, chosen[2]});
        }
        int roof = Math.floorDiv(Math.max(hh, doors.getLast()[1]), 2) + 3;
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++)
            for (int y = base; y <= roof + 4; y++) world.clear(x, y, z);
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
            boolean wall = Math.abs(x - cx) == 2 || Math.abs(z - cz) == 2, newel = x == cx && z == cz;
            if (!wall && !newel) continue;
            boolean corner = Math.abs(x - cx) == 2 && Math.abs(z - cz) == 2;
            for (int y = base; y <= roof; y++)
                world.set(x, y, z, (y == base ? s.plinth : corner || newel ? s.trim : this.wall).block(seed, x, y, z, 0));
        }
        // The stair's floors show outside as dressed courses, and a corbelled one carries the cap.
        for (int x = cx - 2; x <= cx + 2; x++) for (int z = cz - 2; z <= cz + 2; z++) {
            if (Math.abs(x - cx) != 2 && Math.abs(z - cz) != 2) continue;
            for (int[] door : doors) world.set(x, Math.floorDiv(door[1], 2) - 1, z, s.trim.block(seed, x, Math.floorDiv(door[1], 2) - 1, z, 0));
            world.set(x, roof, z, s.trim.block(seed, x, roof, z, 0));
        }
        boolean[] seen = new boolean[8];
        for (int[] step : path) {
            int[] on = ring[step[0]];
            int hs = step[1], y = Math.floorDiv(hs, 2);
            boolean odd = Math.floorMod(hs, 2) == 1;
            if (!seen[step[0]]) {
                seen[step[0]] = true;
                for (int yy = base; yy <= (odd ? y - 1 : y - 2); yy++) world.set(on[0], yy, on[1], wall.block(seed, on[0], yy, on[1], 0));
            }
            if (odd) world.slab(on[0], y, on[1], s.trim.slab(seed, on[0], y, on[1], 0), false);
            else world.slab(on[0], y - 1, on[1], s.trim.slab(seed, on[0], y - 1, on[1], 0), true);
        }
        // A lamp in the newel at every turn or so: the stair winds round it, and it needs no room of its own.
        for (int y = Math.floorDiv(target[0][start], 2) + 2; y < roof - 1; y += 5) world.set(cx, y, cz, "minecraft:lantern", "hanging", "false");
        // Ceiling, then a stepped pyramid cap in the roof stone with a finial: alike on every face.
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) world.set(x, roof, z, s.trim.block(seed, x, roof, z, 0));
        for (int ringN = 2; ringN >= 1; ringN--) {
            int y = roof + 3 - ringN;
            for (int x = cx - ringN; x <= cx + ringN; x++) for (int z = cz - ringN; z <= cz + ringN; z++) {
                int dx = x - cx, dz = z - cz;
                if (Math.max(Math.abs(dx), Math.abs(dz)) == ringN) {
                    String facing = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "west" : "east") : (dz > 0 ? "north" : "south");
                    world.stairs(x, y, z, s.roof.stairs(seed, x, y, z, 0), facing, false);
                } else world.set(x, y, z, s.roof.block(seed, x, y, z, 0));
            }
        }
        world.set(cx, roof + 3, cz, s.trim.wall(seed, cx, roof + 3, cz, 0));
        // Slits on the three faces away from the bridge, one per turn of the stair.
        for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            if (o[0] == d[0] && o[1] == d[1]) continue;
            for (int y = base + 3; y < roof - 1; y += 5) {
                world.clear(cx + 2 * o[0], y, cz + 2 * o[1]);
                world.clear(cx + 2 * o[0], y + 1, cz + 2 * o[1]);
            }
        }
        // Doors: through the turret wall and the bridge face, floored at the walk they serve.
        for (int[] door : doors) {
            Passage pw = ways[door[0]];
            int hs = door[1], y = Math.floorDiv(hs, 2);
            boolean odd = Math.floorMod(hs, 2) == 1;
            for (int[] cell : pw.cells) {
                int x = cell[0], z = cell[1];
                if (odd) world.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), false);
                else world.set(x, y - 1, z, s.trim.block(seed, x, y - 1, z, 0));
                for (int yy = odd ? y + 1 : y; yy <= y + 3; yy++) world.clear(x, yy, z);
                boolean outside = Math.abs(x - cx) > 2 || Math.abs(z - cz) > 2;
                if (outside && (side > 0 ? cell[2] > face : cell[2] < face)) {
                    // Bridging a gap between the turret and a turned face: wall it in.
                    for (int jamb : new int[]{-1, 1}) for (int yy = y; yy <= y + 3; yy++) {
                        int sx = x + jamb * d[1], sz = z + jamb * d[0];
                        if (world.air(sx, yy, sz)) world.set(sx, yy, sz, wall.block(seed, sx, yy, sz, 0));
                    }
                    if (world.air(x, y + 4, z)) world.set(x, y + 4, z, s.trim.block(seed, x, y + 4, z, 0));
                }
            }
        }
    }
}
