package io.github.tjhgibbs.capella.core.small;

import io.github.tjhgibbs.capella.core.params.BuildingParams;
import io.github.tjhgibbs.capella.core.params.Params;

/** A woodcutter's log cabin and a fisherman's cottage with its living room over the net store. */
final class SmallHouses extends Houses {
    SmallHouses(BuildingParams params) {
        super(params);
    }

    @Override
    void raise(Params.BuildingType type) {
        if (type == Params.BuildingType.CABIN) cabin();
        else fisherCottage();
    }

    /**
     * Round logs notched over one another at the corners, on a fieldstone footing. A fieldstone chimney stands against the
     * north gable, a wood store leans on the south one, a back door faces the front, and a ladder climbs to a sleeping loft under the ridge.
     */
    private void cabin() {
        shutters = true;
        String log = "stripped_spruce_log", bark = "spruce_log", roof = "dark_oak";
        int plate = 4;
        verge = "spruce";
        rooms.add(new int[]{0, 8, -7, 7, -1, plate});
        box(0, 8, -1, -1, -7, 7, FLOOR);
        for (int x = 0; x <= 8; x++)
            for (int z = -7; z <= 7; z++) {
                boolean end = x == 0 || x == 8, side = z == -7 || z == 7;
                if (!end && !side) continue;
                lay(FIELDSTONE, x, 0, z);
                // Courses run past each other by turns where two walls cross.
                for (int y = 1; y <= plate; y++) m.set(x, y, z, log, "axis", end && side ? y % 2 == 0 ? "x" : "z" : end ? "z" : "x");
            }
        for (int z : new int[]{-7, 7}) for (int x : new int[]{-1, 9}) for (int y : new int[]{2, 4}) m.set(x, y, z, log, "axis", "x");
        for (int x : new int[]{0, 8}) for (int z : new int[]{-8, 8}) for (int y : new int[]{1, 3}) m.set(x, y, z, log, "axis", "z");

        Roof main = roof(0, 8, -7, 7, plate, false, mainRoof, roof, FLOOR, false);
        Roof porch = new Roof(-3, 0, -2, 2, 3, true, Params.HouseRoof.GABLE, roof, FLOOR, true, false);
        roofs.add(porch);
        breast(FIELDSTONE, 4, -8, "north", plate, main.top(4, 0) + 2, 2, false);
        // Loft over the south end, on a beam.
        box(1, 7, 3, 3, 1, 6, FLOOR);
        box(1, 7, 3, 3, 1, 1, POST, "axis", "x");
        raiseRoofs();

        // Purlins run out under the gable to carry the boards.
        if (mainRoof != Params.HouseRoof.HIP) for (int x = 2; x <= 6; x += 2) m.setIfAir(x, main.h(x, 7) - 1, 8, bark, "axis", "z");
        porch(porch, bark, FLOOR, "spruce_planks");
        // Rails and a seat to each side, and braces to the beam.
        for (int z : new int[]{-2, 2}) {
            String out = z < 0 ? "north" : "south";
            for (int x = -2; x <= -1; x++) m.set(x, 0, z, trapdoor, "facing", out, "half", "bottom", "open", "true");
            m.stairs(-1, 0, z / 2, "spruce_stairs", "east", false);
            m.stairs(-3, 2, z / 2, roof + "_stairs", out, true);
        }
        door(0, 0, "west");
        door(8, 0, "east");
        for (int z : new int[]{-5, 4}) {
            window(0, 1, z, "west", 2, 2);
            window(8, 1, z, "east", 2, 2);
        }
        if (mainRoof != Params.HouseRoof.HIP) light(3, 6, 7, "south", 3, 1);

        // Wood store: split logs, ends outward, under a lean-to.
        for (int x = 1; x <= 7; x++) {
            m.stairs(x, 3, 8, roof + "_stairs", "north", false);
            m.slab(x, 2, 9, roof + "_slab", true);
            if (x == 1 || x == 7) box(x, x, 0, 1, 9, 9, bark);
            if (x < 7) for (int y = 0; y <= (x == 5 ? 1 : x == 6 ? 0 : 2); y++) m.set(x, y, 8, x == 3 && y == 1 || x == 5 && y == 0 ? "birch_log" : bark, "axis", "z");
        }
        // Chopping block, a billet split beside it, more wood in the dry by the back door and a butt for the rain.
        m.set(3, 0, 11, bark, "axis", "y");
        m.slab(4, 0, 11, "spruce_slab", false);
        box(9, 9, 0, 1, 2, 2, bark, "axis", "x");
        m.set(9, 0, -2, "barrel", "facing", "up");
        new HouseTrim(this, "cobblestone", "cobblestone_stairs", roof).plinth(0, 8, -7, 7, (x, z) -> Math.abs(z) > 2);

        box(1, 1, 0, 2, 1, 1, "stripped_spruce_log");
        for (int y = 0; y <= 3; y++) m.set(1, y, 0, "ladder", "facing", "north");
        for (int x = 2; x <= 7; x++) m.set(x, 4, 1, trapdoor, "facing", "south", "half", "bottom", "open", "true");
        hangingLantern(4, 2, 4);
        lamp(4, 4, 4);
        // A lantern on a chain from the ridge.
        for (int y = main.top(4, -3) - 1; y > 3; y--) if (m.air(4, y, -3)) m.set(4, y, -3, "iron_chain", "axis", "y");
        hangingLantern(4, 3, -3);
        if (furnished) {
            box(3, 5, 0, 0, -4, -3, "brown_carpet");
            m.stairs(2, 0, -4, "spruce_stairs", "west", false);
            m.set(7, 0, -6, "crafting_table");
            m.set(7, 1, -6, "lantern");
            m.set(1, 0, -6, "barrel", "facing", "up");
            // Logs for the fire, and the bench where tools are ground and handles cut.
            m.set(2, 0, -6, bark, "axis", "z");
            m.set(2, 1, -6, "birch_log", "axis", "z");
            m.slab(7, 0, -4, "spruce_slab", true);
            m.set(7, 1, -4, "candle", "candles", "2", "lit", "true");
            m.slab(7, 0, -3, "spruce_slab", true);
            m.set(7, 0, -2, "grindstone", "face", "floor", "facing", "west");
            m.stairs(6, 0, -2, "spruce_stairs", "west", false);
            m.stairs(1, 0, -3, "spruce_stairs", "west", false);
            m.set(1, 0, 3, "chest", "facing", "east");
            m.set(1, 0, 4, "barrel", "facing", "up");
            table(4, 0, 5, 2);
            m.set(7, 0, 6, "barrel", "facing", "up");
            m.set(7, 0, 2, "bookshelf");
            bed(4, 4, 3, "brown");
            bed(4, 4, 5, "green");
            m.set(3, 4, 4, "barrel", "facing", "up");
            m.set(3, 5, 4, "lantern");
        }
    }

    /**
     * The keeper's house beside a lighthouse: a parlour and kitchen with a loft over them to sleep in, running south from the tower's mass at {@code z0} to
     * its own hearth at {@code z1}, {@code cx} on its ridge. The tower is built through its north end afterwards.
     */
    static Mason keepersHouse(BuildingParams params, int cx, int z0, int z1, String wall, String slate) {
        SmallHouses h = new SmallHouses(params);
        int a = cx - 4, b = cx + 4, plate = 4;
        h.trapdoor = "dark_oak_trapdoor";
        h.shutters = true;
        h.room(a, b, z0, z1, -1, plate, wall);
        h.masonry(FIELDSTONE, a, b, z0, z1, 0, 0);
        for (int x : new int[]{a, b}) h.box(x, x, 1, plate - 1, z1, z1, wall);
        Roof main = h.roof(a, b, z0, z1, plate, false, Params.HouseRoof.GABLE, slate, wall, false);
        h.breast(FIELDSTONE, cx, z1 + 1, "south", plate, main.top(cx, z1) + 2, 2, false);
        h.dormerRoof(main, a, cx, z1 - 5);
        h.raiseRoofs();
        h.dormer(main, a, cx, z1 - 5, wall);
        for (int z : new int[]{z1 - 8, z1 - 3}) h.window(a, 1, z, "west", 2, 2);
        h.window(b, 1, z1 - 3, "east", 2, 2);
        h.door(b, z1 - 7, "east");
        for (int z : new int[]{z1 - 6, z1 - 2}) {
            h.box(a + 1, b - 1, plate, plate, z, z, POST, "axis", "x");
            h.hangingLantern(cx, plate - 1, z);
        }
        h.hangingLantern(cx + 1, plate - 1, z1 - 10);
        // The stair stands across the room, and parts a hall by the tower from the parlour.
        h.loftFloor(a + 1, b - 1, plate, z0 + 1, z1 - 1);
        h.steps(a + 1, z1 - 8, "east", 0, plate, false);
        for (int x : new int[]{cx - 2, cx + 2}) h.light(x, plate + 1, z1, "south", 1, 2);
        h.lamp(cx, plate + 1, z1 - 4);
        if (h.furnished) {
            h.box(cx - 1, cx + 1, 0, 0, z1 - 3, z1 - 2, "red_carpet");
            h.m.stairs(cx - 2, 0, z1 - 3, "spruce_stairs", "west", false);
            h.m.stairs(cx + 2, 0, z1 - 3, "spruce_stairs", "east", false);
            h.table(a + 1, 0, z1 - 5, 1);
            h.m.set(b - 1, 0, z1 - 1, "bookshelf");
            h.m.set(b - 1, 1, z1 - 1, "lantern");
            h.m.set(b - 1, 0, z1 - 4, "barrel", "facing", "west");
            h.m.set(b - 1, 0, z1 - 5, "cauldron");
            h.m.set(a + 1, 0, z1 - 1, "crafting_table");
            h.m.set(a + 2, 0, z1 - 1, "barrel", "facing", "up");
            // Oilskins, coal and the week's stores in the hall.
            h.m.set(a + 1, 0, z1 - 9, "chest", "facing", "east");
            h.m.set(a + 1, 0, z1 - 10, "barrel", "facing", "up");
            h.bed(cx - 2, plate + 1, z1 - 2, "west", "red");
            h.bed(cx + 1, plate + 1, z1 - 2, "east", "blue");
            h.m.set(cx, plate + 1, z1 - 1, "chest", "facing", "north");
        }
        return h.m;
    }

    /**
     * Gable to the sea. Nets and barrels are kept behind rubble walls on the ground; the family lives in the limewashed
     * storey above, up a stone stair against the south side or a ladder from the store. Gear is hoisted to a loft in the gable.
     */
    private void fisherCottage() {
        shutters = true;
        trapdoor = "warped_trapdoor";
        doorWood = "warped";
        String wall = "calcite", slate = "dark_prismarine";
        HouseTrim trim = new HouseTrim(this, "stone_bricks", "cobblestone_stairs", slate);
        verge = "pale_oak";
        room(0, 10, -4, 4, -1, 3, "cobblestone");
        masonry(FIELDSTONE, 0, 10, -4, 4, 0, 3);
        room(0, 10, -4, 4, 4, 8, wall);
        // Limewash runs over the corners; only the plate shows its timber.
        for (int x : new int[]{0, 10}) for (int z : new int[]{-4, 4}) box(x, x, 5, 7, z, z, wall);
        Roof main = roof(0, 10, -4, 4, 8, true, mainRoof, slate, wall, false);
        breast(FIELDSTONE, 11, 0, "east", 5, main.top(5, 0) + 2, 2, false);
        hearth(FIELDSTONE, 10, 5, 0, "east");
        raiseRoofs();
        trim.quoins(0, 10, -4, 4, 0, 3);
        trim.course(0, 10, -4, 4, 4, "stone_bricks");
        // From the store to the living room, in the corner.
        m.clear(1, 4, -3);
        for (int y = 0; y <= 4; y++) m.set(1, y, -3, "ladder", "facing", "south");
        // The loft over the seaward half, on a beam, its ladder against the post that carries it.
        loftFloor(1, 4, 8, -3, 3);
        box(5, 5, 8, 8, -3, 3, POST, "axis", "z");
        box(5, 5, 5, 7, 2, 2, POST);
        for (int y = 5; y <= 8; y++) m.set(6, y, 2, "ladder", "facing", "east");
        for (int z = -3; z <= 3; z++) if (z != 2) rail(5, 9, z, "west");

        // The outside stair: solid rubble, a landing over a little store, and a parapet up its edge.
        for (int i = 0; i <= 4; i++) {
            int x = 2 + i;
            for (int y = 0; y < i; y++) lay(FIELDSTONE, x, y, 5);
            m.stairs(x, i, 5, "cobblestone_stairs", "east", false);
            for (int y = 0; y <= i; y++) lay(FIELDSTONE, x, y, 6);
            m.set(x, i + 1, 6, "cobblestone_wall");
        }
        for (int x = 7; x <= 10; x++)
            for (int z = 5; z <= 6; z++) {
                boolean pier = x == 7 || x == 10;
                for (int y = pier ? 0 : 4; y <= 4; y++) lay(FIELDSTONE, x, y, z);
                if (z == 6 || x == 10) m.set(x, 5, z, "cobblestone_wall");
            }
        m.stairs(8, 3, 6, "cobblestone_stairs", "west", true);
        m.stairs(9, 3, 6, "cobblestone_stairs", "east", true);
        door(8, 5, 4, "south");
        m.set(10, 6, 6, "lantern");

        door(0, 0, "west");
        // The store door in dressed stone, under a hood on two brackets.
        for (int z : new int[]{-1, 1}) box(0, 0, 0, 2, z, z, "stone_bricks");
        m.set(0, 2, 0, "stone_bricks");
        for (int z = -2; z <= 2; z++) m.stairs(-1, 3, z, slate + "_stairs", "east", false);
        for (int z : new int[]{-2, 2}) m.stairs(-1, 2, z, "dark_oak_stairs", "east", true);
        light(0, 1, -2, "west", 1, 1);
        light(0, 1, 2, "west", 1, 1);
        window(0, 6, -1, "west", 3, 2);
        for (int x : new int[]{2, 7}) {
            window(x, 6, -4, "north", 2, 2);
            window(x, 1, -4, "north", 2, 2);
        }
        // No sill or shutters here, where they would catch a head on the stair.
        light(3, 6, 4, "south", 2, 2);
        window(10, 6, -3, "east", 1, 2);
        window(10, 6, 3, "east", 1, 2);
        if (mainRoof != Params.HouseRoof.HIP) {
            // Hoist beam over the door gear is swung in by.
            door(0, 9, 0, "west");
            for (int x = -2; x <= 0; x++) m.set(x, 11, 0, POST, "axis", "x");
            m.set(-2, 10, 0, "iron_chain", "axis", "y");
            m.set(-2, 9, 0, "iron_chain", "axis", "y");
            hangingLantern(-2, 8, 0);
            // The ridge runs out in a prow to keep the rain off it.
            for (int z = -1; z <= 1; z++) {
                int y = main.top(0, z);
                if (z == 0) m.slab(-2, y, z, slate + "_slab", false);
                else m.stairs(-2, y, z, slate + "_stairs", z < 0 ? "south" : "north", false);
                if (z == 0) for (int k = 12; k < y; k++) m.set(-2, k, 0, "pale_oak_planks");
            }
        }
        for (int x : new int[]{2, 7}) trim.lintel(x, 3, -4, "north", 2);
        trim.plinth(0, 10, -4, 4, (x, z) -> z < 4);
        // The boat laid up for the winter along the north wall.
        if (furnished) YardGear.skiff(m, 2, 1, -7, "spruce");
        hangingLantern(3, 3, 0);
        hangingLantern(7, 3, 0);
        lamp(2, 5, 2);
        lamp(7, 5, 0);
        lamp(3, 9, 0);
        if (furnished) {
            // Crab pots by the door and under the landing.
            m.set(-1, 0, -3, "barrel", "facing", "up");
            m.set(-1, 0, 3, "composter");
            m.set(8, 0, 5, "barrel", "facing", "south");
            m.set(9, 0, 5, "barrel", "facing", "up");
            box(8, 9, 0, 0, -3, -3, "barrel", "facing", "up");
            m.set(8, 1, -3, "barrel", "facing", "south");
            m.set(1, 0, 3, "crafting_table");
            // Lobster pots and coiled line in the middle of the store, and the week's catch in salt.
            for (int x = 5; x <= 6; x++) m.set(x, 0, 0, "composter");
            m.set(5, 1, 0, "composter");
            m.slab(4, 0, 0, "bamboo_mosaic_slab", false);
            casks(5, 6, 0, -1, -1);
            m.set(2, 0, 3, "loom", "facing", "north");
            m.set(4, 0, -3, "barrel", "facing", "up");
            for (int x = 4; x <= 6; x++) m.slab(x, 0, 3, "spruce_slab", true);
            m.set(5, 1, 3, "lantern");
            table(2, 5, 0, 2);
            m.set(2, 6, 0, "lantern");
            m.set(9, 5, 3, "smoker", "facing", "north");
            m.set(9, 5, -3, "barrel", "facing", "up");
            bed(6, 5, -3, "cyan");
            m.set(8, 5, -3, "barrel", "facing", "up");
            m.set(8, 6, -3, "lantern");
            m.set(1, 5, 3, "bookshelf");
            m.set(3, 5, 3, "chest", "facing", "north");
            box(6, 8, 5, 5, -1, 1, "cyan_carpet");
            m.stairs(5, 5, 1, "spruce_stairs", "west", false);
            m.stairs(5, 5, -1, "spruce_stairs", "west", false);
            // Floats, coils of line and spare nets in the loft, and a bed for the boy.
            bed(2, 9, 2, "east", "light_blue");
            m.set(1, 9, 2, "barrel", "facing", "up");
            casks(3, 4, 9, -2, -2);
            m.set(2, 9, -2, "brown_wool");
            m.slab(1, 9, -2, "bamboo_mosaic_slab", false);
        }
    }
}
