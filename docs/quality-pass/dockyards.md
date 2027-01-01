# Dockyards

Slipway, great slip, boat hall, arsenal, boathouse, warehouse and granary. Pictures: `docs/images/pr-quality/dockyards/`.

| Building | What was wrong | What changed |
|---|---|---|
| Slipway, great slip | Holds and decks bare, and the great slip's hold partly pitch dark. Ribs and planks showed sawn ends. Mould loft empty under its arches | Lamps along every deck. Ballast, casks, cable and timber along the sides, pillars down the middle of broad hulls. Timber without end grain. Spars and a mast on trestles under the mould loft |
| Boat hall | The head of a wet berth was empty; the boats had trapdoor sides | A capstan at the head of berths with room for one; a proper rowing boat |
| Arsenal | Brown patches scattered over the sandstone front. Same berths and boats as the boat hall | One calm wall stone, in all the yards and stores. Capstans and boats as above |
| Boathouse | One big bare room upstairs, open to the roof | Kitchen and bedroom, and a chart room from 25 long. A loft over all of it for nets and sails, with its own stair. Bench, cable and gratings on the dock |
| Warehouse | Upper floors nearly empty and much alike; one lopsided dormer | Goods stand in the open on every floor, different on each: cutting tables and looms, sacks, casks, racks. Cargo waiting in the loggia. A treadwheel over the well and a sail laid out in the loft. Dormers only in matching pairs, so the preset has none |
| Granary | As the warehouse; three dormers unevenly spaced | As the warehouse, with a weighing beam by the cart door and casks in the upper loft. Two dormers a side, evenly set |

Looked at in game: smallest and largest slipway and warehouse, smallest boat hall, smallest and largest boathouse; every stage of the hull; one, two, three, four and six halls;
quays 1, 2, 4, 5, 6 and 9; sandstone; every preset ruined.

Tests added to `DockyardTest`: `theBoathouseIsWalkedToTheLoft` (every length, odd widths, quays 1 to 9, every roof), `everyFloorOfAStoreHoldsSomething` (and no floor repeats the one below),
`theHoldIsLitAndLoaded`. `everyLanternIsHeld` now includes the boathouse.

## Learnings
- `YardGear` has a treadwheel, capstan, weighing beam, sail and rowing boat. The first three look for room themselves and place nothing where there is none.
- `WarehouseStores.islands` puts goods in open floor with a lane all round; what it must keep clear is in `clear`.
- A rack three high in line with a door is taken for a wall by the door tool (`DoorsTest`): keep tall goods off the middle aisle.
- Houses may not contain fences (`NewHousesTest`): use trapdoors and posts.
- `run.sh test` does not compile the main code: run `run.sh compile` first, or you test the old building.

## For the docks
- `HarbourKit`, `HullLines`, `Goods` and `Tide` are unchanged. `Yard.wall` is the calm stone, if the docks want the same.

## Not done
- The hold of the great slip is only two blocks high.
- The warehouse's ground floor stays fairly open: office, stairs, side doors and loggia take most of it. The weighing beam finds no room there.
- In ruined stores the upper floors can be cut off where the stairs have fallen.
- The bedrooms of the largest boathouse are still roomy.
- Two gaps a block wide between staging and hull, and one in the lean-to, were left: they are part of the building.
- The largest arsenal (six of the broadest halls) was neither built in game nor tested. Hip, steep and gambrel boathouses were tested, not looked at.
