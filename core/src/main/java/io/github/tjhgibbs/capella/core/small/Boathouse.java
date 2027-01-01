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
        raiseRoofs();
        // The end wall goes on up to the roof behind the open gable.
        for (int z = -h; z <= h; z++) for (int y = plate + 1; y < main.top(end, z) && m.air(end, y, z); y++) m.set(end, y, z, BOARDS);

        flight(1, -h + 1, q, 4, 1);
        int top = main.top(3, h - 1) + 3;
        box(3, 3, up, top, h - 1, h - 1, "bricks");
        m.set(3, up, h - 1, "smoker", "facing", "north");
        m.set(3, top + 1, h - 1, "brick_wall");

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
        }
        for (int x : new int[]{4, Math.min(11, end - 3)}) {
            box(x, x, plate, plate, -h + 1, h - 1, POST, "axis", "z");
            hangingLantern(x, plate - 1, 0);
            hangingLantern(x, q + 3, 0);
        }
        hangingLantern(sea, q + 3, 0);
        hangingLantern(end + 1, q + 3, h - 1);
        // Name lamp by the door.
        m.set(-1, q + 2, 1, "wall_torch", "facing", "west");
    }

    private void furnish() {
        int end = l - 1;
        // Dock floor: stores along the landward wall, spare timber on the walk.
        m.set(1, q, h - 1, "barrel", "facing", "up");
        m.set(2, q, h - 1, "barrel", "facing", "up");
        m.set(1, q + 1, h - 1, "barrel", "facing", "east");
        m.set(3, q, h - 1, "crafting_table");
        for (int x = end - 5; x <= end - 3; x++) m.set(x, q, -h + 1, "stripped_spruce_log", "axis", "x");
        if (berth >= 2 && end - head >= 9) skiff(head + 2);
        // Rooms: table under the window, bed in the corner away from the stair.
        table(7, up, 0, 2);
        m.set(7, up + 1, 0, "lantern");
        m.set(1, up, h - 1, "barrel", "facing", "up");
        m.set(4, up, h - 1, "barrel", "facing", "up");
        bed(end - 3, up, h - 1, "light_blue");
        m.set(end - 1, up, h - 1, "barrel", "facing", "up");
        m.set(end - 1, up + 1, h - 1, "lantern");
        m.set(end - 1, up, -h + 1, "bookshelf");
        m.set(end - 2, up, -h + 1, "bookshelf");
        box(end - 4, end - 2, up, up, h - 3, h - 2, "light_blue_carpet");
        m.stairs(end + 1, up, h - 2, "spruce_stairs", "west", false);
    }

    /** A rowing boat on the water, seven long. */
    private void skiff(int x) {
        for (int i = 0; i <= 6; i++) for (int z = -1; z <= 1; z++) {
            boolean tip = i == 0 || i == 6;
            if (tip && z != 0) continue;
            m.set(x + i, -1, z, "dark_oak_planks");
            if (tip) m.stairs(x + i, 0, z, "spruce_stairs", i == 0 ? "west" : "east", false);
            else if (z != 0) m.slab(x + i, 0, z, "spruce_slab", false);
            else if (i == 2 || i == 4) m.slab(x + i, 0, z, "dark_oak_slab", false);
        }
    }
}
