package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.hash.Hash;
import io.github.tjhgibbs.capella.core.params.BuildingParams;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A stable range after the great barns: a stone ground storey, framed and plastered lofts over it and a true gambrel roof,
 * steep below and shallow above, with a louvred lantern on the ridge and hay doors under little gables. Barn doors stand at
 * both ends and every loose box has its own door to the yard under a pentice. A stair (in the broader ones) and ladders at
 * both ends climb to the hayloft, to grooms' rooms and workshops in tall ranges, and to platforms on the tie beams, joined
 * by a walk along the north side over the hay.
 */
final class Stables extends Range {
    private static final String PLASTER = "minecraft:calcite";
    /** Aisle centre: the middle when boxes line both walls, otherwise along the north wall. */
    private final int zc;
    private final boolean twoSided;
    /** Steps of the steep lower slope, and whether a proper stair fits beside the boxes. */
    private final int knee;
    private final boolean stair;
    /** Courses of stone at the foot: one storey, or two under the tallest. */
    private final int stone;

    Stables(BuildingParams clamped) {
        super(clamped);
        twoSided = w >= 13;
        zc = twoSided ? 0 : z0 + 2;
        knee = Math.max(2, (int) Math.round(dMax() * 0.4));
        stair = twoSided && n > 1 && posts.length > 5;
        stone = (n > 3 ? 2 : 1) * STOREY - 1;
    }

    private int front(int side) {
        return twoSided ? side * 2 : zc + 2;
    }

    private int[] sides() {
        return twoSided ? new int[]{-1, 1} : new int[]{1};
    }

    @Override
    void build() {
        shell();
        floors(z0 + 1, z1 - 1);
        int peak = roof();
        platforms();
        dormers();
        cupola(peak);
        doors();
        if (stair) switchback(false);
        ladders();
        if (n > 1) hoist();
        if (n > 2) tallFronts();
        partitions();
        if (furnish) furnish();
        lights();
    }

    private void shell() {
        for (int x = -1; x <= l; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean inside = x > 0 && x < l - 1 && z > z0 && z < z1;
                String f;
                if (!inside) f = s.plinth.block(seed, x, -1, z, 0);
                else if (Math.abs(z - zc) <= 1) f = s.plinth.block(seed, x, -1, z, 0);
                else f = Hash.hash(seed, "straw", x, 0, z) < 0.3 ? "minecraft:rooted_dirt" : "minecraft:coarse_dirt";
                m.set(x, -1, z, f);
            }
        for (int x = 0; x < l; x++)
            for (int z = z0; z <= z1; z++) {
                boolean longWall = z == z0 || z == z1, gableWall = x == 0 || x == l - 1;
                if (!longWall && !gableWall) continue;
                boolean corner = longWall && gableWall;
                boolean post = corner || longWall && isPost(x) || gableWall && (Math.abs(z - zc) == 2);
                for (int y = 0; y < h; y++) {
                    if (y < stone) {
                        if (y == STOREY - 1) trim(x, y, z);
                        else if (corner && y % 2 == 0) trim(x, y, z);
                        else stone(x, y, z);
                    } else if (post) log(x, y, z, "y");
                    else if (y % STOREY == STOREY - 1) log(x, y, z, longWall ? "x" : "z");
                    else m.set(x, y, z, PLASTER);
                }
            }
        // Small square lights upstairs, one a bay, and on the aisle wall below.
        for (int i = 0; i < n; i++) {
            int L = level(i);
            for (int b = 0; b + 1 < posts.length; b++) {
                int x = mid(b);
                for (int z : new int[]{z0, z1}) {
                    if (i == 0 && yardDoor(b, z)) continue;
                    int y = L + 1;
                    if (y + 1 >= h) continue;
                    m.set(x, y, z, "minecraft:glass_pane");
                    m.set(x, y + 1, z, "minecraft:glass_pane");
                    if (i == 0) {
                        trim(x, y - 1, z);
                        trim(x, y + 2, z);
                    }
                }
            }
            // Lights in the gables too, clear of the ladders.
            if (i > 0) for (int x : new int[]{0, l - 1}) for (int z : twoSided ? new int[]{zc - 4, zc + 4} : new int[]{z1 - 2})
                for (int y = L + 1; y <= L + 2; y++) m.set(x, y, z, "minecraft:glass_pane");
        }
    }

    /** Whether the long wall at {@code z} backs the loose boxes (and so carries their stable doors). */
    private boolean boxWall(int z) {
        return z == z1 || twoSided && z == z0;
    }

    /** Whether a bay of a long wall has a door to the yard: all but those the stair stands in. */
    private boolean yardDoor(int b, int z) {
        return boxWall(z) && !(stair && z == z0 && b < 2);
    }

    // ---- Roof ------------------------------------------------------------------------------------

    /** Lowest block of the roof over a row, the ceiling's underside. */
    private int ceiling(int z) {
        int d = depth(z);
        if (d == 0) return h;
        if (d == 1) return h + 1;
        // Boarded inside: two courses down, to cover the backs of the tiles in the next row out.
        if (d <= knee) return h + 2 * d - 3;
        int j = d - knee;
        return j == 1 ? h + 2 * knee - 1 : h + 2 * knee + 1 + (j - 1) / 2 - j % 2;
    }

    /** Steep stairs from the eaves to the knee, then slabs rising half a block a row. Returns the top of the ridge. */
    private int roof() {
        int top = h;
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            int d = depth(z), j = d - knee, t = j <= 0 ? h + 2 * d : h + 2 * knee + 1 + (j - 1) / 2;
            boolean ridge = z - (z0 - 1) == z1 + 1 - z;
            String facing = z - z0 < z1 - z ? "south" : "north";
            top = Math.max(top, t + (ridge ? 1 : 0));
            for (int x = -1; x <= l; x++) {
                boolean end = x == -1 || x == l, gable = x == 0 || x == l - 1;
                if (j <= 0) {
                    if (end) m.stairs(x, t, z, s.timberStairs, facing, false);
                    else m.stairs(x, t, z, roofing.stairs(seed, x, t, z, 0), facing, false);
                } else if (j % 2 == 0 && (end || gable)) m.set(x, t, z, end ? s.timber : roofing.block(seed, x, t, z, 0));
                else m.slab(x, t, z, end ? s.timberSlab : roofing.slab(seed, x, t, z, 0), j % 2 == 0);
                if (ridge) m.slab(x, t + 1, z, s.ridge.slab(seed, x, t + 1, z, 0), false);
                // On a half step the crest needs a whole block to sit on.
                if (ridge && j > 0 && j % 2 == 1) m.set(x, t, z, end ? s.timber : roofing.block(seed, x, t, z, 0));
                // Nothing of the covering shows its edge to the gables: bargeboards close the steps.
                for (int y = end ? Math.max(ceiling(z), t - 1) : ceiling(z); y < t; y++) {
                    if (end) m.set(x, y, z, s.timber);
                    else if (j <= 0 && y == t - 1) m.set(x, y, z, roofing.block(seed, x, y, z, 0));
                    else m.set(x, y, z, s.lining);
                }
                if (end || d == 0) continue;
                if (gable) for (int y = h; y < ceiling(z); y++) {
                    if (z == Math.floorDiv(z0 + z1, 2) || y == h) log(x, y, z, y == h ? "z" : "y");
                    else m.set(x, y, z, s.lining);
                }
                else if (d == 1) for (int y = h; y < ceiling(z); y++) log(x, y, z, "x");
            }
        }
        int mid = Math.floorDiv(z0 + z1, 2);
        for (int x : new int[]{0, l - 1}) for (int z : new int[]{mid - 2, mid + 2})
            for (int y = h + 2; y <= h + 3; y++) if (y < ceiling(z)) m.set(x, y, z, "minecraft:glass_pane");
        return top;
    }

    /** Whether there is a floor on the tie beams here: at both ends and along the north side, or everywhere over one storey. */
    private boolean platform(int x, int z) {
        int nb = posts.length - 1, k = nb > 3 ? 2 : 1;
        return n == 1 || x <= posts[k] || x >= posts[nb - k] || z <= z0 + 3;
    }

    /** Tie beams on every bay line, boards on them, a rail along the open edge and a king post to the ridge. */
    private void platforms() {
        int king = Math.floorDiv(z0 + z1, 2);
        for (int x = 1; x < l - 1; x++) for (int z = z0 + 1; z < z1; z++) {
            boolean here = platform(x, z);
            if (isPost(x)) log(x, h, z, "z");
            else if (here) m.set(x, h, z, s.timber);
            if (!here) continue;
            String open = !platform(x, z + 1) ? "north" : !platform(x + 1, z) ? "west" : !platform(x - 1, z) ? "east" : null;
            // The rail stops in the middle, over the hay.
            if (open != null && z + 1 < z1 && Math.abs(2 * x - (l - 1)) > 2)
                m.set(x, h + 1, z, s.timberTrapdoor, "facing", open, "open", "true", "half", "bottom");
        }
        for (int x : posts) if (x > 0 && x < l - 1) for (int y = h + 1; y < ceiling(king); y++) log(x, y, king, "y");
    }

    /** Hay doors under little gables, the middle bay and every third from it, on both slopes. */
    private void dormers() {
        int nb = posts.length - 1;
        if (w < 11) return;
        for (int b = 1; b < nb - 1; b++) if ((b - nb / 2) % 3 == 0) for (int side : new int[]{-1, 1}) {
            int x = mid(b), face = side < 0 ? z0 : z1;
            String in = side < 0 ? "south" : "north";
            for (int k = 0; k <= 2; k++) for (int dx = -2; dx <= 2; dx++) {
                int z = face + side * (1 - k), cap = h + 5 - Math.abs(dx);
                if (dx != 0 && k == 2) continue;
                if (dx == 0) {
                    m.set(x, cap - 1, z, k == 2 ? s.lining : s.timber);
                    m.set(x, cap, z, roofing.block(seed, x, cap, z, 0));
                } else m.stairs(x + dx, cap, z, roofing.stairs(seed, x + dx, cap, z, 0), dx < 0 ? "east" : "west", false);
                if (k == 0 || Math.abs(dx) == 2) {
                    if (k == 1) for (int y = h; y < cap; y++) m.set(x + dx, y, z, roofing.block(seed, x + dx, y, z, 0));
                    continue;
                }
                for (int y = h + 1; y < (dx == 0 ? cap - 1 : cap); y++) {
                    if (dx != 0) log(x + dx, y, z, "y");
                    else if (k == 2) m.clear(x, y, z);
                    else if (y == h + 3) m.set(x, y, z, "minecraft:glass_pane");
                    else m.set(x, y, z, s.timberTrapdoor, "facing", in, "open", "true", "half", "bottom");
                }
            }
        }
    }

    /** A louvred lantern astride the ridge, to let the steam of the horses out, under a hat of the main covering. */
    private void cupola(int peak) {
        int xc = (l - 1) / 2, zr = Math.floorDiv(z0 + z1, 2), t = peak - 1;
        for (int x = xc - 1; x <= xc + 1; x++) for (int z = zr - 1; z <= zr + 1; z++) {
            boolean corner = x != xc && z != zr, edge = x != xc || z != zr;
            for (int y = t - 1; y <= t; y++) if (edge) m.set(x, y, z, s.lining);
            for (int y = t + 1; y <= t + 2; y++) {
                if (corner) log(x, y, z, "y");
                else if (edge) m.set(x, y, z, s.timberTrapdoor, "facing",
                        x < xc ? "east" : x > xc ? "west" : z < zr ? "south" : "north", "open", "true", "half", "bottom");
                else m.clear(x, y, z);
            }
        }
        m.set(xc, t, zr, s.lining);
        for (int r = 2; r >= 0; r--) for (int x = xc - r; x <= xc + r; x++) for (int z = zr - r; z <= zr + r; z++) {
            int dx = x - xc, dz = z - zr, y = t + 5 - r;
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            if (r == 0) m.set(x, y, z, roofing.block(seed, x, y, z, 0));
            else m.stairs(x, y, z, roofing.stairs(seed, x, y, z, 0),
                    Math.abs(dz) == r ? dz < 0 ? "south" : "north" : dx < 0 ? "east" : "west", false);
        }
        for (int x = xc - 1; x <= xc + 1; x++) for (int z = zr - 1; z <= zr + 1; z++) m.set(x, t + 3, z, s.lining);
        m.set(xc, t + 6, zr, "minecraft:lightning_rod", "facing", "up");
    }

    /** Barn doors at both gables, their leaves swung back flat against the wall. */
    private void doors() {
        int top = Math.min(3, h - 2);
        for (int x : new int[]{0, l - 1}) {
            int out = x == 0 ? -1 : l;
            String f = x == 0 ? "west" : "east";
            for (int z = zc - 1; z <= zc + 1; z++) {
                for (int y = 0; y <= top; y++) m.clear(x, y, z);
                m.set(x, -1, z, s.plinth.block(seed, x, -1, z, 0));
            }
            for (int y = 0; y <= top + 1; y++) {
                log(x, y, zc - 2, "y");
                log(x, y, zc + 2, "y");
            }
            for (int z = zc - 2; z <= zc + 2; z++) log(x, top + 1, z, "z");
            for (int z : new int[]{zc - 3, zc - 2, zc + 2, zc + 3}) {
                if (z < z0 || z > z1) continue;
                for (int y = 0; y <= top; y++) m.set(out, y, z, s.timberTrapdoor, "facing", f, "open", "true", "half", "bottom");
            }
            // Pent hood over the doorway.
            for (int z = zc - 2; z <= zc + 2; z++) m.stairs(out, top + 1, z, s.timberStairs, x == 0 ? "east" : "west", false);
        }
        // Each loose box opens to the yard by its own stable door.
        for (int z : new int[]{z0, z1}) {
            if (!boxWall(z)) continue;
            int outZ = z == z0 ? z0 - 1 : z1 + 1;
            String face = z == z0 ? "north" : "south";
            for (int b = 0; b + 1 < posts.length; b++) {
                if (!yardDoor(b, z)) continue;
                int x = mid(b);
                for (int dx = -1; dx <= 1; dx++) for (int y = 0; y <= 2; y++) trim(x + dx, y, z);
                m.set(x, 0, z, s.door, "facing", face, "half", "lower", "hinge", "left", "open", "false");
                m.set(x, 1, z, s.door, "facing", face, "half", "upper", "hinge", "left", "open", "false");
            }
            // A pentice along the yard side shelters the stable doors, on slender stone piers.
            int far = z == z0 ? z0 - 2 : z1 + 2;
            String in = z == z0 ? "south" : "north";
            for (int x = 0; x < l; x++) {
                m.stairs(x, 4, outZ, roofing.stairs(seed, x, 4, outZ, 0), in, false);
                m.stairs(x, 3, far, roofing.stairs(seed, x, 3, far, 0), in, false);
            }
            for (int x : posts) {
                m.stairs(x, 3, outZ, s.timberStairs, in, true);
                m.set(x, -1, far, s.trim.block(seed, x, -1, far, 0));
                trim(x, 0, far);
                for (int y = 1; y <= 2; y++) m.set(x, y, far, s.plinth.wall(seed, x, 0, far, 0));
            }
        }
    }

    private int ladderX() {
        return l - 2;
    }

    private int ladderZ() {
        return front(1) + 1;
    }

    /** Ladders in the corners at both ends, through every floor to the platforms on the tie beams. */
    private void ladders() {
        for (int y = 0; y <= h; y++) m.set(ladderX(), y, ladderZ(), "minecraft:ladder", "facing", "west");
        for (int y = stair ? level(n - 1) : 0; y <= h; y++) m.set(1, y, westZ(), "minecraft:ladder", "facing", "east");
    }

    private int westZ() {
        return twoSided ? -3 : ladderZ();
    }

    /** The hoist door over the west entrance, with its beam and a lamp. */
    private void hoist() {
        int y = level(1);
        for (int z = zc - 1; z <= zc + 1; z++) {
            m.set(0, y - 1, z, s.timber);
            for (int k = 0; k <= 1; k++) m.clear(0, y + k, z);
            log(0, y + 2, z, "z");
        }
        for (int z : new int[]{zc - 1, zc + 1})
            for (int k = 0; k <= 1; k++) m.set(-1, y + k, z, s.timberTrapdoor, "facing", "west", "open", "true", "half", "bottom");
        m.set(0, y, zc, s.timberTrapdoor, "facing", "east", "open", "true", "half", "bottom");
        // In a tall range the beam is over the topmost door instead.
        if (n > 2) return;
        log(-1, y + 3, zc, "x");
        log(-2, y + 3, zc, "x");
        m.stairs(-1, y + 2, zc, s.timberStairs, "east", true);
        lantern(-2, y + 2, zc, true);
    }

    /**
     * The walls of a range of three storeys and more, after the tall hay and hop stores: a boarded bay of hatches one over another in
     * the middle of each front, the western one under a hood with the hoist; a moulded beam at every floor, and shutters to the lights of a second stone storey.
     */
    private void tallFronts() {
        for (int i = 2; i < n; i++) {
            int y = level(i) - 1;
            for (int z = z0; z <= z1; z++) {
                m.stairs(-1, y, z, s.timberStairs, "east", true);
                m.stairs(l, y, z, s.timberStairs, "west", true);
            }
            for (int x = 0; x < l; x++) {
                m.stairs(x, y, z0 - 1, s.timberStairs, "south", true);
                m.stairs(x, y, z1 + 1, s.timberStairs, "north", true);
            }
        }
        // More posts and lights where the front is broad.
        if (twoSided && z1 >= 8) for (int x : new int[]{0, l - 1}) for (int side : new int[]{-1, 1}) for (int i = stone / STOREY + 1; i < n; i++) {
            for (int y = level(i); y < level(i) + STOREY - 1 && y < h; y++) log(x, y, side * 6, "y");
            if (z1 >= 10) for (int y = level(i) + 1; y <= level(i) + 2; y++) m.set(x, y, side * 8, "minecraft:glass_pane");
        }
        int nb = posts.length - 1;
        for (int i = 1; i < n; i++) {
            int y = level(i);
            for (int x : new int[]{0, l - 1}) {
                String out = x == 0 ? "west" : "east";
                int px = x == 0 ? -1 : l;
                if (i > 1 || x != 0) for (int z = zc - 1; z <= zc + 1; z++) for (int k = 0; k < STOREY - 1 && y + k < h; k++) m.set(x, y + k, z, z == zc && (k == 1 || k == 2) ? "minecraft:glass_pane" : s.timber);
                if (i > 1 || x != 0) for (int z : new int[]{zc - 1, zc + 1}) leaf(px, y + 1, z, out);
                // Shutters only where the wall is stone: on the plaster they would leave nothing of it.
                if (y < stone) for (int z = z0 + 1; z < z1; z++) if (m.is(x, y + 1, z, "minecraft:glass_pane") && z != zc) for (int dz : new int[]{-1, 1}) if (plain(x, y + 1, z + dz)) leaf(px, y + 1, z + dz, out);
            }
            for (int z : new int[]{z0, z1}) {
                String out = z == z0 ? "north" : "south";
                int pz = z == z0 ? z - 1 : z + 1;
                for (int b = 0; b < nb; b++) {
                    int x = mid(b);
                    if (2 * b + 1 == nb) for (int dx = posts[b] + 1; dx < posts[b + 1]; dx++) for (int k = 0; k < STOREY - 1 && y + k < h; k++)
                        if (!m.is(dx, y + k, z, "minecraft:glass_pane")) m.set(dx, y + k, z, s.timber);
                    if (y < stone) for (int dx : new int[]{-1, 1}) if (!isPost(x + dx) && m.is(x, y + 1, z, "minecraft:glass_pane")) leaf(x + dx, y + 1, pz, out);
                }
            }
        }
        // The hoist: a beam out of the top storey under a small gable, and a truss of hay on its way up.
        int y = level(n - 1) + 3;
        for (int x = -3; x <= 0; x++) {
            log(x, y, zc, "x");
            if (x == 0) continue;
            m.setIfAir(x, y + 1, zc, s.timber);
            for (int dz : new int[]{-1, 1}) if (m.air(x, y + 1, zc + dz)) m.stairs(x, y + 1, zc + dz, roofing.stairs(seed, x, y + 1, zc + dz, 0), dz < 0 ? "south" : "north", false);
            if (m.air(x, y + 2, zc)) m.slab(x, y + 2, zc, s.ridge.slab(seed, x, y + 2, zc, 0), false);
        }
        m.stairs(-1, y - 1, zc, s.timberStairs, "east", true);
        int load = level(1) + 3;
        for (int k = load + 1; k < y; k++) m.set(-3, k, zc, "minecraft:iron_chain", "axis", "y");
        if (furnish) m.set(-3, load, zc, "minecraft:hay_block", "axis", "x");
        lantern(-2, y - 1, zc, true);
    }

    private boolean plain(int x, int y, int z) {
        return z > z0 && z < z1 && !m.air(x, y, z) && !m.is(x, y, z, s.timberLog) && !m.is(x, y, z, "minecraft:glass_pane");
    }

    /** A board shutter two high, folded back. */
    private void leaf(int x, int y, int z, String out) {
        for (int k = 0; k <= 1; k++) if (m.air(x, y + k, z)) m.set(x, y + k, z, s.timberTrapdoor, "facing", out, "open", "true", "half", "bottom");
    }

    /** Boarded walls across the storeys over the hayloft, each with an opening in the middle. */
    private void partitions() {
        for (int i = 2; i < n; i++) for (int x : divisions()) for (int z = z0 + 1; z < z1; z++)
            for (int k = 0; k < STOREY - 1; k++) {
                int y = level(i) + k;
                if (Math.abs(z) <= 1 && k < 3) continue;
                if (Math.abs(z) == 2) log(x, y, z, "y");
                else if (k == 3) log(x, y, z, "z");
                else m.set(x, y, z, s.lining);
            }
    }

    // ---- Interior -----------------------------------------------------------------------------

    private void furnish() {
        for (int side : sides()) {
            int fr = front(side), wallRow = side > 0 ? z1 - 1 : z0 + 1;
            for (int b = 0; b + 1 < posts.length; b++) {
                int p0 = posts[b], p1 = posts[b + 1];
                boolean last = b + 2 == posts.length;
                if (stair && side < 0 && b < 2) continue;
                else if (last && side > 0) tackRoom(p0, p1, fr, wallRow, side);
                else if (last) feedStore(p0, p1, fr, wallRow, side);
                else box(p0, p1, fr, wallRow, side, b == 0);
            }
        }
        // The farrier keeps his stores under the stair.
        if (stair) {
            m.set(5, 0, z0 + 1, "minecraft:barrel", "facing", "south");
            m.set(6, 0, z0 + 1, "minecraft:barrel", "facing", "south");
            m.set(7, 0, z0 + 1, "minecraft:anvil", "facing", "north");
            m.set(7, 0, z0 + 2, "minecraft:water_cauldron", "level", "3");
        }
        for (int i = 1; i < n; i++) {
            int L = level(i);
            if (i == 1) {
                hay(L);
                continue;
            }
            int[] cut = divisions();
            for (int r = 0; r <= cut.length; r++) fit(L, r == 0 ? 1 : cut[r - 1] + 1, r == cut.length ? l - 2 : cut[r] - 1, upstairs(i, r));
        }
        // On the tie beams, tack and corn out of the way of rats; the walk between is kept clear.
        int nb = posts.length - 1, k = nb > 3 ? 2 : 1;
        if (n == 1) hay(h + 1);
        else {
            fit(h + 1, 1, posts[k] - 1, TowerRoom.Use.STORE);
            fit(h + 1, posts[nb - k] + 1, l - 2, TowerRoom.Use.STORE);
        }
    }

    /** Over the hay: the grooms and their steward; then saddlers and farriers; then stores and a common room. */
    private static TowerRoom.Use upstairs(int i, int r) {
        boolean odd = r % 2 == 1;
        return switch (i) {
            case 2 -> odd ? TowerRoom.Use.MUNIMENT : TowerRoom.Use.LODGING;
            case 3 -> odd ? TowerRoom.Use.STORE : TowerRoom.Use.ARMOURY;
            default -> odd ? TowerRoom.Use.LODGING : TowerRoom.Use.LOFT;
        };
    }

    private void fit(int y, int xa, int xb, TowerRoom.Use use) {
        List<int[]> floor = new ArrayList<>(), ways = new ArrayList<>();
        Set<Long> air = new HashSet<>();
        for (int x = xa; x <= xb; x++) for (int z = z0 + 1; z < z1; z++) {
            if (well(x, z) && y < h) {
                for (int k = 0; k < STOREY; k++) air.add(TowerRoom.voxel(x, y + k, z));
                continue;
            }
            floor.add(new int[]{x, z});
            if (z == 0 || (x == xa || x == xb) && Math.abs(z) <= 1 || nearWay(x, z) || y > h && z <= z0 + 3 && z > z0 + 1) ways.add(new int[]{x, z});
        }
        new TowerRoom(m, s, (xa + xb) / 2.0, (z0 + z1) / 2.0, y * 8 + xa, y, air, floor, ways).heated().furnish(use);
    }

    private boolean well(int x, int z) {
        return stair && inStair(false, x, z);
    }

    /** Beside the stair, or at a ladder. */
    private boolean nearWay(int x, int z) {
        return stair && inStair(false, x - 1, z) || stair && inStair(false, x, z - 1) || well(x, z)
                || x <= 2 && Math.abs(z - westZ()) <= 1 || x >= l - 3 && Math.abs(z - ladderZ()) <= 1;
    }

    private void partition(int x, int fr, int wallRow, int side, boolean full) {
        if (x <= 0 || x >= l - 1) return;
        for (int z = fr + side; side > 0 ? z <= wallRow : z >= wallRow; z += side) {
            m.set(x, 0, z, s.timber);
            m.set(x, 1, z, s.timber);
            m.set(x, 2, z, full ? s.timber : "minecraft:iron_bars");
        }
        for (int y = 0; y <= Math.min(3, h - 2); y++) log(x, y, fr, "y");
    }

    private int bayMiddle(int p0) {
        for (int b = 0; b + 1 < posts.length; b++) if (posts[b] == p0) return mid(b);
        throw new IllegalArgumentException();
    }

    private void box(int p0, int p1, int fr, int wallRow, int side, boolean first) {
        partition(p0, fr, wallRow, side, false);
        partition(p1, fr, wallRow, side, false);
        int mid = bayMiddle(p0);
        for (int x = p0 + 1; x < p1; x++) {
            // Boarded kick-wall with bars above; the gate is the box's way in.
            // A stable door in the middle; the boarded front carries the same bars as the partitions.
            if (x == mid) {
                m.set(x, 0, fr, s.door, "facing", side > 0 ? "south" : "north", "half", "lower", "hinge", "left", "open", "false");
                m.set(x, 1, fr, s.door, "facing", side > 0 ? "south" : "north", "half", "upper", "hinge", "left", "open", "false");
            } else {
                m.set(x, 0, fr, s.timber);
                m.set(x, 1, fr, "minecraft:iron_bars");
            }
        }
        m.set(p0 + 1, 0, wallRow, "minecraft:hay_block", "axis", "y");
        m.set(p1 - 1, 0, wallRow, "minecraft:water_cauldron", "level", "3");
        if (first) m.set(p0 + 1, 1, wallRow, "minecraft:hay_block", "axis", "x");
    }

    /** Saddle racks on the partition, a chest and barrels; the ladder rises in the corner. */
    private void tackRoom(int p0, int p1, int fr, int wallRow, int side) {
        partition(p0, fr, wallRow, side, true);
        int mid = bayMiddle(p0);
        for (int x = p0 + 1; x < p1; x++)
            for (int y = 0; y <= 2; y++) m.set(x, y, fr, s.timber);
        m.set(mid, 0, fr, s.door, "facing", side > 0 ? "south" : "north", "half", "lower", "hinge", "left", "open", "true");
        m.set(mid, 1, fr, s.door, "facing", side > 0 ? "south" : "north", "half", "upper", "hinge", "left", "open", "true");
        for (int x = p0 + 1; x < p1; x++)
            for (int z = fr + side; side > 0 ? z <= wallRow : z >= wallRow; z += side) m.set(x, -1, z, s.timber);
        for (int z = fr + 2 * side; side > 0 ? z <= wallRow : z >= wallRow; z += side)
            m.stairs(p0 + 1, 1, z, s.timberStairs, "west", true);
        m.set(p0 + 1, 0, wallRow, "minecraft:chest", "facing", "east");
        m.set(p1 - 1, 0, wallRow, "minecraft:barrel", "facing", "up");
    }

    private void feedStore(int p0, int p1, int fr, int wallRow, int side) {
        partition(p0, fr, wallRow, side, true);
        int mid = bayMiddle(p0);
        for (int x = p0 + 1; x < p1; x++) if (x != mid) m.slab(x, 0, fr, s.timberSlab, false);
        for (int x = p0 + 1; x < p1; x++)
            for (int z = wallRow; z != fr + side; z -= side) {
                if (x == mid) continue;
                int stack = 1 + (int) (Hash.hash(seed, "feed", x, 0, z) * 2.2);
                if (Math.abs(z - wallRow) == 1) stack = Math.min(stack, 1);
                for (int y = 0; y < stack; y++) m.set(x, y, z, "minecraft:hay_block", "axis", y % 2 == 0 ? "x" : "z");
            }
        m.set(p1 - 1, 0, fr + side, "minecraft:composter", "level", "4");
    }

    /** Hay stacked along both walls of the loft, stepping down to a clear walk in the middle. */
    private void hay(int L) {
        int top = L + 3;
        // In the broad ones a row of ricks down the middle too, to dodge round.
        if (w >= 17) for (int b = 2; b + 3 < posts.length; b++) for (int x = posts[b] + 1; x < posts[b + 1]; x++) for (int z = -1; z <= 1; z++) {
            int stack = z == 0 && x == mid(b) ? 2 : Hash.hash(seed, "rick", x, L, z) < 0.3 ? 2 : 1;
            for (int y = 0; y < stack; y++) if (m.air(x, L + y, z)) m.set(x, L + y, z, "minecraft:hay_block", "axis", (x + y) % 2 == 0 ? "x" : "z");
        }
        for (int x = 1; x < l - 1; x++)
            for (int z = z0 + 1; z < z1; z++) {
                int fromWall = Math.min(z - z0, z1 - z);
                if (fromWall > 2 || nearWay(x, z) || x >= l - 3 && Math.abs(z - ladderZ()) <= 2) continue;
                if (x <= 1 && Math.abs(z - zc) <= 2 || stair && x <= 8 && z <= z0 + 3) continue;
                // Bins stand where the light falls in.
                if (!m.air(x, L, z)) continue;
                double r = Hash.hash(seed, "loft", x, L, z);
                int stack = (fromWall == 1 ? 2 : 1) + (r < 0.35 ? 1 : 0) - (r > 0.85 ? 1 : 0);
                stack = Math.min(stack, top - L);
                for (int y = 0; y < stack && m.air(x, L + y, z) && m.air(x, L + y + 1, z); y++) m.set(x, L + y, z, "minecraft:hay_block", "axis", (x + y) % 2 == 0 ? "x" : "z");
            }
    }

    private void lights() {
        int king = Math.floorDiv(z0 + z1, 2);
        for (int i = 0; i <= n; i++) for (int b = 0; b + 1 < posts.length; b++) {
            if (i > 1 && i < n && furnish) continue;
            if (i == n && furnish && n > 1 || i == 1 && b % 2 == 1) continue;
            int x = mid(b), z = i == 0 ? zc : king, y = i == n ? ceiling(king) - 1 : level(i) + 3;
            while (i < n && y < h + 9 && m.air(x, y + 1, z)) y++;
            int at = i == n ? Math.max(h + 3, y - 3) : level(i) + 3;
            if (!m.air(x, at, z) || m.air(x, y + 1, z)) continue;
            for (int k = at + 1; k <= y; k++) m.set(x, k, z, "minecraft:iron_chain", "axis", "y");
            lantern(x, at, z, true);
        }
    }

    // ---- Materials ----------------------------------------------------------------------------

    @Override
    void roofStairs(int x, int y, int z, String facing) {
        m.stairs(x, y, z, roofing.stairs(seed, x, y, z, 0), facing, false);
    }

    @Override
    void roofBlock(int x, int y, int z) {
        m.set(x, y, z, roofing.block(seed, x, y, z, 0));
    }

    @Override
    void ridge(int x, int y, int z) {
        m.slab(x, y, z, s.ridge.slab(seed, x, y, z, 0), false);
    }

    @Override
    void verge(int x, int y, int z, String facing) {
        m.stairs(x, y, z, s.timberStairs, facing, false);
    }

    @Override
    void plate(int x, int y, int z) {
        log(x, y, z, "x");
    }
}
