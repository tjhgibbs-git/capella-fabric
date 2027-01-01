# Smaller castle towers

| Building | What was wrong | What changed |
|---|---|---|
| Round watchtower | Plain drum, empty plank floors, a square stair in a circle, no lamplight | Battered foot, corbelled crown, beacon house; stone stair winding inside the wall; loops one can step into; a use for every storey; lamps |
| Gothic turret | Clumsy window frames, empty dark floors | Weathered buttresses, lancets, vaulted guardroom, newel stair in a corner, bell loft; a use for every storey; lamps |
| Sentry tower | Dark notches at the corners, loose stubs at the loops, empty rooms | Clasping buttresses, flush loops, lamps on the corners, fire basket, furnished rooms |
| Timber watchtower | Plank box, stone gable verges, empty rooms | Posts, rails and shuttered windows, hipped roof, railed lookout with a bell, furnished rooms; default height 18, was 12 |

Ruins: a breach now avoids the foot of the stair, which affects every ruined building.

## Learnings

- `TowerRoom` furnishes any storey from its cells and never cuts the floor in two. `RoundStair` and `ViceStair` fit their shafts.
- `CompactTower` serves small square ladder towers.
- The ruin setting is `ruination=`, not `ruin=`: a wrong key is ignored without a word.

## Not done

- With furnishings off there are no room lamps: the Gothic turret is wholly without lamplight, the round tower 70%.
- Width 26 with 12-block storeys: 45% (round) and 29% (Gothic) of the floor without lamplight. Timber tower up to 35% at some sizes.
- The Gothic eaves ledge and roof beams cannot be reached.
- Not looked at in game since the rebuild: most sizes, sandstone, `ruined`, handrails, the other access choices. Audited by program only, and ruins not even that.
- No close picture of either stair. The full test suite was not seen to finish on the final code.
