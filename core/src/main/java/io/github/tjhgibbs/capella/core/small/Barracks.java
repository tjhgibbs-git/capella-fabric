package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * A stone garrison block, after the long barracks of Berwick and the lodging ranges of the keeps' own courts: buttresses
 * set out from the middle, barred lights below and shuttered ones above, crow-stepped gables, dormers in a slate roof and
 * stacks on the cross walls. The cross walls carry fires with a doorway to either side, so every storey is a string of
 * rooms with a way round each fire; a stair at both ends climbs them all, and ladders go on into the roof. Yard doors in
 * the middle of both long sides meet in a cross passage. {@link BarrackRooms} says what each room is for.
 */
final class Barracks extends Range {
    /** Bay lines that are stone walls right through the building, the same seen from both ends; none in a short one. */
    final int[] cuts;
    /** Whether the walls are far enough apart for a fire in a cross wall with a way past on both sides. */
    final boolean twin;
    /** Whether there is a floor in the roof, and its standing level. */
    final boolean attic;
    final int loft;
    private final Profile pitch = d -> d;

    Barracks(BuildingParams clamped) {
        super(clamped);
        cuts = divisions();
        twin = w >= 13;
        attic = w >= 11 && (n > 1 || cuts.length > 0);
        loft = level(n);
    }

    @Override
    void build() {
        shell();
        floors(z0 + 1, z1 - 1);
        int peak = roof(h, pitch, false, this::stone);
        peak = Math.max(peak, crowSteps());
        if (attic) atticFloor();
        else trusses(pitch, h);
        dormers();
        for (int c : cuts) crossWall(c);
        if (twin && cuts.length > 0) for (boolean far : new boolean[]{false, true}) hearths(far, peak);
        windows();
        entrance();
        if (cuts.length > 0) yardDoors();
        fireplace(peak);
        if (n > 1) {
            switchback(false);
            if (cuts.length > 0) switchback(true);
            else ladder(posts[posts.length - 2], z1 - 1, 0, level(n - 1), "north");
        }
        if (attic) loftLadders();
        new BarrackRooms(this).build();
    }

    /** From a standing level up to another, through the floors between. */
    private void ladder(int x, int z, int from, int to, String facing) {
        for (int y = from; y < to; y++) m.set(x, y, z, "minecraft:ladder", "facing", facing);
    }

    /** Where the ladders to the roof floor stand: one against the inner side of each outer cross wall. */
    int[][] loftLadderFeet() {
        if (cuts.length == 0) return new int[][]{{1, 0}};
        int z = twin ? 0 : 2;
        return new int[][]{{cuts[0] + 1, z}, {cuts[cuts.length - 1] - 1, z}};
    }

    private void loftLadders() {
        for (int[] q : loftLadderFeet()) ladder(q[0], q[1], level(n - 1), loft, q[0] * 2 < l ? "east" : "west");
    }

    // ---- Shell --------------------------------------------------------------------------------

    private void shell() {
        for (int x = -1; x <= l; x++)
            for (int z = z0 - 1; z <= z1 + 1; z++) {
                boolean inside = x > 0 && x < l - 1 && z > z0 && z < z1;
                boolean ring = x == -1 || x == l || z == z0 - 1 || z == z1 + 1;
                if (inside) {
                    boolean border = x == 1 || x == l - 2 || z == z0 + 1 || z == z1 - 1;
                    m.set(x, -1, z, (border ? s.floorBorder : s.floorField).block(seed, x, -1, z, 0));
                } else m.set(x, -1, z, s.plinth.block(seed, x, -1, z, 0));
                if (ring && !(x == -1 && Math.abs(z) <= 1) && !(x == l && Math.abs(z) <= 1)) {
                    // Chamfered plinth skirt, sloping away from the wall.
                    String f = x == -1 ? "east" : x == l ? "west" : z < 0 ? "south" : "north";
                    m.stairs(x, 0, z, s.plinth.stairs(seed, x, 0, z, 0), f, false);
                }
            }
        for (int x = 0; x < l; x++)
            for (int z = z0; z <= z1; z++) {
                if (x != 0 && x != l - 1 && z != z0 && z != z1) continue;
                boolean corner = (x == 0 || x == l - 1) && (z == z0 || z == z1);
                for (int y = 0; y < h; y++) {
                    // Long-and-short quoins at the corners; a dressed base course all round.
                    if (y == 0 || corner && y % 2 == 0) trim(x, y, z);
                    else stone(x, y, z);
                }
            }
        // String courses mark each floor; the eaves get a corbelled cornice on the long sides.
        for (int i = 1; i < n; i++) band(level(i) - 1, i == 1);
        for (int x = -1; x <= l; x++) {
            trimStairs(x, h - 1, z0 - 1, "south", true);
            trimStairs(x, h - 1, z1 + 1, "north", true);
        }
        // Buttresses on the bay lines of the long walls, weathered back under the cornice.
        for (int i = 1; i + 1 < posts.length; i++) {
            int x = posts[i];
            // Every other bay line counted in from both ends.
            if (Math.min(i, posts.length - 1 - i) % 2 == 1 && posts.length > 4) continue;
            for (int[] side : new int[][]{{z0 - 1, 1}, {z1 + 1, -1}}) {
                for (int y = 0; y <= h - 3; y++) stone(x, y, side[0]);
                trim(x, 0, side[0]);
                trimStairs(x, h - 2, side[0], side[1] > 0 ? "south" : "north", false);
            }
        }
    }

    /** A dressed course at each floor; only the lowest stands proud, as a thin shelf, so tall walls stay calm. */
    private void band(int y, boolean proud) {
        for (int x = 0; x < l; x++) for (int z = z0; z <= z1; z++)
            if (x == 0 || x == l - 1 || z == z0 || z == z1) trim(x, y, z);
        if (!proud) return;
        for (int x = -1; x <= l; x++) for (int z = z0 - 1; z <= z1 + 1; z++)
            if (x == -1 || x == l || z == z0 - 1 || z == z1 + 1) m.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), true);
    }

    /** Crow-stepped parapets on both gables, two-block steps capped with slabs. Returns their top. */
    private int crowSteps() {
        int top = 0, dm = dMax();
        for (int x : new int[]{0, l - 1})
            for (int z = z0; z <= z1; z++) {
                int d = depth(z);
                // The top step is always three or four broad, never a lone spike.
                int step = d >= dm - 1 ? dm : 2 * ((d + 1) / 2);
                int gt = h + pitch.rise(step) + 1 + (step == dm ? 1 : 0);
                for (int y = roofLow(pitch, h, z); y <= gt; y++) stone(x, y, z);
                for (int y = gt - 1; y <= gt; y++) if (y >= h) trim(x, y, z);
                m.slab(x, gt + 1, z, s.trim.slab(seed, x, gt + 1, z, 0), false);
                top = Math.max(top, gt + 1);
            }
        return top;
    }

    /** Gabled stone dormers on both slopes, one over the middle and the rest every other bay: a light and a place to stand at it. */
    private void dormers() {
        int nb = posts.length - 1;
        if (dMax() < 5) return;
        for (int b = 1; b < nb - 1; b++) {
            if (nb == 5 ? b == 2 : (b - nb / 2) % 2 != 0) continue;
            // Two middle columns leave no place for one over the middle.
            if (2 * b == nb - 1 && l % 2 == 0) continue;
            int x = mid(b);
            for (int side : new int[]{-1, 1}) {
                int face = side < 0 ? z0 : z1;
                // k counts inward from the eaves (0) to where the little ridge meets the roof.
                for (int k = 0; k <= 4; k++) {
                    int z = face + side * (1 - k);
                    for (int dx = -2; dx <= 2; dx++) {
                        int cap = h + 4 - Math.abs(dx);
                        if (k >= cap - h + (dx == 0 ? 1 : 0)) {
                            // The valley, where tiles facing two ways leave a slit: solid underneath.
                            if (k == cap - h && k > 1) {
                                m.set(x + dx, cap, z, roofing.block(seed, x + dx, cap, z, 0));
                                m.set(x + dx, cap - 1, z, s.lining);
                            }
                            continue;
                        }
                        if (dx == 0) {
                            m.set(x, cap - 1, z, k <= 1 ? s.trim.block(seed, x, cap - 1, z, 0) : s.lining);
                            if (k == 4) m.set(x, cap, z, roofing.block(seed, x, cap, z, 0));
                            else m.slab(x, cap, z, s.ridge.slab(seed, x, cap, z, 0), false);
                        } else m.stairs(x + dx, cap, z, roofing.stairs(seed, x + dx, cap, z, 0), dx < 0 ? "east" : "west", false);
                        if (k == 0 || Math.abs(dx) == 2) continue;
                        for (int y = h; y < (dx == 0 ? cap - 1 : cap); y++) {
                            if (dx != 0) trim(x + dx, y, z);
                            else if (k == 1 && y > h) m.set(x, y, z, "minecraft:glass_pane");
                            else if (k == 1) trim(x, y, z);
                            else if (y > h || !attic || loft <= h) m.clear(x, y, z);
                        }
                    }
                }
            }
        }
    }

    // ---- Cross walls and roof floor --------------------------------------------------------------

    /** The standing height under the roof at {@code z}, from the roof floor to the sloping ceiling. */
    int atticClear(int z) {
        return roofLow(pitch, h, z) - 1 - loft;
    }

    /** A boarded floor in the roof, with collars overhead instead of beams at shin height. */
    private void atticFloor() {
        for (int x = 1; x < l - 1; x++) for (int z = z0 + 1; z < z1; z++) {
            if (isPost(x)) log(x, loft - 1, z, "z");
            else m.set(x, loft - 1, z, s.timber);
        }
        if (atticClear(Math.floorDiv(z0 + z1, 2)) < 4) return;
        for (int x : posts) if (x > 0 && x < l - 1)
            for (int z = z0 + 1; z < z1; z++) if (atticClear(z) > 3) log(x, loft + 3, z, "z");
    }

    /** One cross wall up to the roof floor, or to the rafters, with arched openings on every storey. */
    private void crossWall(int c) {
        boolean fire = twin && (c == cuts[0] || c == cuts[cuts.length - 1]);
        for (int z = z0 + 1; z < z1; z++)
            for (int y = 0; y < (attic ? loft : roofLow(pitch, h, z)); y++) stone(c, y, z);
        for (int i = 0; i < n; i++) {
            int y = level(i);
            if (fire) for (int side : new int[]{-1, 1}) arch(c, y, side < 0 ? -3 : 2, side < 0 ? -2 : 3);
            else arch(c, y, -1, 1);
        }
    }

    private void arch(int c, int y, int za, int zb) {
        for (int z = za; z <= zb; z++) for (int k = 0; k < 3; k++) m.clear(c, y + k, z);
        trimStairs(c, y + 2, za, "north", true);
        trimStairs(c, y + 2, zb, "south", true);
        for (int z = za - 1; z <= zb + 1; z++) trim(c, y + 3, z);
        for (int k = 0; k < 3; k++) {
            trim(c, y + k, za - 1);
            trim(c, y + k, zb + 1);
        }
    }

    /** Fires one over another on the outer side of an outer cross wall, and their stack through the ridge. */
    private void hearths(boolean far, int peak) {
        int c = far ? cuts[cuts.length - 1] : cuts[0], b = far ? c + 1 : c - 1;
        String wallward = far ? "west" : "east";
        for (int y = 0; y <= peak; y++) for (int z = -1; z <= 1; z++) for (int x : new int[]{c, b}) stone(x, y, z);
        for (int i = 0; i < n; i++) {
            int y = level(i);
            for (int z : new int[]{-1, 1}) for (int k = 0; k < 2; k++) trim(b, y + k, z);
            for (int z = -1; z <= 1; z++) trim(b, y + 2, z);
            m.clear(b, y + 1, 0);
            m.set(b, y, 0, "minecraft:campfire", "lit", "true", "signal_fire", "false", "facing", far ? "east" : "west");
            m.stairs(c, y + 1, 0, s.trim.stairs(seed, c, y + 1, 0, 0), wallward, true);
        }
        pots(Math.min(b, c), peak + 1);
    }

    /** A dressed rim on a stack two by three, and the smoke between its shoulders. */
    private void pots(int x0, int y) {
        for (int x = x0; x <= x0 + 1; x++) {
            for (int z = -1; z <= 1; z++) trim(x, y - 1, z);
            for (int z : new int[]{-1, 1}) m.slab(x, y, z, s.trim.slab(seed, x, y, z, 0), false);
            m.set(x, y, 0, "minecraft:campfire", "lit", "true", "signal_fire", "false", "facing", "west");
        }
    }

    /** The columns of the middle bay that are its door: one, or a pair where the building is an even number long. */
    int[] yardDoorX() {
        int a = (l - 1) / 2;
        return l % 2 == 0 ? new int[]{a, a + 1} : new int[]{a};
    }

    /** A plank door in a dressed frame under a little gable, in the middle of both long sides. */
    private void yardDoors() {
        int[] xs = yardDoorX();
        int a = xs[0] - 1, b = xs[xs.length - 1] + 1;
        for (int z : new int[]{z0, z1}) {
            int out = z == z0 ? z0 - 1 : z1 + 1;
            String in = z == z0 ? "south" : "north";
            for (int x = a; x <= b; x++) {
                for (int y = 0; y <= 3; y++) {
                    trim(x, y, z);
                    m.clear(x, y, out);
                }
                trimStairs(x, 3, out, in, true);
                m.set(x, -1, out, s.floorField.block(seed, x, -1, out, 0));
            }
            for (int x : new int[]{a - 1, b + 1}) {
                for (int y = 0; y <= 2; y++) trim(x, y, out);
                trimStairs(x, 3, out, in, false);
            }
            for (int x : xs) for (int y = 0; y <= 1; y++)
                m.set(x, y, z, s.door, "facing", in, "half", y == 0 ? "lower" : "upper", "hinge", xs.length > 1 && (x == xs[0]) == (z == z0) ? "right" : "left", "open", "false");
        }
    }

    private void windows() {
        for (int i = 0; i < n; i++) {
            int L = level(i);
            int lintel = L + 3;
            if (lintel > h - 1) continue;
            for (int b = 0; b + 1 < posts.length; b++) {
                // In a building an even number long the middle light is a pair.
                int from = mid(b), to = 2 * b == posts.length - 2 && l % 2 == 0 ? from + 1 : from;
                for (int z : new int[]{z0, z1}) {
                    int out = z == z0 ? z0 - 1 : z1 + 1;
                    String face = z == z0 ? "north" : "south", in = z == z0 ? "south" : "north";
                    for (int x = from; x <= to; x++) {
                        for (int y = L + 1; y <= L + 2; y++) m.set(x, y, z, i == 0 ? "minecraft:iron_bars" : "minecraft:glass_pane");
                        trim(x, L, z);
                        trim(x, lintel, z);
                        // The first floor is the grand one: projecting sills, and shutters folded back against the wall.
                        if (i == 1) trimStairs(x, L, out, in, true);
                    }
                    if (i == 1) for (int x : new int[]{from - 1, to + 1}) if (m.air(x, L + 1, out))
                        for (int y = L + 1; y <= L + 2; y++)
                            m.set(x, y, out, s.timberTrapdoor, "facing", face, "open", "true", "half", "bottom");
                }
            }
            // Gable lights: either side of the door upstairs, clear of the chimney to the east.
            if (i > 0) for (int z : new int[]{-3, 3}) gableLight(0, L, z);
            for (int z : new int[]{-3, 3}) if (i > 0 || z1 - z0 >= 12) gableLight(l - 1, L, z);
        }
        // Where the wall goes on above the roof floor, half-lights under the eaves.
        if (attic && h - loft >= 2) for (int b = 0; b + 1 < posts.length; b++) for (int z : new int[]{z0, z1}) {
            m.set(mid(b), loft, z, "minecraft:glass_pane");
            trim(mid(b), loft + 1, z);
        }
        // A small light high in the west gable for the open roof.
        if (dMax() >= 4) for (int y = h + 1; y <= h + 2; y++) m.set(0, y, 0, "minecraft:glass_pane");
    }

    private void gableLight(int x, int L, int z) {
        if (z <= z0 || z >= z1) return;
        for (int y = L + 1; y <= L + 2; y++) m.set(x, y, z, "minecraft:glass_pane");
        trim(x, L + 3, z);
    }

    /**
     * A projecting gabled porch with a round-headed outer arch, sheltering a plank door in a
     * dressed surround; lantern inside, the garrison's banner on the porch gable.
     */
    private void entrance() {
        int top = Math.min(3, h - 2);
        // Door in the gable wall.
        for (int y = 0; y <= 1; y++) m.clear(0, y, 0);
        m.set(0, 0, 0, s.door, "facing", "east", "half", "lower", "hinge", "left", "open", "false");
        m.set(0, 1, 0, s.door, "facing", "east", "half", "upper", "hinge", "left", "open", "false");
        m.set(0, -1, 0, s.floorField.block(seed, 0, -1, 0, 0));
        for (int y = 0; y <= 2; y++) for (int z : new int[]{-1, 1}) trim(0, y, z);
        for (int z = -1; z <= 1; z++) trim(0, 2, z);
        // Porch: side walls, floor, outer arch.
        for (int x = -3; x <= -1; x++)
            for (int z = -2; z <= 2; z++) {
                m.set(x, -1, z, (Math.abs(z) == 2 || x == -3 ? s.trim : s.floorField).block(seed, x, -1, z, 0));
                m.clear(x, 0, z);
                for (int y = 0; y <= top; y++) {
                    if (Math.abs(z) == 2 || x == -3) {
                        if (y == 0 || (x == -3 && Math.abs(z) == 2)) trim(x, y, z);
                        else stone(x, y, z);
                    } else m.clear(x, y, z);
                }
            }
        for (int z = -1; z <= 1; z++) {
            for (int y = 0; y < top; y++) m.clear(-3, y, z);
            m.set(-3, -1, z, s.floorField.block(seed, -3, -1, z, 0));
        }
        if (top >= 3) {
            trimStairs(-3, top - 1, -1, "north", true);
            trimStairs(-3, top - 1, 1, "south", true);
        }
        for (int z = -2; z <= 2; z++) trim(-3, top, z);
        m.set(-2, 1, -2, "minecraft:iron_bars");
        m.set(-2, 1, 2, "minecraft:iron_bars");
        // Gabled roof over the porch, its front gable closed in stone.
        int eave = top + 1;
        for (int x = -4; x <= -1; x++)
            for (int z = -3; z <= 3; z++) {
                int y = eave + 3 - Math.abs(z);
                if (z == 0) {
                    m.set(x, y, z, roofing.block(seed, x, y, z, 0));
                    m.slab(x, y + 1, z, s.ridge.slab(seed, x, y + 1, z, 0), false);
                } else m.stairs(x, y, z, roofing.stairs(seed, x, y, z, 0), z < 0 ? "south" : "north", false);
                if (x >= -3) for (int gy = eave; gy < y; gy++) {
                    if (gy == eave && x > -3 && Math.abs(z) <= 1) m.set(x, gy, z, s.timber);
                    else stone(x, gy, z);
                }
            }
        lantern(-2, top, 0, true);
        m.set(-4, eave + 1, 0, "minecraft:red_wall_banner", "facing", "west");
    }

    /** External chimney stack on the east gable with a hearth opening into the ground floor. */
    private void fireplace(int peak) {
        int top = peak + 1;
        for (int z = -2; z <= 2; z++) {
            // The breast is two deep and five wide to the eaves, enclosing the hearth, then
            // weathers back to a one-deep stack three wide.
            for (int y = -1; y < h; y++)
                for (int x = l; x <= l + 1; x++) {
                    if (y == -1 || Math.abs(z) == 2 && y % 2 == 0) trim(x, y, z);
                    else stone(x, y, z);
                }
            if (Math.abs(z) == 2) {
                for (int x = l; x <= l + 1; x++) trimStairs(x, h, z, z < 0 ? "south" : "north", false);
                continue;
            }
            for (int y = h; y < top; y++) for (int x = l; x <= l + 1; x++) stone(x, y, z);
        }
        pots(l, top);
        // Hearth.
        for (int z = -1; z <= 1; z++)
            for (int y = 0; y <= 1; y++) {
                m.clear(l - 1, y, z);
                m.clear(l, y, z);
            }
        m.set(l, 0, 0, "minecraft:campfire", "lit", "true", "signal_fire", "false", "facing", "west");
        for (int z = -1; z <= 1; z++) trim(l - 1, 2, z);
        // In the narrowest the jambs would stand in the foot of the stair.
        if (w >= 11) for (int y = 0; y <= 1; y++) {
            trim(l - 2, y, -2);
            trim(l - 2, y, 2);
        }
        for (int z = -2; z <= 2; z++) trimStairs(l - 2, 2, z, "east", true);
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
        roofStairs(x, y, z, facing);
    }

    @Override
    void plate(int x, int y, int z) {
        stone(x, y, z);
    }
}
