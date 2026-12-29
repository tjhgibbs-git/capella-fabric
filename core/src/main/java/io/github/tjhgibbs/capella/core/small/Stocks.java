package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.HullStage;

/**
 * A ship being built, from the {@link HullLines} the finished ships use: a keel with its posts, a cage of ribs to walk
 * and climb through, or a hull nearly closed with its decks half laid. Stations are counted from the stern, {@code k} is
 * the height above the keel's lowest strake. The same hull can also lie afloat, and is then made tight.
 */
final class Stocks {
    /** A rib on every third station: two blocks between, room to step through. */
    static final int RIB = 3;
    private final Yard yard;
    private final Mason m;
    final HullLines lines;
    final int depth;
    /** World x of the stern, the way the bow points, the centreline and the height of the lowest strake. */
    private final int stern, dir, zc, base;
    private final boolean afloat;
    /** World height of whatever hangs lowest over the hull. */
    int ceiling = Integer.MAX_VALUE;

    Stocks(Yard yard, HullLines lines, int stern, int dir, int zc, int base, boolean afloat) {
        this.yard = yard;
        m = yard.m;
        this.lines = lines;
        depth = lines.draught + lines.freeboard;
        this.stern = stern;
        this.dir = dir;
        this.zc = zc;
        this.base = base;
        this.afloat = afloat;
    }

    int x(int station) {
        return stern + dir * station;
    }

    int station(int x) {
        return dir * (x - stern);
    }

    int half(int station, int k) {
        return lines.half(station, k - lines.draught);
    }

    /** Height above the keel at which one stands on the weather deck. */
    int weather(int station) {
        return depth + lines.sheer(Math.max(0, Math.min(lines.length - 1, station)));
    }

    /** Standing heights of the decks that run level under the weather deck, lowest first. */
    int[] lower() {
        int n = Math.max(0, (depth - 5) / 4);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = depth - 4 * (n - i);
        return out;
    }

    private boolean inside(int st, int k, int z) {
        return Math.abs(z) <= half(st, k);
    }

    private boolean skin(int st, int k, int z) {
        return inside(st, k, z) && !(inside(st - 1, k, z) && inside(st + 1, k, z) && inside(st, k - 1, z) && inside(st, k, z - 1) && inside(st, k, z + 1));
    }

    private void set(int st, int k, int z, String block, String... props) {
        m.set(x(st), base + k, zc + z, block, props);
    }

    private void timber(int st, int k, int z, String axis) {
        set(st, k, z, yard.hullLog, "axis", axis);
    }

    private void plank(int st, int k, int z) {
        set(st, k, z, yard.hull);
    }

    private boolean rib(int st) {
        return st % RIB == 1 || st == lines.length - 1;
    }

    void build(HullStage stage) {
        if (stage == HullStage.EMPTY) return;
        keel();
        if (stage == HullStage.KEEL) {
            firstFrames();
            return;
        }
        boolean planked = stage == HullStage.PLANKED;
        for (int st = 0; st < lines.length; st++) for (int k = 0; k < weather(st); k++) for (int z = -half(st, k); z <= half(st, k); z++) {
            if (!skin(st, k, z) || z == 0 && lowest(st) == k) continue;
            boolean wale = Math.abs(z) == half(st, k) && (k == weather(st) - 1 || depth >= 8 && k == depth - 5);
            if (wale) timber(st, k, z, "x");
            else if (planked ? !gap(st, k, z) : k < strake(st, z)) plank(st, k, z);
            else if (rib(st)) timber(st, k, z, half(st, k) - Math.abs(z) > 1 ? "z" : "y");
        }
        // Ribs show on the inside of a planked hull as well.
        if (planked) for (int st = 1; st < lines.length - 1; st += RIB) for (int k = 1; k < weather(st) - 1; k++) {
            int in = half(st, k) - 1;
            if (in >= 3) for (int z : new int[]{-in, in}) if (!skin(st, k, z)) timber(st, k, z, "y");
        }
        for (int k : lower()) deck(k, planked);
        weatherDeck(planked);
        hold();
        if (planked) bulwarks();
        else timberheads();
        ladders();
        if (!afloat && lines.beam >= 9 && lines.length >= 36 && base + castleDeck() + 3 <= ceiling) castle(planked);
    }

    /** Ribs run up past the deck, cut to no common length yet. */
    private void timberheads() {
        for (int st = 1; st < lines.length - 1; st += RIB) {
            int k = weather(st), half = half(st, k - 1);
            if (half < 1) continue;
            for (int z : new int[]{-half, half}) for (int i = 0; i < (st % 2 == 0 ? 2 : 3); i++) timber(st, k + i, z, "y");
        }
    }

    /** Stations taken up by the sterncastle, and the height above the keel one stands at on top of it. */
    int castleLength() {
        return Math.max(9, lines.length / 5);
    }

    private int castleDeck() {
        return weather(0) + 4;
    }

    /** The sterncastle in frame: a cabin with open sides, and the highest deck of the yard on its beams. */
    private void castle(boolean planked) {
        int end = castleLength(), top = castleDeck();
        for (int st = 0; st <= end; st++) {
            int half = half(st, weather(st) - 1);
            boolean frame = rib(st) || st == 0 || st == end;
            for (int z = -half; z <= half; z++) {
                boolean side = Math.abs(z) == half, back = st == 0;
                if (frame && (side || back && z % 2 == 0)) for (int k = weather(st); k < top - 1; k++) timber(st, k, z, "y");
                else if (planked && (side || back)) plank(st, weather(st), z);
                if (side) timber(st, top - 1, z, "x");
                else if (planked || Math.abs(z) <= 1 || st % 4 < 2 && z > 0) plank(st, top - 1, z);
                else if (frame) timber(st, top - 1, z, "z");
                // A rail aft and at the sides; the break of the deck is open between the two stairs.
                if (side || back || st == end && Math.abs(z) < half - 3) set(st, top, z, yard.hull.replace("_planks", "_fence"));
            }
        }
        for (int side : new int[]{-1, 1}) {
            int half = half(end, weather(end) - 1), width = half >= 7 ? 2 : 1, z0 = side < 0 ? -half + 1 : half - width;
            // The foot goes as far forward as the climb asks; the sheer may have dropped a step by then.
            int foot = end + 1;
            while (foot < lines.length && foot - end < top - weather(foot)) foot++;
            int rise = top - weather(foot);
            // On a skeleton hull the foot needs boards of its own, from the side to the ones down the middle.
            for (int st = foot + 1; st <= foot + 2; st++) for (int o = 1; o < half; o++) {
                if (m.air(x(st), base + weather(foot) - 1, zc + side * o)) plank(st, weather(foot) - 1, side * o);
            }
            for (int w = 0; w < width; w++) for (int k = top - 1; k <= top + 2; k++) m.clear(x(end), base + k, zc + z0 + w);
            for (int w = 0; w < width; w++) plank(end, top - 1, z0 + w);
            yard.flight(x(foot), base + weather(foot), zc + z0, dir > 0 ? "west" : "east", rise, width, yard.hullStairs);
            for (int w = 0; w < width; w++) for (int i = 0; i < rise; i++) for (int k = weather(foot - i); k < weather(foot) + i - 1; k++) plank(foot - i, k, z0 + w);
        }
    }

    /** Where the bottom planking has got to: a few strakes, further along in some places than in others. */
    private int strake(int st, int z) {
        return (int) Math.round(depth * 0.3 + yard.chance("strake", st / 5, z < 0 ? 0 : 1, 0) * 2);
    }

    /** The patch of a planked side still open, between the ribs, above the turn of the bilge. */
    private boolean gap(int st, int k, int z) {
        if (afloat || Math.abs(z) < half(st, k)) return false;
        double t = st / (lines.length - 1.0);
        boolean near = z < 0 ? t > 0.36 && t < 0.52 : t > 0.6 && t < 0.72;
        return near && k > depth * 0.42 && k < depth - 1 && !rib(st);
    }

    private int lowest(int st) {
        for (int k = 0; k <= depth + 8; k++) if (half(st, k) >= 0) return k;
        return -1;
    }

    private void keel() {
        int n = lines.length;
        for (int st = 0; st < n; st++) {
            int low = lowest(st);
            if (low < 0) continue;
            timber(st, low, 0, "x");
            // Where the keel lifts to the posts it goes up in solid deadwood, never by a corner.
            for (int o : new int[]{st - 1, st + 1}) {
                int other = o < 0 || o >= n ? low : lowest(o);
                for (int k = low + 1; k < other; k++) timber(st, k, 0, "y");
            }
        }
        for (int k = lowest(n - 1); k <= weather(n - 1) + 3; k++) timber(n - 1, k, 0, "y");
        for (int k = lowest(0); k <= weather(0); k++) timber(0, k, 0, "y");
        // The transom's own frame gives the stern its shape from the first.
        int top = weather(0) - 1;
        for (int z = -half(0, top); z <= half(0, top); z++) timber(0, top, z, "z");
        for (int k = lowest(0) + 1; k < top; k++) for (int z : new int[]{-half(0, k), half(0, k)}) if (half(0, k) > 0) timber(0, k, z, "y");
    }

    /** Midship floors and one whole frame set up amidships to fair the others from. */
    private void firstFrames() {
        int mid = lines.length / 2;
        mid -= (mid - 1) % RIB;
        for (int st = 1; st < lines.length - 1; st += RIB) {
            boolean whole = st == mid || st == mid - 4 * RIB || st == mid + 3 * RIB;
            int low = lowest(st);
            if (st < lines.length / 6 || st > lines.length * 4 / 5) continue;
            for (int k = low; k < (whole ? weather(st) : low + 2); k++) for (int z = -half(st, k); z <= half(st, k); z++) {
                if (z != 0 && skin(st, k, z) && (k == low || Math.abs(z) > half(st, k - 1) || Math.abs(z) == half(st, k))) timber(st, k, z, k == low ? "z" : "y");
            }
            if (whole) for (int z = -half(st, weather(st) - 1); z <= half(st, weather(st) - 1); z++) timber(st, weather(st) - 1, z, "z");
        }
    }

    /** A deck stood on at height k: beams on every rib, boards all over or only down the middle and out to the staging. */
    private void deck(int k, boolean planked) {
        for (int st = 1; st < lines.length - 1; st++) {
            int half = half(st, k - 1);
            for (int z = -half; z <= half; z++) {
                if (skin(st, k - 1, z)) continue;
                lay(st, k - 1, z, planked || Math.abs(z) <= 1 || walkway(st, z));
            }
        }
    }

    private void lay(int st, int k, int z, boolean board) {
        if (board) plank(st, k, z);
        else if (rib(st)) timber(st, k, z, "z");
    }

    /** Boards laid across a skeleton hull so that one can get out to the sides at a few places. */
    private boolean walkway(int st, int z) {
        return cross(st) || z > 0 && yard.chance("boards", st / 6, 0, 1) < 0.4;
    }

    private boolean cross(int st) {
        int n = lines.length;
        return Math.abs(st - n / 4) <= 1 || Math.abs(st - n / 2) <= 1 || Math.abs(st - n * 3 / 4) <= 1;
    }

    private void weatherDeck(boolean planked) {
        int n = lines.length;
        for (int st = 0; st < n; st++) {
            int k = weather(st) - 1, half = half(st, k);
            for (int z = -half; z <= half; z++) {
                if (Math.abs(z) == half) {
                    timber(st, k, z, "x");
                    continue;
                }
                // The waist of a planked ship is still open to the beams.
                boolean open = planked && !afloat && st > n * 0.55 && st < n * 0.68 && Math.abs(z) > 1 && half >= 4;
                lay(st, k, z, planked ? !open : Math.abs(z) <= 1 || cross(st));
            }
        }
        // Where the sheer lifts the deck a step, a wedge makes it a slope.
        for (int st = 0; st + 1 < n; st++) {
            int a = weather(st), b = weather(st + 1);
            if (a == b) continue;
            int low = a < b ? st : st + 1, k = Math.min(a, b);
            String up = (a < b) == (dir > 0) ? "east" : "west";
            for (int z = -half(low, k) + 1; z < half(low, k); z++) {
                if (m.air(x(low), base + k - 1, zc + z)) continue;
                set(low, k, z, yard.hullStairs, "facing", up, "half", "bottom");
            }
        }
    }

    /** A floor over the keel and the bottom timbers. */
    private void hold() {
        int f = holdFloor();
        for (int st = 1; st < lines.length - 1; st++) for (int z = -half(st, f - 1); z <= half(st, f - 1); z++) if (!skin(st, f - 1, z)) plank(st, f - 1, z);
    }

    int holdFloor() {
        return depth >= 7 ? 2 : 1;
    }

    /** Rails and timberheads round the weather deck. */
    private void bulwarks() {
        for (int st = 0; st < lines.length; st++) {
            int k = weather(st), half = half(st, k - 1);
            if (half < 1) continue;
            for (int z = -half; z <= half; z++) {
                boolean edge = Math.abs(z) == half || st == 0;
                if (!edge || !m.air(x(st), base + k, zc + z)) continue;
                if (rib(st)) {
                    timber(st, k, z, "y");
                    if (half >= 4) set(st, k + 1, z, yard.hullSlab, "type", "bottom");
                } else plank(st, k, z);
            }
        }
    }

    /** Companion stairs from deck to deck, one on each side of the middle so that a chase can go round. */
    private void ladders() {
        int[] decks = new int[lower().length + 2];
        decks[0] = holdFloor();
        for (int i = 0; i < lower().length; i++) decks[i + 1] = lower()[i];
        decks[decks.length - 1] = depth;
        int n = lines.length;
        for (int i = 0; i + 1 < decks.length; i++) {
            int rise = decks[i + 1] - decks[i];
            if (rise < 2) continue;
            int first = (int) (n * (i % 2 == 0 ? 0.34 : 0.5));
            boolean up = i % 2 == 0;
            for (int turn = 0; turn < 2; turn++) {
                int foot = turn == 0 ? first : n - 1 - first + (up ? 0 : 0), way = (turn == 0) == up ? 1 : -1;
                if (turn == 1 && n < 36) break;
                int side = turn == 0 ? -1 : 1, top = foot + way * rise, width = lines.beam >= 11 ? 2 : 1;
                int off = lines.beam >= 11 ? 2 : lines.beam >= 7 ? 1 : 0;
                // The narrow lower hull has to have room for it, and the deck above has to be level where it lands.
                if (half(foot, decks[i]) <= off || lines.sheer(top) != 0 && i + 2 == decks.length || top < 2 || top > n - 3) continue;
                width = Math.min(width, half(foot, decks[i]) - off);
                int z0 = side < 0 ? -off - width + 1 : off;
                String d = way * dir > 0 ? "east" : "west";
                yard.flight(x(foot), base + decks[i], zc + z0, d, rise, width, yard.hullStairs);
                // Boards to arrive on, for a skeleton hull.
                for (int j = 0; j <= 1; j++) for (int w = 0; w < width; w++) {
                    int st = top + way * j;
                    if (m.air(x(st), base + decks[i + 1] - 1, zc + z0 + w)) plank(st, decks[i + 1] - 1, z0 + w);
                }
            }
        }
    }

    /**
     * Planks from staging whose edge is {@code from} blocks off the centreline to the deck stood on at world height y,
     * through the side if it is closed there.
     */
    void brow(int x, int width, int side, int from, int y) {
        for (int i = 0; i < width; i++) {
            int st = station(x + i), k = y - base;
            if (st < 1 || st > lines.length - 2) continue;
            int skin = half(st, k - 1);
            for (int c = 0; c < 3; c++) for (int o = Math.max(1, half(st, k) - 2); o < from; o++) m.clear(x + i, y + c, zc + side * o);
            for (int o = from - 1; o >= 1; o--) {
                boolean have = !m.air(x + i, y - 1, zc + side * o);
                if (have && o < skin) break;
                if (!have) m.set(x + i, y - 1, zc + side * o, yard.s.timber);
            }
        }
    }
}
