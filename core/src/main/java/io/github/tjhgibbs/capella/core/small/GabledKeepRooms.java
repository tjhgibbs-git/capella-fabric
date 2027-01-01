package io.github.tjhgibbs.capella.core.small;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The inside of a keep or a great tower, storey by storey. Broad storeys are laid out as at Rochester or Hedingham, grown up:
 * an arcade on piers carries the walls above and parts a tall hall from the aisles round it, with a gallery over the aisles.
 * Narrow ones are a single room with a loft. Stairs go up one storey only and the next start at the far end, so that every
 * floor has to be crossed.
 */
final class GabledKeepRooms {
    enum Role { ENTRANCE, GREAT_HALL, LIBRARY, CHAPEL, ARMOURY, COUNCIL, GARRISON, STORES, SOLAR, BEDCHAMBER, STUDY, TREASURY, LOOKOUT }

    /** What the storeys of the main block are for, from the ground up, and then over again from the third. */
    static final Role[] KEEP = {Role.ENTRANCE, Role.GREAT_HALL, Role.LIBRARY, Role.CHAPEL, Role.ARMOURY, Role.COUNCIL, Role.GARRISON, Role.STORES};
    /** And of whatever stands on top of it. */
    static final Role[] LORD = {Role.SOLAR, Role.BEDCHAMBER, Role.STUDY, Role.COUNCIL, Role.ARMOURY};

    /** A storey: people stand at {@code from}, and at {@code to} on the next. */
    private record Storey(int from, int to, Role role) {
    }

    /** A plan rectangle, ends included. */
    record Rect(int x0, int z0, int x1, int z1) {
        int w() {
            return x1 - x0 + 1;
        }

        int l() {
            return z1 - z0 + 1;
        }

        int cx() {
            return (x0 + x1) / 2;
        }

        int cz() {
            return (z0 + z1) / 2;
        }

        Rect in(int d) {
            return new Rect(x0 + d, z0 + d, x1 - d, z1 - d);
        }
    }

    private final Masses b;
    private final Mason m;
    private final Style s;
    private final GabledKeepFront front;
    /** Cells that are somebody's way through. */
    private final Set<Long> keep = new HashSet<>();
    private final GabledKeepFittings fit;
    private Masses.Mass a, next;
    private Rect in;
    /** Where the stairs of the storey in hand stand: at the far or the near end of a broad one, in the south or north corner of a narrow one. */
    private int end;

    GabledKeepRooms(Masses b, GabledKeepFront front) {
        this.b = b;
        this.front = front;
        m = b.m;
        s = b.s;
        fit = new GabledKeepFittings(b, keep);
    }

    void fit(List<Masses.Mass> tiers, Role[] low, Role[] high) {
        end = 1;
        int used = 0;
        for (int t = 0; t < tiers.size(); t++) {
            a = tiers.get(t);
            next = t + 1 < tiers.size() ? tiers.get(t + 1) : null;
            fit.in(a);
            in = new Rect(a.x0 + a.thick, a.z0 + a.thick, a.x1 - a.thick, a.z1 - a.thick);
            List<Storey> storeys = storeys(t == 0 ? low : high, t == 0 ? 0 : used);
            used = t == 0 ? 0 : used + storeys.size();
            if (next != null) ring();
            if (in.w() < 9 || in.l() < 9) {
                turret(storeys);
                continue;
            }
            boolean attic = next == null && attic();
            for (int i = 0; i < storeys.size(); i++) {
                Storey st = storeys.get(i);
                boolean top = i == storeys.size() - 1;
                if (!top || next != null || attic) floor(in, st.to, top && next != null || !top && paved(storeys.get(i + 1).role));
                // The last flight under a narrower block comes up inside it unless there is room to walk round it.
                int ring = next == null ? 99 : next.x0 - a.x0 - a.thick;
                boolean inset = top && next != null && ring < 4;
                boolean stairs = !top || next != null || attic;
                if (Math.min(in.w(), in.l()) >= 23 && !inset) aisled(st, stairs);
                else chamber(st, stairs, inset ? ring + next.thick : 0);
                end = -end;
            }
            if (attic) attic(a.top);
            if (a.y0 == a.lines[0] && t == 0 && a.lines.length > 2) balconies(storeys);
        }
    }

    /** The storeys of a block: one to a stage, or two where a stage is tall and its room has no use for the height. */
    private List<Storey> storeys(Role[] roles, int first) {
        List<Storey> out = new ArrayList<>();
        int n = first;
        for (int i = 0; i + 1 < a.lines.length; i++) {
            int from = a.lines[i], to = a.lines[i + 1];
            Role r = role(roles, n);
            int parts = r == Role.ENTRANCE || r == Role.GREAT_HALL || to - from < 18 ? 1 : to - from < 30 ? 2 : (to - from) / 11;
            for (int k = 0; k < parts; k++) {
                out.add(new Storey(from + k * (to - from) / parts, from + (k + 1) * (to - from) / parts, role(roles, n)));
                n++;
            }
        }
        // A lord lives at the top of the house.
        if (roles == KEEP && next == null && out.size() > 2) {
            Storey last = out.remove(out.size() - 1);
            out.add(new Storey(last.from, last.to, Role.BEDCHAMBER));
        }
        return out;
    }

    private static Role role(Role[] roles, int n) {
        return n < roles.length ? roles[n] : roles[roles == KEEP ? 2 + (n - 2) % (roles.length - 2) : n % roles.length];
    }

    // ---- Floors and roofs ------------------------------------------------------------------------

    private void floor(Rect r, int y, boolean stone) {
        for (int x = r.x0; x <= r.x1; x++) for (int z = r.z0; z <= r.z1; z++) m.set(x, y - 1, z, stone ? flag(x, z) : board(x, z, r));
    }

    private static boolean paved(Role r) {
        return r == Role.ENTRANCE || r == Role.CHAPEL || r == Role.ARMOURY || r == Role.STORES;
    }

    /** Boards laid between beams that show in the floor. */
    private String board(int x, int z, Rect r) {
        int dx = Math.abs(x - r.cx()), dz = Math.abs(z - r.cz());
        boolean rim = x == r.x0 || x == r.x1 || z == r.z0 || z == r.z1;
        return rim ? s.timberLog : dx % 6 == 3 && dz % 6 == 3 ? s.timberLog : s.timber;
    }

    /** Flags in squares of four, set off by dark corner stones. */
    private String flag(int x, int z) {
        int i = Math.floorMod(x - in.cx(), 4), k = Math.floorMod(z - in.cz(), 4);
        return (i == 2 && k == 2 ? s.floorBorder : i == 2 || k == 2 ? s.floorAccent : s.floorField).block(b.seed, x, 0, z, 0);
    }

    /** Whether there is a room to be had under the roof. */
    private boolean attic() {
        return switch (a.roof) {
            case FLAT -> true;
            case SPIRE -> false;
            default -> Math.min(in.w(), in.l()) >= 13;
        };
    }

    /** The space between the walls of a block and the narrower one standing on it: a walk under the roof behind the gables, or solid. */
    private void ring() {
        int y = a.top, deep = next.x0 - in.x0;
        for (int x = in.x0; x <= in.x1; x++) for (int z = in.z0; z <= in.z1; z++) {
            if (x >= next.x0 && x <= next.x1 && z >= next.z0 && z <= next.z1) continue;
            m.set(x, y - 1, z, flag(x, z));
            if (deep < 2) for (int k = y; k <= y + 12 && m.air(x, k, z); k++) if (under(x, k, z)) b.set(b.calm, x, k, z);
        }
        if (deep < 2) return;
        for (int side = 0; side < 4; side++) {
            front.door(next, side, y, next.length(side) >= 19 ? 1 : 0, 3, 2);
            for (int c = -2; c <= 2; c++) for (int d = -3; d <= 4; d++) for (int k = 0; k < 3; k++) {
                keep.add(Masses.key(next.x(side, next.length(side) / 2 + c, d), y + k, next.z(side, next.length(side) / 2 + c, d)));
            }
            int n = next.length(side), mid = n / 2;
            for (int c = -1; c <= 1; c += 2) for (int u = 4; u < n / 2 + deep; u += 7) fit.sconce(next, side, mid + c * u, y);
            if (b.furnish && deep >= 4) for (int c = -1; c <= 1; c += 2) for (int u = 5; u < a.length(side) / 2 - a.thick - 5; u += 6) {
                fit.piece(a, side, a.length(side) / 2 + c * u, y, u % 12 == 5 ? GabledKeepFittings.CRATES : GabledKeepFittings.BENCH);
            }
        }
    }

    /** Whether something covers a place. */
    private boolean under(int x, int y, int z) {
        for (int k = y + 1; k < y + 24; k++) if (!m.air(x, k, z)) return true;
        return false;
    }

    /** The space under the last roof, boarded, with collar beams overhead to hang the lamps from; or a flat roof to stand on. */
    private void attic(int y) {
        if (a.roof == io.github.tjhgibbs.capella.core.params.Params.PartRoof.FLAT) return;
        Rect r = in;
        for (int x = r.cx() - r.w() / 2 + 2; x <= r.x1; x++) {
            if (Math.floorMod(x - r.cx(), 6) != 3) continue;
            int tie = y + 7;
            for (int z = r.z0 - 2; z <= r.z1 + 2; z++) if (m.air(x, tie, z) && under(x, tie, z)) m.set(x, tie, z, s.timberLog, "axis", "z");
            for (int c = -1; c <= 1; c += 2) for (int z : r.l() >= 17 ? new int[]{r.cz() + c * 5} : new int[]{r.cz() + c * 3}) if (!m.air(x, tie, z)) {
                m.setIfAir(x, tie - 1, z, "minecraft:iron_chain", "axis", "y");
                m.setIfAir(x, tie - 2, z, "minecraft:lantern", "hanging", "true");
            }
        }
        if (b.furnish) fit.furnish(Role.TREASURY, r, r.in(3), y, 6, null);
    }

    // ---- A broad storey --------------------------------------------------------------------------

    private void aisled(Storey st, boolean stairs) {
        int w = Math.min(in.w(), in.l()), deep = next != null ? Math.max(4, next.x0 - in.x0) : Math.clamp(w / 6, 4, 8);
        if (w - 2 * deep - 6 < 9) deep = (w - 15) / 2;
        int[] px = piers(in.x0 + deep + 1, in.x1 - deep - 1), pz = piers(in.z0 + deep + 1, in.z1 - deep - 1);
        int high = st.to - st.from, galleries = high < 12 ? 0 : Math.max(1, (int) Math.round(high / 11.0) - 1);
        int[] levels = new int[galleries + 2];
        for (int i = 0; i < levels.length; i++) levels[i] = st.from + i * high / (levels.length - 1);
        Rect well = new Rect(px[0] + 2, pz[0] + 2, px[px.length - 1] - 2, pz[pz.length - 1] - 2);
        pave(st, well);
        for (int l = 0; l + 1 < levels.length; l++) {
            int from = levels[l], to = levels[l + 1];
            if (l > 0) gallery(from, px, pz);
            arcade(from, to - 2, px, pz, l > 0);
            pilasters(from, to - 2, px, pz);
        }
        // Piers standing in the hall itself, where it is too broad for one span.
        int qx = px.length / 3, qz = pz.length / 3;
        if (well.w() > 27 || well.l() > 27) for (int i : new int[]{qx, px.length - 1 - qx}) for (int k : new int[]{qz, pz.length - 1 - qz}) {
            if (i > 0 && k > 0) pier(px[i], pz[k], st.from, st.to - 2);
        }
        beams(well, st.to - 2, px);
        int[] size = NewelStair.fit(Math.min(7, deep));
        int clear = 2 * size[0] + size[1];
        if (stairs) for (int sz = -1; sz <= 1; sz += 2) {
            int x = end > 0 ? in.x1 - clear + 1 : in.x0, z = sz > 0 ? in.z1 - clear + 1 : in.z0;
            new NewelStair(b, x, z, size[0], size[1], -end, -sz).build(levels, true, b.calm, keep);
        }
        // The way in, and round the aisles.
        for (int y : levels) if (y < st.to) for (int side = 0; side < 4; side++) for (int c = -1; c <= 1; c++) for (int d = a.thick; d < a.thick + deep; d++) for (int k = 0; k < 3; k++) {
            keep.add(Masses.key(a.x(side, a.length(side) / 2 + c, d), y + k, a.z(side, a.length(side) / 2 + c, d)));
        }
        int reach = high - 2;
        if (st.role == Role.ENTRANCE && galleries > 0) new GrandStair(b, keep).build(well, st.from, levels[1]);
        light(well, px, pz, levels, reach);
        if (!b.furnish) return;
        fit.furnish(st.role, in, well.in(1), st.from, levels[1] - st.from - 2, deep > 0 ? px : null);
        for (int l = 1; l + 1 < levels.length; l++) fit.gallery(st.role, a, levels[l], px, pz);
    }

    /** Pier middles from one end to the other, an odd number of openings so that one is always on the axis. */
    private static int[] piers(int from, int to) {
        int span = to - from, n = 1;
        for (int k = 3; k < 30; k += 2) if (span / (double) k >= 5.5 && Math.abs(span / (double) k - 7) < Math.abs(span / (double) n - 7)) n = k;
        int[] out = new int[n + 1];
        for (int i = 0; i <= n; i++) out[i] = 2 * i <= n ? from + (int) Math.round(i * span / (double) n) : to - (int) Math.round((n - i) * span / (double) n);
        return out;
    }

    private void pier(int x, int z, int from, int to) {
        for (int y = from; y <= to; y++) for (int i = -1; i <= 1; i++) for (int k = -1; k <= 1; k++) {
            boolean corner = i != 0 && k != 0;
            if (y == from || y == to) b.trim(x + i, y, z + k);
            else if (!corner) b.set(b.calm, x + i, y, z + k);
            else if (y == from + 1 || y == to - 1) b.stairs(s.trim, x + i, y, z + k, Mason.dir(-i, 0), y != from + 1);
            else b.m.set(x + i, y, z + k, s.trim.wall(b.seed, x + i, y, z + k, 0));
        }
    }

    /** Piers round the hall and a pointed arch between each and the next. */
    private void arcade(int from, int to, int[] px, int[] pz, boolean rail) {
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? px[0] : px[px.length - 1], z = side == 0 ? pz[0] : pz[pz.length - 1];
            for (int i = 0; i < px.length; i++) pier(px[i], z, from, to);
            for (int i = 1; i + 1 < pz.length; i++) pier(x, pz[i], from, to);
            for (int i = 0; i + 1 < px.length; i++) arch(px[i] + 2, px[i + 1] - 2, z, true, from, to, rail);
            for (int i = 0; i + 1 < pz.length; i++) arch(pz[i] + 2, pz[i + 1] - 2, x, false, from, to, rail);
        }
    }

    private void arch(int u0, int u1, int at, boolean alongX, int from, int to, boolean rail) {
        double w = (u1 - u0 + 1) / 2.0, mid = (u0 + u1) / 2.0;
        int crown = Math.min(to - 1, from + 12), spring = Math.max(from + 2, crown - (int) Math.round(w * 1.4));
        for (int u = u0; u <= u1; u++) {
            int top = spring;
            while (top < crown && pointed(u - mid, top - spring + 1, w)) top++;
            int x = alongX ? u : at, z = alongX ? at : u;
            for (int y = top + 1; y <= to; y++) {
                if (y == top + 1) b.trim(x, y, z);
                else b.set(b.calm, x, y, z);
            }
            if (rail) b.trimWall(x, from, z);
        }
    }

    private static boolean pointed(double c, int v, double w) {
        double r = w * 1.6, x = Math.abs(c) + r - w, y = v - 0.5;
        return x * x + y * y <= r * r + 0.2;
    }

    /** The floor over the aisles, out to the edge of the arcade. */
    private void gallery(int y, int[] px, int[] pz) {
        int x0 = px[0], x1 = px[px.length - 1], z0 = pz[0], z1 = pz[pz.length - 1];
        for (int x = in.x0; x <= in.x1; x++) for (int z = in.z0; z <= in.z1; z++) {
            if (x > x0 && x < x1 && z > z0 && z < z1) continue;
            boolean edge = x >= x0 && x <= x1 && z >= z0 && z <= z1;
            if (edge) b.trim(x, y - 1, z);
            else m.set(x, y - 1, z, board(x, z, in));
        }
        // A moulding along the edge, seen from the hall.
        for (int x = x0 + 2; x <= x1 - 2; x++) for (int e = -1; e <= 1; e += 2) if (m.air(x, y - 1, e < 0 ? z0 + 1 : z1 - 1)) {
            b.stairs(s.trim, x, y - 1, e < 0 ? z0 + 1 : z1 - 1, Mason.dir(0, e), true);
        }
        for (int z = z0 + 2; z <= z1 - 2; z++) for (int e = -1; e <= 1; e += 2) if (m.air(e < 0 ? x0 + 1 : x1 - 1, y - 1, z)) {
            b.stairs(s.trim, e < 0 ? x0 + 1 : x1 - 1, y - 1, z, Mason.dir(e, 0), true);
        }
        // Nobody falls down the back of a tall window.
        for (int side = 0; side < 4; side++) for (int u = a.thick; u < a.length(side) - a.thick; u++) for (int d = 2; d < a.thick; d++) {
            if (m.air(a.x(side, u, d), y - 1, a.z(side, u, d))) b.trim(a.x(side, u, d), y - 1, a.z(side, u, d));
        }
    }

    /** A flat shaft up the wall behind each pier, with a rib over the aisle between the two. */
    private void pilasters(int from, int to, int[] px, int[] pz) {
        for (int side = 0; side < 4; side++) {
            int[] at = side % 2 == 0 ? px : pz;
            int deep = (side % 2 == 0 ? pz[0] - in.z0 : px[0] - in.x0) - 1;
            for (int p : at) {
                int u = side == 0 ? p - a.x0 : side == 1 ? p - a.z0 : side == 2 ? a.x1 - p : a.z1 - p;
                for (int y = from; y <= to; y++) {
                    int x = a.x(side, u, a.thick), z = a.z(side, u, a.thick);
                    if (y == from || y == to) b.trim(x, y, z);
                    else b.set(b.calm, x, y, z);
                }
                // The rib, rounded into its supports.
                for (int d = 1; d < deep; d++) {
                    int x = a.x(side, u, a.thick + d), z = a.z(side, u, a.thick + d);
                    b.trim(x, to, z);
                    boolean wall = d == 1, pier = d == deep - 1;
                    if (wall ^ pier) b.stairs(s.trim, x, to - 1, z, wall ? Mason.dir(a.x(side, 0, 0) - a.x(side, 0, 1), a.z(side, 0, 0) - a.z(side, 0, 1))
                            : Mason.dir(a.x(side, 0, 1) - a.x(side, 0, 0), a.z(side, 0, 1) - a.z(side, 0, 0)), true);
                }
                fit.sconce(a, side, u, a.thick + 1, from);
            }
            // A skirting of dressed stone.
            for (int u = a.thick; u < a.length(side) - a.thick; u++) if (!m.air(a.x(side, u, a.thick - 1), from, a.z(side, u, a.thick - 1))) b.trim(a.x(side, u, a.thick - 1), from, a.z(side, u, a.thick - 1));
        }
    }

    /** The hall's own floor: a border, and the field inside it by what the room is for. */
    private void pave(Storey st, Rect r) {
        boolean stone = paved(st.role);
        for (int x = r.x0; x <= r.x1; x++) for (int z = r.z0; z <= r.z1; z++) {
            int edge = Math.min(Math.min(x - r.x0, r.x1 - x), Math.min(z - r.z0, r.z1 - z)), dx = Math.abs(x - r.cx()), dz = Math.abs(z - r.cz());
            String t;
            if (edge == 0) t = s.floorBorder.block(b.seed, x, 0, z, 0);
            else if (edge == 1) t = s.floorAccent.block(b.seed, x, 0, z, 0);
            else if (stone) t = ((dx + dz) % 6 == 0 ? s.floorBorder : (dx + dz) % 6 == 3 && (dx - dz) % 2 != 0 ? s.floorAccent : s.floorField).block(b.seed, x, 0, z, 0);
            else t = board(x, z, r.in(2));
            m.set(x, st.from - 1, z, t);
        }
    }

    /** Great beams across the hall under the floor above, braced at the ends. */
    private void beams(Rect r, int y, int[] px) {
        List<Integer> at = new ArrayList<>();
        for (int i = 0; i < px.length; i++) {
            if (i > 0 && i < px.length - 1) at.add(px[i]);
            if (i + 1 < px.length && px[i + 1] - px[i] >= 6) at.add((px[i] + px[i + 1]) / 2);
        }
        for (int x : at) for (int z = r.z0 - 1; z <= r.z1 + 1; z++) {
            m.setIfAir(x, y, z, s.timberLog, "axis", "z");
            int e = Math.min(z - r.z0, r.z1 - z);
            if (e >= 0 && e <= 1) m.stairs(x, y - 1, z, s.timberStairs, Mason.dir(0, z < r.cz() ? -1 : 1), true);
        }
        for (int x = r.x0 - 1; x <= r.x1 + 1; x++) m.setIfAir(x, y, r.cz(), s.timberLog, "axis", "x");
    }

    private void light(Rect well, int[] px, int[] pz, int[] levels, int high) {
        int from = levels[0], ceil = levels[levels.length - 1] - 2, hang = Math.min(ceil - 2, from + 8);
        // Chandeliers, evenly over the floor, hung from the beams.
        int nx = Math.max(1, Math.round(well.w() / 10f)), nz = Math.max(1, Math.round(well.l() / 10f));
        for (int i = 0; i < nx; i++) for (int k = 0; k < nz; k++) {
            int x = well.x0 + (int) ((i + 0.5) * well.w() / nx), z = well.z0 + (int) ((k + 0.5) * well.l() / nz);
            if (k >= nz - k) z = well.z1 - (int) ((nz - 1 - k + 0.5) * well.l() / nz);
            if (i >= nx - i) x = well.x1 - (int) ((nx - 1 - i + 0.5) * well.w() / nx);
            fit.chandelier(x, hang, z, levels[levels.length - 1] - 1);
        }
        for (int y : levels) if (y < levels[levels.length - 1]) for (int i = 0; i < px.length; i++) for (int k = 0; k < pz.length; k++) {
            boolean ex = i == 0 || i == px.length - 1, ez = k == 0 || k == pz.length - 1;
            if (!ex && !ez) continue;
            // A lamp on each pier, towards the hall.
            int dx = ex && !ez ? i == 0 ? 1 : -1 : 0, dz = ez && !ex ? k == 0 ? 1 : -1 : 0;
            if (dx != 0 || dz != 0) fit.bracket(px[i] + 2 * dx, y + 3, pz[k] + 2 * dz, -dx, -dz);
        }
    }

    // ---- A narrow storey -------------------------------------------------------------------------

    private void chamber(Storey st, boolean stairs, int inset) {
        int w = Math.min(in.w(), in.l()), high = st.to - st.from;
        int clear = w - 2 * inset >= 17 ? 5 : 4;
        int[] size = NewelStair.fit(clear);
        boolean walls = w - 2 * inset >= 13, loft = high >= 12 && inset == 0 && w >= 15;
        int deck = st.from + high / 2, sz = end;
        if (stairs && w - 2 * inset >= 5) {
            int x = in.x1 - inset - clear + 1, z = sz > 0 ? in.z1 - inset - clear + 1 : in.z0 + inset;
            new NewelStair(b, x, z, size[0], size[1], -1, -sz).build(loft ? new int[]{st.from, deck, st.to} : new int[]{st.from, st.to}, walls, b.calm, keep);
        }
        if (loft && stairs) loft(st, deck, clear);
        chamberWalls(st, loft ? deck : 0);
        for (int side = 0; side < 4; side++) for (int c = -1; c <= 1; c++) for (int d = a.thick; d < a.thick + 3; d++) for (int k = 0; k < 3; k++) {
            if (st.from == a.y0) keep.add(Masses.key(a.x(side, a.length(side) / 2 + c, d), st.from + k, a.z(side, a.length(side) / 2 + c, d)));
        }
        int ceil = st.to - 2;
        Rect mid = new Rect(in.x0, in.z0, in.x1 - clear - 1 - inset, in.z1);
        if (stairs) {
            for (int x = mid.x0; x <= mid.x1; x++) if ((x - mid.x0) % 4 == 2) for (int z = in.z0; z <= in.z1; z++) m.setIfAir(x, ceil, z, s.timberLog, "axis", "z");
            fit.chandelier(mid.cx(), Math.min(ceil - 1, st.from + 7), mid.cz(), st.to - 1);
        } else fit.chandelier(in.cx(), st.from + 7, in.cz(), a.top + 60);
        for (int side = 0; side < 4; side++) for (int c = -1; c <= 1; c += 2) fit.sconce(a, side, a.length(side) / 2 + c * Math.max(3, w / 4), a.thick, st.from);
        if (b.furnish) fit.furnish(st.role, in, new Rect(mid.x0 + 2, mid.z0 + 2, mid.x1 - 2, mid.z1 - 2), st.from, high - 2, null);
        if (b.furnish && loft && stairs) for (int c : new int[]{-1, 1}) {
            fit.piece(a, 1, a.length(1) / 2 + c * 2, deck, c < 0 ? GabledKeepFittings.SHELVES : GabledKeepFittings.DESK);
        }
    }

    /** A deck over the side of the room the stair is on, railed, on posts, with the stair's own door to it. */
    private void loft(Storey st, int y, int clear) {
        int x0 = in.x1 - clear, x1 = in.x1, edge = x0;
        int z0 = end > 0 ? in.z0 : in.z0 + clear + 1, z1 = end > 0 ? in.z1 - clear - 1 : in.z1;
        for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
            m.set(x, y - 1, z, x == edge ? s.timberLog : s.timber, x == edge ? new String[]{"axis", "z"} : new String[0]);
            if (x == edge) m.set(x, y, z, s.timberFence);
        }
        for (int z = z0 + 1; z <= z1; z += Math.max(4, (z1 - z0 - 1) / 2)) {
            for (int k = st.from; k < y - 1; k++) m.set(edge, k, z, k == st.from ? s.timberLog : s.timberFence);
            m.stairs(edge, y - 2, z, s.timberStairs, Mason.dir(1, 0), true);
        }
    }

    /** Skirting, and a moulded course half way or under the ceiling. */
    private void chamberWalls(Storey st, int band) {
        for (int side = 0; side < 4; side++) {
            int n = a.length(side), mid = n / 2;
            for (int u = a.thick; u < n - a.thick; u++) {
                int x = a.x(side, u, a.thick - 1), z = a.z(side, u, a.thick - 1);
                if (!m.air(x, st.from, z)) b.trim(x, st.from, z);
                if (band > 0 && !m.air(x, band - 1, z)) b.trim(x, band - 1, z);
                if (!m.air(x, st.to - 2, z) && st.to < a.top) b.trim(x, st.to - 2, z);
            }
        }
    }

    /** Too narrow for anything but its stair: a turret to climb, with a lookout at the head of it. */
    private void turret(List<Storey> storeys) {
        int y = storeys.get(storeys.size() - 1).from, w = Math.min(in.w(), in.l());
        if (next != null) y = a.top;
        if (y > a.y0 && w >= 4) {
            int size = Math.min(7, w), core = size <= 4 ? 2 : size == 6 ? 2 : 3, wide = (size - core) / 2;
            floor(in, y, false);
            new NewelStair(b, in.x0, in.z0, wide, core, 1, 1).build(new int[]{a.y0, y}, false, b.calm, keep);
        }
        if (next == null) fit.chandelier(in.cx(), y + 5, in.cz(), a.top + 60);
    }

    /** Front and back on the first floor, and to the sides on the next, so that they do not all look alike. */
    private void balconies(List<Storey> storeys) {
        for (int i = 1; i < storeys.size(); i++) {
            int y = storeys.get(i).from;
            if (i == 1) {
                front.balcony(a, 3, y);
                front.balcony(a, 1, y);
            } else if (i == 2) {
                front.balcony(a, 0, y);
                front.balcony(a, 2, y);
            }
        }
    }
}
