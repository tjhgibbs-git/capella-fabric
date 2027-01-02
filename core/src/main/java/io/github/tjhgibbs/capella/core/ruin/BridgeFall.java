package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.small.Bridge;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A bridge goes bay by bay, from the crowns of its spans. A way over always winds from end to end along the deck: weather only
 * takes the parapet; then the deck holes beside the way; then the longest fall leaves two broken tongues of road with
 * three blocks of air between them, which a running player can just jump. (Where galleries run below, the whole bay of the top
 * arcade goes instead, and the way over is down one stair turret, along a gallery and up the other.) At the last there are piers with stubs on them.
 * Everything is measured along and across the bridge itself, so all sixteen headings break alike.
 */
final class BridgeFall implements RuinProfile.Fall {
    /** Half the width of the way that stays, and half the gap it is broken by. */
    private static final double WAY = 1.5, JUMP = 1.5;
    /** A deck thicker than this has a pier or a haunch under it and does not hole. */
    private static final int THIN = 6;

    private final Ruination state;
    private final BuildingParams p;
    private final double seed, cos, sin;
    private final int length, width, height;
    /** Whether cables carry the deck, and whether a walk under the deck joins both ends when the deck does not. */
    private final boolean hung, galleries;
    /** Deck height over each arcade's foot, lowest first. */
    private final int[] tiers;

    /** Gate towers or houses on the deck: {first, last, floors...}, along the bridge. */
    private final List<int[]> built;
    private final boolean houses;

    private record Bay(int from, int to) {
        double middle() {
            return (from + to) / 2.0;
        }

        int span() {
            return to - from + 1;
        }
    }

    BridgeFall(BuildingParams source, Ruination state) {
        this.state = state;
        p = source.copy();
        Params.clampSizes(p);
        seed = p.seed();
        double turn = Math.floorMod(p.integer(Params.BRIDGE_HEADING), 16) * Math.PI / 8;
        cos = Math.cos(turn);
        sin = Math.sin(turn);
        length = p.integer(Params.LENGTH);
        width = p.integer(Params.WIDTH);
        height = p.integer(Params.HEIGHT);
        tiers = Bridge.tierTops(p);
        hung = p.get(Params.TYPE) == BuildingType.SUSPENSION_BRIDGE;
        built = Bridge.buildings(p);
        houses = p.get(Params.BRIDGE_BUILDINGS) == Params.BridgeBuildings.HOUSES;
        galleries = Bridge.galleryLevels(p).length > 0;
    }

    /** Ground for a bridge: over the lowest pier's foot. */
    int ground() {
        return 1 - height + Math.min(0, Bridge.lift(p, length - 1));
    }

    int feet(int x, int z) {
        return -height + Bridge.lift(p, (int) Math.round(along(x, z)));
    }

    private double along(int x, int z) {
        return cos * x + sin * z;
    }

    private double across(int x, int z) {
        return cos * z - sin * x + (width % 2 == 0 ? 0.5 : 0);
    }

    @Override
    public int[] line(Scars s) {
        RuinGrid g = s.g;
        int[] line = new int[g.sx * g.sz];
        Arrays.fill(line, g.sy);
        List<Bay> bays = bays(g);
        boolean[] down = down(bays);
        for (int gz = 0; gz < g.sz; gz++) for (int gx = 0; gx < g.sx; gx++) {
            int i = gz * g.sx + gx, x = gx + g.atX, z = gz + g.atZ;
            if (s.mass[i] < 0) continue;
            double u = along(x, z), w = across(x, z);
            int deck = Bridge.lift(p, (int) Math.round(u)) - g.v.minY, low = deck - height;
            if (galleries && Math.abs(w) > width / 2.0 + 1.2 && turret(s, i, x, z, u, deck, line)) continue;
            int n = bay(bays, u);
            double way = Math.abs(w - way(u)), fine = Scars.spread(Hash.noise2(seed, "deck-fray", u, w, 3));
            if (n < 0) {
                if (state == Ruination.REMNANTS && u > 2 && u < length - 3) line[i] = deck - pier(u, fine);
                continue;
            }
            Bay b = bays.get(n);
            double off = Math.abs(u - b.middle() - (Hash.hash(seed, "bay-off", n) - 0.5) * Math.min(4, b.span() * 0.15));
            s.scar[i] = Math.max(0, 1 - 2 * off / b.span()) * (down[n] ? 1 : 0.6);
            if (down[n]) {
                double gap = state == Ruination.REMNANTS
                        ? b.span() / 2.0 - Math.min(b.span() * 0.25, 0.5 + 2 * Hash.hash(seed, "stub", n, u > b.middle() ? 1 : 0)) + 0.8 * fine
                        : galleries ? b.span() / 2.0 + 0.7 * fine
                        : JUMP - 0.5 + Math.max(0, way - WAY) * Math.max(0.5, b.span() * 0.8 / width) + 0.7 * Math.max(0, fine) * Math.max(0, way - 1);
                if (off <= gap) line[i] = low + left(n, off, gap);
                continue;
            }
            if (state == Ruination.WEATHERED || way <= WAY || width < 7 && Math.abs(w) < width / 2.0 - 1.6 && state == Ruination.BREACHED) continue;
            // The edge of a hung deck carries the hangers, and stays with them.
            if (hung && Math.abs(w) > width / 2.0 - 1.3) continue;
            // A hole beside the way, in the thin of the span, that may run out through the parapet.
            double reach = Math.min(b.span() * 0.32, 1.5 + (state == Ruination.BREACHED ? 2.0 : 2.6) * Hash.hash(seed, "hole", n, w > way(u) ? 1 : 0)) + 0.9 * fine;
            if (Hash.hash(seed, "holed", n, w > way(u) ? 1 : 0) < (state == Ruination.BREACHED ? 0.7 : 0.85) && off <= reach) {
                int under = soffit(g, gx, gz, deck);
                if (under >= 0) line[i] = under;
            }
        }
        if (state != Ruination.WEATHERED) for (int i = 0; i < line.length; i++) {
            if (s.mass[i] >= 0) line[i] = Math.min(line[i], broken(g, i % g.sx + g.atX, i / g.sx + g.atZ));
        }
        return line;
    }

    /** What stands on the deck is broken off on a slant, each thing its own way: at the head, then across its rooms, then down to the road. */
    private int broken(RuinGrid g, int x, int z) {
        double u = along(x, z), w = across(x, z);
        int n = over(u);
        if (n < 0) return g.sy;
        int[] b = built.get(n);
        int side = houses && w < 0 ? 1 : 0, top = b[b.length - 1], deck = Bridge.lift(p, (b[0] + b[1]) / 2);
        double luck = Hash.hash(seed, "built", n, side), lean = Hash.hash(seed, "built-lean", n, side) * Math.PI * 2;
        double slant = Math.cos(lean) * (u - (b[0] + b[1]) / 2.0) + Math.sin(lean) * (w - (houses ? (side == 0 ? 1 : -1) * width / 2.0 : 0));
        double fine = 2 * Hash.noise2(seed, "built-fray", u, w, 2.5);
        double at = switch (state) {
            case BREACHED -> luck < 0.4 ? 99 : top + 3.5 + 0.5 * slant;
            case RUINED -> (houses ? top + 1 : deck + 5 + (0.3 + 0.5 * luck) * (top - deck)) + 0.7 * slant;
            default -> deck + 2.5 + 0.4 * slant;
        };
        return Math.max(deck - 2, (int) Math.round(at + fine)) - g.v.minY;
    }

    /** Which building stands over this place along the bridge, its eaves and battlements counted in; -1 for none. */
    private int over(double u) {
        for (int n = 0; n < built.size(); n++) if (u > built.get(n)[0] - 2.6 && u < built.get(n)[1] + 2.6) return n;
        return -1;
    }

    /** The parapets, cables and rails, which break off without taking the deck along. */
    @Override
    public void carve(Scars s) {
        shed(s);
        // As long as a cable is up, so are its hangers and the posts they pull on.
        RuinGrid g = s.g;
        if (hung) for (int i = 0; i < g.is.length; i++) if (g.is[i] == RuinGrid.FITTING && g.stateAt(i).name.endsWith("chain"))
            for (int k = i; k >= 0 && k > i - 2 * g.sx * g.sz; k -= g.sx * g.sz) g.kept[k] = true;
    }

    private void shed(Scars s) {
        RuinGrid g = s.g;
        double loss = switch (state) {
            case WEATHERED -> 0.30;
            case BREACHED -> 0.55;
            default -> 0.80;
        };
        int a = Math.max(3, length / 5), b = length - 1 - a;
        int cut = Hash.hash(seed, "cable") < 0.5 ? -1 : 1;
        for (int gz = 0; gz < g.sz; gz++) for (int gx = 0; gx < g.sx; gx++) {
            int x = gx + g.atX, z = gz + g.atZ;
            double u = along(x, z), w = across(x, z);
            if (Math.abs(w) < width / 2.0 - 1.3 || Math.abs(w) > width / 2.0 + 1.2 || u < 1 || u > length - 2 || over(u) >= 0) continue;
            int deck = Bridge.lift(p, (int) Math.round(u)) - g.v.minY, side = w < 0 ? 0 : 1;
            boolean pylon = hung && (Math.abs(u - a) < 2.6 || Math.abs(u - b) < 2.6);
            double run = Hash.noise2(seed, "parapet" + side, u, 0, 6);
            boolean hanger = hung && g.now(gx, deck + 2, gz) != RuinGrid.AIR;
            if (!pylon && !hanger && 0.5 + 0.5 * Scars.spread(run) < loss) {
                boolean course = Hash.noise2(seed, "parapet-course" + side, u, 0, 4) < 0.35;
                for (int y = deck + (course ? 1 : 0); y <= deck + 2; y++) g.clear(gx, y, gz);
            }
            if (!hung || pylon || state == Ruination.WEATHERED) continue;
            // A cable parts at its lowest and what hung from the ends comes down to near the pylons.
            boolean main = u > a && u < b, parted = state == Ruination.REMNANTS || (state == Ruination.RUINED ? main || side == (cut < 0 ? 0 : 1) : main && side == (cut < 0 ? 0 : 1));
            double left = main ? (0.12 + 0.24 * Hash.hash(seed, "cable-left", side, u > length / 2.0 ? 1 : 0)) * (b - a) : 0.3 * a;
            double from = Math.min(Math.abs(u - a), Math.abs(u - b));
            if (parted && from > left) for (int y = deck + 2; y < g.sy; y++) g.clear(gx, y, gz);
        }
    }

    /** Where the way over runs, winding a little from side to side of a wide deck. */
    private double way(double u) {
        double play = Math.max(0, (width - 2) / 2.0 - WAY);
        return play * 0.9 * Scars.spread(Hash.noise2(seed, "way", u, 0, 13));
    }

    /** The spans: stretches with nothing standing under them at the foot, in blocks along the bridge. */
    private List<Bay> bays(RuinGrid g) {
        int[] held = new int[length];
        for (int gz = 0; gz < g.sz; gz++) for (int gx = 0; gx < g.sx; gx++) {
            int x = gx + g.atX, z = gz + g.atZ, u = (int) Math.round(along(x, z));
            if (u < 0 || u >= length || Math.abs(across(x, z)) > width / 2.0 + 0.2) continue;
            if (RuinGrid.solid(g.before(gx, feet(x, z) + 1 - g.v.minY, gz))) held[u]++;
        }
        List<Bay> out = new ArrayList<>();
        for (int u = 0; u < length; u++) if (held[u] < 2) {
            int from = u;
            while (u + 1 < length && held[u + 1] < 2) u++;
            if (u - from >= 2) out.add(new Bay(from, u));
        }
        return out;
    }

    private static int bay(List<Bay> bays, double u) {
        for (int n = 0; n < bays.size(); n++) if (u >= bays.get(n).from - 0.5 && u <= bays.get(n).to + 0.5) return n;
        return -1;
    }

    /** The bays that have fallen: one, or two of a long bridge, wide and near the middle by choice; all of them at the last. */
    private boolean[] down(List<Bay> bays) {
        boolean[] out = new boolean[bays.size()];
        if (state == Ruination.REMNANTS) Arrays.fill(out, true);
        if (state != Ruination.RUINED) return out;
        for (int k = 0; k < (bays.size() >= 5 && !hung ? 2 : 1); k++) {
            int best = -1;
            double most = -9;
            for (int n = 0; n < out.length; n++) {
                if (out[n] || n > 0 && out[n - 1] || n + 1 < out.length && out[n + 1]) continue;
                Bay b = bays.get(n);
                double score = Hash.hash(seed, "down", n) + b.span() / (hung ? 1.0 : 12.0) - Math.abs(b.middle() / length - 0.5);
                if (score > most) {
                    most = score;
                    best = n;
                }
            }
            if (best >= 0) out[best] = true;
        }
        return out;
    }

    /** What stands in a fallen bay, over the pier's foot: nothing, or the arcades below the one that fell, and those too break in turn. */
    private int left(int bay, double off, double gap) {
        for (int k = tiers.length - 2; k >= 0; k--) {
            boolean holds = state == Ruination.RUINED ? k == 0 || galleries || off > gap * 0.6 : k == 0 && Hash.hash(seed, "low-arcade", bay) < 0.6;
            if (holds) return tiers[k] + height;
        }
        return 0;
    }

    /** How far below the deck a pier has worn once the road has gone from both sides of it. */
    private int pier(double u, double fine) {
        int n = (int) Math.floor(u / 7);
        double h = Hash.hash(seed, "pier", n);
        return (int) Math.max(0, Math.round((h < 0.3 ? 0 : (h - 0.1) * 0.7 * (tiers.length > 1 ? -tiers[tiers.length - 2] : height)) + 1.2 * fine));
    }

    /** The first air under a thin deck, or -1 where it is thick. */
    private static int soffit(RuinGrid g, int x, int z, int deck) {
        for (int y = deck - 1; y >= deck - THIN; y--) if (!RuinGrid.solid(g.before(x, y, z))) return y;
        return -1;
    }

    /** The stair turrets beside a tall viaduct: whether this column is one's. The stair is of use as long as there is a deck. */
    private boolean turret(Scars s, int i, int x, int z, double u, int deck, int[] line) {
        int over = s.mass[i] - deck;
        if (over < 3) return false;
        int end = u < length / 2.0 ? 0 : 1;
        double lean = Hash.hash(seed, "turret-lean", end) * Math.PI * 2, k = Math.cos(lean) * (x - 3 * Math.floor(x / 3.0) - 1) + Math.sin(lean) * (z - 3 * Math.floor(z / 3.0) - 1);
        double fine = Hash.noise2(seed, "turret-fray", x, z, 2.5), luck = Hash.hash(seed, "turret", end);
        switch (state) {
            case WEATHERED -> {
            }
            case BREACHED -> {
                if (luck < 0.5) line[i] = deck + 3 + (int) Math.round(3 * fine + k);
            }
            case RUINED -> line[i] = deck + 1 + (int) Math.round(3.5 * fine + k);
            default -> line[i] = deck - (int) Math.round((0.1 + 0.4 * luck) * height + 3 * fine + 1.5 * k);
        }
        return true;
    }
}
