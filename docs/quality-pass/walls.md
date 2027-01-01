# Walls and gatehouses

| Building | What was wrong | What changed |
|---|---|---|
| High curtain wall | A solid mass | Vaulted passages on each level, casemates with loops, court lights, two mirrored stairs in the wall, furnished bays |
| Curtain wall | Solid, no way up | Arched embrasures from the court, a folded stair to the walk, slots in the merlons |
| Arcaded wall | No way up | The middle bay holds the stair; the other arches stay open |
| Low enclosure wall | No way up when walkable | Stair and embrasures from height 8; the low preset is unchanged |
| Gatehouses | Empty rooms, no winch room, 2 of 8 rooms reached when roofed | Winch room with windlass and murder holes, loops on the passage, even storeys, furnished rooms, gate deck, wicket in the timber gate, D-shaped round towers, lookout under the roofs |

## Learnings
- The setting is `ruination=ruined`; an unknown name such as `ruin=` is ignored without a word.
- A breached wall is climbed by its torn flank, so its inside stays nearly solid (`WallChambers.stopped`).
- `Walker` does not climb ladders; see `WallChambersTest.climbed`.

## Not done
- No pictures in `docs/images/pr-quality/walls/`. Ruined walls and gatehouses, and the last versions of all presets, were not looked at in game.
- The full test run was not made. Compact gate piers (length 9) are as before. No portcullis grooves: the jamb is one block thick.
