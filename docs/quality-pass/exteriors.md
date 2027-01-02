# Exteriors

The outsides of buildings whose first pass was mostly indoors. Pictures: `docs/images/pr-quality/exteriors/`.

| Building | What was wrong outside | What changed |
|---|---|---|
| Manor house | Flat fronts that met the grass with no foot; door in a grey patch; chimneys one block thick, pierced like goalposts; black verges on a black roof; plain back | Two-storey stone bays on the wings, an arched and battlemented porch, stone corners, lintels and a sloped plinth; timber oriels at the back; grouped brick stacks with corbelled heads; barge boards; a bell turret on the ridge |
| Coaching inn | Patchy rubble; one chimney at one end only; nothing marking the carriageway; blank stable wall; a gap for a yard gate | One even rubble with dressed corners, lintels and door; an oriel over the carriageway; a stack at each end; settles under the windows; buttresses and lights along the stables; a tiled gate to the back lane; a thin arm for the sign |
| Cabin | Loose boulders at the corners; plain verges; bare porch; thin chimney | A sloped footing all round; pale barge boards on log purlins; rails, seats and braces in the porch; a deep stack; firewood and a rain butt by the back door |
| Fisherman's cottage | Plain box front with two bands of timber; patchy store walls | Dressed corners and string, a slated hood over the door, white barge boards, a prow over the hoist beam, a plinth, a boat laid up on the north side |
| Warehouse | All one grey; a bare triangle for a gable; blank walls beside the door | The piers go on through the gable as pinnacles with blind arches and hatches between; board shutters; barred lights and a foot to the landward front; roofs without odd tiles |
| Granary | The same, and six equal storeys without a break | The same, and a moulded belt half way up every side |
| Boathouse | Long red walls with nothing on them; bare door; chimney one block thick | A gabled porch on stone cheeks; white posts with brackets under the eaves; one white line between storeys instead of three bands; white barge boards; a proper stack; a hoist in the seaward gable |
| Stables, three storeys and more | A grid of identical plaster squares | A boarded bay of hatches up the middle of each side; a moulded beam at every floor; the hoist over the topmost door under a hood. From four storeys the second storey is stone too. Broad fronts get more posts and lights |

Seen in game: every building by day from four or more sides and once at night, and ruined (the granary's ruin stands for both stores at a middle size). Houses with hipped, steep and
gambrel roofs; the smallest and largest warehouse and boathouse; stables 10x15x21 in sandstone and 21x24x65 in deepslate. Houses have no size or stone setting.

Shared code that changed: `Houses.FIELDSTONE` is now cobblestone alone, which also shows on the farmhouse, cottage and lighthouse. The yards' walls and roofs, and the roofs of barracks and
stables, leave out the blocks that read as patches. `HouseTrim` holds plinth, bay, oriel, lintel and turret for any house.

Rooms, stairs and ways are as they were. Small changes seen from inside: the wing rooms of the manor look out through their bays, the inn's gable window became two, the brick storey of the manor shows
brick where its top beam was, and the hay floor of the tallest stables has stone walls. Under a hipped roof a cask in the manor's attic used to stand through the slates; it is gone.

## Left as it was
- Stables of one and two storeys: they were good.
- The manor's hall roof has no dormers: between two wings, a porch gable and a turret it would be crowded.
- The sides of the granary stay sparing with windows, because grain wants air and not light.
- The narrowest warehouses (under 15 wide) keep their plain gable: there is no room for relief.

## Not done
- The balcony over the manor's porch cannot be walked on; there is only a window to it.
- The townhouse, cottage and farmhouse were only checked for harm, not improved.
- Under a gambrel roof the fisherman's hoist prow sits high above its beam.
- Settings were looked at with one seed.
