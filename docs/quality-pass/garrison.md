# Garrison

| Building | What was wrong | What changed |
|---|---|---|
| Barracks | One undivided hall on every floor; dormitories were copies; one stair, one door; roof space out of reach; shutters on every window and strings like balconies; buttresses and dormers not symmetrical | Cross walls with fires and a way past on both sides; a use for every room (`BarrackRooms`); a stair at both ends; yard doors into the middle; a roof floor with stores and dormers; stacks on the ridge; bays set out from the middle |
| Stables | Everything one brown; roof taller than the walls; one ladder; grooms' floors were copies; ridge turret like a chimney | Stone ground storey, plastered frame, a true gambrel boarded inside, hay doors, a louvred lantern; a stair and ladders at both ends; platforms on the tie beams and a walk over the hay; rooms and workshops in tall ranges |

Seen in game: both at the preset size, 9x5x15, 15x19x41, 12x14x26 in sandstone, 21x24x65 in deepslate, and ruined (width x height x length).
After those pictures came gable windows in narrow stables, ricks down the middle of broad haylofts, tables in broad officers' rooms and plain
dormer ridges. These passed the tests but were only photographed where the preset and 15x19x41 show them.

## Learnings
- `Range` gives an odd number of bays mirrored about the middle, `divisions()` for rooms and `switchback(far)` for a stair in either corner.
- `TowerRoom` furnishes any rectangle, but only keeps its own floor in one piece: pass the cells at both ends as ways or goods close the door to the next room.
- A half-step slab roof needs a whole block under the ridge and at the gables, or daylight shows.
- A collar or beam longer than the ceiling is wide comes out through the tiles: look from outside.
- `TowerRoom.heated()` leaves out the fireplace where a room has one, or is made of wood.

## Not done
- Barracks 9 or 10 wide have no floor in the roof, and the single-room ones (under 21 long) no yard doors.
- Stables under 13 wide have ladders only. In an even length their middle hay door and lantern stand half a block off centre.
- The fronts of four and five storey stables are large; nothing but windows breaks them.
- In very broad barracks the audit counts the tops of the collars as rooms it cannot reach.
