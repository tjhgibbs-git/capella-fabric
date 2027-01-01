# Bridges

| Building | What was wrong | What changed |
|---|---|---|
| Fortified bridge | A bridge with battlements; nothing to hold or climb | Two gate towers (one on a short bridge, three on a long one) after the Pont Valentré, each on a pier of its own. A cell or store in the pier, the road through a gate with a raised portcullis, a winding room with grates over the road or a guardroom, an armoury or other room above, and a fighting top with drops over the gate. A stair turret on both flanks serves every floor |
| Town bridge | An empty deck | Facing pairs of timber-framed shops, hung out over the river on brackets, with a room across the street that joins them. Each house has a stair, so there is a way round upstairs; shops differ in trade and plaster |
| Arcaded viaduct | Upper arches hung in the air: the face order had cut away their one-wide posts. Galleries without light or anything in them | Posts stand, lamps in every passage and up the turret stairs, stores and benches along the galleries |
| Stone viaduct | Flat, stepped arches on blocks | Built by `GothicBridge` with half-round arches, dressed rings and imposts, stepped buttresses, tapering tall piers and lamps on pedestals |
| Suspension bridge | Cables like strings of logs, bare posts | Castellated pylons with a walk over the road, climbed by a ladder in either leg; cables laid by half blocks; anchor blocks; fenced rails |
| Timber trestle | A plank box on posts | Bents with raking legs, sills, wales and struts; a refuge with a barrel at each; battered abutments |
| Gothic bridge, Tudor footbridge | Sound already | Calmer wall stone only |

New setting *On the bridge* (`bridge_buildings`: none, gate towers, houses) for every Gothic bridge. Old saved settings read as none. Ruins break the
towers and houses too. Every bridge keeps its walkable deck at all headings and grades.

## Learnings
- Turning by inverse sampling can miss a column one block wide: single lamps vanished at 45°. `GothicBridge.settle` hangs them again and mends beds.
- Off the grid a way must be two wide to stay in one piece, and stairs must climb by half blocks. One-wide spirals are built after the turn, square to the world.
- A stair turret's doors slant away from it at 45°: it is moved along to where most of them open inside.
- Buildings on a graded deck are raised level, after the grade is in and before the turn.
- `env.sh` changes folder: source it first, then `cd`.

## Not done
- Pylon ladders are only there at the four straight headings; otherwise the pylons are solid.
- At slanted headings the house doors are open gaps, and beds may become plank bunks.
- On steep slanted bridges the deck's half steps look ragged, as before.
- `/capella build` (the client's own mod) and the settings screen were not tried with the new setting, and the Gradle game tests were not run.
