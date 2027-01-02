# Courtyards

Cloister, little cloister, great cloister, octagon, hexagon and round court: one builder (`Courtyard`), now with its furniture in `CourtyardFittings`.

| Building | What was wrong | What changed |
|---|---|---|
| All | Walks quite empty; flat ceilings; a hole for a door; a shut void under the roof | Groined bays with lamps, furniture by side and storey, a gabled door bay with lamps, and the void made a loft with trusses, slit windows, dormers over the garth and a stair. A ladder on the west side is the second way up |
| Cloister, little cloister | One floor, nothing to find | Benches by the door, washing trough south, desks north, books east; lamps on pedestals in the corners; loft of stores and books |
| Great cloister | A thin ball of a tree | An old tree with boughs, roots and a stone seat; lamp posts along the paths |
| Octagon court | 44 loose tiles and holes in the slanted roof; two equal floors; corrugated buttresses | Roof closed, ridge level; upper walk an oak gallery with beds; buttresses only at corners and on the square-on sides |
| Hexagon court | Jagged ridge and holes | As the octagon |
| Round court | Three equal floors, ribs at random, fountain small | Dwarf walls and tracery, then colonnettes and a balustrade, then plain arches on a breastwork; dormitory above, library and workrooms above that; calmer wall; fountain grows with the garth |

Each roof walk was decided the same way: a roof, not a walk, but the space under it is used. Only *Terrace* gives a top to stand on.

Tests (`CourtyardTest`): every floor and the loft or terrace walked from the door at seven sizes and every shape; the loft shut against the
weather; every storey furnished differently. The old test took any ladder to mean "no stair"; it now looks for the stair itself.

## Learnings
- On a slanting roof a stair tile closes only the side it faces. Fill under every tile whose lower neighbour faces another way (`roof()`).
- Adding just under half a block to the height function keeps a slanted ridge in one unbroken line, and does not move square roofs.
- Lift the eaves one block over the ceiling and the dead void under a roof has headroom everywhere.
- `Courtyard` is used only by the six presets here. Blocks of every cathedral, abbey and other building hash the same as before.

## Not done
- The garth keeps its hedges, flowers and tree although intact buildings elsewhere have no greenery: *Centrepiece* and the presets promise a garden.
- Walls on the slant still show every step of the grid, the hexagon's most.
- Courts less than 29 across may have a ladder in place of the stair.
- Joining in Compose was checked by its tests only, not in game. Sandstone and the largest size were looked at on the round court only.
