package io.github.tjhgibbs.capella.core.ruin;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.params.Params.Ruination;
import io.github.tjhgibbs.capella.core.small.CastleGatehouse;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A castle wall, stormed. It is broken right through in a few places, each a gap to run through with one flank torn off steep and the
 * other fallen in steps a player can climb to the wall walk. Between breaks the walk is whole. The two ends stand to the last
 * but one state, since a wall is laid in lengths and the next length begins there. At a gatehouse one tower goes before the other.
 */
record WallFall(Ruination state, BuildingParams p) implements RuinProfile.Fall {
    /** A break: its middle, half its open width, and how many blocks its flanks rise for each one along, below and above it. */
    private record Break(double at, double half, double left, double right) {
        double height(double x) {
            double d = x - at;
            return Math.max(0, Math.abs(d) - half) * (d < 0 ? left : right);
        }
    }

    @Override
    public int[] line(Scars s) {
        RuinGrid g = s.g;
        double seed = p.seed();
        int[] line = new int[g.sx * g.sz];
        Arrays.fill(line, g.sy);
        CastleGatehouse.Layout gate = p.bool(Params.GATEHOUSE) ? CastleGatehouse.layout(p) : null;
        int length = p.integer(Params.LENGTH), deck = p.integer(Params.HEIGHT), end = Math.max(1, Math.min(5, length / 8));
        List<Break> breaks = breaks(gate, length, deck, end, seed);
        double worse = Hash.hash(seed, "first-tower") < 0.5 ? 1 : -0.35;
        Shear[] towers = gate == null ? null : new Shear[]{tower(gate, 0, worse), tower(gate, 1, 0.65 - worse)};
        for (int gz = 0; gz < g.sz; gz++) for (int gx = 0; gx < g.sx; gx++) {
            int i = gz * g.sx + gx, x = gx + g.atX, z = gz + g.atZ, top = s.mass[i] - g.ground + 1;
            if (s.mass[i] < 0) continue;
            double fine = Scars.spread(Hash.noise2(seed, "wall-fray", x, z, 3.5)), h;
            if (gate != null && x >= gate.x0() && x <= gate.x1()) {
                boolean first = x < gate.gate0(), last = x > gate.gate1();
                if (first || last) {
                    Shear t = towers[first ? 0 : 1];
                    double side = t.toward(x, z), share = t.share(side);
                    s.scar[i] = Math.max(0, side);
                    if (state == Ruination.WEATHERED) h = top - Math.max(0, Math.max((1 - share) * top, 3.2 * Scars.spread(Hash.noise2(seed, "crest", x, z, 4.5)) - 0.4));
                    else h = share * top + (1 + 0.04 * top) * fine;
                    // Once a tower is a ruin its corbelled crown has gone, all of it.
                    if (state == Ruination.RUINED) h = Math.min(h, gate.wallHeight() + 1.5 + fine);
                } else h = arch(gate, x, fine, seed);
            } else {
                h = crest(x, z, top, deck, seed);
                double slip = 1.3 * Scars.spread(Hash.noise2(seed, "wall-slip", x, z, 6));
                for (Break b : breaks) {
                    // Only the steep flank is ragged: the other is to be climbed.
                    double up = b.height(x < b.at == b.left > b.right ? x + slip : x);
                    h = Math.min(h, up);
                    s.scar[i] = Math.max(s.scar[i], Math.max(0, 1 - up / deck));
                }
                int from = Math.min(x, length - 1 - x);
                // The end itself stays up, torn a little; only at the last is it a stub.
                if (state != Ruination.REMNANTS && from < end) h = Math.max(h, state == Ruination.RUINED ? deck - 1 + from * 0.3 : deck);
            }
            line[i] = g.ground + (int) Math.round(Math.max(0, h));
        }
        return line;
    }

    private Shear tower(CastleGatehouse.Layout a, int n, double worse) {
        double w = a.towerWidth(), cx = n == 0 ? a.x0() + (w - 1) / 2 : a.x1() - (w - 1) / 2, cz = (a.z0() + a.z1()) / 2.0;
        // The outer face takes the shot, and each tower leans its fall away from the road between them.
        return Shear.of(state, p.seed(), "gate" + n, cx, cz, Math.max(1, w / 2), Math.max(1, (a.z1() - a.z0()) / 2.0), n == 0 ? -1 : 1,
                Hash.hash(p.seed(), "gate-side", n) < 0.6 ? -1 : 1, state == Ruination.WEATHERED ? 0.3 + 0.5 * worse : 0.55 * worse);
    }

    /** What is left over the road. It stands while both towers do, then opens from the crown, then only the jambs are left. */
    private double arch(CastleGatehouse.Layout a, int x, double fine, double seed) {
        double off = Math.abs(x - a.centre()) / Math.max(1.0, (a.gate1() - a.gate0()) / 2.0);
        return switch (state) {
            case WEATHERED -> a.wallHeight() + (fine > 0.2 ? 1 : 3);
            case BREACHED -> a.wallHeight() + (fine > -0.2 ? 0 : 1);
            case RUINED -> Hash.hash(seed, "gate-arch") < 0.5 ? a.wallHeight() - 1 + fine : off < 0.5 ? 0 : a.wallHeight() - 2 + fine;
            default -> 0;
        };
    }

    /** The top of the wall where nothing broke it: the walk stays and its parapet goes piece by piece. */
    private double crest(int x, int z, int top, int deck, double seed) {
        // At least one bite out of every parapet, wherever the noise happens to be kind.
        double sure = 1 - Math.abs(x - p.integer(Params.LENGTH) * (0.2 + 0.6 * Hash.hash(seed, "crest-bite"))) / 5;
        double run = Math.max(sure, Scars.spread(Hash.noise2(seed, "wall-crest", x, z * 0.5, 7))), piece = Hash.noise2(seed, "wall-merlon", x, z, 3);
        return switch (state) {
            case WEATHERED -> run > 0 ? deck + (piece < 0.5 ? 1 : 0) : top;
            case BREACHED -> run > -0.15 ? deck + (piece < 0.4 ? 1 : 0) : top;
            case RUINED -> {
                double slump = Scars.spread(Hash.noise2(seed, "wall-slump", x, 0, 13)) - 0.1;
                yield slump > 0 ? deck * (1 - 0.42 * slump) + 0.6 * run : run > -0.6 ? deck : top;
            }
            default -> {
                double broad = Scars.spread(Hash.noise2(seed, "wall-stump", x, 0, 9)), tall = stub(x, deck, seed);
                yield Math.max(tall, Math.max(1, deck * (0.24 + 0.14 * broad)) + 0.7 * Scars.spread(Hash.noise2(seed, "wall-fray", x, z, 3)));
            }
        };
    }

    /** One tall piece about every thirty blocks, stepped down on both sides. */
    private double stub(int x, int deck, double seed) {
        int length = p.integer(Params.LENGTH), n = Math.max(1, length / 30);
        double best = 0;
        for (int k = 0; k < n; k++) {
            double at = (k + 0.2 + 0.6 * Hash.hash(seed, "stub", k)) * length / n, tall = deck * (0.75 + 0.3 * Hash.hash(seed, "stub-tall", k));
            double d = Math.max(0, Math.abs(Math.floor(x / 2.0) * 2 - at) - 1.5 - 2 * Hash.hash(seed, "stub-wide", k));
            best = Math.max(best, tall - d * (x < at == Hash.hash(seed, "stub-side", k) < 0.5 ? 3.2 : 1.6));
        }
        return best;
    }

    /** Where the wall is broken: spread along it, clear of its ends and of the gatehouse. */
    private List<Break> breaks(CastleGatehouse.Layout gate, int length, int deck, int end, double seed) {
        List<Break> out = new ArrayList<>();
        if (state == Ruination.WEATHERED) return out;
        double every = state == Ruination.BREACHED ? 60 : state == Ruination.RUINED ? 32 : 26;
        List<double[]> runs = new ArrayList<>();
        if (gate == null) runs.add(new double[]{end, length - 1 - end});
        else {
            runs.add(new double[]{end, gate.x0() - 2});
            runs.add(new double[]{gate.x1() + 2, length - 1 - end});
        }
        // With a gatehouse the way in is there already: before the last state one side of it is enough on a short wall.
        runs.removeIf(r -> r[1] - r[0] < 3);
        if (runs.size() == 2 && state != Ruination.REMNANTS && length < 60) runs.remove(Hash.hash(seed, "whole-side") < 0.5 ? 0 : 1);
        for (double[] r : runs) {
            double room = r[1] - r[0];
            int n = Math.max(1, (int) Math.round(room / every));
            for (int k = 0; k < n; k++) {
                double half = Math.min(room / n / 5, (state == Ruination.BREACHED ? 1.2 : 2.6) + 1.3 * Hash.hash(seed, "break-wide", k, r[0]));
                double at = r[0] + room * (k + 0.5) / n + (Hash.hash(seed, "break-at", k, r[0]) - 0.5) * room / n * 0.35;
                boolean climbLeft = Hash.hash(seed, "break-climb", k, r[0]) < 0.5;
                // Beside a gatehouse the wall parts at the joint with the tower.
                if (gate != null && k == (r[0] < gate.gate0() ? n - 1 : 0)) {
                    climbLeft = r[0] < gate.gate0();
                    at = climbLeft ? r[1] + 1 - half : r[0] - 1 + half;
                }
                else {
                    double run = Math.min(room / n - half - 2, deck + half + 1), from = r[0] + room * k / n, to = from + room / n;
                    at = climbLeft ? Math.max(at, from + run) : Math.min(at, to - run);
                }
                // The climbing flank is a stair of single blocks where there is room for one.
                double climb = Math.max(0.85, (deck - 1) / Math.max(1, (climbLeft ? at - r[0] : r[1] - at) - half)), steep = 2.4 + 2 * Hash.hash(seed, "break-steep", k, r[0]);
                out.add(new Break(at, half, climbLeft ? climb : steep, climbLeft ? steep : climb));
            }
        }
        return out;
    }
}
