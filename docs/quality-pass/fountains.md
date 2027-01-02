# Fountains and wells

Seven buildings: four that were there, and three new presets (`palacefountain`, `wallfountain`, `washhouse`).

| Building | What was wrong | What changed |
| --- | --- | --- |
| Market fountain | Four pillars of water hid the column; steps in front of four sides only; at 33 broad a bare tower in an empty pond | The water leaves half way up, and an open tabernacle with a lamp, arches, pinnacles and a pointed roof stands over it. A step all round. From 23 broad, a second basin round the column that fills first and brims over at its corners |
| Grand fountain | Plain wall round the basin, lobes empty, the smallest top-heavy | A bench round the wall, a lidded vase in each lobe where the falls leave room, a slimmer bowl at the smallest sizes. The bowls were good and are as they were |
| Village well | Three blocks deep with nothing in it; at 15 broad two thin posts under a large roof | The shaft opens into a cistern with a walk round the pool: casks, jars and a chest. Jars beside the step; four posts and rails from 13 broad. The outside at the usual size was good and is nearly as it was |
| Well house | The same shaft; a plain box under a plain roof | A cistern with a shrine: altar, candles, benches, a chest. Outside, a gable over each arch and spreading feet to the piers |
| Palace fountain | New | 37 to 49 broad. A basin with a bay on each side and drawn-in corners; three terraces of falling water; a stepped jet up to 30 high; gilded sea horses and winged figures, swans, nozzles, eight arcs from the rim; lamps in the walls behind the water |
| Wall fountain | New | 7 to 13 broad, eight deep with the paving in front. A niche between pilasters with one spout or three, over a trough, under a cornice and a small gable. Plain back, to stand against a wall |
| Wash house | New | 15 to 33 long. A sunk pool with sloping stones, fed from a pillar with two spouts, under a hipped roof on oak posts with a gable over the way in; benches, a copper, casks, washing hung up |

## Learnings

- Water that rises or flies cannot be had from the game. Single glass panes read as thin jets, rows of panes overlapping by one as arcs. One spring in the open
  air over a pool makes a free-standing jet; four more round it, lower down, give it shoulders.
- `Fountains.flow` runs the water to rest. It now looks only at water that moved, which took the tests from over ten minutes to seconds, and then `settle` brings early levels up to
  what came later, as the game would.
- The review rig places blocks with `strict`, which starts no water. To see whether it stays put, place without `strict`, wait, and compare block by block.
- Yellow concrete stairs and slabs beside gold blocks pass for gilding. Sulfur is too green and copper golem statues too comical.
- In Compose the ground was cut down to the lowest block of every column, so a cellar got a ring of coping round it. `PieceBuilder` now takes the paving as the level where there is some.
- The placer no longer digs through the lowest layer of the world: on a superflat world a deep well would have opened into the void.

## Checked in game

Fifteen cases, all seven buildings and the smallest and largest of most, were placed with block updates, left for 400 ticks, unloaded and loaded again, and compared: every block of water was where
it was laid and none was outside. Four glass panes of the smallest palace fountain and four walls under candles in the well house took another shape of connection when updated; nothing else changed.

## Not done

- The new game tests (palace, wall fountain, wash house) are written but were not run here, as they need Gradle; nor was the generator screen opened.
- On a superflat world with the ground four blocks over the bottom there is no room for the cistern: the well is a dry hole three deep.
- From the cistern the way up starts in the water: one swims to the ladder.
