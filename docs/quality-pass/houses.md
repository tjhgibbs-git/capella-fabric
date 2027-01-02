# Houses

| Building | What was wrong | What changed |
|---|---|---|
| Townhouse | One thin chimney rising from nothing, an empty roof | Draper's shop, kitchen and solar below, bedchamber above, a garret up a second flight. A brick breast on the end wall serves the hearths |
| Cottage | A one-block flue, a plank screen for a bedroom, no use of the roof | A broad brick stack in the middle with the hearth facing an open hall, a boarded chamber, a ladder to a sleeping loft. The loft is railed back from the gable, whose lights reach the chamber |
| Farmhouse | No chimney on the main house, attic shut off | A central stack with hearths back to back on each floor, stairs over one another at the north end, a back passage, bedrooms, a workroom from three storeys up, and an attic with a dormer nook |
| Cabin | One door, a hole in the wood store | A back door, the hole filled, a workbench corner and a lamp in the loft |
| Fisherman's cottage | One bare room over a store, reached only from outside | A fire upstairs, a ladder from store to living room, a net loft with a hoist door, pots and casks in the store |
| Manor house | Two of four rooms could not be reached; open beams under an empty roof | Every room reached. A long gallery and servants' rooms in the attic, two flights and a ladder in the library, fires upstairs |
| Coaching inn | One of four rooms could not be reached; empty roof and yard | Dormer bedrooms and a linen loft, a second flight and a ladder, a fire upstairs, a coach in the yard |

Wings of the first three are a warehouse, weaving room or dairy (rear ell), or a sitting room with bays (manor). `FamilyHouses` holds these three
houses; `Houses` is the carpentry they all share.

Tests: `NewHousesTest` now covers townhouse, cottage and farmhouse too, in every layout, roof and number of storeys, and checks attics and lofts.
New there: `noRoofLetsTheSkyIn` and `everyHearthHasItsChimney`. The first found an open gable where two ranges of the inn meet.

## Learnings
- A floor level with the wall plate makes almost any roof usable. In a low top storey the stair opening must start at the first tread.
- Two roofs that share a wall each took it for the other's inside, so neither closed the gable. `Houses` now counts only what is strictly inside.
- Hearths back to back need a stack three deep, or one sees through the fire.
- The door tool needs clear floor and height behind a wall: a loft or a bookshelf there can leave no place for a wide arch (`DoorsTest`).

## Not done
- Some openings between manor rooms have no door leaf.
- The black roofs of the manor and the inn stay dark inside, though lamps light them.
- The inside of the lighthouse keeper's house, which shares this code, was tested but not looked at again.
- Seeds and settings were looked at in game by sample, not in every combination. The Gradle game tests and `/capella build` were not run.
