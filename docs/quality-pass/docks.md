# Docks

Fishing jetty, jetty, berthed jetty, stone quay, harbour mole and grand quay. Pictures: `docs/images/pr-quality/docks/`.

| Building | What was wrong | What changed |
|---|---|---|
| All jetties | One brown from pile to roof. Kerb broken every few blocks, bollard, ladder and lamp scattered by chance. Nothing marked the way on from the shore | Edge beams in the bark, dark against the boards, under a kerb that runs through. Bollards, lamps and ladders follow the bents, alike on both sides. Two tall piles and a beam with a lantern stand over the walk ashore. Jetties from four high have a piled face to the land; from six high the bents are tied half way down |
| Fishing jetty, jetty | Heaps of planks, barrels and hay | A rowing boat made fast by the steps, an anchor, a coil of cable, casks and crates, each set where there is a way past |
| Berthed jetty | As above, most of all at the finger piers | As above; the mouth of every finger and landing is kept clear of cargo |
| Stone quay | A bare stub of wall ashore, a slot for a ramp, patches of odd stones | A battlemented gateway over the ramp with the arch set back between two piers, a breastwork to both sides. Calmer stone and setts. Chamfered piers with a lantern on the seaward corners. A fire basket at the end of a quay without a head |
| Harbour mole | A blank wall seven high ashore. A cellar in pitch darkness, vaults nearly empty | Gateway, and arched recesses in the wall under it. Every vault has a use and a light |
| Grand quay | As the mole; a canal without light; a wide deck with specks of cargo | As the mole. Lamps hang low over the canal and a boat lies in it. Cargo in three rows with lanes between |

Uses of the vaults: wine, grain, a cooper, nets and rope, the customs clerk, arms, a shrine to St Nicholas, a smugglers' den, a cell. Bays with one way in
are dens, cells or armouries; the aisles along the canal hold trade only.

Kinds of cargo: casks, lidded crates, bales, trunks and baulks, sacks, dressed stone, anchor, cable, handcart, weighing beam, a boat turned over.

Looked at in game: smallest and largest jetty (9x3; 129x13, nine high, with berths and a light), smallest quay (17x9, one high), largest (161x41, nine high), 70x14 in sandstone,
five high, with an L head, both by day; mole, jetty and grand quay by night; mole and berthed jetty ruined. The light towers were good and only got the calmer stone.

Tests: `DockTest` has new tests that the vaults are lit and used, that decks carry cargo only when asked, and for a boat in the canal. It now says which places were not reached. Two
things were left out of what it counts, because they are new and not part of the floor: lamp brackets, and the sides of boats made fast alongside. All 526 tests pass but
`ParamFuzzTest.randomSettingsAlwaysBuild`, which failed before.

## Learnings
- `Wares` puts cargo on any `Wharf` deck: give it a list of kinds and the lane to keep. It also has the lamp post, the iron bollard and a boat to moor.
- `VaultRooms.fit` furnishes any bay from its walls inwards; the caller says which cells lie before a door.
- The review rig dug the sea only as far as the chunks were loaded, so quays over 80 long stood half on dry land. It now loads the land first.
- A ruined jetty keeps one line that can be crossed (`Planks`). A plank on that line could be swept off later, and lanterns over a gap stop a jump: both are seen to.

## Not done
- Quays 2, 3, 4, 6 and 8 high were walked by tests or seen only as presets, not each looked at.
- The cranes and the inside of the sheds are as they were; `HarbourKit` is shared with the yards.
- Ruined fishing jetty, jetty, stone quay and grand quay were tested, not looked at.
- The audit still counts one room of the mole out of reach. It is the closed space under the roof of the light tower, above the ceiling of the lamp house, and was left shut.
- In `harbourmole-before` and `-after` the game had not drawn most of the distant light tower, so its battlements seem to float. `harbourmole-water` shows it whole.
