package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;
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
    /** The woods the finished ships are built of. */
    private final ShipTimbers wood;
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
        wood = ShipTimbers.of(yard.p.get(Params.SHIP_TIMBER));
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
        // No sawn ends, as on the finished ships: a hull is a shape, not a stack of logs.
        m.set(x(st), base + k, zc + z, block.endsWith("_log") ? block.replace("_log", "_wood") : block, props);
    }

    private void timber(int st, int k, int z, String axis) {
        set(st, k, z, yard.hullLog, "axis", axis);
    }

    /** Keel, posts, wales and rails: the second wood, that the lines of the hull are read by. */
    private void spine(int st, int k, int z, String axis) {
        set(st, k, z, wood.wale(), "axis", axis);
    }

    private void plank(int st, int k, int z) {
        set(st, k, z, wood.deck());
    }

    /** Side planking as the ships have it. On the slip the tar has only been brought part of the way forward. */
    private String strakeOf(int st, int k) {
        int y = k - lines.draught;
        if (y >= 0 || afloat || st < lines.length * 0.55 + yard.chance("tar", k, 0, 0) * lines.length * 0.12) return ShipHull.plank(lines, wood, st, y);
        return Math.floorMod(y, 3) == 1 ? wood.strake() : wood.planks();
    }

    private void side(int st, int k, int z) {
        String block = strakeOf(st, k);
        if (block.endsWith("_log")) set(st, k, z, block, "axis", "x");
        else set(st, k, z, block);
    }

    private boolean isWale(int st, int k) {
        return k >= lines.draught && ShipHull.plank(lines, wood, st, k - lines.draught).equals(wood.wale());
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
            // Wales go on before the planks between them, and hold a skeleton hull together.
            boolean wale = Math.abs(z) == half(st, k) && (k == weather(st) - 1 || isWale(st, k) && depth >= 8);
            if (wale) spine(st, k, z, "x");
            else if (planked ? !gap(st, k, z) : k < strake(st, z)) side(st, k, z);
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
        if (planked) {
            bulwarks();
            fair();
        } else timberheads();
        ladders();
        ends();
        if (!afloat && lines.beam >= 9 && lines.length >= 36 && base + castleDeck() + 3 <= ceiling) {
            if (planked) castle();
            else sternFrames();
        }
        lamps();
        if (!afloat && yard.furnish) outfit(planked);
    }

    /**
     * What the shipwrights have carried aboard, against the sides and between the frames: ballast, casks and cable in the
     * hold, and timber, pitch and benches on the decks over it. The middle of every deck stays clear to run along.
     */
    private void outfit(boolean planked) {
        int[] lower = lower();
        for (int i = -1; i < lower.length; i++) {
            int k = i < 0 ? holdFloor() : lower[i];
            for (int st = 4; st < lines.length - 5; st += 5) for (int side : new int[]{-1, 1}) {
                double draw = yard.chance("aboard", st, k, side);
                if (draw < 0.3) continue;
                int run = draw > 0.75 ? 4 : 3;
                for (int j = 0; j < run; j++) piece(st + j, j, k, side, i < 0, (draw - 0.3) / 0.7);
            }
            if (lines.beam >= 11) pillars(k, i + 1 < lower.length ? lower[i + 1] : depth);
        }
    }

    /** Pillars down the middle of a broad hull carry the deck above, and now and then planks are stacked against one. */
    private void pillars(int k, int above) {
        for (int st = 4; st < lines.length - 4; st += 2 * RIB) {
            boolean free = half(st, k) >= 5;
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) for (int v = k; v < above - 1; v++) free &= m.air(x(st + a), base + v, zc + b);
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) free &= !m.air(x(st + a), base + k - 1, zc + b);
            if (!free || m.air(x(st), base + above - 1, zc)) continue;
            for (int v = k; v < above - 1; v++) spine(st, v, 0, "y");
            double draw = yard.chance("pillar", st, k, 0);
            if (draw < 0.45) for (int a = 1; a <= 2; a++) set(st + a, k, 0, draw < 0.2 ? "minecraft:barrel" : wood.planks());
        }
    }

    private void piece(int st, int j, int k, int side, boolean hold, double kind) {
        // As far out as one can stand, which is inside the frames and clear of the turn of the bilge.
        int o = half(st, k);
        while (o > 2 && !(clear(st, k, side * o) && !m.air(x(st), base + k - 1, zc + side * o))) o--;
        int z = side * o;
        if (o < 4 || !clear(st, k, z) || stepped(st, k - 1, z)) return;
        for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) {
            var near = m.get(x(st + a), base + k, zc + z + b);
            if (near != null && near.name.endsWith("_stairs") && "bottom".equals(near.prop("half")) || m.air(x(st + a), base + k - 1, zc + z + b) && inside(st + a, k - 1, z + b)) return;
        }
        if (hold) {
            if (kind < 0.35) set(st, k, z, "minecraft:cobblestone");
            else if (kind < 0.7) {
                set(st, k, z, "minecraft:barrel", "facing", side < 0 ? "south" : "north");
                if (j == 1 && m.air(x(st), base + k + 1, zc + z)) set(st, k + 1, z, "minecraft:barrel", "facing", side < 0 ? "south" : "north");
            } else if (j == 1) set(st, k, z, "minecraft:bamboo_mosaic");
            else m.slab(x(st), base + k, zc + z, "minecraft:bamboo_mosaic_slab", false);
        } else if (kind < 0.4) m.set(x(st), base + k, zc + z, yard.hullLog, "axis", "x");
        else if (kind < 0.6) set(st, k, z, j == 1 ? "minecraft:cauldron" : "minecraft:barrel", j == 1 ? new String[0] : new String[]{"facing", "up"});
        else if (kind < 0.8) {
            if (j == 0) set(st, k, z, "minecraft:crafting_table");
            else m.slab(x(st), base + k, zc + z, yard.s.timberSlab, true);
        } else set(st, k, z, wood.planks());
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

    /**
     * The sterncastle before any of it is boarded: the ribs of the quarters carried on up past the deck, higher and
     * leaning further aft towards the stern, a ribband along their heads and beams across the transom.
     */
    private void sternFrames() {
        int high = castleDeck() - weather(0) + 1;
        int[] before = null;
        for (int st = castleLength() / RIB * RIB; st >= 0; st -= RIB) {
            int foot = weather(st), half = half(st, foot - 1), top = Math.max(2, high - st / RIB), lean = 0;
            if (half < 1) continue;
            for (int i = 0; i < top; i++) {
                int over = st == 0 ? (i + 1) / 2 : st == RIB ? i / 3 : 0;
                boolean cross = st == 0 && (i == top - 1 || i == top / 2);
                for (int z = -half; z <= half; z++) {
                    boolean post = Math.abs(z) == half || st == 0 && half >= 5 && Math.abs(z) == half / 2;
                    if (post) timber(st - over, foot + i, z, "y");
                    else if (cross) spine(st - over, foot + i, z, "z");
                    // Where it leans it is scarfed, never joined by a corner only.
                    if (post && over > lean) timber(st - over, foot + i - 1, z, "y");
                }
                lean = over;
            }
            int[] head = {st - lean, foot + top - 1, half};
            if (before != null) ribband(head, before);
            before = head;
        }
    }

    /** A batten from the head of one frame to the next, level until it drops to the lower one. */
    private void ribband(int[] a, int[] b) {
        for (int st = a[0] + 1; st < b[0]; st++) for (int side : new int[]{-1, 1}) {
            int half = st + 1 == b[0] ? b[2] : a[2];
            spine(st, a[1], side * half, "x");
            if (st + 1 == b[0]) for (int k = b[1]; k < a[1]; k++) spine(st, k, side * half, "y");
        }
    }

    /** The sterncastle of a planked hull: a cabin with its boards still going on, and the highest deck of the yard. */
    private void castle() {
        int end = castleLength(), top = castleDeck();
        for (int st = 0; st <= end; st++) {
            int half = half(st, weather(st) - 1);
            boolean frame = rib(st) || st == 0 || st == end;
            for (int z = -half; z <= half; z++) {
                boolean side = Math.abs(z) == half, back = st == 0;
                if (frame && (side || back && z % 2 == 0)) for (int k = weather(st); k < top - 1; k++) timber(st, k, z, "y");
                else if (side || back) set(st, weather(st), z, wood.planks());
                // Boards above the windows, but not everywhere yet.
                if ((side || back) && !frame && top - 2 > weather(st) + 1 && yard.chance("cabin", st / RIB, z < 0 ? 0 : 1, 0) < 0.6) set(st, top - 2, z, wood.planks());
                if (side || back) spine(st, top - 1, z, back && !side ? "z" : "x");
                else plank(st, top - 1, z);
                // A rail aft and at the sides; the break of the deck is open between the two stairs.
                if (side || back || st == end && Math.abs(z) < half - 3) set(st, top, z, wood.frameFence());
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

    /**
     * Where the planking is still off and the ribs show: a way in low down on each side, and runs of the upper strakes,
     * which go on last, between one wale and the next.
     */
    private boolean gap(int st, int k, int z) {
        if (afloat || Math.abs(z) < half(st, k) || rib(st)) return false;
        double t = st / (lines.length - 1.0);
        boolean near = z < 0 ? t > 0.36 && t < 0.52 : t > 0.6 && t < 0.72;
        if (near && k > depth * 0.42 && k < depth - 1) return true;
        if (k < lines.draught + 1 || t < 0.2 || t > 0.9 || half(st, k - 1) < half(st, k) - 1) return false;
        int band = 0;
        for (int i = k + 1; i < weather(st); i++) if (isWale(st, i)) band++;
        double done = yard.chance("strakes", st / (2 * RIB), band, z < 0 ? 0 : 1);
        return band == 1 ? done < 0.62 : band == 2 && done < 0.25;
    }

    /** Stairs under each strake that stands out over the one below, as on the finished ships. */
    private void fair() {
        for (int st = -1; st <= lines.length; st++) for (int k = 0; k + 1 < weather(st); k++) for (int z = -half(st, k + 1); z <= half(st, k + 1); z++) {
            if (inside(st, k, z) || !m.air(x(st), base + k, zc + z) || m.air(x(st), base + k + 1, zc + z)) continue;
            int in = -Integer.signum(z);
            String to = in != 0 && inside(st, k, z + in) ? Mason.dir(0, in) : inside(st - 1, k, z) ? Mason.dir(-dir, 0) : inside(st + 1, k, z) ? Mason.dir(dir, 0) : null;
            if (to == null) continue;
            String at = strakeOf(st, k);
            String stairs = at.equals(wood.wale()) ? wood.frameStairs() : !at.equals(wood.bottom) ? wood.hullStairs() : at.contains("spruce") ? "minecraft:spruce_stairs" : "minecraft:dark_oak_stairs";
            m.stairs(x(st), base + k, zc + z, stairs, to, true);
        }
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
            spine(st, low, 0, "x");
            // Where the keel lifts to the posts it goes up in solid deadwood, never by a corner.
            for (int o : new int[]{st - 1, st + 1}) {
                int other = o < 0 || o >= n ? low : lowest(o);
                for (int k = low + 1; k < other; k++) spine(st, k, 0, "y");
            }
        }
        for (int k = lowest(n - 1); k <= weather(n - 1) + 3; k++) spine(n - 1, k, 0, "y");
        for (int k = lowest(0); k <= weather(0); k++) spine(0, k, 0, "y");
        // The transom's own frame gives the stern its shape from the first.
        int top = weather(0) - 1;
        for (int z = -half(0, top); z <= half(0, top); z++) spine(0, top, z, "z");
        for (int k = lowest(0) + 1; k < top; k++) for (int z : new int[]{-half(0, k), half(0, k)}) if (half(0, k) > 0) spine(0, k, z, "y");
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
                    spine(st, k, z, "x");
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
                set(low, k, z, wood.deckStairs(), "facing", up, "half", "bottom");
            }
        }
    }

    /** A floor over the keel and the bottom timbers. */
    private void hold() {
        int f = holdFloor();
        for (int st = 1; st < lines.length - 1; st++) for (int z = -half(st, f - 1); z <= half(st, f - 1); z++) if (!skin(st, f - 1, z)) plank(st, f - 1, z);
    }

    /** The bottom rises towards stem and stern; steps on it make the ends of the hold a way up and not a wall. */
    private void ends() {
        int mid = lines.length / 2;
        for (int k = holdFloor(); k < depth - 1; k++) for (int st = 2; st < lines.length - 2; st++) {
            int out = st < mid ? -1 : 1;
            for (int z = -half(st, k) + 1; z < half(st, k); z++) {
                if (!clear(st, k, z) || !clear(st + out, k + 1, z) || m.air(x(st), base + k - 1, zc + z) || m.air(x(st + out), base + k, zc + z)) continue;
                if (stepped(st, k - 1, z) || stepped(st + out, k, z)) continue;
                m.stairs(x(st), base + k, zc + z, wood.deckStairs(), Mason.dir(out * dir, 0), false);
            }
        }
    }

    private boolean clear(int st, int k, int z) {
        for (int i = 0; i < 2; i++) if (!m.air(x(st), base + k + i, zc + z)) return false;
        return inside(st, k, z);
    }

    private boolean stepped(int st, int k, int z) {
        return m.get(x(st), base + k, zc + z).name.endsWith("_stairs");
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
                    if (half >= 4) set(st, k + 1, z, wood.frameSlab(), "type", "bottom");
                } else side(st, k, z);
            }
        }
    }

    /** The station nearest to the one wanted from which a companion stair can go up, or -1. */
    private int foot(int wanted, int way, int rise, int k, int off, boolean last) {
        for (int i = 0; i < lines.length / 2; i++) {
            int st = wanted + (i % 2 == 0 ? i / 2 : -i / 2 - 1), top = st + way * rise;
            if (st < 2 || st > lines.length - 3 || top < 2 || top > lines.length - 3 || half(st, k) <= off) continue;
            if (!last || lines.sheer(top) == 0 && lines.sheer(top + way) == 0) return st;
        }
        return -1;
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
                int way = (turn == 0) == up ? 1 : -1;
                if (turn == 1 && n < 36) break;
                int side = turn == 0 ? -1 : 1, width = lines.beam >= 11 ? 2 : 1;
                int off = lines.beam >= 11 ? 2 : lines.beam >= 7 ? 1 : 0;
                // The narrow lower hull has to have room for it, and the deck above has to be level where it lands.
                int foot = foot(turn == 0 ? first : n - 1 - first, way, rise, decks[i], off, i + 2 == decks.length), top = foot + way * rise;
                if (foot < 0) continue;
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

    /** A lantern every twenty blocks or so of each deck, under the beams of the one above; the ends are left dark. */
    private void lamps() {
        int[] lower = lower();
        for (int i = 0; i <= lower.length; i++) {
            int top = i < lower.length ? lower[i] : depth;
            int lamps = Math.max(1, Math.round(lines.length / 20f));
            for (int n = 0; n < lamps; n++) for (int j = 0; j < 5; j++) {
                int st = (int) (lines.length * (lamps == 1 ? 0.28 : 0.2 + 0.56 * n / (lamps - 1))) + j, z = i % 2 == 0 ? 0 : 1, k = weather(st) > depth && top == depth ? weather(st) - 2 : top - 2;
                if (!m.air(x(st), base + k - 1, zc + z) || !m.air(x(st), base + k, zc + z) || !Yard.carries(m, x(st), base + k + 1, zc + z)) continue;
                yard.lantern(x(st), base + k, zc + z);
                break;
            }
        }
        if (yard.m.is(x(4), base + castleDeck() - 1, zc, wood.deck())) yard.lantern(x(4), base + castleDeck() - 2, zc);
    }

    /** Whether a companion stair comes up through the deck here, and needs the hole over it. */
    private boolean overStair(int x, int y, int z) {
        for (int v = y - 2; v >= y - 4; v--) if (!m.air(x, v, z)) return m.get(x, v, z).name.endsWith("_stairs");
        return false;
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
                if (!have && !(o < skin && overStair(x + i, y, zc + side * o))) m.set(x + i, y - 1, zc + side * o, yard.s.timber);
            }
        }
    }
}
