# Halls and fronts

| Building | What was wrong | What changed |
|---|---|---|
| Great hall | One bare room; roof space out of reach | Screens with a gallery over them, two newel stairs, a walk round the wall head with the tie beams as bridges, hearth under a louvre, dais, tables, trusses, panelling |
| Palace range | 5 of 17 rooms reached, loose lamps, three empty floors, a stair across the door | Stairs by the door to every floor and the wall head, suites of rooms with two ways through, a long gallery, fireplaces and a stack, strongrooms, turret lookouts |
| Rose front | One thin wall with the rose lost in it, sealed turrets, a sealed gap | Seven deep: a larger rose of slim bars set back in rings, porch, open gallery below it, gable with its own lights; broad ones get side bays with lancets. Turret stairs to every level, a walk behind the rose, loft, lookouts |
| Rose gatehouse | Small rose high up, bare towers, 6 of 10 rooms reached, loose chains, no stair in the narrowest | The middle stands back in a great arch with the rose in it and a gable over it; narrower towers, smoother walls. Guard room with windlass and murder holes over the road, gangways between the towers on every level, stairs at every width |
| Flying buttresses | Thin posts, arches ending in the air | Stepped piers with sunk panels and a spreading foot, open canopies with a figure and spirelet, arches with a straight coping, wall shafts that carry them to the ground. The preset is 16 long, so that the arches have a span |

## Learnings
- `HallRooms` fits out a hall; it shares `NewelStair` with the gabled keep.
- One bad block state makes the placing function fail silently: pictures then show only grass.
- Compose cuts doors at window sills too: leave no pocket under a stair, and keep three clear blocks behind a wall where a side door should fit.

- `RoseWindow` and `GableLights` draw a rose and a gable on any face; `GabledKeepRooms.joined` fits out a pair of towers joined by bridges.
- In remnants a row of buttresses used to keep 199 blocks. The shafts and broader piers leave enough standing to read as a ruin, so `ParamFuzzTest` passes unaltered.

## Not done
- The broadest rose fronts have sill ledges at the foot of the rose which cannot be reached. Large rose gatehouses have 20 to 50% of the floor unlit by lamps.
- Halls under 19 wide keep the old stair round the walls, and an open one has no upper level. A spire roof has no wall walk.
- Broad palace ranges (30 and up) have about 15% of the floor unlit.
- Narrow palace ranges (17) still have the old stair across the hall. The stairs, strongrooms and turret rooms of halls were not looked at from inside.
