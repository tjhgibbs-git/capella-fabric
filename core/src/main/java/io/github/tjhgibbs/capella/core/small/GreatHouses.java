package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** A Tudor manor house between two cross wings, and a coaching inn round its yard. */
final class GreatHouses extends Houses {
    private static final String PLASTER = "calcite";

    GreatHouses(BuildingParams params) {
        super(params);
        trapdoor = "dark_oak_trapdoor";
        doorWood = "dark_oak";
    }

    @Override
    void raise(Params.BuildingType type) {
        if (type == Params.BuildingType.MANOR_HOUSE) manor();
        else inn();
    }

    private void opening(int x0, int x1, int y0, int y1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) m.clear(x, y, z);
    }

    private void posts(int[] xs, int[] zs, int y0, int y1) {
        for (int x : xs) for (int z : zs) box(x, x, y0, y1, z, z, POST);
    }

    /** The roof of a range that dies into a taller or equal one at both ends, where a hip would leave a hole. */
    private Params.HouseRoof between() {
        return mainRoof == Params.HouseRoof.HIP ? Params.HouseRoof.GABLE : mainRoof;
    }

    /**
     * An H on the ground: a hall range between two cross wings, brick below and close timbering above, with a storeyed porch
     * in the middle and tall stacks against the flanks. Everything mirrors about z = 0 but the stair. The roof is a third storey:
     * a long gallery over the hall and servants' and lumber rooms over the wings, reached by the great stair or a ladder behind the books.
     */
    private void manor() {
        String slate = "deepslate_tile";
        HouseTrim trim = new HouseTrim(this, "stone_bricks", "stone_brick_stairs", slate);
        verge = "dark_oak";
        for (int s : new int[]{-1, 1}) room(0, 16, s < 0 ? -16 : 8, s < 0 ? -8 : 16, -1, 3, "bricks");
        room(4, 12, -8, 8, -1, 3, "bricks");
        room(0, 4, -2, 2, -1, 3, "bricks");
        for (int s : new int[]{-1, 1}) room(-1, 16, s < 0 ? -16 : 8, s < 0 ? -8 : 16, 4, 9, PLASTER);
        room(4, 12, -8, 8, 4, 9, PLASTER);
        room(0, 4, -2, 2, 4, 9, PLASTER);

        Roof north = roof(-1, 16, -16, -8, 9, true, mainRoof, slate, PLASTER, true);
        roof(-1, 16, 8, 16, 9, true, mainRoof, slate, PLASTER, true);
        Roof hall = roof(4, 12, -12, 12, 9, false, between(), slate, PLASTER, false);
        roof(0, 8, -2, 2, 9, true, Params.HouseRoof.GABLE, slate, PLASTER, true);

        // Framing, on the lines of the windows.
        for (int s : new int[]{-1, 1}) {
            posts(new int[]{-1, 16}, new int[]{s * 10, s * 14}, 5, 8);
            posts(new int[]{4, 9}, new int[]{s * 16}, 5, 8);
            posts(new int[]{4, 12}, new int[]{s * 3, s * 7}, 5, 8);
            int top = north.top(6, -12) + 1;
            breast(BRICK, 6, s * 17, s < 0 ? "north" : "south", 5, top, 2, true);
            hearth(BRICK, 6, 5, s * 16, s < 0 ? "north" : "south");
        }
        breast(BRICK, 13, 0, "east", 5, north.top(6, -12) + 1, 2, true);
        hearth(BRICK, 12, 5, 0, "east");

        // Ways through: porch to hall, hall to wings, and the same again upstairs.
        opening(4, 4, 0, 2, -1, 1);
        opening(4, 4, 5, 6, 0, 0);
        opening(10, 11, 0, 2, -8, -8);
        opening(7, 8, 0, 2, 8, 8);
        opening(10, 11, 5, 7, -8, -8);
        opening(7, 8, 5, 7, 8, 8);
        for (int s : new int[]{-1, 1}) {
            int a = s < 0 ? -15 : 9, b = s < 0 ? -9 : 15;
            box(9, 9, 0, 3, a, b, PLASTER);
            box(9, 9, 5, 8, a, b, PLASTER);
            opening(9, 9, 0, 1, s * 11, s * 11);
            opening(9, 9, 5, 6, s * 11, s * 11);
        }
        raiseRoofs();
        // Brick to the jetty between stone corners, one dark beam under the timbering.
        for (int[] r : new int[][]{{0, 16, -16, -8}, {0, 16, 8, 16}, {0, 4, -2, 2}}) {
            trim.course(r[0], r[1], r[2], r[3], 3, "bricks");
            trim.quoins(r[0], r[1], r[2], r[3], 0, 3);
        }
        trim.course(4, 12, -8, 8, 3, "bricks");
        for (int[] r : new int[][]{{-1, 16, -16, -8}, {-1, 16, 8, 16}, {4, 12, -8, 8}, {0, 4, -2, 2}}) trim.course(r[0], r[1], r[2], r[3], 4, POST);

        for (int s : new int[]{-1, 1}) {
            loftFloor(0, 15, 9, s < 0 ? -15 : 9, s < 0 ? -9 : 15);
            // Each wing is two rooms up here too: servants to the front, lumber behind.
            int a = s < 0 ? -15 : 9, b = s < 0 ? -9 : 15;
            for (int z = a; z <= b; z++) for (int y = 10; y < 10 + 12 && m.air(9, y, z); y++) m.set(9, y, z, PLASTER);
            way(9, 10, s * 12, "west");
        }
        loftFloor(5, 11, 9, -8, 8);
        loftFloor(1, 4, 9, -1, 1);
        steps(5, -7, "east", 0, 4, true);
        steps(5, -7, "east", 5, 4, false);
        // Behind the books in the library, past the chamber over it to the lumber room.
        for (int y = 0; y <= 9; y++) m.set(10, y, 13, "ladder", "facing", "east");

        for (int s : new int[]{-1, 1}) {
            String flank = s < 0 ? "north" : "south";
            // The fronts of the wings: a broad light below, a three-light window on the jetty, a pair in the gable.
            trim.bay(0, s * 12, "west", 2, 3);
            trim.oriel(-1, 5, s * 12, "west", "stone_bricks", "chiseled_stone_bricks", false);
            window(16, 1, s * 12 - 1, "east", 3, 2);
            trim.lintel(16, 3, s * 12 - 1, "east", 3);
            trim.oriel(16, 5, s * 12, "east", POST, PLASTER, true);
            if (mainRoof != Params.HouseRoof.HIP) for (int z : new int[]{-1, 1}) {
                light(-1, 11, s * 12 + z, "west", 1, 2);
                light(16, 11, s * 12 + z, "east", 1, 2);
            }
            for (int y : new int[]{1, 6}) {
                window(1, y, s * 16, flank, 2, 2);
                window(11, y, s * 16, flank, 3, 2);
                window(4, y, s * 5 - 1, "west", 3, 2);
                window(12, y, s * 5 - 1, "east", 3, 2);
            }
            for (int z : new int[]{8, 16}) m.stairs(-1, 3, s * z, "dark_oak_stairs", "east", true);
            trim.lintel(1, 3, s * 16, flank, 2);
            trim.lintel(11, 3, s * 16, flank, 3);
            trim.lintel(4, 3, s * 5 - 1, "west", 3);
            trim.lintel(12, 3, s * 5 - 1, "east", 3);
        }
        window(0, 6, -1, "west", 3, 2);
        light(0, 11, 0, "west", 1, 1);
        window(2, 1, -2, "north", 1, 2);
        window(2, 1, 2, "south", 1, 2);
        // Dressed doorway.
        for (int z : new int[]{-1, 1}) box(0, 0, 0, 2, z, z, "polished_andesite");
        m.set(0, 2, 0, "polished_andesite");
        door(0, 0, "west");
        // The garden door, beside the hall's stack.
        opening(12, 12, 0, 1, 7, 7);
        door(12, 7, "east");
        manorPorch();
        trim.turret(hall, 8, 0, POST);
        for (int s : new int[]{-1, 1}) trim.plinth(0, 16, s < 0 ? -16 : 8, s < 0 ? -8 : 16);
        for (int s : new int[]{-1, 1}) trim.plinth(-2, 0, s * 12 - 2, s * 12 + 2);
        trim.plinth(4, 12, -8, 8);
        trim.plinth(0, 4, -2, 2);
        hangingLantern(2, 3, 0);
        for (int z : new int[]{-3, 3}) {
            hangingLantern(8, 3, z);
            box(5, 11, 9, 9, z, z, POST, "axis", "x");
            hangingLantern(8, 8, z);
        }
        for (int s : new int[]{-1, 1}) for (int x : new int[]{4, 13}) {
            hangingLantern(x, 3, s * 12);
            box(x, x, 9, 9, s < 0 ? -15 : 9, s < 0 ? -9 : 15, POST, "axis", "z");
            hangingLantern(x, 8, s * 12);
            lamp(x, 10, s * 12);
        }
        for (int z : new int[]{-3, 3}) lamp(8, 10, z);
        if (furnished) furnishManor();
    }

    /** A stone porch before the door: an arch to each side on four piers, and a parapet round the leads over it. */
    private void manorPorch() {
        box(-3, -1, -1, -1, -2, 2, "stone_bricks");
        for (int x = -3; x <= -1; x++) for (int z = -2; z <= 2; z++) {
            boolean side = Math.abs(z) == 2, front = x == -3;
            m.set(x, 4, z, "stone_bricks");
            if (side && x != -2) box(x, x, 0, 3, z, z, "stone_bricks");
            else if (side) m.stairs(x, 3, z, "stone_brick_stairs", "east", true);
            else if (front && z != 0) m.stairs(x, 3, z, "stone_brick_stairs", z < 0 ? "north" : "south", true);
            if (side || front) m.set(x, 5, z, side && front || front && z == 0 ? "chiseled_stone_bricks" : "stone_brick_wall");
        }
        for (int z : new int[]{-2, 2}) m.slab(-3, 6, z, "stone_brick_slab", false);
        // A bench in each side arch.
        for (int z : new int[]{-2, 2}) m.stairs(-2, 0, z, "dark_oak_stairs", z < 0 ? "north" : "south", false);
        hangingLantern(-2, 3, 0);
    }

    private void furnishManor() {
        // Hall: a runner from the porch to the hearth, and the long table.
        box(5, 10, 0, 0, -1, 1, "red_carpet");
        for (int z = 3; z <= 6; z++) {
            m.slab(8, 0, z, "dark_oak_slab", true);
            m.stairs(7, 0, z, "dark_oak_stairs", "west", false);
            m.stairs(9, 0, z, "dark_oak_stairs", "east", false);
        }
        m.set(8, 1, 4, "lantern");
        m.set(11, 0, -4, "bookshelf");
        m.set(11, 0, -3, "bookshelf");
        // Kitchen, and the larder behind it.
        table(3, 0, -12, 3);
        m.set(7, 0, -9, "crafting_table");
        m.set(8, 0, -15, "smoker", "facing", "south");
        m.set(4, 0, -15, "cauldron");
        box(1, 1, 0, 0, -15, -14, "barrel", "facing", "up");
        m.set(1, 1, -15, "barrel", "facing", "east");
        for (int x : new int[]{11, 12, 14, 15}) m.set(x, 0, -15, "barrel", "facing", "up");
        m.set(15, 0, -14, "barrel", "facing", "up");
        m.set(15, 1, -15, "barrel", "facing", "south");
        m.set(15, 0, -9, "hay_block", "axis", "y");
        // Parlour, and the library behind it.
        box(3, 6, 0, 0, 11, 13, "green_carpet");
        m.stairs(3, 0, 14, "dark_oak_stairs", "west", false);
        m.stairs(8, 0, 14, "dark_oak_stairs", "east", false);
        table(4, 0, 10, 2);
        m.set(1, 0, 15, "bookshelf");
        m.set(1, 1, 15, "lantern");
        for (int x = 11; x <= 14; x++) for (int y = 0; y <= (x == 12 ? 1 : 2); y++) m.set(x, y, 9, "bookshelf");
        m.set(13, 0, 12, "lectern", "facing", "west");
        table(12, 0, 14, 2);
        m.set(12, 1, 14, "candle", "candles", "4", "lit", "true");
        m.set(15, 0, 15, "cartography_table");
        m.set(15, 1, 15, "lantern");
        // Four chambers over the wings; a gallery over the hall.
        String[] dyes = {"red", "blue", "green", "purple"};
        int n = 0;
        for (int s : new int[]{-1, 1}) for (int x : new int[]{5, 13}) {
            String dye = dyes[n++];
            bed(x, 5, s * 14, dye);
            m.set(x + 2, 5, s * 14, "barrel", "facing", "up");
            m.set(x + 2, 6, s * 14, "lantern");
            box(x - 2, x + 1, 5, 5, s * 12, s * 12 + 1, dye + "_carpet");
            m.set(x - 3, 5, s * 15, "bookshelf");
            m.set(x + 2, 5, s * 10, "chest", "facing", s < 0 ? "north" : "south");
            m.stairs(x - 3, 5, s * 13, "dark_oak_stairs", "west", false);
        }
        box(7, 9, 5, 5, -2, 6, "red_carpet");
        m.set(11, 5, -2, "bookshelf");
        m.set(11, 5, 2, "bookshelf");
        m.set(5, 5, 7, "lectern", "facing", "north");
        // A writing room over the porch.
        m.slab(1, 5, 0, "dark_oak_slab", true);
        m.stairs(2, 5, 0, "dark_oak_stairs", "east", false);
        m.set(1, 6, 0, "candle", "candles", "2", "lit", "true");
        // The long gallery: a runner between benches and books, with a table of curiosities in the middle.
        box(8, 8, 10, 10, -5, 5, "red_carpet");
        for (int z : new int[]{-4, 4}) for (int k = 0; k <= 1; k++) {
            m.stairs(6, 10, z + k, "dark_oak_stairs", "west", false);
            m.set(10, 10, z + k, "bookshelf");
        }
        m.slab(8, 10, 0, "dark_oak_slab", true);
        m.set(8, 11, 0, "decorated_pot");
        for (int s : new int[]{-1, 1}) {
            for (int x : new int[]{1, 4}) bed(x, 10, s * 13, "east", s < 0 ? "brown" : "gray");
            m.set(3, 10, s * 13, "barrel", "facing", "up");
            m.set(3, 11, s * 13, "candle", "candles", "2", "lit", "true");
            m.set(8, 10, s * 13, "chest", "facing", "west");
            // Under a hip the last place is too low for two.
            casks(13, mainRoof == Params.HouseRoof.HIP ? 14 : 15, 10, s * 13, s * 13);
            m.set(12, 10, s * 13, "chest", "facing", s < 0 ? "south" : "north");
        }
        m.set(13, 10, 10, "hay_block", "axis", "x");
        m.set(14, 10, -11, "white_wool");
        m.set(15, 10, -11, "brown_wool");
    }

    /**
     * A long front on the street with the taproom at the door, and a carriageway beside it through to a cobbled yard.
     * Lodgings open off a timber gallery on the north side of the yard, stables stand on the south. Those who cannot pay for a room sleep behind the dormers.
     */
    private void inn() {
        String tile = "brick";
        HouseTrim trim = new HouseTrim(this, "stone_bricks", "cobblestone_stairs", tile);
        verge = "dark_oak";
        int plate = 9;
        room(0, 9, -8, 8, -1, 3, "cobblestone");
        room(0, 9, 14, 18, -1, 3, "cobblestone");
        room(9, 22, -8, 0, -1, 3, "cobblestone");
        room(10, 22, 14, 18, -1, 3, "cobblestone");
        masonry(FIELDSTONE, 0, 9, -8, 8, 0, 3);
        masonry(FIELDSTONE, 0, 9, 14, 18, 0, 3);
        masonry(FIELDSTONE, 9, 22, -8, 0, 0, 3);
        masonry(FIELDSTONE, 10, 22, 14, 18, 0, 3);
        room(-1, 9, -8, 18, 4, plate, PLASTER);
        room(9, 22, -8, 0, 4, plate, PLASTER);

        Roof street = roof(-1, 9, -8, 18, plate, false, mainRoof, tile, PLASTER, true);
        Roof lodging = roof(4, 22, -8, 0, plate, true, mainRoof, tile, PLASTER, true);
        roof(10, 22, 14, 18, 3, true, Params.HouseRoof.GABLE, tile, FLOOR, false);
        int[] dormers = {-4, 5, 14};
        for (int z : dormers) dormerRoof(street, -1, 4, z);

        int[] bays = {-3, 2, 8, 13};
        posts(new int[]{-1, 9}, bays, 5, 8);
        posts(new int[]{4}, new int[]{-8, 18}, 5, 8);
        posts(new int[]{14, 18}, new int[]{-8, 0}, 5, 8);
        posts(new int[]{22}, new int[]{-6, -2}, 5, 8);
        breast(FIELDSTONE, 4, -9, "north", 5, street.top(4, 5) + 2, 2, false);
        hearth(FIELDSTONE, 4, 5, -8, "north");
        // Its fellow at the other end, so that the front stands between two.
        stack(FIELDSTONE, 4, 19, "south", 5, street.top(4, 5) + 2, 2, false);
        breast(FIELDSTONE, 23, -4, "east", 5, lodging.top(18, -4) + 2, 2, false);

        // Carriageway: cobbles underfoot, joists and braces over.
        for (int x = 0; x <= 9; x++) for (int z = 9; z <= 13; z++) lay(FIELDSTONE, x, -1, z);
        for (int x : new int[]{0, 3, 6, 9}) {
            box(x, x, 0, 3, 8, 8, POST);
            box(x, x, 0, 3, 14, 14, POST);
            box(x, x, 4, 4, 9, 13, POST, "axis", "z");
            m.stairs(x, 3, 9, "dark_oak_stairs", "north", true);
            m.stairs(x, 3, 13, "dark_oak_stairs", "south", true);
        }
        // Chambers over the street, joined by a passage along the back.
        box(0, 8, 5, plate - 1, 2, 2, PLASTER);
        box(0, 8, 5, plate - 1, 9, 9, PLASTER);
        opening(7, 7, 5, 6, 2, 2);
        opening(8, 8, 5, 6, 9, 9);
        for (int x : new int[]{14, 18}) box(x, x, 5, plate - 1, -7, -1, PLASTER);
        raiseRoofs();
        trim.course(-1, 9, -8, 18, 4, POST);
        trim.course(9, 22, -8, 0, 4, POST);
        for (int[] c : new int[][]{{0, -8}, {0, 18}, {22, -8}, {22, 18}, {22, 14}}) box(c[0], c[0], 0, c[0] == 0 || c[1] < 0 ? 3 : 2, c[1], c[1], "stone_bricks");
        for (int z : dormers) dormer(street, -1, 4, z, PLASTER);
        loftFloor(0, 21, plate, -7, -1);
        loftFloor(0, 8, plate, 0, 17);
        steps(4, 7, "east", 0, 4, true);
        steps(2, 7, "east", 5, 4, false);
        // Three common bedrooms, a dormer to each, and the linen over the lodgings.
        for (int z : new int[]{0, 10}) {
            for (int x = -1; x <= 9; x++) for (int y = 10; y < 22 && m.air(x, y, z) && y < street.top(x, z); y++) m.set(x, y, z, FLOOR);
            way(4, 10, z, "north");
        }
        for (int z = -7; z <= -1; z++) for (int y = 10; y < 22 && m.air(10, y, z); y++) m.set(10, y, z, FLOOR);
        way(10, 10, -4, "west");
        // And down again at the far end, into the last of the lodgings.
        for (int y = 5; y <= plate; y++) m.set(21, y, -3, "ladder", "facing", "west");

        door(0, 0, "west");
        window(0, 1, -6, "west", 3, 2);
        window(0, 1, 3, "west", 3, 2);
        window(0, 1, 16, "west", 1, 2);
        window(-1, 6, -6, "west", 2, 2);
        window(-1, 6, -1, "west", 2, 2);
        window(-1, 6, 4, "west", 3, 2);
        // Over the carriageway, where the ostler looks out for the mail.
        trim.oriel(-1, 5, 11, "west", POST, PLASTER, true);
        window(-1, 6, 15, "west", 2, 2);
        for (int z : new int[]{4, 10, 15}) window(9, 6, z, "east", 2, 2);
        for (int x : new int[]{0, 6}) {
            window(x, 6, 18, "south", 3, 2);
            window(x + 1, 1, -8, "north", 1, 2);
        }
        window(1, 6, -8, "north", 1, 2);
        window(7, 6, -8, "north", 1, 2);
        for (int x : new int[]{11, 15, 19}) {
            window(x, 6, -8, "north", 2, 2);
            window(x, 1, -8, "north", 2, 2);
        }
        if (mainRoof != Params.HouseRoof.HIP) for (int x : new int[]{2, 6}) light(x, 11, 18, "south", 1, 2);
        for (int z : new int[]{-8, -3, 2, 8, 14, 18}) m.stairs(-1, 3, z, "dark_oak_stairs", "east", true);

        gallery();
        yard();
        innFront(trim);
        // The sign, on its arm.
        for (int x : new int[]{-2, -3}) m.slab(x, 5, -3, "dark_oak_slab", false);
        m.set(-3, 4, -3, "dark_oak_hanging_sign", "rotation", "0", "attached", "false");
        hangingLantern(-1, 3, -1);
        hangingLantern(-1, 3, 1);
        hangingLantern(4, 3, 11);
        hangingLantern(4, 3, -3);
        hangingLantern(4, 3, 3);
        hangingLantern(13, 3, -4);
        hangingLantern(18, 3, -4);
        opening(9, 9, 0, 1, -4, -4);
        opening(9, 9, 5, 6, -4, -4);
        for (int z : new int[]{-3, 5, 13}) {
            box(0, 8, plate, plate, z, z, POST, "axis", "x");
            hangingLantern(4, plate - 1, z);
        }
        for (int z : new int[]{-4, 5, 14}) lamp(5, 10, z);
        for (int x : new int[]{13, 18}) lamp(x, 10, -4);
        for (int x : new int[]{12, 16, 20}) lamp(x, 5, -3);
        if (furnished) furnishInn();
    }

    /** What stands on the ground outside: the door in dressed stone between settles, a plinth, buttresses to the stables and a roofed gate to the back lane. */
    private void innFront(HouseTrim trim) {
        for (int z : new int[]{-1, 1}) box(0, 0, 0, 2, z, z, "stone_bricks");
        m.set(0, 2, 0, "chiseled_stone_bricks");
        box(-2, -1, -1, -1, -1, 1, "stone_bricks");
        trim.lintel(0, 3, -6, "west", 3);
        trim.lintel(0, 3, 3, "west", 3);
        for (int x : new int[]{11, 15, 19}) trim.lintel(x, 3, -8, "north", 2);
        for (int z : new int[]{-5, 4}) for (int k = -1; k <= 1; k++) m.stairs(-1, 0, z + k, "dark_oak_stairs", "east", false);
        for (int x : new int[]{10, 14, 18, 22}) {
            box(x, x, -1, 1, 19, 19, "stone_bricks");
            m.stairs(x, 2, 19, "stone_brick_stairs", "north", false);
        }
        for (int x : new int[]{12, 16, 20}) light(x, 1, 18, "south", 1, 1);
        // The carriageway and the yard are kept clear of it.
        java.util.function.BiPredicate<Integer, Integer> street = (x, z) -> x < 0 && (z < -1 || z > 1 && z < 8 || z > 14) || z < -8 || z > 18 || x > 22 && (z < 1 || z > 13);
        trim.plinth(0, 9, -8, 8, street);
        trim.plinth(0, 9, 14, 18, street);
        trim.plinth(9, 22, -8, 0, street);
        trim.plinth(10, 22, 14, 18, street);
        for (int z : new int[]{7, 11}) {
            box(23, 23, 0, 3, z, z, "stone_bricks");
            m.stairs(23, 3, z == 7 ? 8 : 10, "dark_oak_stairs", z == 7 ? "north" : "south", true);
        }
        box(23, 23, 4, 4, 6, 12, POST, "axis", "z");
        for (int z = 6; z <= 12; z++) {
            m.stairs(22, 4, z, "brick_stairs", "east", false);
            m.stairs(24, 4, z, "brick_stairs", "west", false);
            m.slab(23, 5, z, "brick_slab", false);
        }
        hangingLantern(23, 3, 9);
    }

    /** A covered walk along the lodgings' upper floor, with a stair down to the yard. */
    private void gallery() {
        for (int x = 10; x <= 22; x++) {
            m.set(x, 4, 1, FLOOR);
            m.set(x, 4, 2, POST, "axis", "x");
            m.slab(x, 8, 2, "brick_slab", true);
            m.slab(x, 8, 3, "brick_slab", false);
            if (x <= 16) m.set(x, 5, 3, trapdoor, "facing", "south", "half", "bottom", "open", "true");
        }
        for (int x : new int[]{10, 14, 18, 22}) {
            box(x, x, 0, 3, 2, 2, POST);
            box(x, x, 5, 7, 2, 2, POST);
        }
        for (int z = 1; z <= 2; z++) m.set(23, 5, z, trapdoor, "facing", "east", "half", "bottom", "open", "true");
        for (int i = 0; i <= 4; i++) {
            for (int y = 0; y < i; y++) m.set(16 + i, y, 3, FLOOR);
            m.stairs(16 + i, i, 3, "spruce_stairs", "east", false);
        }
        m.set(21, 4, 3, FLOOR);
        box(21, 21, 0, 3, 3, 3, POST);
        m.set(21, 5, 4, trapdoor, "facing", "south", "half", "bottom", "open", "true");
        m.set(22, 5, 3, trapdoor, "facing", "east", "half", "bottom", "open", "true");
        for (int x : new int[]{12, 16, 20}) {
            door(x, 5, 0, "south");
            hangingLantern(x, 8 - 1, 2);
        }
        door(12, 0, 0, "south");
        window(15, 1, 0, "south", 2, 2);
        window(19, 1, 0, "south", 2, 2);
    }

    private void yard() {
        for (int x = 10; x <= 22; x++) for (int z = 1; z <= 13; z++) lay(FIELDSTONE, x, -1, z);
        // The end of the yard: a coped wall with a gap for the back lane.
        for (int z = 3; z <= 13; z++) {
            if (z == 8 || z == 9 || z == 10) continue;
            for (int y = -1; y <= 1; y++) if (m.air(23, y, z)) lay(FIELDSTONE, 23, y, z);
            m.slab(23, 2, z, "cobblestone_slab", false);
        }
        // Stables: three loose boxes with their half doors.
        for (int x : new int[]{12, 16, 20}) {
            opening(x - 1, x, 0, 1, 14, 14);
            for (int k = x - 1; k <= x; k++) m.set(k, 0, 14, "spruce_trapdoor", "facing", "north", "half", "bottom", "open", "true");
            box(x - 1, x, 2, 2, 14, 14, POST, "axis", "x");
        }
        for (int x : new int[]{14, 18}) box(x, x, 0, 2, 15, 17, FLOOR);
        door(4, 0, 14, "north");
        door(6, 0, 8, "south");
    }

    private void furnishInn() {
        // Taproom: a bar across the back, settles by the fire, tables by the windows.
        for (int z = -3; z <= 2; z++) m.slab(6, 0, z, "dark_oak_slab", true);
        m.set(6, 1, -2, "lantern");
        for (int z = -2; z <= 2; z++) {
            m.set(8, 0, z, "barrel", "facing", "west");
            if (z % 2 == 0) m.set(8, 1, z, "barrel", "facing", "west");
        }
        m.stairs(2, 0, -6, "spruce_stairs", "west", false);
        m.stairs(6, 0, -6, "spruce_stairs", "east", false);
        box(3, 5, 0, 0, -6, -5, "red_carpet");
        table(2, 0, -3, 2);
        table(2, 0, 4, 2);
        // Kitchen in the wing.
        table(15, 0, -4, 3);
        m.set(21, 0, -7, "smoker", "facing", "west");
        m.set(20, 0, -7, "cauldron");
        m.set(10, 0, -7, "crafting_table");
        box(11, 13, 0, 0, -7, -7, "barrel", "facing", "up");
        m.set(12, 1, -7, "barrel", "facing", "south");
        // Lodgings.
        String[] dyes = {"yellow", "orange", "red"};
        int[][] beds = {{11, -6}, {15, -6}, {20, -6}};
        for (int i = 0; i < 3; i++) {
            bed(beds[i][0], 5, beds[i][1], dyes[i]);
            m.set(beds[i][0] - 1, 5, -7, "barrel", "facing", "up");
            m.set(beds[i][0] - 1, 6, -7, "lantern");
        }
        bed(1, 5, -5, "blue");
        bed(1, 5, -1, "blue");
        m.set(1, 5, -3, "barrel", "facing", "up");
        m.set(1, 6, -3, "lantern");
        m.stairs(2, 5, -6, "spruce_stairs", "west", false);
        m.stairs(6, 5, -6, "spruce_stairs", "east", false);
        box(3, 5, 5, 5, -6, -5, "blue_carpet");
        m.set(8, 5, -1, "chest", "facing", "west");
        m.slab(8, 5, 0, "spruce_slab", true);
        m.set(8, 6, 0, "decorated_pot");
        m.set(6, 5, 1, "bookshelf");
        m.set(8, 5, 17, "chest", "facing", "west");
        box(4, 6, 5, 5, 12, 15, "green_carpet");
        m.slab(6, 5, 17, "spruce_slab", true);
        m.stairs(5, 5, 17, "spruce_stairs", "west", false);
        m.set(6, 6, 17, "candle", "candles", "2", "lit", "true");
        bed(1, 5, 11, "green");
        bed(1, 5, 15, "green");
        m.set(1, 5, 13, "barrel", "facing", "up");
        m.set(1, 6, 13, "lantern");
        table(2, 5, 5, 2);
        m.set(1, 5, 8, "bookshelf");
        // Tack and hay.
        m.set(8, 0, 17, "barrel", "facing", "up");
        m.set(7, 0, 17, "barrel", "facing", "up");
        m.set(1, 0, 17, "crafting_table");
        for (int x : new int[]{11, 15, 21}) m.set(x, 0, 17, "hay_block", "axis", "y");
        m.set(13, 0, 17, "cauldron");
        m.set(17, 0, 17, "cauldron");
        // In the yard.
        m.set(11, 0, 13, "hay_block", "axis", "x");
        m.set(10, 0, 13, "hay_block", "axis", "y");
        m.set(10, 1, 13, "hay_block", "axis", "z");
        m.set(22, 0, 12, "barrel", "facing", "up");
        m.set(22, 0, 13, "barrel", "facing", "up");
        coach(13, 6);
        // Under the roof: pallets in rows, a chest to each room.
        for (int z : new int[]{-6, -2, 3, 12, 16}) {
            bed(2, 10, z, "east", "brown");
            if (z != 3) bed(5, 10, z, "east", "gray");
            m.set(4, 10, z, "barrel", "facing", "up");
            m.set(4, 11, z, "candle", "candles", "2", "lit", "true");
        }
        for (int z : new int[]{-4, 14}) m.set(7, 10, z, "chest", "facing", "west");
        for (int x = 12; x <= 15; x++) m.set(x, 10, -6, x % 2 == 0 ? "white_wool" : "yellow_wool");
        for (int x = 12; x <= 14; x++) m.slab(x, 11, -6, "spruce_slab", false);
        casks(16, 19, 10, -2, -2);
        m.set(18, 10, -6, "chest", "facing", "south");
    }

    /** A coach stood in the yard with its pole down: something to hide behind. (x, z) is its hind wheel on the north side. */
    private void coach(int x, int z) {
        for (int w : new int[]{x, x + 4}) for (int k : new int[]{z, z + 2}) m.set(w, 0, k, "stripped_dark_oak_log", "axis", "z");
        for (int i = 0; i <= 4; i++) for (int k = 0; k <= 2; k++) m.slab(x + i, 1, z + k, "dark_oak_slab", false);
        for (int i = 1; i <= 3; i++) for (int k = 0; k <= 2; k++) {
            boolean corner = i != 2 && k != 1, door = i == 2 && k != 1;
            if (i == 2 && k == 1) {
                m.slab(x + i, 1, z + k, "dark_oak_slab", true);
                m.set(x + i, 2, z + k, "red_carpet");
            } else {
                m.set(x + i, 1, z + k, door ? "mangrove_planks" : "red_terracotta");
                m.set(x + i, 2, z + k, corner ? "red_terracotta" : "glass_pane");
            }
            m.slab(x + i, 3, z + k, "dark_oak_slab", false);
        }
        // The driver's box in front, trunks strapped on behind.
        for (int k = 0; k <= 2; k++) m.stairs(x + 4, 1, z + k, "dark_oak_stairs", "west", false);
        for (int k = 0; k <= 2; k++) m.set(x, 1, z + k, "barrel", "facing", "west");
        for (int i = 5; i <= 6; i++) m.set(x + i, 0, z + 1, "spruce_log", "axis", "x");
        m.set(x + 4, 0, z + 1, "spruce_log", "axis", "x");
    }
}
