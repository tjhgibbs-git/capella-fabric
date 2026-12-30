package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.Walker;
import io.github.tjhgibbs.capella.core.blockstate.BlockState;
import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Goes aboard by the gangplank, up and down every stair and ladder, and notes which rooms and corners were never seen. */
final class ShipSurvey {
    final Ship s;
    final Mason m;
    final Walker.World w;
    final Set<Long> seen;

    ShipSurvey(BuildingParams p) {
        s = Ships.raise(p);
        m = Harbour.blocks(p);
        w = (x, y, z) -> {
            BlockState b = m.get(x, y, z);
            return b == null ? "" : b.key();
        };
        seen = Walker.walk(w, s.footX, p.integer(Params.QUAY_HEIGHT), s.footZ, 1 << 20);
        for (int before = -1; before != seen.size(); ) {
            before = seen.size();
            climb();
        }
    }

    private boolean ladder(int x, int y, int z) {
        BlockState b = m.get(x, y, z);
        return b != null && b.name.equals("minecraft:ladder");
    }

    /** From any end of a ladder that has been reached to the other. */
    private void climb() {
        for (int x = -3; x < s.l; x++) for (int z = -s.b; z <= s.b; z++) for (int y = s.decks[0]; y <= s.weather + 16; y++) {
            if (!ladder(x, y, z) || ladder(x, y - 1, z)) continue;
            int top = y;
            while (ladder(x, top, z)) top++;
            List<int[]> ends = new ArrayList<>();
            boolean got = false;
            for (int q : new int[]{y, top}) for (int[] d : new int[][]{{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (Double.isNaN(Walker.stand(w, x + d[0], q, z + d[1]))) continue;
                ends.add(new int[]{x + d[0], q, z + d[1]});
                got |= seen.contains(Walker.key(x + d[0], q, z + d[1]));
            }
            if (got) for (int[] e : ends) if (!seen.contains(Walker.key(e[0], e[1], e[2]))) seen.addAll(Walker.walk(w, e[0], e[1], e[2], 1 << 20));
        }
    }

    /** A bare piece of deck to stand on. */
    private boolean floor(int x, int y, int z) {
        BlockState b = m.get(x, y - 1, z);
        // Not the planks of the ship's side.
        if (y > 0 && Math.abs(z) >= s.side(x)) return false;
        return b != null && b.name.endsWith("_planks") && !w.at(x, y, z).contains("_slab") && !Double.isNaN(Walker.stand(w, x, y, z));
    }

    /** Every room by itself: each hold, the waist, each cabin and each open castle deck. */
    List<String> shut() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i + 1 < s.decks.length; i++) room(out, "deck " + i, 0, s.l, s.decks[i]);
        room(out, "waist", s.aft[0] + 1, s.fore.length > 0 ? s.fore[0] - 1 : s.l - 1, s.weather);
        for (int i = 0; i < s.aft.length; i++) {
            room(out, "cabin " + i, -3, s.aft[i] - 1, s.weather + i * s.storey);
            room(out, "after deck " + i, i + 1 < s.aft.length ? s.aft[i + 1] + 1 : -3, s.aft[i] - 1, s.weather + (i + 1) * s.storey);
        }
        for (int i = 0; i < s.fore.length; i++) {
            room(out, "forecastle " + i, s.fore[i] + 1, s.l + 9, s.weather + i * s.storey);
            room(out, "fore deck " + i, s.fore[i] + 1, i + 1 < s.fore.length ? s.fore[i + 1] - 1 : s.l + 9, s.weather + (i + 1) * s.storey);
        }
        pockets(out);
        return out;
    }

    private void room(List<String> out, String name, int x0, int x1, int y) {
        int all = 0, got = 0;
        for (int x = x0; x <= x1; x++) for (int z = -s.b; z <= s.b; z++) {
            if (!floor(x, y, z)) continue;
            all++;
            if (seen.contains(Walker.key(x, y, z))) got++;
        }
        if (all == 0 || got < all * 0.8) out.add(name + ": " + got + " of " + all);
    }

    private boolean bare(int x, int y, int z) {
        String c = w.at(x, y, z);
        return c.isEmpty() || c.endsWith("air");
    }

    /** Everywhere a jump will take one besides: over crates, up the turn of the bilge. */
    private Set<Long> jump() {
        Set<Long> all = new HashSet<>(seen);
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int y = s.decks[0]; y <= s.weather + 16; y++) for (int x = -3; x < s.l + 9; x++) for (int z = -s.b; z <= s.b; z++) if (seen.contains(Walker.key(x, y, z))) q.add(new int[]{x, y, z});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            double from = Walker.stand(w, c[0], c[1], c[2]);
            boolean room = Double.isNaN(from) || bare(c[0], c[1] + 2, c[2]);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = 1; dy >= -2; dy--) {
                int x = c[0] + d[0], y = c[1] + dy, z = c[2] + d[1];
                double to = Walker.stand(w, x, y, z);
                if (Double.isNaN(to) || to - from > 1.2 || to > from && !room || to < from && !bare(x, c[1] + 1, z)) continue;
                if (all.add(Walker.key(x, y, z))) q.add(new int[]{x, y, z});
                break;
            }
        }
        return all;
    }

    /** Pieces of floor with room to turn round in that nobody can get to. */
    private void pockets(List<String> out) {
        Set<Long> jumped = jump(), done = new HashSet<>();
        for (int y = s.decks[0]; y <= s.weather + 3 * s.storey; y++) for (int x = -3; x < s.l + 9; x++) for (int z = -s.b; z <= s.b; z++) {
            if (!floor(x, y, z) || jumped.contains(Walker.key(x, y, z)) || !done.add(Walker.key(x, y, z))) continue;
            int n = 0;
            ArrayDeque<int[]> q = new ArrayDeque<>();
            q.add(new int[]{x, z});
            while (!q.isEmpty()) {
                int[] c = q.poll();
                n++;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int a = c[0] + d[0], b = c[1] + d[1];
                    if (floor(a, y, b) && !jumped.contains(Walker.key(a, y, b)) && done.add(Walker.key(a, y, b))) q.add(new int[]{a, b});
                }
            }
            // One may look into the boat on its chocks, but not stand in it.
            if (y == s.weather + 1 && x > s.port) continue;
            if (n >= 4) out.add("pocket of " + n + " at " + x + " " + y + " " + z);
        }
    }
}
