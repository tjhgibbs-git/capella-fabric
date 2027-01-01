# Gabled keep, tiered spire, stately tower

Stopped early: read *Not done*.

| Building | What was wrong | What changed |
|---|---|---|
| Gabled keep | Half its rooms could not be reached; bare halls, lanterns on long chains | Entrance hall with a grand stair, galleries on piers, great hall, library, chapel and lord's rooms, each joined by stairs; a walk behind the gables; treasury under the roof; portal and balconies |
| Tiered spire | 6 of 26 rooms reached | Same rooms and portal; all 10 rooms reached at the preset size; the point of a lower roof no longer stands in the top room |
| Stately tower | 5 of 9 rooms reached; a sealed roof | One furnished room to a storey, doors to the gallery, a room under the roof; all 6 rooms reached at the preset size |

Furnishings and Usable blocks can now be set for all three. `GabledKeepTest` is new; the gabled keep moved there from the hall test in `PartsTest`.
The stair, great hall, balcony and roof walk pictures are from a slightly earlier build of the keep.

## Learnings
- `GabledKeepRooms` lays out any stack of `Mass` blocks built with `shell = true`; `GabledKeepFittings` holds lamps and furniture, `NewelStair` and `GrandStair` the stairs.
- A lower roof can reach up into the block above it: clear it before furnishing.

## Not done
- Rooms still unreached by the audit at large sizes: tiered spire 61 wide with full turrets 22 of 26, 81 wide 24 of 32; gabled keep 81 wide 20 of 33 (and one hole at -31,69,2); stately tower 35 wide 12 of 15.
- Pitch-dark storeys in the tallest stately towers. At the preset size the keep's open valleys between gables are not reached.
- Small rooms of the tiered spire and stately tower are thinly furnished.
- Sandstone was not looked at, nor were the ruined pictures; other stones, window kinds and buttress settings, Furnishings off, Usable blocks on and true light were not checked.
