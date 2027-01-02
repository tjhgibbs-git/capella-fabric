package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.small.SmallChurch.Face;

import java.util.ArrayList;
import java.util.List;

/**
 * A church of the military orders, on the plan of the Holy Sepulchre: a round nave with a ring of stout piers, a vaulted aisle
 * round them, a gallery over the aisle looking down into the middle, and a drum of windows under a cone. East of it a chancel
 * is raised over a crypt, with steps up between two flights down. Stair turrets in the angles climb from the aisle to the
 * gallery and out on to the battlements, which go all the way round.
 *
 * <p>Set out by radius from the middle of the nave at (c, 0): the outer wall from {@code rw} to {@code rr}, the aisle in to
 * {@code ro}, the ring of piers in to {@code ri}. Bays are counted by angle from due east, so there is always an opening on
 * the axis at both ends.
 */
final class RoundChurch extends ChurchKit {
    private final int c, piers, ci, co, xa, xs;
    /** {@code bay} is the angle between piers; the outer wall and the drum are divided twice as finely, {@code lights}. */
    private final double rr, rw, ro, ri, rp, bay, lights;
    /** Levels: gallery floor, wall walk, drum top; chancel floor, crypt floor and chancel eaves. */
    private final int gf, gw, h, up, down, he;
    private final boolean northStair, southStair;

    RoundChurch(BuildingParams p) {
        super(p);
        int r = (odd(size(Params.WIDTH)) - 1) / 2, length = size(Params.LENGTH);
        h = size(Params.HEIGHT);
        c = r;
        rr = r + 0.35;
        rw = r - 1.6;
        ro = rw - (r >= 15 ? 4 : 3);
        ri = ro - 2;
        rp = (ro + ri) / 2;
        piers = r < 16 ? 6 : 8;
        bay = 2 * Math.PI / piers;
        lights = bay / 2;
        ci = clamp((int) Math.round(r * 0.32), 3, 5);
        co = ci + 2;
        gf = clamp((int) Math.round(h * 0.37), 7, 10);
        gw = gf + 5;
        up = 3;
        down = -4;
        he = gf + 2;
        xs = 2 * r - 1;
        xa = Math.max(length - 1 - co, xs + 7);
        double t = roll("turrets");
        northStair = t < 0.67;
        southStair = t < 0.34 || t >= 0.67;
    }

    private double r(int x, int z) {
        return Math.hypot(x - c, z);
    }

    /** Blocks along a circle of radius {@code at} from the nearest bay's middle. */
    private double off(int x, int z, double at) {
        return off(x, z, at, bay);
    }

    private double off(int x, int z, double at, double bay) {
        double a = Math.atan2(z, x - c) / bay;
        return (a - Math.rint(a)) * bay * at;
    }

    /** The nearest window bay's number: 0 due east, {@code piers} due west. */
    private int bayOf(int x, int z) {
        return Math.floorMod((int) Math.rint(Math.atan2(z, x - c) / lights), 2 * piers);
    }

    private String inward(int x, int z) {
        int dx = x - c;
        return Math.abs(dx) >= Math.abs(z) ? Mason.dir(-dx, 0) : Mason.dir(0, -z);
    }

    private interface Cell {
        void at(int x, int z, double r);
    }

    private void ring(double from, double to, Cell f) {
        int n = (int) Math.ceil(to) + 1;
        for (int x = c - n; x <= c + n; x++) for (int z = -n; z <= n; z++) {
            double r = r(x, z);
            if (r > from && r <= to) f.at(x, z, r);
        }
    }

    @Override
    void build() {
        chancelShell();
        walls();
        arcade();
        vaults();
        drum();
        chancelInside();
        portal();
        if (northStair) turret(-1);
        if (southStair) turret(1);
        relicLoft();
        if (furnished) furnish();
        lights();
        doorstep(-5, -2, -3, 2);
        plinth();
        places();
    }

    private void places() {
        place("round nave", c, 0, 0);
        place("ring aisle", c, 0, (int) (ro + 1.5));
        for (int s : new int[]{-1, 1}) {
            place("gallery", c, gf, s * (int) Math.floor(rw - 1));
            place("wall walk", c, gw, s * (int) Math.floor(rw + 0.2));
        }
        place("gallery over the door", 3, gf, 0);
        place("chancel", xs + 4, up, 0);
        place("apse", xa, up, 1);
        place("crypt", xs + 5, down, 0);
        place("crypt apse", xa, down, 0);
    }

    // ---- round nave ---------------------------------------------------------------------------

    private void walls() {
        ring(-1, rr, (x, z, r) -> {
            base(x, -1, z);
            if (r > rw) for (int y = 0; y < gw; y++) wall(x, y, z);
            else for (int y = 0; y < h + 2; y++) m.clear(x, y, z);
            if (r <= rw) {
                base(x, -2, z);
                if (r <= ri) {
                    // The middle: rings of flags about a boss.
                    int k = (int) Math.floor(r + 0.5);
                    if (k == 0 || k % 3 == 2) m.set(x, -1, z, st.floorBorder.block(seed, x, -1, z, 0));
                    else flag(x, -1, z, false);
                } else flag(x, -1, z, r <= ro || r > rw - 1);
            }
        });
        // Strips of wall between the bays, a string at the gallery floor and a corbel table under the battlements.
        ring(rr, rr + 1, (x, z, r) -> {
            if (inChancel(x, z)) return;
            double strip = lights * r / 2 - Math.abs(off(x, z, r, lights));
            if (strip < 0.95) {
                for (int y = 0; y < gw - 2; y++) wall(x, y, z);
                foot(x, z);
            } else trimSlab(x, gf - 1, z, true);
            // A table of corbels, one to each tooth of the battlements.
            trim(x, gw - 1, z);
            if (strip < 0.95 || Math.floorMod((int) Math.rint(Math.atan2(z, x - c) * r), 2) == 0) trimWall(x, gw - 2, z);
        });
        ring(rw, rr, (x, z, r) -> {
            int b = bayOf(x, z);
            if (b == 0 && Math.abs(z) <= co) return;
            double s = Math.abs(off(x, z, r, lights));
            // Round-headed lights below and above, splayed: the opening is wider outside than the glass.
            boolean outer = r > rr - 1;
            if (b != piers) light(x, z, s, outer, 3, gf - 3, true);
            light(x, z, s, outer, gf + 1, gw - 2, true);
        });
        // Battlements, and a walk two broad behind them.
        ring(rr - 1, rr, (x, z, r) -> {
            double seg = 2 * Math.PI / (piers * 6);
            boolean merlon = Math.floorMod((int) Math.rint(Math.atan2(z, x - c) / seg), 2) == 0;
            battlement(x, gw, z, merlon);
        });
        ring(rw - 1, rr - 1, (x, z, r) -> trim(x, gw - 1, z));
    }

    /**
     * One column of a window in a round wall: a round-headed opening about three broad outside and two at the glass, with a
     * dressed reveal beside and over it.
     */
    private void light(int x, int z, double s, boolean outer, int sill, int head, boolean rich) {
        double open = outer ? 1.55 : 1.3;
        if (s < open) {
            int top = s < 0.6 ? head : head - 1;
            for (int y = sill; y <= top; y++) {
                if (outer) m.clear(x, y, z);
                else m.set(x, y, z, glass(rich, y));
            }
            for (int y = top + 1; y <= head + 1; y++) trim(x, y, z);
            trim(x, sill - 1, z);
        } else if (s < open + 1) for (int y = sill - 1; y <= head; y++) trim(x, y, z);
    }

    private String glass(boolean rich, int y) {
        String pane = pane(rich, 0, y);
        return pane.substring(0, pane.length() - "_pane".length());
    }

    private double half() {
        return rp * bay / 2 - 1.3;
    }

    /** The ring of piers and the wall it carries: round arches below, paired lights to the gallery, windows in the drum. */
    private void arcade() {
        double hs = half(), hg = rp * bay / 2 - 0.9;
        int spring = gf - 2 - (int) Math.ceil(hs), lo = gf + 1, hi = gf + 2;
        ring(ri, ro, (x, z, r) -> {
            double s = off(x, z, rp), a = Math.abs(s);
            double open = a < hs ? spring + Math.sqrt(hs * hs - s * s) : -1, over = a < hs + 1 ? spring + Math.sqrt((hs + 1.1) * (hs + 1.1) - s * s) : -1;
            for (int y = 0; y < h; y++) {
                if (y < spring && a < hs || y < open) m.clear(x, y, z);
                else if (y < over && y >= spring) voussoir(x, y, z, s / (hs + 0.55), (y + 0.5 - spring) / (hs + 0.55));
                else if (y >= spring) wall(x, y, z);
            }
            if (a < hs) flag(x, -1, z, true);
            // The gallery's arches on to the nave, broader than those below so that only a slim pier parts them: the outer
            // half of the wall is floor to stand on, the inner a low balustrade and two shafts.
            boolean inner = r <= ri + 1;
            trim(x, gf - 1, z);
            if (a < hg) {
                int crown = a < hg - 1 ? hi + 1 : hi;
                for (int y = gf; y <= crown; y++) m.clear(x, y, z);
                trim(x, crown + 1, z);
                if (inner) trimWall(x, gf, z);
            } else trim(x, gf, z);
        });
        for (int i = 0; i < piers; i++) for (int k : new int[]{-1, 1}) {
            double t = i * bay + k * hg / 3 / rp, at = ri + 0.5;
            int x = c + (int) Math.round(at * Math.cos(t)), z = (int) Math.round(at * Math.sin(t));
            for (int y = gf; y <= hi + 1; y++) if (m.air(x, y, z) || y == gf) trimWall(x, y, z);
        }
        // Over each arch a roll moulding stands out from the wall, and a shaft runs up from each pier to the cornice.
        ring(ri - 1, ri, (x, z, r) -> {
            double s = off(x, z, rp), a = Math.abs(s);
            if (a < hs + 1) {
                int y = spring + (int) Math.floor(Math.sqrt((hs + 1.1) * (hs + 1.1) - s * s));
                boolean along = Math.abs(x - c) >= Math.abs(z);
                // Only where the wall is there behind it.
                boolean held = !m.air(along ? x + Integer.signum(x - c) : x, y, along ? z : z + Integer.signum(z));
                if (y < gf - 1 && held) trimStairs(x, y, z, outward(x, z), true);
            } else for (int y = spring; y < gf - 1; y++) trimWall(x, y, z);
        });
        // A cornice under the gallery's sill, on corbels, stepping out over the middle.
        ring(ri - 1, ri, (x, z, r) -> {
            trimSlab(x, gf, z, false);
            if (Math.floorMod((int) Math.rint(Math.atan2(z, x - c) * r), 2) == 0) trimStairs(x, gf - 1, z, outward(x, z), true);
            else trimSlab(x, gf - 1, z, true);
        });
        for (int i = 0; i < piers; i++) {
            double t = (i + 0.5) * bay;
            int px = c + (int) Math.round(rp * Math.cos(t)), pz = (int) Math.round(rp * Math.sin(t));
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                boolean corner = dx != 0 && dz != 0;
                int x = px + dx, z = pz + dz;
                flag(x, -1, z, true);
                for (int y = 0; y < spring; y++) {
                    if (corner) m.clear(x, y, z);
                    else masonryDrum(x, y, z);
                }
                if (corner) {
                    baseStairs(x, 0, z, Mason.dir(-dx, 0), false);
                    trimStairs(x, spring - 1, z, Mason.dir(-dx, 0), true);
                } else trim(x, spring - 1, z);
                if (m.air(x, spring, z)) wall(x, spring, z);
            }
        }
    }

    private void masonryDrum(int x, int y, int z) {
        if (y == 0) base(x, y, z);
        else m.set(x, y, z, masonry.block(seed, x, y, z, 0));
    }

    /** Arch stones light and dark by turns about the arch. */
    private void voussoir(int x, int y, int z, double s, double rise) {
        int k = (int) Math.floor(Math.toDegrees(Math.atan2(rise, s)) / 22.5);
        if (k % 2 == 0) trim(x, y, z);
        else m.set(x, y, z, masonry.block(seed, x, y, z, 0));
    }

    /** The aisle's vault: a barrel bent round the ring, groined where each bay's cross vault meets it, with ribs at the piers. */
    private void vaults() {
        double mid = (rw + ro) / 2, half = (rw - ro) / 2 + 0.3, hs = half() + 0.6;
        int spring = gf - 2 - (int) Math.round(half);
        ring(ro, rw, (x, z, r) -> {
            double s = Math.abs(off(x, z, mid)), q = r - mid;
            double barrel = spring + Math.sqrt(Math.max(0, half * half - q * q)) + 0.6;
            double cross = s < hs ? spring + Math.sqrt(hs * hs - s * s) * half / hs + 0.6 : 0;
            boolean rib = bay * mid / 2 - s < 0.75;
            int v = (int) Math.floor(Math.max(barrel, cross));
            if (rib) v = (int) Math.floor(barrel - 0.6);
            v = Math.max(3, Math.min(v, gf - 2));
            for (int y = v; y < gf; y++) {
                if (y == gf - 1) flag(x, y, z, r <= ro + 1 || r > rw - 1);
                else if (rib) trim(x, y, z);
                else m.set(x, y, z, masonry.block(seed, x, y, z, 0));
            }
            // The gallery's ceiling is the walk outside and the lean-to roof.
            if (r > rw - 1) m.set(x, gw - 1, z, st.trim.block(seed, x, gw - 1, z, 0));
        });
        lean(rw - 1, gw, 1.35, ro);
        // The gallery's own little arches across from each pier.
        ring(ro, rw, (x, z, r) -> {
            if (bay * mid / 2 - Math.abs(off(x, z, mid)) < 0.6 && r > rw - 1) trimStairs(x, gw - 2, z, outward(x, z), true);
        });
    }

    private String outward(int x, int z) {
        int dx = x - c;
        return Math.abs(dx) >= Math.abs(z) ? Mason.dir(dx, 0) : Mason.dir(0, z);
    }

    /** A cone of roof about the nave from radius {@code out} at {@code y0}, rising {@code slope} a block, in as far as {@code in}. */
    private void lean(double out, int y0, double slope, double in) {
        int deep = (int) Math.ceil(slope);
        ring(in, out, (x, z, r) -> {
            int y = y0 + (int) Math.floor((out - r) * slope);
            for (int k = 1; k <= deep; k++) if (y - k >= y0) roof(x, y - k, z);
            if (y - deep - 1 >= y0 - 1) m.set(x, y - deep - 1, z, st.lining);
            roofStairs(x, y, z, inward(x, z), false);
        });
    }

    private int coneTop;

    private void drum() {
        double drumBay = 2 * Math.PI / 8;
        int lo = gw + 1 + (int) Math.ceil((rw - 1 - ro) * 1.35), hi = h - 3;
        ring(ri, ro, (x, z, r) -> {
            boolean outer = r > ro - 1;
            if (hi >= lo) light(x, z, Math.abs(off(x, z, r, drumBay)), outer, lo, hi, false);
            if (!outer) dressed(x, lo - 2, z);
        });
        // A shaft up the wall between the windows, from the gallery piers to the wall plate.
        ring(ro, ro + 1, (x, z, r) -> {
            trim(x, h - 1, z);
            if (drumBay * r / 2 - Math.abs(off(x, z, r, drumBay)) < 0.75) {
                for (int y = lo - 2; y < h - 1; y++) if (m.air(x, y, z)) wall(x, y, z);
            } else trimSlab(x, h - 2, z, true);
        });
        // The cone, boarded inside, on a wheel of tie beams.
        double out = ro + 1.7, slope = 1.75;
        lean(out, h, slope, 0.8);
        coneTop = h + (int) Math.floor((out - 1) * slope) + 1;
        for (int y = coneTop - 3; y <= coneTop; y++) roof(c, y, 0);
        trim(c, coneTop + 1, 0);
        trimWall(c, coneTop + 2, 0);
        cross(c, coneTop + 3, 0, false);
        int reach = (int) Math.floor(ro);
        for (int i = -reach; i <= reach; i++) {
            beam(c + i, h, 0, true);
            if (i != 0) beam(c, h, i, false);
        }
        for (int y = h; y < coneTop - 3; y++) post(c, y, 0);
        for (int s : new int[]{-1, 1}) {
            int a = (int) Math.floor(ri);
            timberStairs(c + s * a, h - 1, 0, Mason.dir(s, 0), true);
            timberStairs(c, h - 1, s * a, Mason.dir(0, s), true);
        }
        lucarnes(out, slope);
    }

    /** Little gabled lights low on the cone, to the four quarters. */
    private void lucarnes(double out, double slope) {
        if (ro < 7) return;
        for (int[] d : SIDES) {
            int a = (int) Math.floor(out) - 2, y = h + (int) Math.floor((out - a) * slope);
            Face f = new Face(c + d[0] * a, d[1] * a, d[1] != 0 ? 1 : 0, d[0] != 0 ? 1 : 0, d[0], d[1]);
            for (int depth = 0; depth < 3; depth++) for (int o = -1; o <= 1; o++) {
                int x = fx(f, o, depth), z = fz(f, o, depth);
                if (o != 0) for (int k = y - 2; k <= y + 1; k++) if (depth == 0 || m.air(x, k, z)) trim(x, k, z);
                if (o != 0) roofStairs(x, y + 2, z, f.along(-o), false);
                else {
                    roof(x, y + 2, z);
                    m.slab(x, y + 3, z, st.roof.slab(seed, x, y + 3, z, 0), false);
                }
            }
            trim(fx(f, 0, 0), y - 2, fz(f, 0, 0));
            for (int k = y - 1; k <= y + 1; k++) m.set(fx(f, 0, 0), k, fz(f, 0, 0), st.timberSlab, "type", "top");
        }
    }

    // ---- chancel ------------------------------------------------------------------------------

    private boolean inChancel(int x, int z) {
        return x > c && Math.abs(z) <= co && (x <= xa || Math.hypot(x - xa, z) <= co + 0.35);
    }

    /** How far in from the chancel's outer face: 1 the outer layer, 2 the inner, more is room; 0 is outside. */
    private int deep(int x, int z) {
        double d = x <= xa ? Math.abs(z) : Math.hypot(x - xa, z);
        return d > co + 0.35 ? 0 : d > co - 0.65 ? 1 : d > ci + 0.35 ? 2 : 3;
    }

    private void chancelShell() {
        int x0 = xs - 1;
        for (int x = x0; x <= xa + co; x++) for (int z = -co; z <= co; z++) {
            int d = deep(x, z);
            if (d == 0) continue;
            for (int y = down - 1; y < he; y++) {
                if (d < 3 || y == down - 1) {
                    if (y < 0) base(x, y, z);
                    else wall(x, y, z);
                }
            }
        }
        // Outside: strips and paired windows, a corbel table, a string at the chancel floor.
        for (int x = xs + 2; x <= xa + co + 1; x++) for (int z = -co - 1; z <= co + 1; z++) {
            double q = x <= xa ? Math.abs(z) : Math.hypot(x - xa, z);
            if (q <= co + 0.35 || q > co + 1.35 || r(x, z) <= rr + 0.5) continue;
            String in = x <= xa || Math.abs(z) > x - xa ? Mason.dir(0, -z) : "west";
            boolean strip = x <= xa ? Math.floorMod(xa - x, 5) == 0 : Math.abs(Math.toDegrees(Math.atan2(Math.abs(z), x - xa)) - 38) < 6;
            if (strip) {
                for (int y = 0; y < he - 2; y++) wall(x, y, z);
                foot(x, z);
                trimStairs(x, he - 2, z, in, true);
            } else trimStairs(x, up - 1, z, in, false);
            trimStairs(x, he - 1, z, in, true);
        }
        for (int s : new int[]{-1, 1}) {
            Face f = new Face(0, s * co, 1, 0, 0, s);
            for (int x = xa - 3; x - 1 > xs + 2; x -= 5) if (r(x - 1, co) > rr + 0.5) romanesque(f, x, up + 2, he - 3);
            // The crypt's lights are slits at the foot of the wall.
            for (int x = xa - 3; x - 1 > xs + 4; x -= 5) {
                m.clear(x, 0, s * co);
                m.set(x, 0, s * (co - 1), "minecraft:iron_bars");
            }
        }
        // The apse's three lights.
        for (int x = xa + 1; x <= xa + co; x++) for (int z = -co; z <= co; z++) {
            int d = deep(x, z);
            if (d != 1 && d != 2) continue;
            double a = Math.abs(Math.toDegrees(Math.atan2(z, x - xa)));
            double q = Math.hypot(x - xa, z), s = Math.min(a, Math.abs(a - 75)) / 180 * Math.PI * q;
            boolean lit = a < 90 && s < 0.6;
            for (int y = up + 2; y <= he - 3; y++) {
                if (lit) {
                    if (d == 1) m.clear(x, y, z);
                    else m.set(x, y, z, glass(true, y));
                } else if (s < 1.5) trim(x, y, z);
            }
            if (s < 1.5) trim(x, he - 2, z);
        }
        roofs();
    }

    /** A round-headed window three wide outside, one deep, with coloured glass. */
    private void romanesque(Face f, int c, int sill, int crown) {
        arch(f, 0, c, 1, sill, crown, true);
        for (int o = -1; o <= 1; o++) for (int y = sill; y <= crown; y++) {
            if (o == 0) m.set(fx(f, c, 1), y, fz(f, c, 1), pane(true, 0, y));
            else trim(fx(f, c + o, 1), y, fz(f, c + o, 1));
        }
        hood(f, c, 1, crown);
        ledge(f, c - 1, c + 1, sill - 1, false);
    }

    private int chancelRoof(int a) {
        return he + (co + 1 - a) + (co + 1 - a) / 3;
    }

    private void roofs() {
        for (int x = xs - 1; x <= xa + co + 1; x++) for (int z = -co - 1; z <= co + 1; z++) {
            double r = r(x, z);
            if (r <= rr) continue;
            double q = x <= xa ? Math.abs(z) : Math.hypot(x - xa, z);
            if (q > co + 1.35) continue;
            int a = (int) Math.round(Math.min(co + 1, q)), y = chancelRoof(a), below = a == co + 1 ? he : chancelRoof(a + 1);
            for (int k = Math.min(below, y - 1); k < y; k++) roof(x, k, z);
            String in = x <= xa || Math.abs(z) > x - xa ? Mason.dir(0, -z) : "west";
            boolean end = x >= xa && a == 0;
            if (a == 0) m.slab(x, y, z, st.roof.slab(seed, x, y, z, 0), false);
            else m.stairs(x, y, z, st.roof.stairs(seed, x, y, z, 0), in, false);
            // Where it runs into the round nave a wall fills the end of the roof.
            if (r <= rr + 1.5 && a <= co) {
                for (int k = he; k < y; k++) wall(x, k, z);
                if (a == 0) trim(x, y, z);
                else trimStairs(x, y, z, in, false);
            }
            if (end && x == xa) cross(x, y, z, false);
        }
    }

    /**
     * The space between the chancel's vault and its roof, which nobody down in the church would guess at: boarded level, and got
     * into from the wall walk by a low door behind the battlements. The order keeps its treasure here.
     */
    private void relicLoft() {
        int x0 = 2 * c, rise = ci - 3, floor = gw + rise;
        for (int x = x0 + 2 + rise + (rise > 0 ? 1 : 0); x <= xa + ci; x++) for (int z = -ci; z <= ci; z++) {
            double q = x <= xa ? Math.abs(z) : Math.hypot(x - xa, z);
            int under = chancelRoof((int) Math.round(q)) - 1;
            if (r(x, z) <= rr + 1.5 || deep(x, z) != 3 || under < floor + 1) continue;
            m.set(x, floor - 1, z, st.timber);
            for (int y = floor; y < under - 1; y++) if (!m.air(x, y, z) && y < floor + 2) m.clear(x, y, z);
        }
        // Level as far as just inside the door, so that its head is clear of the steps.
        for (int i = 0; i <= rise + 2; i++) {
            int y = gw + Math.max(0, Math.min(i - 1, rise));
            for (int k = y; k <= y + 2; k++) m.clear(x0 + i, k, 0);
            if (i > 1 && i <= rise + 1) {
                trim(x0 + i, gw + i - 3, 0);
                trimStairs(x0 + i, gw + i - 2, 0, "east", false);
            }
            else if (m.air(x0 + i, y - 1, 0)) trim(x0 + i, y - 1, 0);
        }
        for (int z : new int[]{-1, 1}) for (int y = gw; y <= gw + 2; y++) trim(x0, y, z);
        trim(x0, gw + 2, 0);
        for (int z = -1; z <= 1; z++) trimSlab(x0, gw + 3, z, false);
        door(x0, gw, 0, "east");
        // Collars across the rafters, with a lamp on the middle one.
        for (int x = xa; x > x0 + 3 + rise; x -= 5) {
            int y = floor + 3;
            // Only under the slope: at its full length a collar would come out through the tiles.
            for (int z = -ci; z <= ci; z++) if (chancelRoof(Math.abs(z)) > y && m.air(x, y, z)) beam(x, y, z, false);
            if (!m.air(x, y, 0)) m.set(x, y - 1, 0, "minecraft:lantern", "hanging", "true");
        }
        place("relic loft", xa - 2, floor, 0);
        if (!furnished) return;
        int e = xa + 1;
        for (int z = -1; z <= 1; z++) base(e, floor, z);
        m.set(e, floor + 1, 0, "minecraft:chest", "facing", "west", "type", "single");
        for (int z : new int[]{-1, 1}) candles(e, floor + 1, z, 3);
        for (int x = x0 + 5 + rise; x < e - 1; x += 3) {
            int s = (x / 3) % 2 == 0 ? 1 : -1;
            if (m.air(x, floor, 2 * s)) m.set(x, floor, 2 * s, "minecraft:barrel", "facing", "up");
            if (m.air(x + 1, floor, 2 * s)) m.set(x + 1, floor, 2 * s, "minecraft:chest", "facing", Mason.dir(0, -s), "type", "single");
        }
    }

    /** The steps, the raised floor under a barrel vault, and the crypt beneath. */
    private void chancelInside() {
        int x1 = xs + 3, crown = gf - 2, lane = ci - 1;
        // The arch from the round nave, as wide as the chancel.
        for (int x = c; x <= x1 + 1; x++) {
            if (r(x, 0) <= rw - 0.5 && x < xs - 1) continue;
            for (int o = -ci; o <= ci; o++) {
                if (r(x, o) <= rw) continue;
                int top = head(o, crown);
                boolean stone = r(x, o) <= rr + 0.5;
                for (int y = 0; y <= (stone ? top : he + 2); y++) m.clear(x, y, o);
                if (stone && o != 0) trimStairs(x, top, o, Mason.dir(0, o), true);
                if (stone) trim(x, top + 1, o);
                flag(x, -1, o, true);
            }
            if (r(x, ci + 1) > rw) for (int s : new int[]{-1, 1}) for (int y = 0; y <= crown - 2; y++) dressed(x, y, s * (ci + 1));
        }
        for (int x = xs; x <= xa + ci; x++) for (int z = -ci; z <= ci; z++) {
            if (deep(x, z) != 3) continue;
            boolean flight = x < x1, side = Math.abs(z) >= lane;
            for (int y = down - 1; y < he + 3; y++) if (r(x, z) > rr + 0.5 || y < crown - 3) m.clear(x, y, z);
            if (flight && !side) {
                int k = x - xs;
                for (int y = down; y < k; y++) base(x, y, z);
                m.stairs(x, k, z, st.trim.stairs(seed, x, k, z, 0), "east", false);
                base(x, down - 1, z);
            } else if (flight) {
                int k = x - xs + 1;
                for (int y = down - 1; y < -k; y++) base(x, y, z);
                trimStairs(x, -k, z, "west", false);
                for (int y = -k + 1; y < 0; y++) dig(x, y, z);
            } else {
                // Chancel floor over the crypt, a course of vault under it.
                m.set(x, up - 1, z, (Math.floorMod(x + z, 2) == 0 ? st.sanctuary : st.floorField).block(seed, x, up - 1, z, 0));
                m.set(x, up - 2, z, masonry.block(seed, x, up - 2, z, 0));
                flag(x, down - 1, z, Math.abs(z) == ci);
                for (int y = down; y < 0; y++) dig(x, y, z);
                if (x == x1 && side) m.set(x, up, z, st.trim.wall(seed, x, up, z, 0));
            }
        }
        for (int s : new int[]{-1, 1}) {
            int z = s * lane;
            // The last step down, under the edge of the chancel floor.
            for (int o = lane; o <= ci; o++) {
                m.clear(x1, down, s * o);
                trimStairs(x1, down, s * o, "west", false);
                base(x1, down - 1, s * o);
            }
            // Cheeks to the middle flight.
            for (int x = xs; x < x1; x++) for (int y = down; y < 0; y++) if (m.air(x, y, s * (lane - 1))) base(x, y, s * (lane - 1));
            for (int x = xs; x < x1; x++) {
                m.set(x, x - xs + 1, s * (lane - 1), st.trim.wall(seed, x, 0, z, 0));
                trim(x, x - xs, s * (lane - 1));
            }
        }
        crypt(x1);
        // The barrel vault, on ribs.
        int spring = he - 3;
        for (int x = xs - 1; x <= xa + ci; x++) for (int z = -ci; z <= ci; z++) {
            if (r(x, z) <= rr || deep(x, z) != 3) continue;
            double q = x <= xa ? Math.abs(z) : Math.hypot(x - xa, z);
            int v = spring + 1 + (int) Math.round(Math.sqrt(Math.max(0, (ci + 0.5) * (ci + 0.5) - q * q)) * 0.9);
            boolean rib = x <= xa && Math.floorMod(xa - x, 5) == 0;
            int roof = chancelRoof((int) Math.round(q));
            for (int y = rib ? v - 1 : v; y <= Math.min(v + 1, roof - 1); y++) {
                if (rib) trim(x, y, z);
                else m.set(x, y, z, masonry.block(seed, x, y, z, 0));
            }
            if (rib && Math.abs(z) == ci) for (int y = up; y < v; y++) trimWall(x, y, z);
        }
    }

    /** Low vaults on two rows of short columns, and an altar under the one above. */
    private void crypt(int x1) {
        int a = ci >= 4 ? 2 : 1;
        for (int x = x1 + 2; x <= xa + 1; x += 3) for (int s : new int[]{-1, 1}) {
            int z = s * a;
            base(x, down, z);
            for (int y = down + 1; y < 0; y++) trimWall(x, y, z);
            trim(x, 0, z);
            for (int[] d : SIDES) if (m.air(x + d[0], 0, z + d[1])) trimStairs(x + d[0], 0, z + d[1], Mason.dir(-d[0], -d[1]), true);
        }
        for (int x = x1 + 2; x <= xa + 1; x += 3) for (int s : new int[]{-1, 1}) if (deep(x, s * ci) == 3) trimStairs(x, 0, s * ci, Mason.dir(0, s), true);
        for (int x = x1 + 3; x <= xa; x += 3) if (m.air(x, 0, 0)) m.set(x, 0, 0, "minecraft:lantern", "hanging", "true");
        if (furnished) {
            altar(xa + ci - 1, down, 1);
            // A saint's tomb by the wall.
            int tx = Math.min(x1 + 4, xa - 2);
            if (ci >= 4) effigy(tx, down, (roll("tomb") < 0.5 ? 1 : -1) * ci);
        }
    }

    /** The height of a round head {@code k} to each side at {@code o}. */
    private static int round(int o, int k, int crown) {
        double r = k + 0.5;
        return crown - (int) Math.round(r - Math.sqrt(Math.max(0, r * r - o * o)));
    }

    // ---- portal -------------------------------------------------------------------------------

    /** The west door: four orders stepping in through a gabled block that stands out from the round wall. */
    private void portal() {
        int hw = 4, top = Math.min(gf, 8);
        for (int x = -2; x <= 1; x++) for (int z = -hw; z <= hw; z++) {
            int peak = top + hw - Math.abs(z);
            base(x, -1, z);
            for (int y = 0; y < peak; y++) if (m.air(x, y, z) || x < 1 && y < peak) wall(x, y, z);
            if (r(x, z) > rr) {
                if (z == 0) trim(x, peak, 0);
                else trimStairs(x, peak, z, Mason.dir(0, -z), false);
            }
        }
        Face f = new Face(-2, 0, 0, 1, -1, 0);
        for (int d = 0; d < 4; d++) {
            int k = d < 2 ? 3 - d : 1, crown = d == 0 ? 6 : d == 1 ? 5 : 4;
            if (d == 3) {
                for (int o = -1; o <= 1; o++) for (int y = 0; y <= crown; y++) trim(fx(f, o, d), y, fz(f, o, d));
                door(fx(f, 0, d), 0, 0, "east");
                // A carved tympanum with a cross of dark stone.
                for (int y = 2; y <= 4; y++) base(fx(f, 0, d), y, 0);
                for (int o : new int[]{-1, 1}) base(fx(f, o, d), 3, o);
                continue;
            }
            for (int o = -k - 1; o <= k + 1; o++) {
                int x = fx(f, o, d), y1 = round(o, k, crown);
                if (Math.abs(o) <= k) {
                    for (int y = 0; y <= y1; y++) m.clear(x, y, o);
                    if (Math.abs(o) == k || k > 2 && Math.abs(o) == k - 1) trimStairs(x, y1, o, f.along(o > 0 ? 1 : -1), true);
                }
                // Arch stones dark and light by turns.
                for (int y = Math.abs(o) == k + 1 ? round(k, k, crown) : y1 + 1; y <= (Math.abs(o) == k ? round(k - 1, k, crown) + 1 : y1 + 1); y++) {
                    if ((Math.abs(o) + y + d) % 2 == 0) trim(x, y, o);
                    else base(x, y, o);
                }
            }
            // Nook shafts, each on a base and under a capital.
            for (int s : new int[]{-1, 1}) if (k >= 2) {
                int x = fx(f, 0, d + 1), z = s * k;
                m.set(x, 0, z, st.plinth.block(seed, x, 0, z, 0));
                for (int y = 1; y < round(k, k, crown) - 1; y++) trimWall(x, y, z);
                trim(x, round(k, k, crown) - 1, z);
            }
        }
        for (int d = 0; d < 3; d++) for (int o = -3; o <= 3; o++) flag(fx(f, o, d), -1, o, true);
        // A cross let into the gable, dark on light.
        for (int o = -2; o <= 2; o++) for (int y = top - 1; y <= top + 3; y++) if (Math.abs(o) + Math.abs(y - top - 1) <= 3) {
            if (o == 0 || y == top + 1) base(-2, y, o);
            else trim(-2, y, o);
        }
        // A small cross in relief over the arch, and one on the gable.
        cross(-2, top + hw + 1, 0, false);
    }

    // ---- stair turrets ------------------------------------------------------------------------

    private void turret(int s) {
        int cz = s * (co + 3), cx = c + (int) Math.round(Math.sqrt((c + 1.4) * (c + 1.4) - cz * cz));
        int top = gw + 5;
        for (int x = cx - 2; x <= cx + 2; x++) for (int a = co + 1; a <= co + 5; a++) for (int y = 0; y < top + 8; y++)
            if (!(Math.abs(x - cx) == 2 && Math.abs(a - co - 3) == 2) && (r(x, s * a) > rr || y >= gw)) m.clear(x, y, s * a);
        List<Stop> stops = new ArrayList<>(List.of(new Stop(0, WEST), new Stop(gf, WEST), new Stop(gw, WEST)));
        newel(cx, cz, top, stops, (x, z) -> r(x, z) > rr + 1.5 && Math.abs(z) > co + 1);
        for (Stop stop : stops) {
            int y = stop.level(), n = 0;
            while (r(cx - 2 - n, cz) > (y == gw ? rr - 1 : rw)) n++;
            // Where the round wall curves away from the passage it is walled in.
            if (y < gw) for (int i = 0; i < n; i++) for (int o : new int[]{-1, 1}) for (int k = y; k < y + 3; k++)
                if (r(cx - 2 - i, cz + o) > rw && m.air(cx - 2 - i, k, cz + o)) wall(cx - 2 - i, k, cz + o);
            passage(cx - 2, cz, -1, 0, n, y, 2);
            if (y == gw) for (int i = 0; i < n; i++) m.clear(cx - 2 - i, y + 2, cz);
            door(cx - 2, y, cz, "west");
            if (y == gw) dressed(cx - 2, y + 2, cz);
            if (y == gw && m.air(cx - 2, y + 2, cz)) trim(cx - 2, y + 2, cz);
        }
        for (int y : new int[]{gf - 1, gw - 1, top - 1}) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            if ((Math.abs(dx) == 2) != (Math.abs(dz) == 2) && !(y == gw - 1 && dx == -2 && dz == 0)) dressed(cx + dx, y, cz + dz);
        // The slit left where the turret's corner stands against the chancel is built up solid.
        for (int x = cx - 3; x <= cx + 3; x++) for (int y = -1; y < gw && shut(x, y, s * (co + 1)); y++) {
            if (y < 0) base(x, y, s * (co + 1));
            else wall(x, y, s * (co + 1));
        }
        // A cone of its own.
        for (int k = 0; k < 7; k++) for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double r = Math.hypot(dx, dz), at = 3.3 - k * 0.5;
            if (r > at) continue;
            int x = cx + dx, z = cz + dz;
            if (r > at - 0.5 && r > 0.1) roofStairs(x, top + k, z, Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), false);
            else roof(x, top + k, z);
        }
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            double r = Math.hypot(dx, dz);
            if (r > 2.5 && r <= 3.3 && m.air(cx + dx, top - 1, cz + dz))
                trimStairs(cx + dx, top - 1, cz + dz, Math.abs(dx) >= Math.abs(dz) ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), true);
        }
        roof(cx, top + 7, cz);
        trimWall(cx, top + 8, cz);
        trimWall(cx, top + 9, cz);
    }

    /** An empty block with masonry on all four sides. */
    private boolean shut(int x, int y, int z) {
        if (!m.air(x, y, z)) return false;
        for (int[] d : SIDES) if (m.air(x + d[0], y, z + d[1])) return false;
        return true;
    }

    // ---- fittings -----------------------------------------------------------------------------

    private void furnish() {
        // Knights in the middle, two and two, with the way to the chancel between them.
        int a = Math.max(2, (int) Math.floor(ri * 0.45)), b = Math.max(2, (int) Math.floor(ri * 0.4));
        double t = roll("knights");
        for (int sx : new int[]{-1, 1}) for (int s : new int[]{-1, 1}) {
            if (ri < 5 && sx < 0) continue;
            if (t > 0.7 && sx > 0 && s > 0 || t > 0.85 && sx < 0 && s < 0) continue;
            effigy(ri < 5 ? c : c + sx * a, 0, s * b);
        }
        // A stone bench round the aisle wall, broken at the doors.
        ring(rw - 1, rw, (x, z, r) -> {
            if (Math.abs(z) <= 2 || x > c && Math.abs(z) <= co + 1) return;
            if (stairDoor(x, z)) return;
            int k = bayOf(x, z);
            if (m.air(x, 0, z)) {
                if (Math.abs(off(x, z, r, lights)) < 0.6 && roll("niche", k) < 0.45) {
                    trim(x, 0, z);
                    candles(x, 1, z, 3);
                } else trimStairs(x, 0, z, outward(x, z), false);
            }
        });
        // A chapel altar in the gallery over the door, and chests by the seed.
        ring(rw - 1, rw, (x, z, r) -> {
            if (stairDoor(x, z)) return;
            int k = bayOf(x, z);
            double s = Math.abs(off(x, z, r, lights));
            if (k == piers || k == 0 || !m.air(x, gf, z)) return;
            if (s < 0.5 && roll("gallery", k) < 0.5) m.set(x, gf, z, "minecraft:lectern", "facing", inward(x, z));
            else if (s > 1.2 && roll("chest", k) < 0.3 && lights * r / 2 - s < 0.6) m.set(x, gf, z, "minecraft:barrel", "facing", "up");
        });
        // The chancel: the brothers' stalls down each side, the altar in the apse on a step.
        for (int x = xs + 6; x < xa - 1; x++) for (int s : new int[]{-1, 1})
            if (m.air(x, up, s * ci)) timberStairs(x, up, s * ci, Mason.dir(0, s), false);
        for (int x = xa + 1; x <= xa + ci; x++) for (int z = -ci; z <= ci; z++) {
            if (deep(x, z) != 3 || !m.air(x, up, z)) continue;
            if (x == xa + 1) trimStairs(x, up, z, "east", false);
            else m.set(x, up, z, st.sanctuary.block(seed, x, up, z, 0));
        }
        altar(xa + ci - 1, up + 1, 1);
        for (int x = 2; x < xs; x++) m.set(x, 0, 0, runner());
        for (int x = xs + 3; x <= xa; x++) m.set(x, up, 0, runner());
    }

    /** Within a step or two of where a turret's stair comes in. */
    private boolean stairDoor(int x, int z) {
        return x > c && Math.abs(Math.abs(z) - co - 3) <= 1 && (z < 0 ? northStair : southStair);
    }

    private void lights() {
        // A great hoop in the middle, and a lantern in each bay of the aisle and the gallery.
        int y = 6;
        for (int k = h - 1; k > y; k--) m.set(c, k, 0, "minecraft:iron_chain", "axis", "y");
        m.set(c, y, 0, st.timberFence);
        int w = ri >= 5 ? 2 : 1;
        for (int[] d : SIDES) {
            for (int i = 1; i <= w; i++) m.set(c + d[0] * i, y, d[1] * i, st.timberFence);
            m.set(c + d[0] * w, y - 1, d[1] * w, "minecraft:lantern", "hanging", "true");
        }
        double mid = (rw + ro) / 2;
        for (int i = 0; i < 2 * piers; i++) {
            int x = c + (int) Math.round(mid * Math.cos(i * lights)), z = (int) Math.round(mid * Math.sin(i * lights));
            if (i != 0) hang(x, 3, z);
            // The gallery's hang by the wall, under the walk outside; its ceiling is only roof further in.
            double at = rw - 0.5;
            hang(c + (int) Math.round(at * Math.cos(i * lights)), gf + 3, (int) Math.round(at * Math.sin(i * lights)));
        }
        // In the wide ones a lamp under every arch as well.
        if (ri >= 7) for (int i = 0; i < piers; i++) hang(c + (int) Math.round(rp * Math.cos(i * bay)), 4, (int) Math.round(rp * Math.sin(i * bay)));
        for (int x = xa - 2; x > xs + 4; x -= 5) for (int k = up + 5; k < he + 4; k++) if (!m.air(x, k, 0)) {
            lamp(x, k - 1, up + 3, 0);
            break;
        }
    }
}
