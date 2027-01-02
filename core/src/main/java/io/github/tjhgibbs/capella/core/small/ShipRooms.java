package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params.BuildingType;
import io.github.tjhgibbs.capella.core.small.ShipFittings.Kind;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntUnaryOperator;

/**
 * What a ship is divided into and filled with: cargo and a brig in the hold, hammocks and mess tables on the berth
 * deck, a galley under the forecastle, the steerage and above it the cabins aft. Lanes are left clear first, two of
 * them where she is broad enough, so nothing put down can shut a deck off.
 */
final class ShipRooms {
    private final Ship s;
    private final Mason m;
    private final ShipTimbers t;
    private final ShipCastles castles;
    /** Lanes run at these distances from the centreline. */
    private final int lane0, lane1;
    private final ShipFittings fittings;

    ShipRooms(Ship s, ShipCastles castles) {
        this.s = s;
        this.castles = castles;
        m = s.m;
        t = s.t;
        fittings = new ShipFittings(s);
        lane0 = s.b >= 9 ? 3 : 0;
        lane1 = s.b >= 9 ? 4 : s.b >= 5 ? 1 : 0;
    }

    void build() {
        if (s.type == BuildingType.CARRACK && s.l >= 58) secret();
        if (s.l >= 45 && s.b >= 5) for (int i = 0; i + 1 < s.decks.length; i++) {
            bulkhead(i, s.l * 30 / 100);
            bulkhead(i, s.l * 71 / 100);
        }
        // The long halls under the castles are two rooms each.
        for (int i = 0; i < s.aft.length; i++) if (s.aft[i] - castles.stern(i) >= 20) screen(s.weather + i * s.storey, (s.aft[i] + castles.stern(i)) / 2);
        for (int y : s.decks) lanes(y, 0, s.l - 1);
        for (int i = 1; i <= s.aft.length; i++) lanes(s.weather + i * s.storey, castles.stern(Math.min(i, s.aft.length - 1)), s.aft[i - 1]);
        for (int i = 1; i <= s.fore.length; i++) lanes(s.weather + i * s.storey, s.fore[i - 1], castles.stem());
        rooms();
        if (s.furnish) {
            if (lane0 > 0) stations();
            for (int i = 0; i + 1 < s.decks.length; i++) {
                int y = s.decks[i], high = s.decks[i + 1] - 1 - y;
                if (i == s.decks.length - 2 && i > 0) berths(y, high);
                else cargo(y, high, i);
            }
            if (s.l >= 58) brig(s.decks[0]);
            cabins();
            waist();
            openDecks();
        }
        lights();
        if (s.furnish) nooks();
    }

    /** Both ends of every room are to be got to, as well as every stair. */
    private void rooms() {
        for (int i = 0; i + 1 < s.decks.length; i++) ends(s.decks[i], 0, s.l);
        ends(s.weather, s.aft[0] + 1, s.fore.length > 0 ? s.fore[0] - 1 : s.l - 3);
        for (int i = 0; i < s.aft.length; i++) ends(s.weather + i * s.storey, castles.stern(i) + 1, s.aft[i] - 1);
        for (int i = 0; i < s.fore.length; i++) ends(s.weather + i * s.storey, s.fore[i] + 1, castles.stem());
        for (int y : s.decks) s.joinGoals(y);
        for (int i = 1; i < Math.max(s.aft.length, s.fore.length); i++) s.joinGoals(s.weather + i * s.storey);
    }

    private void ends(int y, int x0, int x1) {
        for (int dir = 1; dir >= -1; dir -= 2) end:for (int x = dir > 0 ? x0 : x1; x >= x0 && x <= x1; x += dir) for (int k = 0; k < 4; k++) {
            // On a lane if there are two, to leave the middle for what stands there.
            int z = lane0 > 0 ? 3 - k : k;
            if (!s.pass(x, y, z)) continue;
            s.goals.add(new int[]{x, y, z});
            break end;
        }
    }

    /** A partition across a cabin, open on the lanes, with the head of each opening framed. */
    private void screen(int y, int want) {
        if (s.b < 9) return;
        int top = y + s.storey - 1;
        for (int off = 0; off < 6; off++) for (int sign = -1; sign <= 1; sign += 2) {
            int x = want + sign * off;
            boolean ok = true;
            for (int z = -s.b; z <= s.b; z++) ok &= m.air(x, y, z) ? !s.kept(x, y, z) || Math.abs(z) >= lane0 && Math.abs(z) <= lane1 : Math.abs(z) > lane1 + 1;
            for (int z = lane0; z <= lane1; z++) for (int q = -1; q <= 1; q++) ok &= s.pass(x + q, y, z) && s.pass(x + q, y, -z);
            if (!ok) continue;
            for (int side = -1; side <= 1; side += 2) for (int a = side > 0 ? 0 : 1; a <= s.b && m.air(x, y, side * a); a++) for (int q = y; q < top; q++) {
                boolean door = a >= lane0 && a <= lane1;
                if (door && q < y + 2 || !m.air(x, q, side * a)) continue;
                if (a == lane0 - 1 || a == lane1 + 1) s.log(x, q, side * a, t.wale(), "y");
                else if (door || q == top - 1) s.log(x, q, side * a, t.wale(), "z");
                else m.set(x, q, side * a, t.boards());
            }
            return;
        }
    }

    /** What each deck of a broad ship is for, set out down the middle and, in the broadest, along the sides too. */
    private void stations() {
        int aft = s.l * 30 / 100, fore = s.l * 71 / 100, n = s.decks.length - 1;
        int hold = s.decks[0], berth = s.decks[n - 1];
        fittings.row(hold, 2, aft - 2, 0, 2, Kind.CASKS);
        fittings.sides(hold, 2, aft - 2, lane1, 2, Kind.CASKS);
        fittings.row(hold, fore + 2, s.l, 0, 2, Kind.CABLE);
        if (n > 2) {
            // The orlop: gunner and armourer aft, boatswain and carpenter amidships, the sick in the bows.
            int orlop = s.decks[1];
            fittings.row(orlop, 2, aft - 2, 0, 2, Kind.ARMOURER, Kind.PIKES);
            fittings.sides(orlop, 2, aft - 2, lane1, 2, Kind.PIKES, Kind.CASKS);
            fittings.row(orlop, aft + 2, fore - 2, 0, 3, Kind.CANVAS, Kind.CARPENTER, Kind.CABLE);
            fittings.sides(orlop, aft + 2, fore - 2, lane1, 4, Kind.CARPENTER, Kind.CANVAS);
            fittings.row(orlop, fore + 2, s.l, 0, 2, Kind.SICKBAY);
            fittings.sides(orlop, fore + 2, s.l, lane1, 2, Kind.SICKBAY);
        }
        fittings.row(berth, 2, s.l, 0, 3, Kind.TABLE);
        for (int i = 0; i < s.aft.length; i++) {
            int y = s.weather + i * s.storey, x0 = castles.stern(i) + 2, x1 = s.aft[i] - 2;
            if (i == s.aft.length - 1) {
                fittings.row(y, x0 + 3, x1, 0, 2, Kind.TABLE, Kind.CHARTS);
                fittings.sides(y, x0 + 4, x1, lane1, 2, Kind.CHARTS, Kind.TABLE);
                continue;
            }
            if (i == 0) {
                fittings.row(y, x0, x1, 0, 1, Kind.HELM, Kind.PIKES, Kind.TABLE, Kind.ARMOURER, Kind.CHARTS);
                continue;
            }
            fittings.row(y, x0, x1, 0, 2, Kind.CHARTS, Kind.TABLE, Kind.PIKES);
            fittings.sides(y, x0, x1, lane1, 3, Kind.CHARTS, Kind.ARMOURER, Kind.PIKES);
        }
        for (int i = 0; i < s.fore.length; i++) {
            int y = s.weather + i * s.storey, x0 = s.fore[i] + 2, x1 = i == 0 ? s.l - 2 : castles.stem() - 1;
            if (i == 0) fittings.row(y, x0, x1, 0, 2, Kind.HEARTH, Kind.TABLE, Kind.CASKS, Kind.CABLE);
            else fittings.row(y, x0, x1, 0, 2, Kind.PIKES, Kind.ARMOURER);
            fittings.sides(y, x0, x1, lane1, 2, i == 0 ? Kind.TABLE : Kind.PIKES, Kind.CASKS);
        }
    }

    private void lanes(int y, int x0, int x1) {
        for (int x = x0; x <= x1; x++) for (int z = -s.b; z <= s.b; z++) {
            int a = Math.abs(z);
            // Lanes cross over now and then; there is a way round every mast.
            if (a >= lane0 && a <= lane1 || a <= lane1 && Math.floorMod(x, 9) < 2) s.keep(x, y, z);
        }
    }

    // ---- Below --------------------------------------------------------------------------------

    /** A boarded partition with a doorway on each lane, wherever near {@code want} it does not cut across a stair. */
    private void bulkhead(int deck, int want) {
        int y = s.decks[deck], top = s.decks[deck + 1] - 1;
        for (int off = 0; off < 7; off++) for (int sign = -1; sign <= 1; sign += 2) {
            int x = want + sign * off;
            boolean ok = false;
            // One must be able to walk through: near the ends the bilge rises across the lanes.
            for (int z = -lane1; z <= lane1; z++) if (Math.abs(z) >= lane0) ok |= s.pass(x - 1, y, z) && s.pass(x, y, z) && s.pass(x + 1, y, z);
            for (int z = -s.b; z <= s.b && ok; z++) for (int q = -1; q <= 1; q++) if (s.kept(x + q, y, z) || s.within(x, y, z) && !m.air(x, y, z) && Math.abs(z) < s.lines.half(x, y) - 2) ok = false;
            if (!ok) continue;
            for (int z = -s.b; z <= s.b; z++) for (int q = y; q < top; q++) {
                if (!s.within(x, q, z)) continue;
                int a = Math.abs(z);
                boolean door = a >= lane0 && a <= lane1;
                if (door && q < y + 2) m.clear(x, q, z);
                else if (!door && (a == lane1 + 1 || lane0 > 0 && a == lane0 - 1)) s.log(x, q, z, t.wale(), "y");
                else m.set(x, q, z, t.planks());
            }
            s.dark.add(new int[]{x + 2, y, lane1});
            return;
        }
    }

    /** Stowed goods, stacked against the sides and down the middle in lots of one kind. */
    private void cargo(int y, int high, int deck) {
        for (int x = 1; x < s.l; x++) for (int z = -s.b; z <= s.b; z++) {
            if (!s.free(x, y, z)) continue;
            int a = Math.abs(z), lot = Math.floorDiv(x, 4), row = a <= 2 ? 0 : z > 0 ? 1 : 2;
            double kind = s.hash("lot" + deck, lot, row, 0), gap = s.hash("gap", x, y, z);
            if (kind < (deck == 0 ? 0.24 : 0.36) || gap < 0.10) continue;
            int tall = Math.min(high - 1, 1 + (int) (s.hash("stack", lot, row, deck) * 2.2) + (a > lane1 + 2 ? 1 : 0) - (gap < 0.3 ? 1 : 0));
            for (int k = 0; k < Math.max(1, tall); k++) {
                if (!m.air(x, y + k, z)) break;
                goods(x, y + k, z, deck == 0 ? kind : 0.17 + (kind - 0.36) * 1.3, k);
            }
        }
    }

    private void goods(int x, int y, int z, double kind, int k) {
        if (kind < 0.42) m.set(x, y, z, "minecraft:barrel", "facing", "up", "open", "false");
        else if (kind < 0.58) m.set(x, y, z, "minecraft:barrel", "facing", z > 0 ? "north" : "south", "open", "false");
        else if (kind < 0.70) m.set(x, y, z, "minecraft:hay_block", "axis", "x");
        else if (kind < 0.84) m.set(x, y, z, s.hash("sack", x, y, z) < 0.7 ? "minecraft:white_wool" : "minecraft:light_gray_wool");
        else s.log(x, y, z, t.spar, "x");
    }

    /** A cage of iron in the bows of the hold. */
    private void brig(int y) {
        int x0 = s.l * 74 / 100, high = s.decks[1] - 1 - y;
        for (int x = x0; x < x0 + 6; x++) for (int z = lane1 + 1; z <= s.b; z++) {
            if (!s.within(x, y, z) || !s.full(x, y - 1, z) || m.is(x, y, z, t.wale())) continue;
            boolean bars = z == lane1 + 1 || x == x0 || x == x0 + 5;
            for (int q = y; q < y + high; q++) if (bars || q < y + 3) {
                if (s.within(x, q, z) && !m.is(x, q, z, t.wale())) m.clear(x, q, z);
                if (bars && s.within(x, q, z) && m.air(x, q, z)) m.set(x, q, z, "minecraft:iron_bars");
            }
            s.keep(x, y, z);
        }
        for (int q = y; q < y + 2; q++) if (m.is(x0 + 2, q, lane1 + 1, "minecraft:iron_bars")) m.clear(x0 + 2, q, lane1 + 1);
        if (s.full(x0 + 4, y - 1, lane1 + 2)) m.setIfAir(x0 + 4, y, lane1 + 2, "minecraft:hay_block", "axis", "x");
    }

    /** Hammocks slung between posts along the sides, and mess tables down the middle of a broad ship. */
    private void berths(int y, int high) {
        for (int side = -1; side <= 1; side += 2) for (int x = 4; x < s.l - 6; x += 4) for (int z = lane1 + 1; z < s.b; z += 2) {
            boolean room = true;
            for (int i = 0; i <= 3; i++) room &= i == 3 && m.is(x + i, y, side * z, t.trimFence()) || s.free(x + i, y, side * z);
            // Every third bay is left as a way through to the side.
            if (!room || x / 4 % 3 == 0 || s.hash("sling", x, side, z) < 0.12) continue;
            if (!passable(x, y, side * z)) continue;
            for (int i = 0; i <= 3; i += 3) for (int q = y; q < y + high; q++) m.setIfAir(x + i, q, side * z, t.trimFence());
            String cloth = s.hash("cloth", x, side, z) < 0.6 ? "minecraft:white_wool_slab" : "minecraft:light_gray_wool_slab";
            for (int i = 1; i <= 2; i++) m.slab(x + i, y + 1, side * z, cloth, false);
            if (s.hash("chest", x, side, z) < 0.3) m.set(x + 1, y, side * z, "minecraft:barrel", "facing", "up", "open", "false");
        }
        if (lane0 == 0) return;
        for (int x = 6; x < s.l - 8; x += 9) table(x + 2, y, 0, 5);
    }

    /** Whether a hammock in this bay still leaves a way in to all there is behind it. */
    private boolean passable(int x, int y, int z) {
        int[] from = null;
        for (int[] g : s.goals) if (from == null && g[1] == y && s.pass(g[0], y, g[2])) from = g;
        if (from == null) return true;
        Set<Long> shut = new HashSet<>();
        for (int i = 0; i <= 3; i++) if (s.pass(x + i, y, z)) shut.add(Ship.key(x + i, y, z));
        return s.reach(from[0], y, from[2], shut).size() >= s.reach(from[0], y, from[2], Set.of()).size() - shut.size() - 2;
    }

    /** A board on trestles with a bench down either side. */
    private boolean table(int x0, int y, int z, int len) {
        for (int x = x0; x < x0 + len; x++) for (int q = -1; q <= 1; q++) if (!s.free(x, y, z + q) || !m.air(x, y + 2, z + q)) return false;
        for (int x = x0; x < x0 + len; x++) {
            boolean end = x == x0 || x == x0 + len - 1;
            m.slab(x, y, z, t.trimSlab(), true);
            for (int q = -1; q <= 1; q += 2) m.stairs(x, y, z + q, t.trimStairs(), Mason.dir(0, q), false);
            if (!end && s.hash("board", x, y, z) < 0.35) m.set(x, y + 1, z, "minecraft:candle", "candles", "2", "lit", "true");
        }
        return true;
    }

    /** Corners that crates and bulkheads have shut off are stowed full, so that no deck hides an empty cell. */
    private void nooks() {
        Set<Integer> levels = new TreeSet<>(), floors = new HashSet<>();
        for (int y : s.decks) floors.add(y);
        for (int i = 0; i + 1 < s.decks.length; i++) levels.add(s.decks[i]);
        // The ledges where the planking turns up to the side, and over the counter.
        for (int y = s.decks[0]; y < s.weather - 1; y++) levels.add(y);
        for (int i = 0; i < Math.max(s.aft.length, s.fore.length); i++) levels.add(s.weather + i * s.storey);
        Set<Long> open = new HashSet<>();
        for (int y : levels) {
            List<Set<Long>> parts = new ArrayList<>();
            Set<Long> done = new HashSet<>();
            for (int x = castles.stern(s.aft.length - 1); x <= castles.stem(); x++) for (int z = -s.b; z <= s.b; z++) {
                // Inside her, that is: there are ledges along the outside too, over the wales.
                if (y < s.weather && !s.within(x, y, z)) continue;
                if (done.contains(Ship.key(x, y, z)) || !s.pass(x, y, z)) continue;
                Set<Long> part = s.reach(x, y, z, Set.of());
                done.addAll(part);
                parts.add(part);
            }
            for (Set<Long> part : parts) {
                boolean shelf = y < s.weather && !floors.contains(y);
                if (!shelf && part.size() > (y < s.weather ? 30 : 12)) {
                    open.addAll(part);
                    continue;
                }
                List<int[]> cells = new ArrayList<>();
                boolean bare = true, step = false;
                for (long k : part) {
                    int x = (int) (k >> 40) - 512, z = (int) (k & 0xfffff) - 512;
                    bare &= m.air(x, y, z) && m.air(x, y + 1, z) && !s.head.contains(Ship.key(x, y, z)) && (y < s.weather || s.full(x, y + s.storey - 1, z));
                    if (shelf) for (int i = -1; i <= 1; i += 2) step |= open.contains(Ship.key(x + i, y - 1, z)) && m.air(x + i, y + 1, z) || open.contains(Ship.key(x, y - 1, z + i)) && m.air(x, y + 1, z + i);
                    cells.add(new int[]{x, z});
                }
                if (step) open.addAll(part);
                else if (bare && part.size() <= 40) for (int[] c : cells) goods(c[0], y, c[1], 0.2 + 0.5 * s.hash("nook", c[0] / 3, y, c[1] / 3), 0);
            }
        }
    }

    // ---- Castles ------------------------------------------------------------------------------

    private void cabins() {
        boolean carrack = s.type == BuildingType.CARRACK;
        for (int i = 0; i < s.aft.length; i++) {
            int y = s.weather + i * s.storey, x0 = castles.stern(i) + 1, x1 = s.aft[i] - 1;
            if (i == s.aft.length - 1) greatCabin(y, x0, x1, castles.afterSide(i));
            else {
                if (i == 0) berthsAft(y, x0, x1);
                quarters(y, x0, x1);
            }
        }
        for (int i = 0; i < s.fore.length; i++) {
            int y = s.weather + i * s.storey, x0 = s.fore[i] + 1, x1 = i == 0 ? s.l - 2 : castles.stem() - 1;
            // A broad ship has her hearth in the middle of the deck.
            if (i == 0 && carrack && lane0 == 0) galley(y, x0);
            if (lane0 > 0) for (int x = x0 + 1; x + 6 < x1; x++) if (table(x, y, 0, 5)) x += 8;
            for (int x = x0; x <= x1; x++) for (int side = -1; side <= 1; side += 2) {
                int z = wall(x, y, side);
                if (z == 0 || s.hash("locker", x / 2, i, side) < 0.45) continue;
                double kind = s.hash("kind", x / 3, i, side);
                // Arms and arrows in the fighting storey, stores by the galley.
                if (i > 0 && kind < 0.5) m.set(x, y, z, kind < 0.25 ? "minecraft:fletching_table" : "minecraft:smithing_table");
                else goods(x, y, z, 0.2 + 0.35 * kind, 0);
            }
        }
    }

    /** The free cell nearest the side of the ship at x, or 0. */
    private int wall(int x, int y, int side) {
        for (int z = s.b; z > lane1; z--) if (s.free(x, y, side * z)) return m.air(x, y, side * (z + 1)) ? 0 : side * z;
        return 0;
    }

    /** Bunks, lockers and arms for the ship's officers. */
    private void quarters(int y, int x0, int x1) {
        for (int sd = -1; sd <= 1; sd += 2) for (int x = x0 + 1; x + 2 < x1; x += 4) {
            int z = wall(x, y, sd);
            if (z != 0 && s.free(x + 1, y, z)) bed(x, y, z, "brown");
            int c = wall(x + 2, y, sd);
            if (c != 0) m.set(x + 2, y, c, "minecraft:chest", "facing", Mason.dir(0, -sd));
        }
        if (lane0 > 0) for (int x = x0 + 2; x + 5 < x1; x++) if (table(x, y, 0, 5)) x += 8;
    }

    /** Small cabins either side of the steerage, each with its own door, a bunk and a chest. */
    private void berthsAft(int y, int x0, int x1) {
        if (s.b < 9) return;
        int w = lane1 + 1, high = s.storey - 1;
        for (int side = -1; side <= 1; side += 2) for (int x = x0 + 4; x + 5 < x1; x += 5) {
            boolean room = true;
            for (int i = 0; i <= 5; i++) for (int z = w; z <= w + 3; z++) room &= s.free(x + i, y, side * z) || i == 0 && !s.kept(x, y, side * z) && s.full(x, y, side * z);
            if (!room) continue;
            for (int i = 0; i <= 5; i++) for (int z = w; z <= s.b; z++) for (int q = y; q < y + high; q++) {
                if (i > 0 && i < 5 && z > w || !m.air(x + i, q, side * z) || Math.abs(z) >= s.side(x + i)) continue;
                if (z == w && i % 5 == 0) s.log(x + i, q, side * z, t.wale(), "y");
                else m.set(x + i, q, side * z, t.planks());
            }
            for (int k = 0; k < 2; k++) m.set(x + 2, y + k, side * w, t.door(), "facing", Mason.dir(0, side), "half", k == 0 ? "lower" : "upper", "hinge", "left", "open", "false");
            s.keep(x + 2, y, side * (w + 1));
            int z = wall(x + 1, y, side);
            if (z != 0 && s.free(x + 2, y, z)) bed(x + 1, y, z, "brown");
            int c = wall(x + 4, y, side);
            if (c != 0) m.set(x + 4, y, c, "minecraft:chest", "facing", Mason.dir(0, -side));
            for (int i = 1; i < 5; i++) for (int q = w; q <= s.b; q++) s.keep(x + i, y, side * q);
        }
    }

    private void bed(int x, int y, int z, String colour) {
        m.set(x, y, z, "minecraft:" + colour + "_bed", "facing", "west", "part", "head");
        m.set(x + 1, y, z, "minecraft:" + colour + "_bed", "facing", "west", "part", "foot");
    }

    /** The captain's: carpet, books, a chart table under the stern lights, a bed and a chest worth climbing for. */
    private void greatCabin(int y, int x0, int x1, IntUnaryOperator side) {
        for (int sd = -1; sd <= 1; sd += 2) for (int x = x0 + 1; x <= x1 - 1; x++) {
            int z = wall(x, y, sd);
            if (z == 0) continue;
            int n = Math.floorMod(x - x0, 5);
            if (sd < 0 && x == x0 + 1 && s.free(x + 1, y, z)) bed(x, y, z, "red");
            else if (n == 1 && (sd > 0 || x > x0 + 2)) {
                m.set(x, y, z, "minecraft:bookshelf");
                if (s.storey > 4) m.set(x, y + 1, z, "minecraft:bookshelf");
            } else if (n == 3) m.set(x, y, z, sd > 0 ? "minecraft:chest" : "minecraft:barrel", "facing", Mason.dir(0, -sd));
        }
        if (side.applyAsInt(Math.max(0, x0)) - 1 <= lane1 && x1 - x0 >= 4) {
            // So narrow a cabin has its things right aft, and one walks between them.
            boolean clear = true;
            for (int x = x0; x <= x0 + 1; x++) for (int z = -1; z <= 1; z++) clear &= s.pass(x, y, z) && m.air(x, y, z);
            if (clear) {
                bed(x0, y, -1, "red");
                m.set(x0, y, 1, "minecraft:chest", "facing", "north");
                m.set(x0 + 1, y, 1, "minecraft:bookshelf");
            }
        }
        int desk = x0 + 2;
        if (s.b >= 6 && m.air(desk, y, 0) && m.air(desk, y, 1) && m.air(desk, y, -1) && m.air(desk, y + 1, 1)) {
            // Across the cabin if there is a way round behind it, else to one side.
            boolean past = false;
            for (int z = -2; z <= 2; z += 4) past |= s.pass(desk - 1, y, z) && s.pass(desk, y, z) && s.pass(desk + 1, y, z);
            for (int z = past ? -1 : 0; z <= 1; z++) {
                m.slab(desk, y, z, t.frameSlab(), true);
                s.keep(desk, y, z);
            }
            m.set(desk, y + 1, 1, "minecraft:candle", "candles", "3", "lit", "true");
            m.stairs(desk - 1, y, 0, t.trimStairs(), "west", false);
        }
        for (int x = x0; x <= x1; x++) for (int z = -Math.min(2, side.applyAsInt(x) - 2); z <= Math.min(2, side.applyAsInt(x) - 2); z++) {
            if (m.air(x, y, z) && s.full(x, y - 1, z)) m.set(x, y, z, Math.abs(z) == 2 ? "minecraft:yellow_carpet" : "minecraft:red_carpet");
        }
    }

    /** A brick hearth against the ship's side, with its pots. */
    private void galley(int y, int x0) {
        for (int x = x0 + 1; x < s.l - 6; x++) {
            int z = wall(x, y, -1), a = wall(x - 1, y, -1), b = wall(x + 1, y, -1);
            if (z == 0 || a != z || b != z) continue;
            for (int i = -1; i <= 1; i++) for (int q = y; q < y + s.storey - 1; q++) if (i != 0 || q > y) m.set(x + i, q, z, "minecraft:bricks");
            m.set(x, y - 1, z, "minecraft:bricks");
            m.set(x, y, z, "minecraft:campfire", "lit", "true", "facing", "south", "signal_fire", "false");
            if (s.free(x + 1, y, z + 1)) m.set(x + 1, y, z + 1, "minecraft:cauldron");
            if (s.free(x - 1, y, z + 1)) m.set(x - 1, y, z + 1, "minecraft:smoker", "facing", "south", "lit", "false");
            s.keep(x, y, z + 1);
            return;
        }
    }

    /** Cover on the open deck: barrels and coils by the bulwark, clear of the stairs. */
    private void waist() {
        if (s.l >= 90 && s.b >= 9) skiff(s.port + s.portWide + 2, s.weather);
        if (s.l >= 70 && s.b >= 9) midships(s.weather);
        for (int side = -1; side <= 1; side += 2) for (int x = s.aft[0] + 2; x < (s.fore.length > 0 ? s.fore[0] : s.l - 6); x++) {
            if (s.b < 4 || s.hash("deck", x / 3, side, 0) > 0.34) continue;
            int z = wall(x, s.weather, side);
            if (z == 0 || !m.air(x, s.weather + 2, z)) continue;
            goods(x, s.weather, z, 0.17 + 0.5 * s.hash("lash", x / 3, side, 0), 0);
        }
    }

    /** Down the middle of a big waist, between the crossings: gratings, a capstan and spare spars, each with a lane round it. */
    private void midships(int y) {
        int turn = 0;
        for (int x = s.aft[0] + s.storey + 5; x < s.fore[0] - s.storey - 4; x++) {
            int kind = turn % 3, half = kind == 2 ? 3 : 2;
            if (!bare(x, 0, y, half + 1, 2)) continue;
            turn++;
            if (kind == 0) capstan(x, y);
            else if (kind == 1) grating(y, x);
            else spars(x, 0, y, half);
            x += 2 * half + 1;
        }
        // Lots of cargo lashed down between the lanes and the bulwarks.
        for (int side = -1; side <= 1; side += 2) for (int x = s.aft[0] + s.storey + 4; x < s.fore[0] - s.storey - 4; x++) {
            int z = side * ((lane1 + s.b) / 2);
            if (s.b < 12 || s.hash("lot", x, side, y) < 0.7 || !bare(x, z, y, 3, 2)) continue;
            double kind = s.hash("bale", x, side, y);
            if (kind < 0.35) spars(x, z, y, 2);
            else for (int dx = -1; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                goods(x + dx, y, z + side * dz, 0.17 + 0.5 * kind, 0);
                if (dx < 1 && dz == 0) goods(x + dx, y + 1, z, 0.17 + 0.5 * kind, 1);
            }
            x += 8;
        }
        // Ropes coiled down by the bulwarks.
        for (int side = -1; side <= 1; side += 2) for (int x = s.aft[0] + s.storey + 3; x < s.fore[0] - s.storey - 3; x += 7) {
            int z = wall(x, y, side);
            if (z == 0 || s.hash("coil", x, side, 0) < 0.4 || !s.free(x + 1, y, z) || !m.air(x, y + 2, z) || !m.air(x + 1, y + 2, z)) continue;
            m.slab(x, y, z, "minecraft:brown_wool_slab", false);
            m.slab(x + 1, y, z, "minecraft:brown_wool_slab", false);
        }
    }

    /** A clear piece of open deck round (x, z) that no one needs to step on to a stair. */
    private boolean bare(int x, int z, int y, int half, int across) {
        for (int dx = -half; dx <= half; dx++) for (int dz = -across; dz <= across; dz++) {
            if (!m.air(x + dx, y, z + dz) || !m.air(x + dx, y + 1, z + dz) || !m.air(x + dx, y + 2, z + dz) || !s.full(x + dx, y - 1, z + dz) || s.feet.contains(Ship.key(x + dx, y, z + dz))) return false;
            if (z != 0 && s.kept(x + dx, y, z + dz)) return false;
        }
        return true;
    }

    /** Spare yards, stacked three and one. */
    private void spars(int x, int z, int y, int half) {
        for (int dx = -half; dx <= half; dx++) for (int dz = -1; dz <= 1; dz++) {
            s.log(x + dx, y, z + dz, t.spar, "x");
            if (dz == 0 && Math.abs(dx) < half) s.log(x + dx, y + 1, z, t.spar, "x");
        }
    }

    /** The drum that raises the yards, with its bars shipped. */
    private void capstan(int x, int y) {
        for (int dx = -1; dx <= 1; dx++) for (int z = -1; z <= 1; z++) if (dx != 0 || z != 0) m.slab(x + dx, y, z, t.frameSlab(), false);
        for (int q = y; q < y + 2; q++) s.log(x, q, 0, t.wale(), "y");
        for (int k = 1; k <= 2; k++) for (int side = -1; side <= 1; side += 2) {
            m.set(x + side * k, y + 1, 0, t.trimFence());
            m.set(x, y + 1, side * k, t.trimFence());
        }
        m.slab(x, y + 2, 0, t.frameSlab(), false);
    }

    // ---- Open decks of the castles ------------------------------------------------------------

    private void openDecks() {
        for (int i = 0; i < s.aft.length; i++) {
            int y = s.weather + (i + 1) * s.storey, x1 = s.aft[i] - 1;
            boolean poop = i == s.aft.length - 1;
            int x0 = poop ? castles.stern(i) + 1 : s.aft[i + 1] + 1;
            if (poop && s.type != BuildingType.COG && s.b >= 6) awning(y, x0 + 1, x1 - 2, castles.afterSide(i).applyAsInt(x0) - 2);
            if (i == 0) binnacle(y, x1);
            else if (s.b >= 9) grating(y, (x0 + x1) / 2);
            seats(y, x0, x1);
        }
        boolean cable = s.b < 7;
        // Without a forecastle the cable comes in over the open bow.
        if (s.fore.length == 0 && s.b >= 4) windlass(s.weather, s.main.x() + 4, s.l * 80 / 100);
        for (int i = 0; i < s.fore.length; i++) {
            int y = s.weather + (i + 1) * s.storey, x0 = s.fore[i] + 1;
            boolean head = i == s.fore.length - 1;
            if (!cable) cable = windlass(y, x0 + 1, head ? castles.stem() - 6 : s.fore[i + 1] - 3);
            if (s.b >= 7) grating(y, x0 + 2);
            seats(y, x0, head ? castles.stem() - 2 : s.fore[i + 1] - 1);
        }
    }

    /** Benches with their backs to the breastwork, lockers between them. */
    private void seats(int y, int x0, int x1) {
        for (int side = -1; side <= 1; side += 2) for (int x = x0; x <= x1; x++) {
            int z = wall(x, y, side), n = Math.floorMod(x - x0, 7);
            if (Math.abs(z) < 3 || n == 0 || n > 4 || !m.air(x, y + 2, z)) continue;
            if (n < 4) m.stairs(x, y, z, t.trimStairs(), Mason.dir(0, side), false);
            else m.set(x, y, z, s.hash("locker", x, y, side) < 0.5 ? "minecraft:chest" : "minecraft:barrel", "facing", Mason.dir(0, -side));
        }
    }

    /** The compass in its case, by the helmsman's hand at the fore edge of the quarterdeck. */
    private void binnacle(int y, int x) {
        for (int k = 1; k <= 4; k++) for (int z : new int[]{0, 1, -1}) {
            int at = x - k;
            if (!m.air(at, y, z) || !m.air(at, y + 1, z) || !s.full(at, y - 1, z) || !m.air(at - 1, y, z) || s.b < 6) continue;
            s.log(at, y, z, t.wale(), "y");
            m.set(at, y + 1, z, "minecraft:lantern", "hanging", "false");
            for (int side = -1; side <= 1; side += 2) if (m.air(at, y, z + side)) {
                m.set(at, y, z + side, t.trapdoor(), "facing", Mason.dir(0, side), "half", "bottom", "open", "true");
            }
            return;
        }
    }

    /** A low coaming with a grating over it, to let air down to the cabins. */
    private void grating(int y, int xc) {
        for (int off = 0; off < 9; off++) for (int sign = -1; sign <= 1; sign += 2) {
            int x = xc + sign * off;
            boolean room = true;
            for (int dx = -2; dx <= 2; dx++) for (int z = -2; z <= 2; z++) room &= m.air(x + dx, y, z) && m.air(x + dx, y + 1, z) && s.full(x + dx, y - 1, z);
            if (!room) continue;
            for (int dx = -2; dx <= 2; dx++) for (int z = -2; z <= 2; z++) {
                if (Math.abs(dx) == 2 || Math.abs(z) == 2) m.slab(x + dx, y, z, t.frameSlab(), false);
                else m.set(x + dx, y, z, t.trapdoor(), "facing", "north", "half", "top", "open", "false");
            }
            return;
        }
    }

    /** The barrel that heaves the cable in, between its two bitts. */
    private boolean windlass(int y, int x0, int x1) {
        int half = Math.max(2, Math.min(3, s.b / 3));
        for (int x = x1; x >= x0; x--) {
            boolean room = true;
            for (int z = -half; z <= half; z++) for (int dx = -1; dx <= 1; dx++) room &= m.air(x + dx, y, z) && s.full(x + dx, y - 1, z);
            // And a way past it on both sides.
            for (int z = half + 1; z <= half + 2; z++) for (int dx = -1; dx <= 1; dx++) room &= s.pass(x + dx, y, z) && s.pass(x + dx, y, -z);
            if (!room) continue;
            for (int z = -half; z <= half; z++) {
                if (Math.abs(z) == half) for (int q = 0; q < 2; q++) s.log(x, y + q, z, t.wale(), "y");
                else s.log(x, y, z, t.spar, "z");
            }
            return true;
        }
        return false;
    }

    /** Striped cloth on four or six posts, shade for the poop. */
    private void awning(int y, int x0, int x1, int w) {
        x1 = Math.min(x1, x0 + 8);
        if (x1 - x0 < 3 || w < 2) return;
        // A mast may come up through it, and nothing else.
        for (int x = x0; x <= x1; x++) for (int z = -w; z <= w; z++) for (int q = y; q <= y + 3; q++) if (!m.air(x, q, z) && z != 0) return;
        for (int x : new int[]{x0, x1}) for (int z = -w; z <= w; z += 2 * w) for (int q = y; q < y + 3; q++) m.set(x, q, z, t.trimFence());
        for (int x = x0; x <= x1; x++) for (int z = -w; z <= w; z++) if (m.air(x, y + 3, z)) {
            m.slab(x, y + 3, z, Math.floorMod(x - x0, 4) < 2 ? "minecraft:red_wool_slab" : "minecraft:white_wool_slab", false);
        }
    }

    /** The ship's boat, stowed on chocks before the main mast. */
    private void skiff(int x0, int y) {
        int len = Math.min(11, s.fore[0] - s.storey - 2 - x0);
        if (len < 7) return;
        HullLines boat = new HullLines(len, 5, 1, 1, HullLines.Form.BOAT);
        for (int x = 0; x < len; x++) for (int k = -1; k <= 1; k++) {
            int h = boat.half(x, k);
            for (int z = -h; z <= h; z++) {
                boolean shell = k < 0 || Math.abs(z) == h || Math.abs(z) > boat.half(x - 1, k) || Math.abs(z) > boat.half(x + 1, k) || boat.half(x - 1, k) <= 0 || boat.half(x + 1, k) <= 0;
                if (k == 1 && shell) m.slab(x0 + x, y + 2, z, t.frameSlab(), false);
                else if (shell) ShipHull.lay(m, x0 + x, y + 1 + k, z, k < 0 ? t.trimPlanks() : t.strake());
                if (k == 0 && Math.abs(z) > boat.half(x, -1) && z != 0) m.stairs(x0 + x, y, z, t.trimStairs(), Mason.dir(0, -z), true);
                if (k == 0 && !shell && x % 3 == 0) m.slab(x0 + x, y + 1, z, t.trimSlab(), false);
            }
        }
        for (int x = x0 - 1; x <= x0 + len; x++) for (int z = -3; z <= 3; z++) s.keep(x, y, z);
    }

    /**
     * A ladder in the thickness of the stern, from the berth deck to the captain's cabin, boarded in on the decks
     * between: the quiet way up for whoever finds the locker door.
     */
    private void secret() {
        int lo = s.decks[s.decks.length - 2];
        // To the highest cabin with room for it. As far aft as the hull is wide enough to hide it, against the side if it can be, else a little way in.
        for (int last = s.aft.length - 1; last >= 0; last--) for (int in = 1; in <= 4; in++) for (int x = 3; x <= s.aft[last] - 3; x++) {
            int z = -(castles.afterSide(last).applyAsInt(x) - in);
            boolean room = z < -2;
            for (int q = lo; q < s.weather; q++) room &= s.within(x, q, z);
            if (!room) continue;
            shaft(x, z, lo, s.weather + last * s.storey);
            return;
        }
    }

    private void shaft(int x, int z, int lo, int hi) {
        for (int q = lo; q < hi + s.storey - 1; q++) {
            boolean floor = q == hi - 1 || q == s.weather - 1;
            for (int i = s.aft.length; i > 0; i--) floor |= q == s.weather + i * s.storey - 1;
            if (!s.full(x, q, z - 1)) m.set(x, q, z - 1, t.planks());
            for (int dx = -1; dx <= 1; dx += 2) if (!floor) m.set(x + dx, q, z, t.planks());
            if (!floor) m.set(x, q, z + 1, t.planks());
            m.clear(x, q, z);
            if (q < hi) m.set(x, q, z, "minecraft:ladder", "facing", "south");
        }
        for (int y : new int[]{lo, hi}) {
            for (int k = 0; k < 2; k++) m.set(x, y + k, z + 1, t.door(), "facing", "north", "half", k == 0 ? "lower" : "upper", "hinge", "left", "open", "false");
            s.goals.add(new int[]{x, y, z + 2});
            for (int k = 2; k <= 3; k++) s.keep(x, y, z + k);
            // From the door to the lane.
            for (int q = z + 2; q <= -lane0; q++) s.keep(x, y, q);
        }
    }

    // ---- Lights -------------------------------------------------------------------------------

    private void lights() {
        for (int[] c : s.dark) for (int i = 0; i + 1 < s.decks.length; i++) if (s.decks[i] == c[1]) near(c[0], s.decks[i + 1] - 1, c[2]);
        for (int i = 0; i + 1 < s.decks.length; i++) {
            // People live on the deck under the weather deck; the holds are meant to have dark corners.
            boolean berths = i == s.decks.length - 2 && i > 0;
            int step = berths ? 9 : s.l >= 80 ? 14 : 10, n = 0;
            for (int x = s.l / 6; x < s.l * 0.9; x += step) if (berths || s.hash("lamp", x, i, 0) > 0.25) hang(x, s.decks[i + 1] - 1, n++ % 2 == 0 ? lane1 : -lane1);
        }
        for (int i = 0; i < s.aft.length; i++) for (int x = castles.stern(i) + 3; x < s.aft[i] - 1; x += 8) hang(x, s.weather + (i + 1) * s.storey - 1, lane0);
        for (int i = 0; i < s.fore.length; i++) hang(s.fore[i] + 3, s.weather + (i + 1) * s.storey - 1, lane0);
        if (s.type != BuildingType.COG) return;
        int x = castles.stern(0), y = s.weather + s.storey;
        while (!m.air(x, y, 0)) y++;
        if (m.get(x, y - 1, 0).name.endsWith("_slab")) y--;
        for (int k = 0; k < 2; k++) m.set(x, y + k, 0, t.frameFence());
        m.set(x, y + 2, 0, "minecraft:lantern", "hanging", "false");
    }

    /** Hangs a lantern at the given side if it can, else at the other. */
    private void hang(int x, int ceiling, int z) {
        for (int dx = 0; dx < 3; dx++) for (int side = 1; side >= -1; side -= 2) if (lantern(x + dx, ceiling, side * z)) return;
    }

    /** One lantern as near as may be to a stair or a door, unless there is light there already. */
    private void near(int x, int ceiling, int z) {
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (m.is(x + dx, ceiling - 1, z + dz, "minecraft:lantern")) return;
        for (int r = 0; r <= 3; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) == r && lantern(x + dx, ceiling, z + dz)) return;
        }
    }

    private boolean lantern(int x, int ceiling, int z) {
        if (s.head.contains(Ship.key(x, ceiling - 1, z)) || !s.full(x, ceiling, z)) return false;
        for (int k = 1; k <= 3; k++) if (!m.air(x, ceiling - k, z)) return false;
        m.set(x, ceiling - 1, z, "minecraft:lantern", "hanging", "true");
        return true;
    }
}
