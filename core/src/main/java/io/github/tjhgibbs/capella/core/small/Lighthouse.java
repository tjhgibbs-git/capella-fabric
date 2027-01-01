package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.HashSet;
import java.util.Set;

/**
 * A lighthouse: a round tower that sweeps in from a broad foot to a corbelled gallery, a glazed lantern under a dome, and
 * the keeper's house against its south side. A stair winds up a square shaft in the masonry, past a room on every floor cut
 * into the wall as far as its thickness allows, to the watch room, and a ladder goes on to the lamp.
 * Two others share its stair: an eight-sided one of boards on a stone storey, and a pharos after the ancients, a square, an
 * eight-sided and a round stage of sandstone with an open fire on top.
 * The west threshold is the origin, with the floor immediately below.
 */
public final class Lighthouse {
    private static final String IRON = "deepslate_tile";

    /** What each kind is dressed in: names of a full block, or of a family with stairs, slabs and walls. */
    private record Dress(String core, String floor, String frame, String hood, String porch, String porchRoof, String slab, String deck, String corbel, String rail, String post) {
    }

    private static final Dress PAINTED = new Dress("stone_bricks", "polished_andesite", "stone_bricks", "stone_brick", "stone_bricks", IRON, "stone_brick", "polished_deepslate", IRON, "iron_bars", IRON + "s");
    private static final Dress BOARDED = new Dress("cobblestone", "polished_andesite", "dark_oak_planks", "dark_oak", "cobblestone", "dark_oak", "cobblestone", "spruce_planks", "dark_oak", "iron_bars", "stripped_dark_oak_log");
    private static final Dress ANCIENT = new Dress("sandstone", "smooth_sandstone", "cut_sandstone", "smooth_sandstone", "cut_sandstone", "smooth_sandstone", "smooth_sandstone", "smooth_sandstone", "smooth_sandstone", "sandstone_wall", "cut_sandstone");

    private static final Style.Mix WHITE = new Style.Mix("whitewash", plain("white_concrete"), 1);

    private final BuildingParams p;
    private final Mason m;
    private final Style s;
    private final boolean timber, pharos;
    private final Dress d;
    private final double seed;
    private final Params.LighthousePaint paint;
    /** Half the clear shaft, and the tower's radius at its foot and under the gallery. */
    private final int in, foot, neck;
    /** The middle of the tower, and the standing level of the gallery. */
    private final int cx, deck;
    private final int[] floors;
    /** Where the square stage of a pharos ends, and where its eight-sided stage does. */
    private final int terrace, drum;
    private final boolean furnish, house;
    private final SquareStair stair;
    private final LighthouseRooms rooms;
    /** Radius of the lantern: a broad tower carries a larger lamp. */
    private final int lamp;
    /** Least radius at which the corners of the shaft are still behind the outer face. */
    private final double least;

    private Lighthouse(BuildingParams source) {
        p = source.copy();
        Params.clampSizes(p);
        seed = p.seed();
        m = new Mason(seed);
        timber = p.get(Params.TYPE) == Params.BuildingType.TIMBER_LIGHTHOUSE;
        pharos = p.get(Params.TYPE) == Params.BuildingType.PHAROS;
        s = Style.of(pharos ? Params.Stone.SANDSTONE : Params.Stone.LIMESTONE);
        d = timber ? BOARDED : pharos ? ANCIENT : PAINTED;
        paint = p.get(Params.LIGHTHOUSE_PAINT);
        furnish = p.bool(Params.FURNISHINGS);
        house = !pharos && p.bool(Params.KEEPERS_HOUSE);
        foot = p.integer(Params.WIDTH) / 2;
        in = foot >= 7 ? 3 : 2;
        neck = Math.max(in + 2, (int) Math.round(foot * (pharos ? 0.5 : 0.58)));
        cx = foot + 2;
        deck = p.integer(Params.HEIGHT);
        int top = deck - 5, n = Math.max(2, (int) Math.round(top / 6.0));
        floors = new int[n + 1];
        for (int i = 0; i <= n; i++) floors[i] = Math.round(i * top / (float) n);
        terrace = floors[Math.max(1, Math.round(n * 0.38f))];
        drum = floors[Math.max(1, Math.round(n * 0.8f))];
        stair = new SquareStair(m, s, cx, 0, in, floors);
        if (pharos) stair.of("minecraft:cut_sandstone", "minecraft:smooth_sandstone_stairs");
        else if (!timber) stair.of("minecraft:polished_andesite", "minecraft:polished_andesite_stairs");
        lamp = neck >= 6 ? 4 : 3;
        least = Math.hypot(in + 2, in) - 0.39;
        rooms = new LighthouseRooms(m, s, new LighthouseRooms.Shell() {
            @Override
            public boolean within(int dx, int dz, int y, double inset) {
                return plan(dx, dz, radius(y) - inset, y);
            }

            @Override
            public boolean face(int dx, int dz, int y) {
                return edge(dx, dz, radius(y), y);
            }
        }, timber ? new LighthouseRooms.Lining("spruce_planks", "pale_oak_planks", "spruce_planks", "bricks", "stripped_dark_oak_log", true, true)
                : pharos ? new LighthouseRooms.Lining("sandstone", "smooth_sandstone", "cut_sandstone", "cut_red_sandstone", "cut_sandstone", false, false)
                : new LighthouseRooms.Lining("stone_bricks", "white_concrete", "polished_andesite", "bricks", "stripped_spruce_log", true, false), stair, cx, in, floors, deck - 1);
    }

    public static Volume build(BuildingParams params, int turns) {
        Lighthouse l = new Lighthouse(params);
        l.raise();
        return l.m.toVolume(turns);
    }

    private static Style.Suite plain(String block) {
        return new Style.Suite("minecraft:" + block, null, null, null);
    }

    private void raise() {
        if (house) m.putAll(SmallHouses.keepersHouse(p, cx, neck, foot + 11, timber ? "pale_oak_planks" : "white_concrete", timber ? "dark_oak" : IRON));
        tower();
        plinth();
        for (int i = 0; i < floors.length; i++) {
            Set<Integer> kept = new HashSet<>();
            if (i == 0) kept.add(0);
            if (i == 0 && house) kept.add(1);
            // Timber walls are a frame and its boards; stone ones are left thick enough to stand, and for the niches of a pharos.
            rooms.open(i, timber ? 1 : pharos && floors[i] < terrace ? 3 : 2, kept);
        }
        for (int i = 0; i < floors.length; i++) rooms.line(i);
        stair.climb((i, y) -> {
        });
        if (pharos) ledges();
        else balcony();
        if (timber) weatherings();
        for (int i = 0; i < floors.length; i++) windows(i);
        gallery();
        lantern();
        pillar();
        if (pharos) {
            mouldings();
            shafts();
        }
        entrance();
        if (house) link();
        for (int i = 0; i < floors.length; i++) {
            if (furnish) rooms.furnish(i);
            else rooms.light(i);
        }
    }

    /** The lamp's pillar stands in the watch room, with the ladder up its side. */
    private void pillar() {
        int i = floors.length - 1;
        for (int h = floors[i]; h < deck; h++) {
            m.set(cx, h, 0, "polished_andesite");
            m.set(cx - 1, h, 0, "ladder", "facing", "west");
        }
        rooms.way(i, cx - 2, 0);
    }

    // ---- shape ----------------------------------------------------------------------------------

    private static boolean disc(int dx, int dz, double r) {
        return dx * dx + dz * dz <= (r + 0.4) * (r + 0.4);
    }

    /** In the disc, with some of the four cells beside it outside. */
    private static boolean rim(int dx, int dz, double r) {
        return disc(dx, dz, r) && !(disc(dx + 1, dz, r) && disc(dx - 1, dz, r) && disc(dx, dz + 1, r) && disc(dx, dz - 1, r));
    }

    private static boolean octagon(int dx, int dz, double r) {
        int a = Math.abs(dx), b = Math.abs(dz);
        return Math.max(a, b) <= r + 0.4 && (a + b) * 0.7071 <= r + 0.4;
    }

    /** Within {@code r} of the middle, in the plan the tower has at this height. */
    private boolean plan(int dx, int dz, double r, int y) {
        if (timber) return octagon(dx, dz, r);
        if (!pharos || y >= drum) return disc(dx, dz, r);
        return y < terrace ? Math.max(Math.abs(dx), Math.abs(dz)) <= r : octagon(dx, dz, r);
    }

    private boolean edge(int dx, int dz, double r, int y) {
        return plan(dx, dz, r, y) && !(plan(dx + 1, dz, r, y) && plan(dx - 1, dz, r, y) && plan(dx, dz + 1, r, y) && plan(dx, dz - 1, r, y));
    }

    /** Sweeps in quickly from the foot, then climbs almost straight; the boarded tower tapers evenly, and a pharos by stages. */
    private double radius(int y) {
        if (pharos) return y < terrace / 2 ? foot : y < terrace ? foot - 1 : y < drum ? middle() : Math.max(least, neck);
        double t = Math.max(0, Math.min(1, y / (double) (deck - 4)));
        return Math.max(least, neck + (foot - neck) * Math.pow(1 - t, timber ? 1 : 1.7));
    }

    /** Radius of the eight-sided stage of a pharos. */
    private int middle() {
        return Math.min(foot - 1, Math.max(neck + 1, (int) Math.round(foot * 0.68)));
    }

    private boolean shaft(int dx, int dz) {
        return Math.abs(dx) <= in && Math.abs(dz) <= in;
    }

    private static String inward(int dx, int dz) {
        return Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz);
    }

    /** How far the masonry reaches along an axis from the middle, {@code a} to one side. */
    private int reach(int y, int a) {
        int k = 0;
        while (plan(k + 1, a, radius(y), y)) k++;
        return k;
    }

    // ---- tower ----------------------------------------------------------------------------------

    private void skin(int x, int y, int z) {
        int dx = x - cx;
        if (timber) {
            int a = Math.abs(dx), b = Math.abs(z);
            boolean course = false;
            for (int i = 2; i < floors.length; i++) course |= y == floors[i] - 1;
            if (y < floors[1] - 1) m.set(x, y, z, Houses.FIELDSTONE.block(seed, x, y, z, 0));
            else if (y == floors[1] - 1 || course) m.set(x, y, z, "dark_oak_planks");
            // Posts up the eight corners, where two faces meet.
            else if (Math.abs(Math.max(a, b) - (a + b) * 0.7071) < 0.36) m.set(x, y, z, d.post);
            else m.set(x, y, z, "pale_oak_planks");
            return;
        }
        if (pharos) {
            boolean frieze = y == drum - 2 || y == deck - 5, quoin = y < terrace && Math.abs(dx) == foot && Math.abs(z) == foot;
            m.set(x, y, z, frieze ? "cut_red_sandstone" : quoin || y == terrace - 1 || y == drum - 1 || y == 0 || arris(dx, z, y) ? "cut_sandstone" : y % 4 == 3 ? "sandstone" : "smooth_sandstone");
            return;
        }
        // A granite foot, which the sea would otherwise scour the paint from.
        if (y <= FOOTING) {
            m.set(x, y, z, y == FOOTING ? "polished_andesite" : "stone_bricks");
            return;
        }
        if (paint == Params.LighthousePaint.STONE && string(y)) {
            m.set(x, y, z, "polished_andesite");
            return;
        }
        boolean mark = switch (paint) {
            case WHITE, STONE -> false;
            case RED_BANDS, BLACK_BANDS -> {
                int bands = Math.max(3, (int) Math.round(deck / 7.5)) | 1;
                yield (Math.min(bands - 1, y * bands / (deck - 3)) & 1) == 1;
            }
            case SPIRAL -> {
                double turn = Math.atan2(z, dx) / (2 * Math.PI) + y / 18.0;
                yield (turn * 2 % 1 + 1) % 1 < 0.5;
            }
        };
        if (paint == Params.LighthousePaint.STONE) m.set(x, y, z, s.wall.block(seed, x, y, z, 0));
        else if (mark) m.set(x, y, z, paint == Params.LighthousePaint.BLACK_BANDS ? "black_concrete" : "red_concrete");
        else m.set(x, y, z, WHITE.block(seed, x, y, z, 0));
    }

    private static final int FOOTING = 3;

    /** Bare stone is banded by a course of dressed stone under every second floor. */
    private boolean string(int y) {
        for (int i = 2; i < floors.length; i += 2) if (y == floors[i] - 1) return true;
        return false;
    }

    /** Where two faces of the eight-sided stage of a pharos meet. */
    private boolean arris(int dx, int dz, int y) {
        int a = Math.abs(dx), b = Math.abs(dz);
        return y >= terrace && y < drum && Math.abs(Math.max(a, b) - (a + b) * 0.7071) < 0.36;
    }

    private void tower() {
        for (int y = -1; y < deck - 1; y++) {
            double r = radius(Math.max(0, y));
            for (int dx = -foot; dx <= foot; dx++) for (int dz = -foot; dz <= foot; dz++) {
                if (!plan(dx, dz, r, y)) continue;
                int x = cx + dx;
                if (y < 0) m.set(x, y, dz, d.floor);
                else if (shaft(dx, dz)) m.clear(x, y, dz);
                // Rough stone behind the painted face.
                else if (edge(dx, dz, r, y) || edge(dx, dz, r - 1, y)) skin(x, y, dz);
                else m.set(x, y, dz, pharos && y == terrace - 1 ? "smooth_sandstone" : timber && y >= floors[1] - 1 ? "stripped_spruce_wood" : d.core);
            }
        }
        for (int i = 1; i < floors.length; i++)
            for (int dx = -in; dx <= in; dx++) for (int dz = -in; dz <= in; dz++) m.set(cx + dx, floors[i] - 1, dz, s.timber);
    }

    private void plinth() {
        for (int dx = -foot - 1; dx <= foot + 1; dx++) for (int dz = -foot - 1; dz <= foot + 1; dz++) {
            if (!plan(dx, dz, foot + 1, 0) || plan(dx, dz, radius(1), 1)) continue;
            m.setIfAir(cx + dx, 0, dz, d.porch);
            if (plan(dx, dz, foot, 1)) m.setIfAir(cx + dx, 1, dz, d.slab + "_slab", "type", "bottom");
        }
    }

    /**
     * A light beside the stair wherever it passes the middle of a side, so that the windows wind up the tower as the stair
     * does; one or two more in the wall of each room, and four in the watch room.
     */
    private void windows(int i) {
        boolean watch = i == floors.length - 1;
        int rooms = 0;
        for (int side = 0; side < 4; side++) {
            // Low in the watch room, to look out under the brackets of the gallery.
            if (watch) window(side, floors[i]);
            else {
                int tread = stair.treadAt(cx + LighthouseRooms.ux(side) * in, LighthouseRooms.uz(side) * in, floors[i] + 1);
                if (tread > floors[i] && tread < floors[i + 1]) window(side, tread + 1);
            }
        }
        if (!watch) for (int side : new int[]{0, 2, 1, 3})
            if (rooms < 2 && this.rooms.free(i, LighthouseRooms.ux(side) * in, LighthouseRooms.uz(side) * in) && window(side, floors[i] + 1)) rooms++;
        // No side is left blank for long, though it be a landing that is lit.
        for (int side = 0; side < 4 && !watch; side++) {
            boolean blank = true;
            for (int y = floors[i] - 7; y <= floors[i] + 9; y++) blank &= !glazed.contains(y * 4 + side);
            int x = cx + LighthouseRooms.ux(side) * in, z = LighthouseRooms.uz(side) * in;
            if (blank && m.air(x, floors[i] + 1, z) && m.air(x, floors[i] + 2, z)) window(side, floors[i] + 1);
        }
    }

    private final Set<Integer> glazed = new HashSet<>();

    private boolean window(int side, int sill) {
        int ux = LighthouseRooms.ux(side), uz = LighthouseRooms.uz(side);
        // Not over the door, nor into the keeper's roof, nor across another.
        if (side == 0 && sill < 7 || house && side == 1 && sill < 14) return false;
        for (int y = sill - 4; y <= sill + 4; y++) if (glazed.contains(y * 4 + side)) return false;
        if (pharos) for (int ledge : new int[]{terrace / 2, terrace, drum}) if (sill + 4 >= ledge - 2 && sill - 1 <= ledge) return false;
        glazed.add(sill * 4 + side);
        for (int y = sill - 1; y <= sill + 2; y++) for (int a = -1; a <= 1; a++) {
            int k = reach(y, a);
            boolean glass = a == 0 && (y == sill || y == sill + 1);
            int x = cx + ux * k + uz * a, z = uz * k + ux * a;
            if (glass) {
                // Through a thick wall the sill slopes, and is no place to stand.
                boolean sloped = y == sill && reach(y, 0) - in > 3;
                for (int j = in + 1; j < k; j++) {
                    if (!sloped) m.clear(cx + ux * j, y, uz * j);
                    else if (!m.air(cx + ux * j, y, uz * j)) m.set(cx + ux * j, y, uz * j, d.slab + "_slab", "type", "bottom");
                }
                // Stone is thick enough to set the glass back in it.
                int set = !timber && k > in + 1 ? 1 : 0;
                if (set > 0) m.clear(x, y, z);
                m.set(x - ux * set, y, z - uz * set, "glass_pane");
            } else if (y > sill - 1 && (a != 0 || y == sill + 2)) m.set(x, y, z, d.frame);
        }
        if (!timber) return true;
        int k = reach(sill + 2, 0) + 1;
        m.stairs(cx + ux * k, sill + 2, uz * k, d.hood + "_stairs", inward(ux, uz), true);
        return true;
    }

    private void gallery() {
        int out = neck + 2;
        for (int dx = -out; dx <= out; dx++) for (int dz = -out; dz <= out; dz++) {
            int x = cx + dx;
            if (!planTop(dx, dz, out)) continue;
            m.set(x, deck - 1, dz, planTop(dx, dz, out - 1) ? d.deck : (timber ? "dark_oak_planks" : pharos ? "cut_sandstone" : IRON + "s"));
            if (rail(dx, dz, out)) m.set(x, deck, dz, d.rail);
            else if (!planTop(dx, dz, neck)) m.stairs(x, deck - 2, dz, d.corbel + "_stairs", inward(dx, dz), true);
            if (!planTop(dx, dz, neck) && planTop(dx, dz, neck + 1)) {
                m.set(x, deck - 2, dz, (timber ? "dark_oak_planks" : pharos ? "cut_sandstone" : IRON + "s"));
                m.stairs(x, deck - 3, dz, d.corbel + "_stairs", inward(dx, dz), true);
            }
        }
    }

    /** A tall tower has a second gallery part of the way up, where the keepers could clean the windows and watch the near shore. */
    private void balcony() {
        if (deck < (timber ? 38 : 54)) return;
        int i = Math.round((floors.length - 1) * 0.58f), y = floors[i];
        double r = radius(y - 1);
        int reach = (int) r + 4;
        String edging = timber ? "dark_oak_planks" : IRON + "s";
        for (int dx = -reach; dx <= reach; dx++) for (int dz = -reach; dz <= reach; dz++) {
            if (plan(dx, dz, radius(y), y) || !plan(dx, dz, r + 3, y)) continue;
            int x = cx + dx;
            boolean end = false;
            for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) end |= !plan(dx + a, dz + b, r + 3, y);
            m.set(x, y - 1, dz, end ? edging : d.deck);
            if (end) m.set(x, y, dz, d.rail);
            if (!plan(dx, dz, r + 2, y)) continue;
            if (plan(dx, dz, r + 1, y)) {
                m.setIfAir(x, y - 2, dz, edging);
                if (m.air(x, y - 3, dz)) m.stairs(x, y - 3, dz, d.corbel + "_stairs", inward(dx, dz), true);
            } else m.stairs(x, y - 2, dz, d.corbel + "_stairs", inward(dx, dz), true);
        }
        doors(y);
        // No window where the gallery's brackets are.
        for (int side = 0; side < 4; side++) for (int h = y - 3; h <= y; h++) glazed.add(h * 4 + side);
    }

    /** Boarding is kept dry by a little roof over the stone storey, and a drip board at every floor above it. */
    private void weatherings() {
        for (int i = 1; i < floors.length; i++) {
            int y = floors[i] - 1;
            double r = radius(y);
            for (int dx = -foot - 2; dx <= foot + 2; dx++) for (int dz = -foot - 2; dz <= foot + 2; dz++) {
                if (plan(dx, dz, r, y) || !plan(dx, dz, r + 1, y)) continue;
                if (!m.air(cx + dx, y, dz)) continue;
                if (i == 1) m.stairs(cx + dx, y, dz, "dark_oak_stairs", inward(dx, dz), false);
                else m.slab(cx + dx, y, dz, "dark_oak_slab", true);
            }
        }
    }

    /** Engaged shafts on a pharos: one up each corner of the eight sides, and pairs on the round stage, sprung clear of the walks below. */
    private void shafts() {
        for (int stage = 0; stage < 2; stage++) {
            int y0 = (stage == 0 ? terrace : drum) + 3, y1 = (stage == 0 ? drum - 1 : deck - 3), r = stage == 0 ? middle() + 1 : neck + 1;
            if (y1 - y0 < 4) continue;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                int a = Math.abs(dx), b = Math.abs(dz);
                boolean corner = stage == 0 ? octagon(dx, dz, r) && !octagon(dx, dz, r - 1) && Math.abs(Math.max(a, b) - (a + b) * 0.7071) < 0.36 : Math.max(a, b) == r && Math.min(a, b) == 2;
                if (!corner) continue;
                for (int y = y0; y < y1; y++) {
                    if (!m.air(cx + dx, y, dz)) continue;
                    if (y == y0) m.stairs(cx + dx, y, dz, "smooth_sandstone_stairs", inward(dx, dz), true);
                    else m.set(cx + dx, y, dz, y == y0 + 1 || y == y1 - 1 ? "chiseled_sandstone" : "cut_sandstone");
                }
            }
        }
    }

    private boolean planTop(int dx, int dz, double r) {
        return plan(dx, dz, r, deck);
    }

    /** The outermost cells, and those inside a corner that join them up. */
    private boolean rail(int dx, int dz, double r) {
        if (!planTop(dx, dz, r)) return false;
        for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) if (!planTop(dx + i, dz + k, r)) return true;
        return false;
    }

    /** Two tiers of blind arches round the square stage, the upper set back, and a cornice round the head of each stage below the last. */
    private void mouldings() {
        int half = terrace / 2;
        arcade(foot + 1, 0, half - 1);
        arcade(foot, half, terrace - 2);
        // A sloping ledge where the wall steps in.
        for (int a = -foot - 1; a <= foot + 1; a++) for (int side = -1; side <= 1; side += 2) {
            m.stairs(cx + side * (foot + 1), half, a, "smooth_sandstone_stairs", Mason.dir(-side, 0), false);
            if (Math.abs(a) <= foot) m.stairs(cx + a, half, side * (foot + 1), "smooth_sandstone_stairs", Mason.dir(0, -side), false);
        }
        for (int y : new int[]{terrace - 1, drum - 1}) {
            double r = radius(y);
            for (int dx = -foot - 1; dx <= foot + 1; dx++) for (int dz = -foot - 1; dz <= foot + 1; dz++)
                if (!plan(dx, dz, r, y) && plan(dx, dz, r + 1, y)) m.stairs(cx + dx, y, dz, "smooth_sandstone_stairs", inward(dx, dz), true);
        }
    }

    /** Piers in the square {@code r} from the middle, with arches between them and a coloured frieze over, and a niche in each side bay. */
    private void arcade(int r, int y0, int y1) {
        int pier = Math.max(2, Math.round(r * 0.45f)), bay = (pier + r) / 2;
        boolean arches = y1 - y0 >= 5;
        for (int side = -1; side <= 1; side += 2) for (int turn = 0; turn < 2; turn++) for (int a = -r; a <= r; a++) {
            int b = Math.abs(a);
            boolean post = b == r || b == pier, beside = b == r - 1 || b == pier + 1 || b == pier - 1;
            for (int y = y0; y <= y1; y++) {
                int x = turn == 0 ? cx + side * r : cx + a, z = turn == 0 ? a : side * r;
                if (y == y1) m.set(x, y, z, post ? "chiseled_sandstone" : "cut_red_sandstone");
                else if (post) m.set(x, y, z, y == y1 - 1 || y == y0 + 1 ? "smooth_sandstone" : "cut_sandstone");
                else if (arches && y == y1 - 1 && !glazed(turn == 0 ? x - side : x, y, turn == 0 ? z : z - side)) m.set(x, y, z, "smooth_sandstone");
                else if (arches && y == y1 - 2 && beside) {
                    int to = b == pier - 1 ? 1 : b == pier + 1 ? -1 : 1;
                    to *= Integer.signum(a);
                    if (r - pier > 2 || b < pier) m.stairs(x, y, z, "smooth_sandstone_stairs", turn == 0 ? Mason.dir(0, to) : Mason.dir(to, 0), true);
                }
                // A niche in each side bay, with a coloured back and a vase in it.
                if (arches && r - pier > 3 && b == bay && y <= y1 - 3 && (y >= y0 + 2 && y <= y0 + 5 || y1 - y0 > 14 && y >= y0 + 9 && y <= y0 + 12)) {
                    int nx = turn == 0 ? cx + side * (r - 1) : cx + a, nz = turn == 0 ? a : side * (r - 1);
                    int bx = turn == 0 ? nx - side : nx, bz = turn == 0 ? nz : nz - side;
                    m.clear(nx, y, nz);
                    m.set(bx, y, bz, "red_sandstone");
                    if (y == y0 + 2 || y == y0 + 9) m.set(nx, y, nz, "cut_sandstone_slab", "type", "bottom");
                }
            }
        }
    }

    private boolean glazed(int x, int y, int z) {
        return !m.air(x, y, z) && m.get(x, y, z).name.endsWith("glass_pane");
    }

    /** The roof of the square stage is a walk with a battlement, and a door to it from the stair. */
    private void terrace() {
        int y = terrace, half = foot - 1, walk = half - middle();
        if (walk < 1) return;
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            int a = Math.abs(dx), b = Math.abs(dz);
            if (Math.max(a, b) != half) continue;
            m.set(cx + dx, y, dz, "cut_sandstone");
            if (a == b) {
                // A beacon bowl on each corner.
                m.set(cx + dx, y + 1, dz, "chiseled_sandstone");
                m.set(cx + dx, y + 2, dz, "smooth_sandstone_slab", "type", "bottom");
            } else if ((a == half ? b : a) % 2 == half % 2) m.set(cx + dx, y + 1, dz, "smooth_sandstone_slab", "type", "bottom");
        }
        if (walk >= 2) doors(y);
    }

    /** The walks where a pharos steps in, each behind its parapet and with doors from the stair. */
    private void ledges() {
        terrace();
        int out = middle(), walk = out - neck;
        for (int dx = -out; dx <= out; dx++) for (int dz = -out; dz <= out; dz++) {
            if (!plan(dx, dz, out, drum - 1) || plan(dx, dz, radius(drum), drum)) continue;
            boolean end = false;
            for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) end |= !plan(dx + i, dz + k, out, drum - 1);
            // Too narrow to walk, it is sloped to shed the rain.
            if (walk < 2) m.stairs(cx + dx, drum, dz, "smooth_sandstone_stairs", inward(dx, dz), false);
            else if (end) m.set(cx + dx, drum, dz, d.rail);
        }
        if (walk >= 2) doors(drum);
    }

    /** Doors out of the room at this level on two sides, where the stair leaves them free. */
    private void doors(int y) {
        int i = 0, made = 0;
        while (floors[i] != y) i++;
        for (int side = 0; side < 4 && made < 2; side++) for (int a : new int[]{0, 1, -1, 2, -2}) {
            if (Math.abs(a) >= in) continue;
            int ux = LighthouseRooms.ux(side), uz = LighthouseRooms.uz(side);
            if (!rooms.free(i, ux * in + uz * a, uz * in + ux * a)) continue;
            int k = in + 1;
            for (; plan(ux * k + uz * a, uz * k + ux * a, radius(y), y); k++) {
                int x = cx + ux * k + uz * a, z = uz * k + ux * a;
                for (int h = 0; h < 2; h++) m.clear(x, y + h, z);
                rooms.way(i, x, z);
            }
            k--;
            int x = cx + ux * k + uz * a, z = uz * k + ux * a;
            for (int h = 0; h < 2; h++) m.set(x, y + h, z, "spruce_door", "facing", Mason.dir(ux, uz), "half", h == 0 ? "lower" : "upper");
            // Clear just outside, whatever stands on the walk.
            for (int h = -4; h <= 4; h++) glazed.add((y + 1 + h) * 4 + side);
            made++;
            break;
        }
    }

    /** Eight sides of glass on a low wall round the lamp, under a dome. */
    private void lantern() {
        boolean lit = p.get(Params.LIGHTING) != Params.Lighting.NONE;
        int head = deck + (pharos ? 6 : 5) + lamp - 3;
        for (int dx = -lamp; dx <= lamp; dx++) for (int dz = -lamp; dz <= lamp; dz++) {
            if (!rim(dx, dz, lamp)) continue;
            boolean mullion = Math.abs(Math.abs(dx) - Math.abs(dz)) <= lamp - 3;
            if (pharos) {
                // Eight columns and as many openings, under a plain beam.
                for (int y = deck; y < head; y++) if (y == head - 1 || !mullion && dx != 0 && dz != 0) m.set(cx + dx, y, dz, y == deck || y == head - 2 ? "chiseled_sandstone" : "cut_sandstone");
                continue;
            }
            m.set(cx + dx, deck, dz, timber ? "dark_oak_planks" : IRON + "s");
            for (int y = deck + 1; y < head; y++) m.set(cx + dx, y, dz, mullion ? d.post : "glass");
        }
        String dome = timber ? "waxed_weathered_cut_copper" : pharos ? "smooth_sandstone" : switch (paint) {
            case RED_BANDS, SPIRAL -> "red_concrete";
            case BLACK_BANDS -> IRON;
            case WHITE, STONE -> "waxed_oxidized_cut_copper";
        };
        String full = dome.equals(IRON) ? IRON + "s" : dome;
        int[] r = lamp > 3 ? timber ? new int[]{5, 4, 3, 3, 2, 1, 1} : new int[]{5, 4, 4, 3, 2, 1} : timber ? new int[]{4, 3, 2, 2, 1, 1} : new int[]{4, 3, 3, 2, 1};
        for (int i = 0; i < r.length; i++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            if (!disc(dx, dz, r[i])) continue;
            int x = cx + dx, y = head + i;
            // Upright where the next course stands on the whole of this one, otherwise a step in.
            boolean upright = i + 1 < r.length && r[i] == r[i + 1];
            if (!rim(dx, dz, r[i]) || upright) {
                if (!upright || rim(dx, dz, r[i])) m.set(x, y, dz, full);
            } else m.stairs(x, y, dz, dome + "_stairs", inward(dx, dz), false);
        }
        int y = head + r.length;
        m.set(cx, y - 1, 0, full);
        if (pharos) {
            m.set(cx, y, 0, "gold_block");
            m.set(cx, deck, 0, "chiseled_sandstone");
            // The fire, heaped in a stone bowl.
            for (int k = 1; k <= 3; k++) m.set(cx, deck + k, 0, !lit ? "coal_block" : k == 3 ? "ochre_froglight" : "shroomlight");
            for (int[] u : new int[][]{{1, 0}, {0, 1}, {0, -1}}) m.stairs(cx + u[0], deck + 1, u[1], "smooth_sandstone_stairs", inward(u[0], u[1]), true);
            for (int[] u : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) m.set(cx + u[0], deck + 2, u[1], lit ? "shroomlight" : "coal_block");
            return;
        }
        m.set(cx, y, 0, IRON + "_wall");
        m.set(cx, y + 1, 0, "lightning_rod", "facing", "up");
        // The lamp, as broad as the pillar allows, to be seen from far off.
        m.set(cx, deck, 0, "polished_andesite");
        m.set(cx, deck + 1, 0, "polished_andesite");
        for (int k = 2; k < head - deck - 1; k++) m.set(cx, deck + k, 0, lit ? "ochre_froglight" : "coal_block");
        m.set(cx, head - 1, 0, "iron_chain", "axis", "y");
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int k = 2; k < head - deck - 1; k++) m.set(cx + d[0], deck + k, d[1], lit ? "ochre_froglight" : "iron_bars");
        // Out to the gallery.
        m.set(cx - lamp, deck, 0, "spruce_door", "facing", "west", "half", "lower");
        m.set(cx - lamp, deck + 1, 0, "spruce_door", "facing", "west", "half", "upper");
        m.clear(cx - 1, deck, 0);
        m.clear(cx - 1, deck + 1, 0);
    }

    // ---- ways in --------------------------------------------------------------------------------

    /** A gabled stone porch on the west, and a passage through the thickness of the wall. */
    private void entrance() {
        int back = cx - in - 1;
        for (int x = 0; x <= back; x++) for (int z = -2; z <= 2; z++) {
            int a = Math.abs(z), top = 5 - a;
            m.set(x, -1, z, d.floor);
            boolean clear = a <= 1 && x > 0;
            for (int y = 0; y <= top; y++) {
                if (clear && y < 3) m.clear(x, y, z);
                else if (m.air(x, y, z) || x < 3) m.set(x, y, z, x == 0 && (a == 1 && y < 3 || a == 0 && y == 2 || a == 2 && !timber) ? (timber ? "dark_oak_planks" : pharos ? "chiseled_sandstone" : "polished_andesite") : d.porch);
            }
            if (x > 3) continue;
            if (a == 0) m.setIfAir(x, top + 1, z, d.porchRoof + "_slab", "type", "bottom");
            else m.setIfAir(x, top + 1, z, d.porchRoof + "_stairs", "facing", z < 0 ? "south" : "north", "half", "bottom");
        }
        m.set(0, 0, 0, "spruce_door", "facing", "west", "half", "lower");
        m.set(0, 1, 0, "spruce_door", "facing", "west", "half", "upper");
        m.set(2, 2, 0, "lantern", "hanging", "true");
        rooms.way(0, cx - in, 0);
    }

    /** From the foot of the stair into the keeper's house. */
    private void link() {
        int end = reach(0, 0);
        for (int z = in + 1; z <= end; z++) for (int y = 0; y <= 2; y++) {
            m.clear(cx, y, z);
            m.set(cx, -1, z, d.floor);
        }
        rooms.way(0, cx, in);
        m.set(cx, 2, end, d.porch);
        m.set(cx, 0, end, "spruce_door", "facing", "north", "half", "lower");
        m.set(cx, 1, end, "spruce_door", "facing", "north", "half", "upper");
        // The daymark stops at the keeper's roof: whitewash, or boards, where the tower shows in the loft.
        for (int x = cx - 3; x <= cx + 3; x++) for (int y = 4; y < 13; y++) for (int z = foot + 2; z > in + 1; z--) {
            if (m.air(x, y, z)) continue;
            if (m.get(x, y, z).name.contains("_tile")) break;
            int up = y + 1;
            while (up < 14 && m.air(x, up, z + 1)) up++;
            if (m.air(x, y, z + 1) && up < 14 && m.get(x, up, z + 1).name.contains(timber ? "dark_oak" : IRON)) m.set(x, y, z, timber ? "pale_oak_planks" : "white_concrete");
            break;
        }
    }
}
