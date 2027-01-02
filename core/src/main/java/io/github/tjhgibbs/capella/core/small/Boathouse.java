package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * A house over the water: a wet berth between two walks on the dock floor, living rooms above, and the roof carried out
 * on posts over a balcony at the seaward end. Set out like the rest of the harbour (see {@link Harbour}): the landward
 * door is at x = 0, and the dock is walked at the quay height.
 */
final class Boathouse extends Houses {
    /** How far the piles go down, and how far the balcony stands out. */
    private static final int DEPTH = 8, BALCONY = 3;
    private static final String BOARDS = "mangrove_planks", TRIM = "stripped_pale_oak_log", PILE = "dark_oak_log", SLATE = "deepslate_tile";

    /** Standing levels of the dock and of the rooms; length; half widths of the house and of the berth; where the berth starts. */
    private final int q, up, l, h, berth, head;

    private Boathouse(BuildingParams p) {
        super(p);
        trapdoor = "pale_oak_trapdoor";
        doorWood = "pale_oak";
        shutters = true;
        verge = "pale_oak";
        q = p.integer(Params.QUAY_HEIGHT);
        up = q + 5;
        l = p.integer(Params.LENGTH);
        h = p.integer(Params.WIDTH) / 2;
        berth = h - 4;
        head = 6;
    }

    static Mason build(BuildingParams p) {
        Boathouse b = new Boathouse(p);
        b.dock();
        b.rooms();
        b.loft();
        if (b.furnished) b.furnish();
        return b.m;
    }

    private boolean water(int x, int z) {
        return x >= head && Math.abs(z) <= berth;
    }

    private void pile(int x, int z) {
        box(x, x, -DEPTH, q - 1, z, z, PILE);
    }

    /** Piles and planking, the boarded walls of the dock floor, and the arch the boats go out by. */
    private void dock() {
        int end = l - 1, sea = end + BALCONY;
        // A stone footing where the house meets the shore, and steps up to its door.
        for (int z = -h; z <= h; z++) for (int y = -DEPTH; y < q; y++) lay(FIELDSTONE, 0, y, z);
        for (int k = 1; k <= q; k++) for (int z = -1; z <= 1; z++) {
            for (int y = -2; y < q - k; y++) lay(FIELDSTONE, -k, y, z);
            m.stairs(-k, q - k, z, "cobblestone_stairs", "east", false);
        }
        for (int x = 1; x <= sea; x++) for (int z = -h; z <= h; z++) {
            if (water(x, z) || x > end && Math.abs(z) == h) continue;
            m.set(x, q - 1, z, FLOOR);
        }
        for (int z : new int[]{-h, -berth - 1, berth + 1, h}) {
            for (int x = head - 1; x < end - 1; x += 4) pile(x, z);
            pile(end, z);
            if (Math.abs(z) != h) pile(sea, z);
        }
        pile(head - 1, 0);
        for (int y = -1; y < q; y++) m.set(head, y, 0, "ladder", "facing", "east");

        for (int x = 0; x <= end; x++) for (int z = -h; z <= h; z++) {
            boolean side = Math.abs(z) == h;
            if (x != 0 && x != end && !side) continue;
            boolean arch = x == end && Math.abs(z) <= berth + 1;
            for (int y = q; y <= q + 3; y++) if (!arch) m.set(x, y, z, (x == 0 || x == end) && side ? TRIM : BOARDS);
            m.set(x, q + 3, z, TRIM, "axis", side ? "x" : "z");
        }
        for (int s : new int[]{-1, 1}) {
            box(end, end, q, q + 3, s * (berth + 2), s * (berth + 2), TRIM);
            m.stairs(end, q + 2, s * (berth + 1), "pale_oak_stairs", Mason.dir(0, s), true);
            // The walks go on outside, under the balcony, to a mooring post.
            m.clear(end, q, s * (h - 1));
            m.clear(end, q + 1, s * (h - 1));
            box(sea, sea, q, q + 3, s * (h - 1), s * (h - 1), TRIM);
            pile(sea, s * (h - 1));
            box(sea, sea, q, q, s * (berth + 1), s * (berth + 1), PILE);
        }
    }

    private void rooms() {
        int end = l - 1, sea = end + BALCONY, plate = up + 4;
        room(0, end, -h, h, up - 1, plate, BOARDS);
        for (int x : new int[]{0, end}) for (int z : new int[]{-h, h}) box(x, x, up, plate - 1, z, z, TRIM);
        for (int x = 0; x <= end; x++) for (int z = -h; z <= h; z++) {
            boolean side = Math.abs(z) == h;
            if (side || x == 0 || x == end) m.set(x, plate, z, TRIM, "axis", side ? "x" : "z");
        }
        // The balcony, railed on three sides, and the posts that bring the roof out over it.
        for (int x = end + 1; x <= sea; x++) for (int z = -h + 1; z < h; z++) {
            m.set(x, up - 1, z, FLOOR);
            if (x == sea) m.set(x, up, z, trapdoor, "facing", "west", "half", "bottom", "open", "true");
            else if (Math.abs(z) == h - 1) m.set(x, up, z, trapdoor, "facing", z < 0 ? "south" : "north", "half", "bottom", "open", "true");
        }
        for (int z = -h; z <= h; z++) m.set(sea, plate, z, TRIM, "axis", "z");
        for (int z : new int[]{-h, h}) for (int x = end + 1; x < sea; x++) m.set(x, plate, z, TRIM, "axis", "x");
        for (int z : new int[]{-h + 1, h - 1}) {
            box(sea, sea, up, plate - 1, z, z, TRIM);
            m.stairs(sea, plate - 1, z - Integer.signum(z), "pale_oak_stairs", Mason.dir(0, z), true);
        }

        Roof main = roof(0, sea, -h, h, plate, true, mainRoof, SLATE, BOARDS, false);
        // A gabled porch over the steps.
        roofs.add(new Roof(-2, 0, -2, 2, q + 3, true, Params.HouseRoof.GABLE, SLATE, BOARDS, true, false));
        raiseRoofs();
        porch();
        frame(main, end, sea);
        // The end wall goes on up to the roof behind the open gable.
        for (int z = -h; z <= h; z++) for (int y = plate + 1; y < main.top(end, z) && m.air(end, y, z); y++) m.set(end, y, z, BOARDS);

        flight(1, -h + 1, q, 4, 1);
        int top = main.top(3, h - 1) + 3;
        box(3, 3, up, top, h - 1, h - 1, "bricks");
        // Over the slates it is a proper stack, three broad and two deep.
        for (int x = 2; x <= 4; x++) for (int z = h - 2; z <= h - 1; z++) {
            for (int y = main.top(x, z); y <= top; y++) m.set(x, y, z, "bricks");
            if (x != 3) m.set(x, top + 1, z, "brick_wall");
            else m.slab(x, top + 1, z, "brick_slab", false);
        }
        m.set(3, up, h - 1, "smoker", "facing", "north");

        door(0, q, 0, "west");
        for (int s : new int[]{-1, 1}) {
            String face = s < 0 ? "north" : "south";
            for (int x = 7; x + 1 < end - 1; x += 5) {
                window(x, up + 1, s * h, face, 2, 2);
                window(x, q + 1, s * h, face, 2, 1);
            }
            window(0, q + 1, s * (h - 3), "west", 1, 1);
            window(0, up + 1, s > 0 ? 2 : -3, "west", 2, 2);
            window(end, up + 1, s > 0 ? 2 : -3, "east", 2, 2);
        }
        door(end, up, 0, "east");
        if (mainRoof != Params.HouseRoof.HIP) {
            light(0, plate + 2, -1, "west", 3, 2);
            light(sea, plate + 2, -1, "east", 3, 2);
            light(end, plate + 2, -1, "east", 3, 2);
        }
        for (int x : new int[]{4, Math.min(11, end - 3)}) hangingLantern(x, q + 3, 0);
        hangingLantern(sea, q + 3, 0);
        hangingLantern(end + 1, q + 3, h - 1);
        // Name lamp by the door.
        m.set(-1, q + 2, 1, "wall_torch", "facing", "west");
    }

    /** The porch stands on stone cheeks beside the steps, its roof on two posts. */
    private void porch() {
        for (int z : new int[]{-2, 2}) {
            for (int x = -2; x <= -1; x++) for (int y = -2; y < q; y++) lay(FIELDSTONE, x, y, z);
            box(-2, -2, q, q + 2, z, z, TRIM);
            m.set(-1, q, z, trapdoor, "facing", z < 0 ? "south" : "north", "half", "bottom", "open", "true");
            for (int x = -2; x <= -1; x++) m.set(x, q + 3, z, TRIM, "axis", "x");
            m.stairs(-2, q + 2, z / 2, "pale_oak_stairs", Mason.dir(0, z), true);
        }
        for (int z = -2; z <= 2; z++) m.set(-2, q + 3, z, TRIM, "axis", "z");
        for (int z = -1; z <= 1; z++) for (int y = q + 4; y < q + 6 - Math.abs(z); y++) m.set(-2, y, z, BOARDS);
        for (int z = -h; z <= h; z++) if (Math.abs(z) > 2) m.stairs(-1, 0, z, "cobblestone_stairs", "east", false);
    }

    /** White posts between the windows with a bracket under the eaves on each, one white line between the storeys, and a hoist in the seaward gable. */
    private void frame(Roof main, int end, int sea) {
        for (int z : new int[]{-h, h}) {
            for (int x = 1; x < end; x++) m.set(x, up - 1, z, BOARDS);
            for (int x : new int[]{0, end}) m.set(x, up - 1, z, TRIM);
            for (int x = 5; x < end; x += 5) {
                box(x, x, q, q + 2, z, z, TRIM);
                box(x, x, up - 1, up + 3, z, z, TRIM);
                m.stairs(x, up + 3, z + Integer.signum(z), "pale_oak_stairs", Mason.dir(0, -z), true);
            }
        }
        for (int z = -h + 1; z < h; z++) m.set(0, up - 1, z, BOARDS);
        if (mainRoof == Params.HouseRoof.HIP) return;
        int y = up + 8;
        for (int x = sea; x <= sea + 2; x++) m.set(x, y, 0, POST, "axis", "x");
        for (int k = 1; k <= 3; k++) m.set(sea + 2, y - k, 0, "iron_chain", "axis", "y");
        m.set(sea + 2, y - 4, 0, "barrel", "facing", "up");
    }

    private void furnish() {
        int end = l - 1;
        // Dock floor: stores along the landward wall, spare timber on the walk.
        m.set(1, q, h - 1, "barrel", "facing", "up");
        m.set(2, q, h - 1, "barrel", "facing", "up");
        m.set(1, q + 1, h - 1, "barrel", "facing", "east");
        m.set(3, q, h - 1, "crafting_table");
        for (int x = end - 5; x <= end - 3; x++) m.set(x, q, -h + 1, "stripped_spruce_log", "axis", "x");
        if (berth >= 2 && end - head >= 9) YardGear.skiff(m, head + 2, 0, "minecraft:spruce");
        // On the other walk a bench with the gear in hand, cable, and gratings stood against the wall.
        m.set(7, q, h - 1, "fletching_table");
        for (int x = 8; x <= 9; x++) m.slab(x, q, h - 1, "spruce_slab", true);
        m.slab(10, q, h - 1, "bamboo_mosaic_slab", false);
        for (int x = 7; x <= Math.min(10, end - 7); x++) box(x, x, q, q + 1, -h + 1, -h + 1, "spruce_trapdoor", "facing", "south", "half", "bottom", "open", "true");
        rooms(end);
        // A chair to watch the boats from.
        m.stairs(end + 1, up, h - 2, "spruce_stairs", "west", false);
    }

    /** First partition: kitchen before it, bedroom behind; and the second, in a long house, with a store beyond. */
    private int partition() {
        return l >= 25 ? 12 : l >= 18 ? 10 : 9;
    }

    private int second() {
        return l >= 25 ? l - 8 : l;
    }

    /**
     * Partitions, and a loft for the nets under the whole roof: the boards lie level with the wall plates, and the stair goes up
     * across the kitchen so that it comes out under the ridge.
     */
    private void loft() {
        int end = l - 1, plate = up + 4, p = partition(), stair = p - 1;
        for (int x = 1; x < end; x++) for (int z = -h + 1; z < h; z++) {
            if (x == 3 && z == h - 1) continue;
            if (x % 4 == 0) m.set(x, plate, z, POST, "axis", "z");
            else m.set(x, plate, z, FLOOR);
        }
        for (int x : new int[]{p, second()}) {
            if (x >= end) continue;
            for (int z = -h + 1; z < h; z++) for (int y = up; y < plate; y++) m.set(x, y, z, z == -h + 1 || z == h - 1 ? POST : FLOOR);
            // Not opposite each other, nor in line with the door to the balcony.
            door(x, up, x == p ? 3 : -2, "east");
        }
        for (int i = 0; i < 5; i++) {
            int z = i - 3;
            m.stairs(stair, up + i, z, "spruce_stairs", "south", false);
            if (i > 0) m.stairs(stair, up + i - 1, z, "spruce_stairs", "north", true);
            if (i > 0 && i < 4) m.clear(stair, plate, z);
        }
        for (int z = -2; z <= 0; z++) for (int side : new int[]{-1, 1}) m.set(stair + side, plate + 1, z, trapdoor, "facing", side < 0 ? "west" : "east", "half", "bottom", "open", "true");
        m.set(stair, plate + 1, -3, trapdoor, "facing", "north", "half", "bottom", "open", "true");
        hangingLantern(4, plate - 1, 0);
        hangingLantern((p + Math.min(end, second())) / 2, plate - 1, 0);
        if (second() < end) hangingLantern((second() + end) / 2, plate - 1, 0);
        for (int x : new int[]{5, end - 4}) {
            int y = plate + 3;
            while (y < plate + 20 && m.air(x, y, 0)) y++;
            if (Yard.carries(m, x, y, 0)) hangingLantern(x, y - 1, 0);
        }
    }

    private void rooms(int end) {
        int p = partition(), bed = Math.min(end, second()), plate = up + 4;
        // Kitchen: table in the middle, the range against the seaward wall with its fuel by it, a dresser between the windows.
        table(4, up, 0, 2);
        m.set(4, up + 1, 0, "candle", "candles", "2", "lit", "true");
        m.set(1, up, h - 1, "barrel", "facing", "up");
        m.set(2, up, h - 1, "barrel", "facing", "up");
        m.set(4, up, h - 1, "water_cauldron", "level", "3");
        m.set(5, up, h - 1, "crafting_table");
        for (int z = -1; z <= 1; z++) m.set(1, up, z, z == 0 ? "bookshelf" : "barrel", z == 0 ? new String[0] : new String[]{"facing", "east"});
        m.set(1, up + 1, 0, "flower_pot");
        // Bedroom: bed in the corner, chest at its foot, a desk under the other window.
        bed(bed - 2, up, h - 1, "light_blue");
        m.set(bed - 3, up, h - 1, "chest", "facing", "north");
        for (int x = bed - 3; x <= bed - 2; x++) for (int z = h - 3; z <= h - 2; z++) m.set(x, up, z, "light_blue_carpet");
        m.slab(bed - 1, up, -h + 1, "spruce_slab", true);
        m.slab(bed - 2, up, -h + 1, "spruce_slab", true);
        m.set(bed - 1, up + 1, -h + 1, "candle", "candles", "1", "lit", "true");
        m.stairs(bed - 2, up, -h + 2, "spruce_stairs", "south", false);
        box(p + 1, p + 1, up, up + 1, -h + 1, -h + 1, "bookshelf");
        if (bed - p >= 9) {
            // A long bedroom sleeps two, with a rug and a table between the beds.
            bed(p + 3, up, -h + 1, "light_blue");
            m.set(p + 5, up, -h + 1, "barrel", "facing", "up");
            int mid = (p + bed) / 2;
            for (int x = mid - 2; x <= mid + 2; x++) for (int z = -2; z <= 2; z++) m.set(x, up, z, Math.abs(z) == 2 || Math.abs(x - mid) == 2 ? "blue_carpet" : "light_blue_carpet");
            table(mid, up, 0, 1);
        }
        if (bed < end) {
            // The chart room of a long house.
            m.set(end - 1, up, h - 1, "cartography_table");
            m.slab(end - 2, up, h - 1, "spruce_slab", true);
            m.set(end - 1, up, -h + 1, "chest", "facing", "west");
            box(end - 3, end - 2, up, up, -h + 1, -h + 1, "barrel", "facing", "south");
            m.set(bed + 1, up, h - 1, "bookshelf");
            m.set(bed + 1, up + 1, h - 1, "bookshelf");
        }
        // The loft: nets in heaps, a spare sail, floats and line, and a boy's pallet by the gable.
        int y = plate + 1, out = h - 3;
        for (int x = p + 2; x < end - 2; x++) {
            if (x % 4 != 1) m.set(x, y, -out, x % 4 == 2 ? "brown_wool" : "gray_wool");
            else m.slab(x, y, -out, "bamboo_mosaic_slab", false);
        }
        for (int x = p + 2; x < Math.min(end - 1, p + 6); x++) m.set(x, y, out, "white_wool");
        // In a broad loft more nets lie folded between posts down the middle.
        if (h >= 7) for (int x = p + 3; x + 2 < end - 1; x += 6) for (int i = 0; i < 3; i++) {
            m.set(x + i, y, 0, i == 1 ? "brown_wool" : "stripped_spruce_log");
            if (i == 1) m.set(x + i, y + 1, 0, "brown_carpet");
        }
        m.set(1, y, out, "barrel", "facing", "up");
        m.set(2, y, out, "barrel", "facing", "up");
        m.set(1, y, -out, "chest", "facing", "east");
        m.set(3, y, -out, "hay_block", "axis", "x");
        m.set(4, y, -out, "hay_block", "axis", "x");
    }
}
