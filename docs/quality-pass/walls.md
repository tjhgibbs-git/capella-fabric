# Walls and gatehouses

| Building | What was wrong | What changed |
|---|---|---|
| High curtain wall | A solid mass | Vaulted passages on each level, casemates with loops, court lights, two mirrored stairs in the wall, furnished bays |
| Curtain wall | Solid, no way up | Arched embrasures from the court, a folded stair to the walk, slots in the merlons |
| Arcaded wall | No way up | The middle bay holds the stair; the other arches stay open |
| Low enclosure wall | No way up when walkable | Stair and embrasures from height 8; the low preset is unchanged |
| Gatehouses | Empty rooms, no winch room, 2 of 8 rooms reached when roofed | Winch room with windlass and murder holes, loops on the passage, even storeys, furnished rooms, gate deck, wicket in the timber gate, D-shaped round towers, lookout under the roofs |

Outside, from the second pass:

| Building | What changed outside |
|---|---|
| High curtain wall | The blank court side has one tall arch to each bay and a cornice under the walk, one block deep |
| Curtain, arcaded and low walls | A weathered foot between and round the buttresses; otherwise left calm |
| Gatehouses | Spreading foot, notched in front of low loops; a course that carries the line of the wall walk round the towers; brackets under the eaves of roofed ones |

## Learnings
- The setting is `ruination=ruined`; an unknown name such as `ruin=` is ignored without a word.
- A breached wall is climbed by its torn flank, so its inside stays nearly solid (`WallChambers.stopped`).
- `Walker` does not climb ladders; see `WallChambersTest.climbed`.

- The court side of a thick wall stands one block further out than before; `WallChambersTest` pins that and the closed ends.
- A round tower curves away from the gate block: look for gaps to fall down beside it (`HOLE` in the audit). One was found at 64 long and closed.

## Not done
- Compact gate piers (length 9) are as before. No portcullis grooves: the jamb is one block thick.
- Long passages are 40 to 50% unlit by lamps. The wall stairs were not looked at from inside.
