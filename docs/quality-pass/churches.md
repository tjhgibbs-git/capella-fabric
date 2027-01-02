# Small churches

Wayside chapel, chapel, village church, parish church, town church, round church and stave church.
The free-standing bell tower and the great towers have notes of their own. Cathedrals and abbeys build as before.

| Building | What was wrong | What changed |
|---|---|---|
| All four small ones | Bare grey walls inside under a timber roof, noisy with carved panels; the west front carved differently on each side of the door; moss and brick patches that read as damage | Calm walls inside, roof trusses on posts and corbels, timber aisles in the broad ones, a pulpit, a font on a stem; the front matches on both sides; sound walls |
| Wayside chapel | Two closed spaces of 19 cells over the side walls; nothing to find | The wall heads are solid; the plate is hidden behind the altar |
| Chapel | One room, one floor | A loft over the door with a stair, and, where the plan allows, a crypt under the altar with a founder's tomb |
| Village church | Porch blocked at head height by the nave's sill course; ladder in the tower held by nothing; tower top not reached | Porch clear; ladder held all the way up and out on the roof; a loft, and a ringing chamber behind it |
| Parish church | The same ladder; spire room not reached; tower floors empty | In towers nine broad or more a stair round the walls: ringing chamber, clock works behind a dial, bells in a frame, the spire's loft. A screen in the chancel arch. A vestry with a door to the churchyard |
| Town church | Grass in the floor under a side chapel's arch and in two nooks outside | Paved |
| Round church | 39 closed cells in the chancel roof; a slit beside the stair turret | A relic loft with a door from the wall walk; the slit is built up |
| Stave church | The ladder came up under the slope of the roof, so the loft was never reachable | The ladder stands on an inner stave; the loft has a chest at its far end and a second ladder to a lookout under the bell |

## Learnings
- A test that only asks whether known places are reached does not see a room nobody listed. The audit's closed spaces, and `floorsHaveNoHoles`, found those.
- `Walker` does not climb. `SmallChurchTest.climb` adds ladders, and it was the first thing to notice that the stave church's loft could not be entered.
- `Detailer` carves wherever there is room, so it breaks symmetry on a front that is drawn to be symmetrical. `SmallChurch.undress` takes its work back off the west front and the inside faces.
- Courses run along a wall before porches and lean-tos are added. Whatever is added in front has to clear them out of its own way in.
- `Style.Mix.without` takes a contrasting block out of one building's walls without touching the shared palettes. Mixes cluster by noise, so even two in a hundred gather into patches.
- Compose finds indoors by letting air in from outside. An open roof hatch lets it into the nave, and then a side door is only known by a clear straight way out.

## Not done
- Nothing was looked at ruined in game. The setting is `ruination=ruined`; the brief's `ruin=ruined` is ignored without a word, which was noticed too late.
  The tests build ruins, but nobody has judged how the new lofts, crypts and vestries look broken.
- Looked at in game at other sizes: chapel (19 broad in sandstone, and with a tower) and parish church (11 and 23 broad). The smallest and largest
  town, round and stave churches, and the smallest wayside chapel, were only checked by the tests. So were domes, and stones other than limestone and sandstone in the four small ones.
- The round church's loft is low and plain brick inside, and the stave church's loft is dark.
- The audit still lists 16 cells on the stave church's turret at 34: the ledge of its outside skirt, not a room.
- The smallest towers (seven broad) keep ladders; there is no room for a stair that can be walked.
- A tower with a flat top has an open hatch or stairwell on the roof, without a cover.
- The outsides of the town, round and stave churches were already good and are as they were, but for the paving.
- With *Porch* off there is no vestry either, since that setting promises plain sides.
