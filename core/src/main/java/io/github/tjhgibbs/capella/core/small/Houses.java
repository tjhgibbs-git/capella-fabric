package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;
import io.github.tjhgibbs.capella.core.raster.Volume;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The carpentry every house is put together with; {@link FamilyHouses}, {@link SmallHouses} and
 * {@link GreatHouses} draw their plans with it. The west threshold is the origin, with the floor immediately below.
 *
 * <p>Every roof (main range, wing, porch, dormer, bay) is registered first and raised together
 * from one combined height field, so where two roofs meet the lower one stops at the higher
 * one's surface. Valleys, dormer cheeks and wing junctions close without hand-placed patches.
 */
public class Houses {
    static final String FLOOR = "spruce_planks";
    static final String POST = "stripped_dark_oak_log";
    static final int[][] CARDINAL = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};

    final Params.HouseRoof mainRoof;
    final Params.HouseLayout layout;
    final Mason m;
    final boolean furnished;
    final Params.HouseCladding cladding;
    final int storeys;
    final List<Roof> roofs = new ArrayList<>();
    final List<int[]> rooms = new ArrayList<>();
    /** Roof cells placed so far, with the index of the roof that owns each. */
    final Map<Long, Integer> roofCells = new HashMap<>();
    String trapdoor = "spruce_trapdoor", doorWood = "spruce";
    boolean shutters;
    /** Timber of the barge boards on the gables; without it the roof covering runs to the edge. */
    String verge;

    Houses(BuildingParams params) {
        mainRoof = params.get(Params.HOUSE_ROOF);
        layout = params.get(Params.HOUSE_LAYOUT);
        m = new Mason(params.seed());
        furnished = params.bool(Params.FURNISHINGS);
        cladding = params.get(Params.HOUSE_CLADDING);
        storeys = params.get(Params.HOUSE_STOREYS);
    }

    public static Volume build(BuildingParams params, int turns) {
        Params.BuildingType type = params.get(Params.TYPE);
        Houses house = switch (type) {
            case CABIN, FISHER_COTTAGE -> new SmallHouses(params);
            case MANOR_HOUSE, COACHING_INN -> new GreatHouses(params);
            default -> new FamilyHouses(params);
        };
        house.raise(type);
        return house.m.toVolume(turns);
    }

    void raise(Params.BuildingType type) {
        throw new IllegalArgumentException("Expected a house");
    }

    // ------------------------------------------------------------------ roofs

    /**
     * A roof over the wall rectangle x0..x1, z0..z1 (odd across the ridge), with one block of
     * eave and verge beyond it. Open roofs (porches) have no walls under them: they hide nothing
     * and are never closed below.
     */
    record Roof(int x0, int x1, int z0, int z1, int plate, boolean alongX,
                        Params.HouseRoof profile, String wood, String gable, boolean open, boolean kingPost) {
        int start() { return alongX ? x0 : z0; }
        int end() { return alongX ? x1 : z1; }
        int centre() { return alongX ? (z0 + z1) / 2 : (x0 + x1) / 2; }
        int radius() { return alongX ? (z1 - z0) / 2 : (x1 - x0) / 2; }
        boolean covers(int x, int z) { return x >= x0 - 1 && x <= x1 + 1 && z >= z0 - 1 && z <= z1 + 1; }
        boolean walls(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }
        int cross(int x, int z) { return (alongX ? z : x) - centre(); }
        int run(int x, int z) { return alongX ? x : z; }

        /** Height of the profile line, before the ridge is capped. */
        int h(int x, int z) {
            if (!covers(x, z)) return Integer.MIN_VALUE;
            int d = radius() + 1 - Math.abs(cross(x, z));
            int r = run(x, z);
            int dEnd = Math.min(r - start() + 1, end() + 1 - r);
            return plate + switch (profile) {
                case GABLE -> d;
                case HIP -> Math.min(d, dEnd);
                case STEEP -> 2 * d;
                case GAMBREL -> d <= 2 ? 2 * d : 4 + (d - 2);
            };
        }

        /** No neighbour, diagonals included, stands higher. */
        boolean peak(int x, int z) {
            int h = h(x, z);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) if (h(x + dx, z + dz) > h) return false;
            return true;
        }

        /** The y of this roof's surface block in the column: a slab half a block over the slopes at a peak. */
        int top(int x, int z) {
            if (!covers(x, z)) return Integer.MIN_VALUE;
            int h = h(x, z);
            if (!peak(x, z)) return h;
            int lower = Integer.MIN_VALUE;
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++) {
                    int n = h(x + dx, z + dz);
                    if (n < h) lower = Math.max(lower, n);
                }
            return lower == Integer.MIN_VALUE ? h : lower + 1;
        }

        String stairs() { return wood + "_stairs"; }
        String slab() { return wood + "_slab"; }
        String backing() {
            return switch (wood) {
                case "deepslate_tile" -> "deepslate_tiles";
                case "bamboo_mosaic", "dark_prismarine" -> wood;
                case "brick", "stone_brick", "mud_brick" -> wood + "s";
                default -> wood + "_planks";
            };
        }
    }

    Roof roof(int x0, int x1, int z0, int z1, int plate, boolean alongX, Params.HouseRoof profile,
                      String wood, String gable, boolean kingPost) {
        Roof r = new Roof(x0, x1, z0, z1, plate, alongX, profile, wood, gable, false, kingPost);
        roofs.add(r);
        return r;
    }

    static long key(int x, int y, int z) {
        return ((long) (x + 4096) << 26) | ((long) (y + 512) << 14) | (z + 4096);
    }

    /** Another roof with walls under this column stands higher (ties go to the earlier roof). */
    boolean shadowed(int i, int x, int z, int top) {
        for (int j = 0; j < roofs.size(); j++) {
            if (j == i) continue;
            Roof s = roofs.get(j);
            if (!s.walls(x, z)) continue;
            int t = s.top(x, z);
            if (t > top || (t == top && j < i)) return true;
        }
        return false;
    }

    /** An eave or verge of roof i overhanging into a building whose roof stands above i's plate there. */
    boolean intrudes(int i, int x, int z) {
        Roof r = roofs.get(i);
        if (r.walls(x, z)) return false;
        for (int j = 0; j < roofs.size(); j++) {
            Roof s = roofs.get(j);
            if (j != i && !s.open() && s.walls(x, z) && s.top(x, z) >= r.plate()) return true;
        }
        return false;
    }

    /** Inside another walled roof's attic or rooms. Over a wall the two share, neither closes the other. */
    boolean enclosed(int i, int x, int y, int z) {
        for (int j = 0; j < roofs.size(); j++) {
            Roof s = roofs.get(j);
            if (j != i && !s.open() && x > s.x0() && x < s.x1() && z > s.z0() && z < s.z1() && y <= s.top(x, z)) return true;
        }
        return false;
    }

    void putRoof(int i, int x, int y, int z, String name, String... props) {
        long k = key(x, y, z);
        Integer owner = roofCells.get(k);
        if (owner == null) {
            if (!m.air(x, y, z)) return;
        } else if (owner != i) {
            // Two eaves meeting in the open: perpendicular slopes make a valley stair, opposed ones a gutter.
            var old = m.get(x, y, z);
            String oldFacing = old.prop("facing");
            String facing = null;
            for (int p = 0; p + 1 < props.length; p += 2) if (props[p].equals("facing")) facing = props[p + 1];
            if (oldFacing == null || facing == null) return;
            if (opposite(oldFacing).equals(facing)) {
                m.slab(x, y, z, roofs.get(i).slab(), false);
                roofCells.put(k, i);
                return;
            }
        }
        m.set(x, y, z, name, props);
        roofCells.put(k, i);
    }

    static String opposite(String facing) {
        return switch (facing) {
            case "north" -> "south";
            case "south" -> "north";
            case "east" -> "west";
            default -> "east";
        };
    }

    /** Lays every registered roof, then closes gables and any gap between wall plate and roof. */
    void raiseRoofs() {
        for (int i = 0; i < roofs.size(); i++) {
            Roof r = roofs.get(i);
            for (int x = r.x0() - 1; x <= r.x1() + 1; x++)
                for (int z = r.z0() - 1; z <= r.z1() + 1; z++) {
                    int top = r.top(x, z);
                    if (shadowed(i, x, z, top) || intrudes(i, x, z)) continue;
                    int below = Integer.MAX_VALUE;
                    for (int[] c : CARDINAL) {
                        int n = r.covers(x + c[0], z + c[1]) ? r.top(x + c[0], z + c[1]) : top - 1;
                        below = Math.min(below, n);
                    }
                    boolean board = verge != null && r.profile() != Params.HouseRoof.HIP && (r.run(x, z) < r.start() || r.run(x, z) > r.end());
                    for (int y = below + 1; y < top; y++) putRoof(i, x, y, z, board ? verge + "_planks" : r.backing());
                    if (r.peak(x, z)) {
                        putRoof(i, x, top, z, board ? verge + "_slab" : r.slab(), "type", "bottom");
                        continue;
                    }
                    putRoof(i, x, top, z, board ? verge + "_stairs" : r.stairs(), "facing", uphill(r, x, z), "half", "bottom");
                }
        }
        for (int i = 0; i < roofs.size(); i++) {
            Roof r = roofs.get(i);
            if (r.open()) continue;
            for (int x = r.x0(); x <= r.x1(); x++)
                for (int z = r.z0(); z <= r.z1(); z++) {
                    boolean edge = x == r.x0() || x == r.x1() || z == r.z0() || z == r.z1();
                    if (!edge) continue;
                    int lid = Integer.MIN_VALUE;
                    for (int y = r.plate() + 1; y < r.plate() + 40; y++)
                        if (roofCells.containsKey(key(x, y, z))) { lid = y; break; }
                    if (lid == Integer.MIN_VALUE) continue;
                    boolean king = r.kingPost() && r.cross(x, z) == 0
                            && (r.run(x, z) == r.start() || r.run(x, z) == r.end());
                    for (int y = r.plate() + 1; y < lid; y++)
                        if (m.air(x, y, z) && !enclosed(i, x, y, z)) m.set(x, y, z, king ? POST : r.gable());
                }
        }
    }

    /** The cardinal direction toward higher roof (stairs face uphill); hip lines take the x component. */
    static String uphill(Roof r, int x, int z) {
        int h = r.h(x, z), best = h;
        String facing = null;
        for (int[] c : CARDINAL) {
            int n = r.h(x + c[0], z + c[1]);
            if (n > best) { best = n; facing = Mason.dir(c[0], c[1]); }
        }
        if (facing != null) return facing;
        for (int dx = -1; dx <= 1; dx += 2)
            for (int dz = -1; dz <= 1; dz += 2)
                if (r.h(x + dx, z + dz) > h) return Mason.dir(dx, 0);
        return "north";
    }

    // ------------------------------------------------------------------ walls and openings

    void box(int x0, int x1, int y0, int y1, int z0, int z1, String block, String... props) {
        for (int x = x0; x <= x1; x++)
            for (int y = y0; y <= y1; y++)
                for (int z = z0; z <= z1; z++) m.set(x, y, z, block, props);
    }

    /** Floor, perimeter walls with corner posts, and a continuous plate. Earlier walls are kept where they meet. */
    void room(int x0, int x1, int z0, int z1, int floor, int plate, String wall) {
        rooms.add(new int[]{x0, x1, z0, z1, floor, plate});
        box(x0, x1, floor, floor, z0, z1, FLOOR);
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                boolean end = x == x0 || x == x1;
                boolean side = z == z0 || z == z1;
                if (!end && !side) continue;
                for (int y = floor + 1; y < plate; y++) m.setIfAir(x, y, z, end && side ? POST : wall);
                m.setIfAir(x, plate, z, POST, "axis", end ? "z" : "x");
            }
    }

    boolean inRoom(int x, int y, int z) {
        for (int[] r : rooms)
            if (x >= r[0] && x <= r[1] && z >= r[2] && z <= r[3] && y >= r[4] && y <= r[5]) return true;
        return false;
    }

    static int dx(String face) { return face.equals("east") ? 1 : face.equals("west") ? -1 : 0; }
    static int dz(String face) { return face.equals("south") ? 1 : face.equals("north") ? -1 : 0; }

    /**
     * Panes in the wall facing {@code face}, running east or south from (x, z), with a thin
     * trapdoor sill and, on some houses, open shutters. Skipped if anything stands in front of it.
     */
    void window(int x, int y, int z, String face, int width, int height) {
        window(x, y, z, face, width, height, true);
    }

    /** A small gable light: panes only, no sill or shutters. */
    void light(int x, int y, int z, String face, int width, int height) {
        window(x, y, z, face, width, height, false);
    }

    void window(int x, int y, int z, String face, int width, int height, boolean dressed) {
        int ox = dx(face), oz = dz(face);
        int ax = oz != 0 ? 1 : 0, az = ox != 0 ? 1 : 0;
        for (int i = 0; i < width; i++)
            for (int h = 0; h < height; h++) {
                int wx = x + ax * i + ox, wz = z + az * i + oz;
                if (!m.air(wx, y + h, wz) || inRoom(wx, y + h, wz)) return;
            }
        for (int i = 0; i < width; i++) {
            int wx = x + ax * i, wz = z + az * i;
            for (int h = 0; h < height; h++) m.set(wx, y + h, wz, "glass_pane");
            if (!dressed) continue;
            int sx = wx + ox, sz = wz + oz;
            if (m.air(sx, y - 1, sz))
                m.set(sx, y - 1, sz, trapdoor, "facing", face, "half", "top", "open", "false");
        }
        if (!shutters || !dressed) return;
        for (int side : new int[]{-1, width}) {
            int sx = x + ax * side + ox, sz = z + az * side + oz;
            boolean clear = true;
            for (int h = 0; h < height; h++) clear &= m.air(sx, y + h, sz);
            if (!clear) continue;
            for (int h = 0; h < height; h++)
                m.set(sx, y + h, sz, trapdoor, "facing", face, "half", h == 0 ? "bottom" : "top", "open", "true");
        }
    }

    void door(int x, int z, String facing) {
        door(x, 0, z, facing);
    }

    void door(int x, int y, int z, String facing) {
        m.set(x, y, z, doorWood + "_door", "facing", facing, "half", "lower");
        m.set(x, y + 1, z, doorWood + "_door", "facing", facing, "half", "upper");
    }

    /** What carries an open roof running back to the front wall: two posts, a tie beam and side plates, a boarded pediment, a flagged floor. */
    void porch(Roof r, String post, String boards, String flags) {
        int x0 = r.x0(), p = r.plate();
        box(x0, -1, -1, -1, r.z0(), r.z1(), flags);
        for (int z : new int[]{r.z0(), r.z1()}) {
            box(x0, x0, 0, p - 1, z, z, post);
            box(x0 + 1, -1, p, p, z, z, post, "axis", "x");
        }
        box(x0, x0, p, p, r.z0(), r.z1(), post, "axis", "z");
        for (int z = r.z0() + 1; z < r.z1(); z++)
            for (int y = p + 1; y < r.top(x0, z); y++) m.set(x0, y, z, boards);
        hangingLantern(x0 + 1, p + 2, r.centre());
    }

    /** The roof of a gabled dormer over the street wall at {@code front}, running back to {@code back} under the main slope. */
    void dormerRoof(Roof main, int front, int back, int z) {
        roof(front, back, z - 2, z + 2, main.plate() + 3, true, Params.HouseRoof.GABLE, main.wood(), main.gable(), false);
    }

    /** Dormer face and cheeks, which rise from wherever the main roof meets them, and its window. Call once the roofs are on. */
    void dormer(Roof main, int front, int back, int z, String wall) {
        int plate = main.plate();
        for (int x = front; x <= back; x++)
            for (int dz = -2; dz <= 2; dz++) {
                if (x != front && Math.abs(dz) != 2) continue;
                int base = x == front ? plate + 1 : main.top(x, z + dz);
                if (base > plate + 3) continue;
                for (int y = Math.max(plate + 1, base); y <= plate + 2; y++) m.set(x, y, z + dz, Math.abs(dz) == 2 ? POST : wall);
                m.set(x, plate + 3, z + dz, POST, "axis", x == front ? "z" : "x");
            }
        window(front, plate + 1, z - 1, "west", 3, 2);
    }

    /** Rubble walling, all of one stone: mixed with smoother ones it came out in patches. */
    static final Style.Mix FIELDSTONE = new Style.Mix("fieldstone", suite("cobblestone", "cobblestone"), 1);
    /** Soft red brick with a few burnt headers. */
    static final Style.Mix BRICK = new Style.Mix("brick", suite("bricks", "brick"), 1);

    private static final Style.Mix DRESSED = new Style.Mix("dressed", suite("stone_bricks", "stone_brick"), 1);

    private static Style.Suite suite(String block, String form) {
        return new Style.Suite("minecraft:" + block, "minecraft:" + form + "_stairs", "minecraft:" + form + "_slab",
                "minecraft:" + (form.equals("stone") ? "cobblestone" : form) + "_wall");
    }

    void lay(Style.Mix mix, int x, int y, int z) {
        m.set(x, y, z, mix.block(m.seed, x, y, z, 0));
    }

    /** Relays what stands in the outer walls of a storey in masonry, corner posts included. */
    void masonry(Style.Mix mix, int x0, int x1, int z0, int z1, int y0, int y1) {
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                for (int y = y0; y <= y1; y++) lay(mix, x, y, z);
            }
    }

    /**
     * A chimney breast against the outside of a wall, with an open hearth on the inside: three wide to the shoulder, then
     * its stack up to {@code top}, with two pots on it. (x, z) is its middle, just outside the wall, and
     * {@code out} the way it faces; {@code deep} is how far it stands out. {@code twin} flues are parted by a groove under a corbelled head. Goes up before the roofs do, so that the eaves are laid round it.
     */
    void breast(Style.Mix mix, int x, int z, String out, int shoulder, int top, int deep, boolean twin) {
        stack(mix, x, z, out, shoulder, top, deep, twin);
        hearth(mix, x - dx(out), 0, z - dz(out), out);
    }

    /** A breast and its stack alone, without a hearth. */
    void stack(Style.Mix mix, int x, int z, String out, int shoulder, int top, int deep, boolean twin) {
        int ox = dx(out), oz = dz(out), ax = oz != 0 ? 1 : 0, az = ox != 0 ? 1 : 0;
        for (int a = -2; a <= 2; a++) for (int d = 0; d < deep; d++) {
            int px = x + ax * a + ox * d, pz = z + az * a + oz * d;
            if (Math.abs(a) == 2) {
                for (int y = -1; y < shoulder; y++) lay(mix, px, y, pz);
                m.stairs(px, shoulder, pz, mix.stairs(m.seed, px, shoulder, pz, 0), Mason.dir(-ax * a, -az * a), false);
                continue;
            }
            boolean groove = twin && a == 0 && d == deep - 1;
            for (int y = -1; y <= top; y++) if (!groove || y < shoulder || y == top) lay(mix, px, y, pz);
            // A deep stack of rubble is finished in dressed stone.
            Style.Mix coping = deep > 1 && mix == FIELDSTONE ? DRESSED : mix;
            if (coping != mix) lay(coping, px, top, pz);
            if (a == 0) m.slab(px, top + 1, pz, coping.slab(m.seed, px, top + 1, pz, 0), false);
            else m.set(px, top + 1, pz, coping.wall(m.seed, px, top + 1, pz, 0));
        }
        int far = deep - 1;
        if (twin) head(mix, Math.min(x, x + ox * far) - ax, Math.max(x, x + ox * far) + ax, Math.min(z, z + oz * far) - az, Math.max(z, z + oz * far) + az, top - 1);
    }

    /** A course standing out all round a stack, one below its top. */
    private void head(Style.Mix mix, int x0, int x1, int z0, int z1, int y) {
        for (int x = x0 - 1; x <= x1 + 1; x++) for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean end = x < x0 || x > x1, side = z < z0 || z > z1;
            if ((end || side) && m.air(x, y, z)) m.stairs(x, y, z, mix.stairs(m.seed, x, y, z, 0), end ? x < x0 ? "east" : "west" : z < z0 ? "south" : "north", true);
        }
    }

    /** An open fire in the thickness of a wall, its flue towards {@code out}, under a shelf of stone. (x, z) is its middle. */
    void hearth(Style.Mix mix, int x, int y, int z, String out) {
        int ox = dx(out), oz = dz(out), ax = oz != 0 ? 1 : 0, az = ox != 0 ? 1 : 0;
        for (int a = -1; a <= 1; a++) for (int k = -1; k <= 2; k++) lay(mix, x + ax * a, y + k, z + az * a);
        m.clear(x, y + 1, z);
        m.set(x, y, z, "campfire", "facing", opposite(out), "lit", "true");
        for (int a = -1; a <= 1; a++) m.stairs(x - ox + ax * a, y + 2, z - oz + az * a, mix.stairs(m.seed, x, y + 2, z, 0), out, true);
    }

    /** A stack rising inside the house, through every floor and out at the ridge, under a coping and pots. Goes up before the roofs do. */
    void flue(Style.Mix mix, int x0, int x1, int z0, int z1, int top) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            for (int y = -1; y <= top; y++) lay(mix, x, y, z);
            boolean pot = (x == x0 || x == x1) && (z == z0 || z == z1);
            if (pot) m.set(x, top + 1, z, mix.wall(m.seed, x, top + 1, z, 0));
            else m.slab(x, top + 1, z, mix.slab(m.seed, x, top + 1, z, 0), false);
        }
    }

    void bed(int x, int y, int z, String dye) {
        m.set(x, y, z, dye + "_bed", "part", "foot", "facing", "east");
        m.set(x + 1, y, z, dye + "_bed", "part", "head", "facing", "east");
    }

    /** A board table along x with a stair chair on each side. */
    void table(int x, int y, int z, int length) {
        for (int i = 0; i < length; i++) {
            m.slab(x + i, y, z, "spruce_slab", true);
            m.stairs(x + i, y, z + 1, "spruce_stairs", "south", false);
            m.stairs(x + i, y, z - 1, "spruce_stairs", "north", false);
        }
    }

    void hangingLantern(int x, int y, int z) {
        m.set(x, y, z, "lantern", "hanging", "true");
    }

    /** From standing level {@code base}, {@code rise} steps up; the rail stands on the {@code side} (+1 south, -1 north). */
    void flight(int x, int z, int base, int rise, int side) {
        for (int i = 0; i <= rise; i++) {
            for (int y = base; y < base + i; y++) m.set(x + i, y, z, FLOOR);
            m.stairs(x + i, base + i, z, "spruce_stairs", "east", false);
            if (i > 0 && i < rise) {
                m.clear(x + i, base + rise, z);
                m.set(x + i, base + rise + 1, z + side, trapdoor,
                        "facing", side > 0 ? "south" : "north", "half", "bottom", "open", "true");
            }
        }
    }

    void bed(int x, int y, int z, String facing, String dye) {
        m.set(x, y, z, dye + "_bed", "part", "foot", "facing", facing);
        m.set(x + dx(facing), y, z + dz(facing), dye + "_bed", "part", "head", "facing", facing);
    }

    /** Casks stood in a heap from {@code x0, z0} to {@code x1, z1}, every other one with another on top. */
    void casks(int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            m.set(x, y, z, "barrel", "facing", "up");
            if (((x + z) & 1) == 0) m.set(x, y + 1, z, "barrel", "facing", "up");
        }
    }

    /**
     * A flight up from standing level {@code base}, {@code rise} risers to the floor above, whose boards are level with the
     * top tread. Solid, with a cupboard's worth of boarding under it, or open with a second stair turned over under each tread.
     * The floor is opened over it and railed on the sides that are walked on.
     */
    void steps(int x, int z, String up, int base, int rise, boolean solid) {
        int ox = dx(up), oz = dz(up);
        for (int i = 0; i <= rise; i++) {
            int sx = x + ox * i, sz = z + oz * i;
            if (solid) for (int y = base; y < base + i; y++) m.set(sx, y, sz, FLOOR);
            else if (i > 0) m.stairs(sx, base + i - 1, sz, "spruce_stairs", opposite(up), true);
            m.stairs(sx, base + i, sz, "spruce_stairs", up, false);
            // Three clear over every tread, so a low storey is opened from the first.
            int first = rise - 3;
            if (i == first) rail(sx - ox, base + rise + 1, sz - oz, opposite(up));
            if (i < first || i == rise) continue;
            m.clear(sx, base + rise, sz);
            rail(sx + oz, base + rise + 1, sz + ox, Mason.dir(oz, ox));
            rail(sx - oz, base + rise + 1, sz - ox, Mason.dir(-oz, -ox));
        }
    }

    /** A board rail on the edge of the floor at (x, z), the drop lying the other way from {@code facing}. */
    void rail(int x, int y, int z, String facing) {
        if (m.air(x, y, z) && !m.air(x, y - 1, z)) m.set(x, y, z, trapdoor, "facing", facing, "half", "bottom", "open", "true");
    }

    /** Boards on the joists, level with the wall plate, over the rooms between these walls. */
    void loftFloor(int x0, int x1, int y, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) m.setIfAir(x, y, z, FLOOR);
    }

    /** A lantern hung from whatever is overhead, on a chain where that is high. */
    void lamp(int x, int y, int z) {
        int top = y;
        while (m.air(x, top, z) && top < y + 24) top++;
        if (top == y + 24 || top < y + 2) return;
        int at = Math.min(top - 1, y + 3);
        for (int k = top - 1; k > at; k--) m.set(x, k, z, "iron_chain", "axis", "y");
        hangingLantern(x, at, z);
    }

    /** A partition one block thick, left open where something stands already. */
    void screen(int x0, int x1, int y0, int y1, int z0, int z1, String block) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) m.setIfAir(x, y, z, block);
    }

    /** A doorway with its door through a partition. */
    void way(int x, int y, int z, String facing) {
        m.clear(x, y, z);
        m.clear(x, y + 1, z);
        door(x, y, z, facing);
    }
}
