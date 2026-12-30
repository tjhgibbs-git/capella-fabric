# Ruination

One setting, `ruination`, on every building: `intact` (the default), `weathered`, `breached`, `ruined`, `remnants`.

It is a pass over the finished blocks (`core/ruin`), run after the last detail pass, so no generator knows about it. An intact
building is untouched, block for block. The pass sees the building in its own frame, so it falls the same way whichever way it is
turned, and everything it does comes from the seed.

## In order

1. **Grid** (`RuinGrid`): what each block is, and how far it *hangs*: the steps sideways or down to it from a column that stands
   on the ground.
2. **Scars** (`Scars`): walls are lowered from their joins (corners, and where a tall part meets a low one), in steps, along a
   smoothed line. Roofs, vaults and floors open in the middle of their spans, and each hole gets smaller on the way down.
3. **Ways in** (`Breaches`), at the ground.
4. **Contents**: glass, fittings and furniture near a break.
5. **Settling** (`Ruin.settle`): whatever now hangs further than it was built to, by more than some slack, falls. Repeated
   until nothing does, so nothing is left in the air.
6. **Rubble** (`Rubble`) at the foot of breaks, sparse and low enough to walk over, and **wear** (`Wear`) along the edges.

Noise only decides between places that are already weak. It never picks single blocks.

## Families

`RuinProfile.base` holds the amounts for each state. `SacredRuins`, `CastleRuins` and `TownRuins` change them, and add what a
family does in its own way:

- **Churches**: `Composition` keeps one part standing high (often a tower or the west front) and lets another go.
- **Castles and bridges**: `TowerFall`, `WallFall` and `BridgeFall` say how the walls come down; `Route` keeps a way up where
  one is left.
- **Houses, docks and ships**: `Hearth` leaves chimneys standing, `Planks` takes boards in patches, `Wreck` brings down masts and
  opens hulls. Nothing under the waterline changes, so holds stay dry.

## Meant to be so

- In the later states upper floors may be out of reach, and bridges may not be crossable.
- There is no greenery, and most of what falls is gone.

## Looking at it

`./gradlew :core:reviewRuins` draws contact sheets of a building in all five states without the game.
