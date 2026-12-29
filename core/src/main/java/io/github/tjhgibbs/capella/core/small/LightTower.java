package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.Params;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A light tower to climb: a square stair winding up inside the walls past a room on every floor, to a lamp house with a
 * gallery round it. Of dressed stone with chamfered corners on a quay, of braced and boarded timber on a jetty.
 */
final class LightTower {
    static final int STOREY = 6;
    private final Mason m;
    private final Style s;
    private final double seed;
    private final int cx, cz, y, in, out, storeys;
    private final boolean timber, furnish;
    private final Params.Lighting lighting;
    /** Standing level of the lamp gallery. */
    final int gallery;

    private record Step(int x, int z, int stand, String facing) {
    }

    private final List<Step> stair = new ArrayList<>();
    private final Set<Long> open = new HashSet<>();

    /** @param in half the clear room (2 to 4): the tower is 2 in + 1 clear, plus its walls */
    LightTower(Wharf q, int cx, int cz, int in, int storeys, boolean timber) {
        m = q.m;
        s = q.s;
        seed = q.seed;
        y = q.q;
        furnish = q.furnish;
        lighting = q.p.get(Params.LIGHTING);
        this.cx = cx;
        this.cz = cz;
        this.in = in;
        this.out = outer(in, timber);
        this.storeys = storeys;
        this.timber = timber;
        gallery = y + STOREY * storeys;
    }

    static int outer(int in, boolean timber) {
        return timber || in == 2 ? in + 1 : in + 2;
    }

    void build() {
        planStair();
        for (int i = 0; i < storeys; i++) storey(i);
        if (timber) timberFoot();
        else plinth();
        gallery();
        lampHouse();
        climb();
        door();
    }

    /** Whether a cell of the plan is inside the outer face. */
    private boolean within(int dx, int dz, int half) {
        int a = Math.abs(dx), b = Math.abs(dz);
        return a <= half && b <= half && (timber || a + b <= half + in + (half - out));
    }

    private boolean room(int dx, int dz) {
        return Math.abs(dx) <= in && Math.abs(dz) <= in;
    }

    private void wall(int x, int h, int z) {
        m.set(x, h, z, s.wall.block(seed, x, h, z, 0));
    }

    private void trim(int x, int h, int z) {
        m.set(x, h, z, s.trim.block(seed, x, h, z, 0));
    }

    private void trimStairs(int x, int h, int z, int dx, int dz, boolean top) {
        m.stairs(x, h, z, s.trim.stairs(seed, x, h, z, 0), Math.abs(dx) >= Math.abs(dz) ? Mason.dir(dx, 0) : Mason.dir(0, dz), top);
    }

    private void storey(int i) {
        int base = y + i * STOREY;
        for (int dx = -out; dx <= out; dx++) for (int dz = -out; dz <= out; dz++) {
            if (!within(dx, dz, out)) continue;
            int x = cx + dx, z = cz + dz, a = Math.abs(dx), b = Math.abs(dz);
            if (room(dx, dz)) {
                m.set(x, base - 1, z, i == 0 && !timber ? s.floorField.block(seed, x, base, z, 0) : s.timber);
                continue;
            }
            boolean face = a == out || b == out, corner = a == out && b == out || !timber && a + b == out + in;
            for (int h = base; h < base + STOREY; h++) {
                int k = h - base;
                if (!timber) {
                    if (k == STOREY - 1 || corner && (h & 3) < 2) trim(x, h, z);
                    else wall(x, h, z);
                } else if (corner) m.set(x, h, z, HarbourKit.bark(s), "axis", "y");
                else if (k == STOREY - 1) m.set(x, h, z, s.timberLog, "axis", a == out ? "z" : "x");
                else m.set(x, h, z, k == 0 ? s.timber : s.lining);
            }
            if (face && Math.min(a, b) == 0) light(i, base, dx, dz);
        }
        if (!timber) return;
        // A string board marks every floor of a timber tower.
        for (int dx = -out - 1; dx <= out + 1; dx++) for (int dz = -out - 1; dz <= out + 1; dz++) {
            if (within(dx, dz, out) || !within(dx, dz, out + 1) || i == storeys - 1) continue;
            int a = Math.abs(dx), b = Math.abs(dz);
            if (a == out + 1 && b == out + 1) continue;
            m.slab(cx + dx, base + STOREY - 1, cz + dz, s.timberSlab, true);
        }
    }

    /** A lancet in the middle of a face: open to shoot from, under a pointed drip. */
    private void light(int i, int base, int dx, int dz) {
        int sx = Integer.signum(dx), sz = Integer.signum(dz);
        int sill = base + (i == 0 ? 2 : 1), head = sill + (timber ? 1 : 2);
        for (int h = sill; h <= head; h++) {
            for (int k = in + 1; k <= out; k++) m.clear(cx + sx * k, h, cz + sz * k);
        }
        if (timber) return;
        for (int k = -1; k <= 1; k++) {
            int x = cx + sx * out + sz * k, z = cz + sz * out + sx * k;
            if (k != 0) for (int h = sill; h <= head; h++) trim(x, h, z);
            trim(x, head + 1, z);
            trim(x, sill - 1, z);
        }
        trimStairs(cx + sx * (out + 1), sill - 1, cz + sz * (out + 1), -sx, -sz, true);
        trimStairs(cx + sx * (out + 1), head + 1, cz + sz * (out + 1), -sx, -sz, true);
    }

    /** A battered base, and buttresses beside each corner that run up to the corbels with a set-off at every floor. */
    private void plinth() {
        for (int dx = -out - 1; dx <= out + 1; dx++) for (int dz = -out - 1; dz <= out + 1; dz++) {
            if (within(dx, dz, out) || !within(dx, dz, out + 1)) continue;
            int a = Math.abs(dx), b = Math.abs(dz), x = cx + dx, z = cz + dz;
            boolean straight = a > out || b > out;
            if (straight && Math.min(a, b) == Math.min(in, 3)) {
                for (int h = y; h < gallery - 2; h++) {
                    if ((h - y) % STOREY == STOREY - 1) trim(x, h, z);
                    else wall(x, h, z);
                }
            } else if (straight) trimStairs(x, y, z, a > out ? -dx : 0, a > out ? 0 : -dz, false);
            else wall(x, y, z);
        }
    }

    /** Raking struts from the deck to the corners. */
    private void timberFoot() {
        for (int sx = -1; sx <= 1; sx += 2) for (int sz = -1; sz <= 1; sz += 2) {
            m.stairs(cx + sx * (out + 1), y, cz + sz * out, s.timberStairs, Mason.dir(-sx, 0), false);
            m.stairs(cx + sx * out, y, cz + sz * (out + 1), s.timberStairs, Mason.dir(0, -sz), false);
        }
    }

    private void gallery() {
        int edge = out + 2;
        for (int dx = -edge; dx <= edge; dx++) for (int dz = -edge; dz <= edge; dz++) {
            if (!within(dx, dz, edge)) continue;
            int x = cx + dx, z = cz + dz, a = Math.abs(dx), b = Math.abs(dz);
            if (timber) m.set(x, gallery - 1, z, s.timber);
            else m.set(x, gallery - 1, z, within(dx, dz, out) && !room(dx, dz) ? s.trim.block(seed, x, gallery, z, 0) : s.floorField.block(seed, x, gallery, z, 0));
            if (within(dx, dz, out)) continue;
            boolean inner = within(dx, dz, out + 1);
            int tx = a > out ? -dx : 0, tz = a > out ? 0 : -dz;
            if (inner) {
                // Corbels, every second one brought lower.
                if (timber) {
                    if (Math.min(a, b) % 3 == 0 || a == b) m.stairs(x, gallery - 2, z, s.timberStairs, Mason.dir(tx, tz), true);
                } else {
                    trimStairs(x, gallery - 2, z, tx, tz, true);
                    if ((a > out || b > out) && Math.min(a, b) % 2 == 0) trimStairs(x, gallery - 3, z, tx, tz, true);
                }
                continue;
            }
            if (timber) {
                boolean corner = a == edge && b == edge;
                if (corner) m.set(x, gallery, z, s.timberLog, "axis", "y");
                else m.set(x, gallery, z, s.timberTrapdoor, "facing", Mason.dir(tx, tz), "open", "true", "half", "bottom");
            } else {
                if (a == edge || b == edge) if (Math.min(a, b) % 2 == 0) trimStairs(x, gallery - 2, z, tx, tz, true);
                boolean corner = a + b == edge + in + 2 || a == b;
                if (corner || Math.min(a, b) % 3 != 1) {
                    wall(x, gallery, z);
                    if (Math.min(a, b) % 3 == 0 || corner) {
                        wall(x, gallery + 1, z);
                        m.slab(x, gallery + 2, z, s.trim.slab(seed, x, gallery + 2, z, 0), false);
                    } else m.slab(x, gallery + 1, z, s.trim.slab(seed, x, gallery + 1, z, 0), false);
                } else m.slab(x, gallery, z, s.trim.slab(seed, x, gallery, z, 0), false);
            }
        }
    }

    /** Piers and pointed arches round the lamp, under a spire. */
    private void lampHouse() {
        int top = gallery + 4;
        for (int dx = -out; dx <= out; dx++) for (int dz = -out; dz <= out; dz++) {
            if (!within(dx, dz, out) || room(dx, dz)) continue;
            int x = cx + dx, z = cz + dz, a = Math.abs(dx), b = Math.abs(dz);
            boolean face = a == out || b == out, corner = a + b >= out + in - (timber ? 0 : 1) || a == out && b == out;
            if (out - in == 2 && !face && a <= in + 1 && b <= in + 1) {
                if (corner) for (int h = gallery; h <= top; h++) wall(x, h, z);
                else wall(x, top, z);
                continue;
            }
            int from = Math.min(a, b), wide = in - 1;
            for (int h = gallery; h <= top; h++) {
                boolean solid = corner || from > wide || h == top || h == top - 1 && from == wide;
                if (!solid) continue;
                if (h == top - 1 && from == wide && !corner) {
                    int tx = a == out ? 0 : Integer.signum(dx), tz = a == out ? Integer.signum(dz) : 0;
                    if (timber) m.stairs(x, h, z, s.timberStairs, Mason.dir(tx, tz), true);
                    else m.stairs(x, h, z, s.trim.stairs(seed, x, h, z, 0), Mason.dir(tx, tz), true);
                } else if (timber) m.set(x, h, z, h == top ? s.timberLog : HarbourKit.bark(s), "axis", h == top && !corner ? a == out ? "z" : "x" : "y");
                else if (h == top) trim(x, h, z);
                else wall(x, h, z);
            }
        }
        int eave = out + 1, h = top + 1;
        for (int r = eave; r >= 0; r--) {
            int rise = r == eave || r == 0 ? 1 : timber || r > eave - 2 ? 1 : 2;
            for (int k = 0; k < rise; k++, h++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                int a = Math.abs(dx), b = Math.abs(dz);
                boolean cut = !timber && r > 2 && a + b > 2 * r - Math.max(1, r / 3);
                if (cut) continue;
                // Two cells thick, so that the cut corners of one course cover the next.
                boolean edge = Math.max(a, b) >= r - 1 || !timber && a + b >= 2 * r - Math.max(1, r / 3) - 2;
                if (!edge && !(r == eave && a <= out && b <= out && !room(dx, dz))) {
                    if (r == eave && room(dx, dz)) m.set(cx + dx, h, cz + dz, s.lining);
                    continue;
                }
                int x = cx + dx, z = cz + dz;
                boolean rim = a == r || b == r || !timber && r > 2 && a + b == 2 * r - Math.max(1, r / 3);
                if (r == 0 || k < rise - 1 || !rim) m.set(x, h, z, s.roof.block(seed, x, h, z, 0));
                else m.stairs(x, h, z, s.roof.stairs(seed, x, h, z, 0), a >= b ? Mason.dir(-dx, 0) : Mason.dir(0, -dz), false);
            }
        }
        m.set(cx, h, cz, s.ridge.wall(seed, cx, h, cz, 0));
        m.set(cx, h + 1, cz, "minecraft:lightning_rod", "facing", "up");
        lamp(top);
    }

    /** A fire basket on a low plinth; the roof's boards above it carry the lanterns. */
    private void lamp(int top) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int x = cx + dx, z = cz + dz;
            if (dx != 0 && dz != 0 || in < 3 && dx + dz != 0) {
                if (in >= 3) m.set(x, gallery, z, s.trim.wall(seed, x, gallery, z, 0));
                continue;
            }
            if (dx == 0 && dz == 0) trim(x, gallery, z);
            else trimStairs(x, gallery, z, -dx, -dz, false);
        }
        boolean lit = lighting != Params.Lighting.NONE;
        // Raised clear of the parapet, to be seen from the sea.
        trim(cx, gallery + 1, cz);
        m.set(cx, gallery + 2, cz, lit ? "minecraft:shroomlight" : "minecraft:coal_block");
        if (in >= 3) {
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) m.set(cx + d[0], gallery + 2, cz + d[1], "minecraft:iron_bars");
            if (lit) m.set(cx, gallery + 3, cz, "minecraft:ochre_froglight", "axis", "y");
        }
        for (int h = gallery + 3; h <= top; h++) if (m.air(cx, h, cz)) m.set(cx, h, cz, "minecraft:iron_chain", "axis", "y");
    }

    // ---- The stair ----------------------------------------------------------------------------

    /** Round the walls clockwise from the north-west: six rises to a storey, flat at the corners and two cells at each floor. */
    private void planStair() {
        List<int[]> ring = new ArrayList<>();
        for (int i = -in; i < in; i++) ring.add(new int[]{i, -in});
        for (int i = -in; i < in; i++) ring.add(new int[]{in, i});
        for (int i = in; i > -in; i--) ring.add(new int[]{i, in});
        for (int i = in; i > -in; i--) ring.add(new int[]{-in, i});
        int c = 1, stand = y;
        for (int i = 0; i < storeys; i++) {
            int to = y + (i + 1) * STOREY;
            while (stand < to) {
                int[] at = ring.get(c % ring.size()), before = ring.get((c - 1 + ring.size()) % ring.size());
                boolean corner = Math.abs(at[0]) == in && Math.abs(at[1]) == in;
                if (!corner) stand++;
                stair.add(new Step(cx + at[0], cz + at[1], stand, corner ? null : Mason.dir(at[0] - before[0], at[1] - before[1])));
                c++;
            }
            c++;
        }
    }

    private void climb() {
        // Headroom is cut through every floor first, so that a flight never clears the one above it.
        for (Step t : stair) for (int h = t.stand; h <= t.stand + 2; h++) m.clear(t.x, h, t.z);
        for (Step t : stair) {
            if (t.facing == null) {
                m.set(t.x, t.stand - 1, t.z, s.timber);
                continue;
            }
            m.stairs(t.x, t.stand - 1, t.z, s.timberStairs, t.facing, false);
            if (t.stand - 2 >= y && m.air(t.x, t.stand - 2, t.z)) m.stairs(t.x, t.stand - 2, t.z, s.timberStairs, opposite(t.facing), true);
        }
        for (Step t : stair) for (int h = t.stand; h <= t.stand + 1; h++) open.add((long) (t.x + 4096) << 32 | (long) (h + 512) << 16 | t.z + 4096);
        for (int i = 0; i <= storeys; i++) {
            int stand = y + i * STOREY;
            // Rails round the stairwell, where one could step off the floor into it.
            for (Step t : stair) {
                if (t.stand > stand - 1 || t.stand < stand - 3) continue;
                int ix = Math.abs(t.x - cx) == in ? t.x - Integer.signum(t.x - cx) : t.x, iz = Math.abs(t.z - cz) == in ? t.z - Integer.signum(t.z - cz) : t.z;
                if (ix != t.x && iz != t.z || !m.air(ix, stand, iz) || m.air(ix, stand - 1, iz)) continue;
                m.set(ix, stand, iz, s.timberTrapdoor, "facing", ix != t.x ? Mason.dir(ix - t.x, 0) : Mason.dir(0, iz - t.z), "open", "true", "half", "bottom");
            }
            if (i < storeys) furnish(i, stand);
        }
    }

    private static String opposite(String f) {
        return switch (f) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }

    /** Things in the middle of the floor, off the stair: stores below, the keeper's room, then oil and rope. */
    private void furnish(int i, int stand) {
        if (m.air(cx, stand + STOREY - 2, cz) && !m.air(cx, stand + STOREY - 1, cz) && (i % 2 == 0 || in < 3))
            m.set(cx, stand + STOREY - 2, cz, "minecraft:lantern", "hanging", "true");
        if (!furnish) return;
        if (in < 3) {
            if (i > 0) put(cx, stand, cz, "minecraft:barrel", "facing", "up");
            return;
        }
        if (i == 0) {
            HarbourKit.cargo(m, s, seed, cx, cx + 1, stand, cz, cz + 1, 2);
        } else if (i % 2 == 1) {
            String bed = s.carpet.replace("_carpet", "_bed");
            put(cx + 1, stand, cz - 1, bed, "part", "head", "facing", "east");
            put(cx, stand, cz - 1, bed, "part", "foot", "facing", "east");
            put(cx + 1, stand, cz, "minecraft:barrel", "facing", "up");
            put(cx + 1, stand + 1, cz, "minecraft:candle", "candles", "2", "lit", "true");
            put(cx + 1, stand, cz + 1, "minecraft:chest", "facing", "west");
        } else {
            put(cx - 1, stand, cz, "minecraft:barrel", "facing", "up");
            put(cx - 1, stand, cz + 1, "minecraft:barrel", "facing", "up");
            put(cx - 1, stand + 1, cz + 1, "minecraft:barrel", "facing", "south");
            put(cx + 1, stand, cz, "minecraft:cauldron");
        }
    }

    private void put(int x, int h, int z, String name, String... props) {
        if (m.air(x, h, z) && !open.contains((long) (x + 4096) << 32 | (long) (h + 512) << 16 | z + 4096)) m.set(x, h, z, name, props);
    }

    /** The way in, from the landward side, under a pointed head. */
    private void door() {
        for (int k = in + 1; k <= out + 1; k++) {
            int x = cx - k;
            boolean face = k == out + 1;
            for (int z = cz - 2; z <= cz + 2; z++) {
                int a = Math.abs(z - cz);
                for (int h = y; h <= y + 4; h++) {
                    if (a == 0 && h <= y + 2 || a == 1 && h <= y + 1) m.clear(x, h, z);
                    else if (timber) {
                        if (!face && a < 2 && h == y + 2 && a == 1) m.stairs(x, h, z, s.timberStairs, Mason.dir(0, z - cz), true);
                        else if (!face && h <= y + 3) m.set(x, h, z, s.timberLog, "axis", h == y + 3 ? "z" : "y");
                    } else if (a == 1 && h == y + 2) m.stairs(x, h, z, s.trim.stairs(seed, x, h, z, 0), Mason.dir(0, z - cz), true);
                    else if (h < y + 4 || !face && a < 2) trim(x, h, z);
                    else if (face && a < 2) trimStairs(x, h, z, 1, 0, false);
                }
            }
            for (int z = cz - 1; z <= cz + 1; z++) if (!m.air(x, y - 1, z)) m.set(x, y - 1, z, timber ? s.timber : s.floorBorder.block(seed, x, y, z, 0));
        }
    }
}
