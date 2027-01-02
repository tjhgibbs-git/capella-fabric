package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/**
 * A merchant's townhouse, a cottage and a farmhouse, each with or without a wing into the garden. All three are built round
 * their fires: a stack on the end wall of the townhouse, and one in the middle of the other two with a hearth to each side.
 */
final class FamilyHouses extends Houses {
    private static final String PLASTER = "calcite";
    private static final int[] BOTH = {-1, 1};

    FamilyHouses(BuildingParams params) {
        super(params);
    }

    @Override
    void raise(Params.BuildingType type) {
        switch (type) {
            case TOWNHOUSE -> townhouse();
            case COTTAGE -> cottage();
            case FARMHOUSE -> farmhouse();
            default -> throw new IllegalArgumentException("Expected a house");
        }
    }

    // ------------------------------------------------------------------ garden wing

    private int wingLeft, wingRight, wingEnd;

    /** An offset garden wing, or a broad reception room with twin glazed bays, off the south wall. */
    private void wingFrame(int wallZ, int centre, int mainCentreZ, int plate, String wall, String roofWood, String gable) {
        if (layout == Params.HouseLayout.ORIGINAL) return;
        boolean manor = layout == Params.HouseLayout.MANOR;
        int radius = manor ? 4 : 3;
        wingLeft = centre - radius;
        wingRight = centre + radius;
        wingEnd = wallZ + (manor ? 6 : 10);
        room(wingLeft, wingRight, wallZ, wingEnd, -1, plate, wall);
        roof(wingLeft, wingRight, mainCentreZ, wingEnd, plate, false,
                manor ? Params.HouseRoof.HIP : Params.HouseRoof.GABLE, roofWood, gable, false);
        if (manor) for (int bay : new int[]{centre - 2, centre + 2}) {
            rooms.add(new int[]{bay - 1, bay + 1, wingEnd, wingEnd + 2, -1, plate});
            roof(bay - 1, bay + 1, wingEnd + 1, wingEnd + 2, plate, false, Params.HouseRoof.HIP, roofWood, gable, false);
        }
    }

    /** The wing's openings; without a wing, a garden door where it would have joined. */
    private void wingDetails(int wallZ, int centre, int plate, String wall) {
        if (layout == Params.HouseLayout.ORIGINAL) {
            door(centre, wallZ, "south");
            return;
        }
        boolean manor = layout == Params.HouseLayout.MANOR;
        for (int x = centre - 1; x <= centre + 1; x++)
            for (int y = 0; y < plate; y++) m.clear(x, y, wallZ);
        for (int x : new int[]{centre - 2, centre + 2}) box(x, x, 0, plate - 1, wallZ, wallZ, POST);
        if (manor) {
            window(wingLeft, 1, wallZ + 2, "west", 3, 2);
            window(wingRight, 1, wallZ + 2, "east", 3, 2);
            for (int bay : new int[]{centre - 2, centre + 2}) {
                for (int x = bay - 1; x <= bay + 1; x++) {
                    for (int y = 0; y < plate; y++) m.clear(x, y, wingEnd);
                    for (int z = wingEnd + 1; z <= wingEnd + 2; z++) {
                        m.set(x, -1, z, FLOOR);
                        boolean rim = x != bay || z == wingEnd + 2;
                        if (!rim) continue;
                        boolean corner = x != bay && z == wingEnd + 2;
                        m.set(x, 0, z, corner ? POST : wall);
                        box(x, x, 1, plate - 1, z, z, corner ? POST : "glass_pane");
                        m.set(x, plate, z, POST, "axis", z == wingEnd + 2 ? "x" : "z");
                    }
                }
            }
        } else {
            box(wingLeft, wingLeft, 0, plate - 1, wallZ + 5, wallZ + 5, POST);
            box(wingRight, wingRight, 0, plate - 1, wallZ + 5, wallZ + 5, POST);
            for (int z : new int[]{wallZ + 2, wallZ + 7}) {
                window(wingLeft, 1, z, "west", 2, 2);
                window(wingRight, 1, z, "east", 2, 2);
            }
            window(centre - 2, 1, wingEnd, "south", 1, 2);
            window(centre + 2, 1, wingEnd, "south", 1, 2);
            light(centre, plate + 2, wingEnd, "south", 1, 1);
        }
        door(centre, wingEnd, "south");
        // Tie beams, and a lamp over each.
        for (int z : manor ? new int[]{wallZ + 3} : new int[]{wallZ + 3, wallZ + 7}) {
            box(wingLeft + 1, wingRight - 1, plate, plate, z, z, POST, "axis", "x");
            hangingLantern(centre, plate - 1, z);
        }
    }

    /** The room with the bays: seats in both of them, and two settles on a carpet to face each other. */
    private void sittingRoom(int wallZ, int centre, String dye, String wood) {
        for (int s : BOTH) {
            m.stairs(centre + 2 * s, 0, wingEnd + 1, wood + "_stairs", "south", false);
            for (int z = wallZ + 2; z <= wallZ + 4; z++) m.stairs(centre + 3 * s, 0, z, wood + "_stairs", s < 0 ? "west" : "east", false);
            m.set(centre + 3 * s, 0, wallZ + 1, "bookshelf");
            m.set(centre + 3 * s, 1, wallZ + 1, s < 0 ? "bookshelf" : "decorated_pot");
            m.slab(centre + 2 * s, 0, wallZ + 3, wood + "_slab", true);
        }
        m.set(centre - 2, 1, wallZ + 3, "candle", "candles", "3", "lit", "true");
        box(centre - 1, centre + 1, 0, 0, wallZ + 3, wallZ + 5, dye + "_carpet");
    }

    /** Bolts of cloth and casks in two rows down the merchant's warehouse, a desk by the door to check them off. */
    private void warehouse(int wallZ, int centre) {
        String[] cloth = {"red_wool", "white_wool", "blue_wool", "brown_wool", "yellow_wool"};
        for (int i = 0; i < 4; i++) {
            int z = wallZ + 1 + i;
            m.set(centre - 2, 0, z, cloth[i]);
            if (i != 2) m.set(centre - 2, 1, z, cloth[i + 1]);
            m.slab(centre - 2, i == 2 ? 1 : 2, z, "spruce_slab", false);
        }
        casks(centre + 2, centre + 2, 0, wallZ + 1, wallZ + 4);
        for (int z = wallZ + 6; z <= wallZ + 7; z++) m.set(centre + 2, 0, z, FLOOR);
        m.slab(centre + 2, 1, wallZ + 6, "spruce_slab", false);
        m.set(centre - 2, 0, wallZ + 7, "lectern", "facing", "east");
        m.slab(centre - 2, 0, wallZ + 8, "spruce_slab", true);
        m.set(centre - 2, 1, wallZ + 8, "candle", "candles", "3", "lit", "true");
        m.set(centre + 2, 0, wallZ + 9, "chest", "facing", "west");
    }

    /** Looms in the light of the windows, and the wool for them. */
    private void weaving(int wallZ, int centre) {
        for (int z : new int[]{wallZ + 2, wallZ + 7}) {
            m.set(centre - 2, 0, z, "loom", "facing", "east");
            m.stairs(centre - 2, 0, z + 1, "spruce_stairs", "south", false);
        }
        m.set(centre + 2, 0, wallZ + 1, "white_wool");
        m.set(centre + 2, 1, wallZ + 1, "white_wool");
        m.set(centre + 2, 0, wallZ + 2, "green_wool");
        for (int z = wallZ + 6; z <= wallZ + 8; z++) m.slab(centre + 2, 0, z, "spruce_slab", true);
        m.set(centre + 2, 1, wallZ + 6, "green_carpet");
        m.set(centre + 2, 1, wallZ + 7, "white_carpet");
        m.set(centre + 2, 1, wallZ + 8, "candle", "candles", "3", "lit", "true");
        m.set(centre - 2, 0, wallZ + 5, "barrel", "facing", "up");
        m.set(centre + 2, 0, wallZ + 4, "chest", "facing", "west");
    }

    /** Setting pans on a stone bench down one side, butter and cheese on shelves down the other. */
    private void dairy(int wallZ, int centre) {
        for (int z = wallZ + 1; z <= wallZ + 4; z++) m.slab(centre - 2, 0, z, "smooth_stone_slab", true);
        for (int z = wallZ + 6; z <= wallZ + 8; z++) {
            if (z == wallZ + 7) m.set(centre - 2, 0, z, "cauldron");
            else m.set(centre - 2, 0, z, "barrel", "facing", "up");
        }
        for (int z = wallZ + 1; z <= wallZ + 4; z++) m.set(centre + 2, 0, z, "barrel", "facing", "west");
        for (int z : new int[]{wallZ + 1, wallZ + 4}) m.slab(centre + 2, 1, z, "smooth_sandstone_slab", false);
        m.slab(centre + 2, 0, wallZ + 7, "spruce_slab", true);
        m.set(centre + 2, 1, wallZ + 7, "decorated_pot");
        m.slab(centre + 2, 0, wallZ + 8, "spruce_slab", true);
    }

    // ------------------------------------------------------------------ townhouse

    /**
     * Stone shop storey; a timber-framed chamber floor jettied over the street on carved brackets; a slate roof with the gable
     * to the street and the apprentices' garret in it. Posts stand on a four-block grid so every window sits centred in its
     * bay, above the shop window below it. Shop and solar are to the street, kitchen and bedchamber to the fire behind.
     */
    private void townhouse() {
        room(0, 14, -2, 6, -1, 3, "stone_bricks");
        room(-1, 14, -2, 6, 4, 9, PLASTER);
        Roof main = roof(-1, 14, -2, 6, 9, true, mainRoof, "deepslate_tile", PLASTER, true);
        wingFrame(6, 7, 2, 3, "stone_bricks", "deepslate_tile", "stone_bricks");
        for (int x : new int[]{4, 9})
            for (int z : new int[]{-2, 6}) box(x, x, 5, 8, z, z, POST);
        for (int z : new int[]{1, 3}) box(-1, -1, 5, 8, z, z, POST);
        breast(BRICK, 15, 2, "east", 5, main.top(5, 2) + 2, 1, false);
        hearth(BRICK, 14, 5, 2, "east");
        // Partitions on the post line, below and above, with a door each.
        screen(9, 9, 0, 3, -1, 5, PLASTER);
        screen(9, 9, 5, 8, -1, 5, PLASTER);
        for (int y : new int[]{0, 5}) for (int z : new int[]{-1, 1}) box(9, 9, y, y + 3, z, z, POST);
        way(9, 0, 0, "west");
        way(9, 5, 0, "west");
        raiseRoofs();

        loftFloor(0, 13, 9, -1, 5);
        steps(3, -1, "east", 0, 4, true);
        steps(8, 4, "north", 5, 4, false);

        for (int z : new int[]{-2, 1, 3, 6}) m.stairs(-1, 3, z, "dark_oak_stairs", "east", true);
        wingDetails(6, 7, 3, "stone_bricks");
        for (int x : new int[]{1, 6, 11}) {
            window(x, 6, 6, "south", 2, 2);
            window(x, 6, -2, "north", 2, 2);
            if (x != 6) window(x, 1, 6, "south", 2, 2);
        }
        window(1, 1, -2, "north", 2, 2);
        window(11, 1, -2, "north", 2, 2);
        for (int z : new int[]{-1, 4}) window(-1, 6, z, "west", 2, 2);
        for (int y : new int[]{1, 6}) for (int z : new int[]{-1, 5}) window(14, y, z, "east", 1, 2);
        if (mainRoof != Params.HouseRoof.HIP) {
            for (int z : new int[]{1, 3}) {
                light(-1, 11, z, "west", 1, 2);
                light(14, 11, z, "east", 1, 2);
            }
            // The collar of the front truss breaks up a tall gable.
            if (mainRoof == Params.HouseRoof.STEEP) for (int z = 1; z <= 3; z++) m.set(-1, 13, z, POST, "axis", "z");
        }
        window(0, 1, 2, "west", 4, 2);
        door(0, 0, "west");
        hangingLantern(-1, 3, -1);
        for (int x : new int[]{4, 11}) {
            lamp(x, 0, 3);
            lamp(x, 5, 2);
            lamp(x, 10, 2);
        }
        if (!furnished) return;

        // The shop: a draper's. Cloth laid out in the window and shelved behind the counter.
        String[] dyes = {"red", "blue", "yellow"};
        for (int i = 0; i < 3; i++) {
            m.slab(1, 0, 3 + i, "dark_oak_slab", true);
            m.set(1, 1, 3 + i, dyes[i] + "_carpet");
            m.slab(3, 0, 3 + i, "dark_oak_slab", true);
        }
        m.set(3, 1, 5, "candle", "candles", "2", "lit", "true");
        m.set(5, 0, 5, "barrel", "facing", "north");
        m.set(5, 1, 5, "white_wool");
        m.slab(5, 2, 5, "dark_oak_slab", false);
        m.set(4, 0, 5, "red_wool");
        m.set(4, 1, 5, "blue_wool");
        m.slab(4, 2, 5, "dark_oak_slab", false);
        // Kitchen.
        table(10, 0, 4, 2);
        m.set(13, 0, 5, "smoker", "facing", "north");
        m.set(13, 0, -1, "barrel", "facing", "up");
        m.set(12, 0, -1, "cauldron");
        m.set(13, 1, -1, "decorated_pot");
        // Solar: the best table, by the street windows.
        table(2, 5, 3, 3);
        m.set(3, 6, 3, "candle", "candles", "4", "lit", "true");
        box(0, 0, 5, 5, 1, 4, "red_carpet");
        m.set(0, 5, 5, "bookshelf");
        m.set(0, 6, 5, "bookshelf");
        m.set(7, 5, 5, "chest", "facing", "north");
        m.set(0, 5, -1, "lectern", "facing", "east");
        // The merchant's own chamber.
        bed(12, 5, 5, "east", "red");
        m.set(11, 5, 5, "chest", "facing", "north");
        box(11, 12, 5, 5, 1, 3, "red_carpet");
        m.set(13, 5, -1, "bookshelf");
        m.set(12, 5, -1, "bookshelf");
        m.set(12, 6, -1, "candle", "candles", "3", "lit", "true");
        // Apprentices under the slates to the street, stock to the yard.
        bed(1, 10, 1, "east", "brown");
        bed(1, 10, 3, "east", "brown");
        m.set(3, 10, 2, "barrel", "facing", "up");
        m.set(3, 11, 2, "candle", "candles", "2", "lit", "true");
        casks(12, 13, 10, 0, 1);
        m.set(11, 10, 4, "white_wool");
        m.set(12, 10, 4, "white_wool");
        m.set(13, 10, 4, "brown_wool");
        m.slab(12, 11, 4, "spruce_slab", false);
        switch (layout) {
            case REAR_ELL -> warehouse(6, 7);
            case MANOR -> sittingRoom(6, 7, "red", "dark_oak");
            default -> {
            }
        }
    }

    // ------------------------------------------------------------------ cottage

    /**
     * A limewashed cottage on a rubble footing with shuttered windows and a gabled porch over the west door. The stack stands
     * in the middle: the hall before its fire is open to the thatch, with a bedchamber behind and a loft over that.
     */
    private void cottage() {
        shutters = true;
        String thatch = "bamboo_mosaic";
        room(0, 10, -4, 4, -1, 3, PLASTER);
        masonry(FIELDSTONE, 0, 10, -4, 4, 0, 0);
        Roof main = roof(0, 10, -4, 4, 3, true, mainRoof, thatch, PLASTER, true);
        Roof porch = new Roof(-3, 0, -2, 2, 2, true, Params.HouseRoof.GABLE, thatch, FLOOR, true, false);
        roofs.add(porch);
        wingFrame(4, 5, 0, 3, PLASTER, thatch, PLASTER);
        flue(BRICK, 5, 6, -1, 1, main.top(5, 0) + 2);
        hearth(BRICK, 5, 0, 0, "east");
        raiseRoofs();

        loftFloor(5, 9, 3, -3, 3);
        // Open along the middle of the gable: its lights reach the chamber, and there is height for a broad door below.
        box(9, 9, 3, 3, -1, 1, "air");
        for (int z = -1; z <= 1; z++) rail(8, 4, z, "west");
        // The chamber's boarded walls: one by the ladder, one with the door, off the way through to the garden.
        screen(5, 5, 0, 2, -3, -2, FLOOR);
        screen(7, 7, 0, 2, 2, 3, FLOOR);
        way(7, 0, 2, "west");
        for (int y = 0; y <= 3; y++) m.set(4, y, -2, "ladder", "facing", "west");
        for (int z : new int[]{-3, 2, 3}) rail(5, 4, z, "east");

        porch(porch, "stripped_spruce_log", FLOOR, "cobblestone");
        door(0, 0, "west");
        for (int x : new int[]{1, 8}) window(x, 1, 4, "south", 2, 2);
        for (int x : new int[]{2, 7}) window(x, 1, -4, "north", 2, 2);
        for (int z : new int[]{-2, 2}) window(0, 1, z, "west", 1, 2);
        window(10, 1, -1, "east", 3, 2);
        if (mainRoof != Params.HouseRoof.HIP) for (int z : BOTH) light(10, 5, z, "east", 1, 1);
        wingDetails(4, 5, 3, PLASTER);
        if (layout != Params.HouseLayout.ORIGINAL) masonryFoot(4);
        // A tie beam across the hall, and a lamp on it.
        box(2, 2, 3, 3, -3, 3, POST, "axis", "z");
        hangingLantern(2, 2, 1);
        lamp(8, 0, 0);
        lamp(7, 4, 0);
        for (int z : new int[]{-2, 2}) for (int x = -2; x <= -1; x++) m.stairs(x, 0, z, "spruce_stairs", Mason.dir(0, z), false);
        if (!furnished) return;

        table(2, 0, 2, 2);
        m.set(2, 1, 2, "candle", "candles", "3", "lit", "true");
        box(2, 3, 0, 0, -1, 0, "green_carpet");
        m.set(1, 0, -3, "crafting_table");
        m.set(1, 1, -3, "decorated_pot");
        m.set(2, 0, -3, "barrel", "facing", "up");
        m.set(3, 0, -3, "smoker", "facing", "south");
        bed(8, 0, -3, "east", "green");
        m.set(7, 0, -3, "barrel", "facing", "up");
        m.set(7, 1, -3, "candle", "candles", "2", "lit", "true");
        m.set(9, 0, 3, "chest", "facing", "west");
        m.set(8, 0, 3, "bookshelf");
        box(8, 8, 0, 0, -2, 1, "green_carpet");
        // Children in the loft, one each side of the stack.
        for (int z : new int[]{-2, 2}) bed(8, 4, z, "east", "yellow");
        switch (layout) {
            case REAR_ELL -> weaving(4, 5);
            case MANOR -> sittingRoom(4, 5, "green", "spruce");
            default -> {
            }
        }
    }

    /** Carries a rubble footing round the wing. */
    private void masonryFoot(int wallZ) {
        for (int x = wingLeft; x <= wingRight; x++) for (int z = wallZ + 1; z <= wingEnd; z++)
            if ((x == wingLeft || x == wingRight || z == wingEnd) && m.is(x, 0, z, "minecraft:" + PLASTER)) lay(FIELDSTONE, x, 0, z);
    }

    // ------------------------------------------------------------------ farmhouse

    /**
     * A boarded farmhouse of two to four storeys: a long veranda on the street face, a gabled dormer in the roof over the
     * door, and a lower stone kitchen wing behind with its own stack and yard door. Storeys are five blocks apart. The stairs
     * rise over one another at the north end, a passage runs along the back, and the stack stands between the rooms.
     */
    private void farmhouse() {
        String wall = switch (cladding) {
            case PALE_OAK -> "pale_oak_planks";
            case BRICK -> "bricks";
            case SPRUCE -> "spruce_planks";
            case BIRCH -> "birch_planks";
        };
        trapdoor = "dark_oak_trapdoor";
        int plate = 5 * storeys - 2, top = storeys - 1;
        for (int k = 0; k < storeys; k++) room(0, 10, -8, 8, 5 * k - 1, 5 * k + 3, wall);
        Roof main = roof(0, 10, -8, 8, plate, false, mainRoof, "dark_oak", wall, false);
        dormerRoof(main, 0, 5, 0);
        room(10, 17, 0, 6, -1, 3, "cobblestone");
        for (int x = 11; x <= 17; x++) for (int z = 0; z <= 6; z++) if (x == 17 || z == 0 || z == 6)
            for (int y = 0; y <= 2; y++) lay(FIELDSTONE, x, y, z);
        masonry(FIELDSTONE, 0, 10, -8, 8, 0, 0);
        roof(5, 17, 0, 6, 3, true, Params.HouseRoof.GABLE, "dark_oak", wall, false);
        wingFrame(8, 5, 0, 3, wall, "dark_oak", wall);
        breast(FIELDSTONE, 14, 7, "south", 2, 9, 1, false);
        flue(BRICK, 4, 6, 1, 3, main.top(5, 0) + 2);
        hearth(BRICK, 5, 0, 1, "south");
        hearth(BRICK, 5, 0, 3, "north");
        for (int k = 0; k < storeys; k++) {
            int y = 5 * k, lid = k == top ? y + 2 : y + 3;
            for (int z : new int[]{-4, 4})
                for (int x : new int[]{0, 10}) box(x, x, Math.max(y, 1), y + 2, z, z, POST);
            if (k == 0) {
                // Hall and dining room, back to back at the stack, with a broad way past it.
                screen(1, 3, 0, 3, 1, 1, wall);
                box(7, 7, 0, 3, 1, 1, POST);
                continue;
            }
            hearth(BRICK, 5, y, 1, "south");
            hearth(BRICK, 5, y, 3, "north");
            // The stairs are shut off, a passage runs down the back, and the rooms open off it.
            screen(1, 7, y, lid, -4, -4, wall);
            screen(7, 7, y, lid, -3, 7, wall);
            for (int z : new int[]{-4, 1}) box(7, 7, y, lid, z, z, POST);
            way(7, y, -2, "east");
            way(7, y, 5, "east");
            // The second floor is one long workroom round the stack.
            if (k != 2) screen(1, 3, y, lid, 1, 1, wall);
        }
        raiseRoofs();

        loftFloor(1, 9, plate, -7, 7);
        for (int k = 0; k < top; k++) steps(2, -7, "east", 5 * k, 4, k == 0);
        steps(8, 3, "north", 5 * top, 3, false);
        dormer(main, 0, 5, 0, wall);

        // Veranda along the street face, with a bench under each pair of windows.
        box(-3, -1, -1, -1, -7, 7, FLOOR);
        for (int z = -7; z <= 7; z++) {
            m.stairs(-1, 4, z, "dark_oak_stairs", "east", false);
            m.stairs(-2, 3, z, "dark_oak_stairs", "east", false);
            m.slab(-3, 3, z, "dark_oak_slab", false);
        }
        for (int z : new int[]{-7, -2, 2, 7}) box(-3, -3, 0, 2, z, z, POST);
        hangingLantern(-2, 2, -1);
        hangingLantern(-2, 2, 1);

        for (int k = 0; k < storeys; k++) {
            int y = 5 * k + 1;
            for (int z : new int[]{-6, -3, 2, 5}) {
                window(0, y, z, "west", 2, 2);
                window(10, y, z, "east", 2, 2);
            }
            if (k > 0) window(4, y, 8, "south", 3, 2);
            lamp(8, y - 1, -5);
            lamp(k == 0 ? 8 : 9, y - 1, 6);
            lamp(3, y - 1, -2);
            lamp(3, y - 1, 4);
        }
        for (int k = 0; k < storeys; k++) for (int x : new int[]{1, 8}) window(x, 5 * k + 1, -8, "north", 2, 2);
        window(11, 1, 6, "south", 1, 2);
        window(13, 1, 0, "north", 3, 2);
        light(17, 5, 3, "east", 1, 1);
        wingDetails(8, 5, 3, wall);
        door(0, 0, "west");
        door(10, 3, "east");
        door(17, 3, "east");
        lamp(13, 0, 3);
        lamp(5, plate + 1, -5);
        lamp(5, plate + 1, 5);
        if (furnished) furnishFarm(plate);
    }

    private void furnishFarm(int plate) {
        for (int z : new int[]{-5, -4, 4, 5}) m.stairs(-1, 0, z, "dark_oak_stairs", "east", false);
        m.set(-1, 0, 7, "barrel", "facing", "up");
        // Hall: settles drawn up to the fire, a dresser under the windows.
        box(4, 6, 0, 0, -2, -1, "cyan_carpet");
        m.stairs(3, 0, -2, "dark_oak_stairs", "west", false);
        m.stairs(3, 0, -1, "dark_oak_stairs", "west", false);
        m.stairs(7, 0, -2, "dark_oak_stairs", "east", false);
        m.stairs(7, 0, -1, "dark_oak_stairs", "east", false);
        m.set(1, 0, -4, "bookshelf");
        m.set(1, 1, -4, "decorated_pot");
        for (int z = -4; z <= -2; z++) m.slab(9, 0, z, "dark_oak_slab", true);
        m.set(9, 1, -3, "candle", "candles", "3", "lit", "true");
        m.set(9, 0, -7, "barrel", "facing", "up");
        // Dining room, clear of the ways to kitchen and garden.
        for (int z = 4; z <= 6; z++) {
            m.slab(2, 0, z, "dark_oak_slab", true);
            m.stairs(1, 0, z, "dark_oak_stairs", "west", false);
            m.stairs(3, 0, z, "dark_oak_stairs", "east", false);
        }
        m.set(2, 1, 5, "candle", "candles", "4", "lit", "true");
        m.set(9, 0, 7, "bookshelf");
        m.set(9, 1, 7, "decorated_pot");
        // Kitchen.
        m.set(11, 0, 5, "barrel", "facing", "up");
        m.set(12, 0, 5, "smoker", "facing", "north");
        m.set(16, 0, 5, "cauldron");
        m.set(16, 0, 1, "barrel", "facing", "up");
        for (int x = 12; x <= 15; x++) m.set(x, 0, 1, x == 14 ? "crafting_table" : "barrel", x == 14 ? new String[0] : new String[]{"facing", "south"});
        m.set(12, 1, 1, "decorated_pot");
        String[] dyes = {"yellow", "blue", "white", "orange", "light_blue", "lime"};
        for (int k = 1; k < storeys; k++) {
            int y = 5 * k;
            m.set(9, y, -7, "barrel", "facing", "up");
            m.set(9, y, 7, "chest", "facing", "north");
            if (k == 2) {
                workroom(y);
                continue;
            }
            bed(2, y, -3, "west", dyes[2 * k - 2]);
            m.set(3, y, -3, "chest", "facing", "south");
            m.set(1, y, 0, "bookshelf");
            m.set(1, y + 1, 0, "candle", "candles", "2", "lit", "true");
            box(3, 5, y, y, -1, -1, dyes[2 * k - 2] + "_carpet");
            for (int z : k == 3 ? new int[]{3, 5, 7} : new int[]{6}) bed(2, y, z, "west", dyes[2 * k - 1]);
            m.set(1, y, k == 3 ? 6 : 7, "barrel", "facing", "up");
            m.set(1, y + 1, k == 3 ? 6 : 7, "candle", "candles", "2", "lit", "true");
            box(4, 6, y, y, 4, 5, dyes[2 * k - 1] + "_carpet");
            m.set(6, y, 7, "chest", "facing", "north");
            if (k == 1) m.stairs(3, y, 4, "dark_oak_stairs", "west", false);
        }
        // Under the roof: apples, sacks and trunks, and a seat in the dormer.
        int y = plate + 1;
        m.slab(2, y, 0, "dark_oak_slab", true);
        m.stairs(3, y, 0, "dark_oak_stairs", "east", false);
        m.set(2, y + 1, 0, "candle", "candles", "3", "lit", "true");
        casks(3, 4, y, 5, 5);
        m.set(6, y, 5, "packed_mud");
        m.set(7, y, 5, "packed_mud");
        m.slab(7, y + 1, 5, "mud_brick_slab", false);
        m.set(3, y, -5, "chest", "facing", "south");
        m.set(4, y, -5, "hay_block", "axis", "x");
        m.set(7, y, -5, "barrel", "facing", "up");
        switch (layout) {
            case REAR_ELL -> dairy(8, 5);
            case MANOR -> sittingRoom(8, 5, "cyan", "dark_oak");
            default -> {
            }
        }
    }

    /** Spinning and weaving for the household, on a floor of its own in the taller houses. */
    private void workroom(int y) {
        for (int z : new int[]{-3, 3, 6}) {
            m.set(1, y, z, "loom", "facing", "east");
            m.stairs(2, y, z, "dark_oak_stairs", "east", false);
        }
        m.set(4, y, 7, "white_wool");
        m.set(5, y, 7, "white_wool");
        m.set(5, y + 1, 7, "brown_wool");
        m.set(6, y, -3, "barrel", "facing", "up");
        for (int z = 4; z <= 5; z++) m.slab(4, y, z, "dark_oak_slab", true);
        m.set(4, y + 1, 4, "red_carpet");
        m.set(4, y + 1, 5, "candle", "candles", "3", "lit", "true");
        box(2, 5, y, y, -1, -1, "white_carpet");
    }
}
