# Lighthouses

| Building | What was wrong | What changed |
|---|---|---|
| Lighthouse, inside | The daymark's red and white showed on the inner walls; every floor was the same 7 x 7 shaft with two or three things in the middle, the same three rooms over and over | Rooms are cut into the wall wherever the stair is on the other side, so each has its own shape and the low ones are broad. Each has a use: oil store with copper cisterns, stores, workshop, kitchen, bunks, books and charts, signal flags, and on tall ones guard, armoury, chapel, gaol. Plastered or bare stone walls, a stone stair |
| Lighthouse, outside | Window hoods stuck out like ears; white paint down to the ground; gaps in the gallery rail; the same small lantern on a tower of any breadth; nothing between foot and gallery on an 80 high tower | Windows set back into the wall, one wherever the stair passes, so they wind up with it. No side stays blank for long on a slim tower, and the watch room looks out under the gallery. A granite foot with a dressed course. A closed rail. A wider lantern and dome from a neck of 6, a larger lamp. From 54 high a second gallery with doors. A course of dressed stone under every second floor of the bare stone one |
| Keeper's house | One room, a long bare roof | A hall by the tower, a stair, a parlour with the fire, and a loft with two beds; a dormer to the front and two lights in the gable. The paint of the tower stops where it shows in the loft |
| Timber lighthouse | Cobblestone inside the boarded storeys; flat walls | Walls are frame and boards only one thick where a room opens, lined in boards, with timber posts. Outside a small roof over the stone storey and drip boards at every floor; a second gallery from 38 high |
| Pharos | Ledge of the round stage could not be reached; upper stages plain; niches were flat orange stripes; grey stair and dark wood | Both set-backs are walks with a parapet and up to two doors; a ledge too narrow to walk is sloped. Shafts up the corners of the eight-sided stage and in pairs on the round one. Real niches. A stair of sandstone, halls up to six blocks deep in the square stage, a larger fire |
| Ruins of the first two | The keeper's low walls set the height the tower fell to: a stump of six blocks | The tower's height is taken from the tower alone, and the house falls in proportion to its own (`TowerFall`, `annex`) |

Kept outside: the silhouettes, the sweep of the foot, the corbelled gallery, the copper cap, and the two arcaded tiers of the pharos; they were good.

## Learnings
- `LighthouseRooms` asks `SquareStair.crosses` which cells the stair leaves free and opens only those, so a stair always has wall behind it. It works for any round, square or eight-sided shell.
- New uses in `TowerRoom`: `OIL`, `KITCHEN`, `WORKSHOP`, `SIGNALS`, `BUNKS`, `LAMP`; `framed()` gives timber posts.
- The round wall must be at least as thick at the shaft's corners as on its sides, or the paint shows inside: see `Lighthouse.least`.
- A window through a wall more than three thick gets a sloped sill, or tests (and players) take it for a room.

## Remnants
A timber lighthouse in remnants kept 647 blocks, the stone one 592: only footings, because of the fault above. Now one corner of the stone storey stands with
the porch, and the plan of the house can be read: 1047 and 1003 blocks at seeds 1 and 2. Nothing was added to reach a number, and small sizes still keep fewer.

## Not done
- Drip boards on tall timber towers can be stood on but not reached; the audit lists them as unreached rooms.
- The three "pitch-dark" places on a pharos 33 broad are the open bays of the arcade at the very edge of the volume: the audit knows no sky beyond it.
- A pharos under 15 broad does not always have room for a bed.
- `LightTower` (the beacons on quay and jetty) was left alone; it went with the harbour sections.
