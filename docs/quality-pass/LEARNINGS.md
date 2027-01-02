# Quality pass on keeps and the smaller buildings: notes

Every smaller building looked at in game, inside and out, fixed and looked at again. Cathedrals and abbey churches (which the cathedral
generator builds) are left out. Each group has its own page here; [BRIEF.md](BRIEF.md) is what each was asked to do.

## The review rig

- `tools/review/ingame.py` places a building in a block-scraper client and photographs it from outside and on every floor, in about 15 seconds.
  It writes the blocks through a datapack function, so a changed generator needs no client restart. `--mod` goes through `/capella build`.
- `tools/review/run.sh audit all` checks all buildings in about 10 seconds: floating pieces, unheld ladders and lanterns, floors that cannot be reached, dark rooms, holes.
- `tools/review/run.sh compile` and `test` do without Gradle. Maven answers 429 on a cold cache: wait and run again.
- Memory: a client takes a quarter of the machine unless capped (4.4 GB here). Start it with `-Xmx2g` in `JAVA_TOOL_OPTIONS`, and keep to two heavy jobs beside two clients on 16 GB.
- Several checkouts at once: make sure the one you compile and photograph is the one you edit. `run.sh` prints it.
- Looking matters more than the audit. The square keep passed every test and was still five copies of an empty floor.

## Learnings by group

### Small churches ([churches.md](churches.md)):
- Take before pictures from a worktree at the old commit with the same `--cam`: exact pairs, at any time.
- Walk in through every door in a test, not only the front one. A church porch had been blocked at head height all along.
- To tell your failures from other people's, lay only your files over the commit you started from and run all tests there.
- `Detailer` carves at random, so take its work back where a front is drawn to be symmetrical; `SmallChurch.undress` shows how.
- The setting for ruins is `ruination=ruined`. A misspelt one, such as `ruin=`, is ignored silently: compare the block counts.

### Square keep ([keep.md](keep.md)):
- Put the plan (floors, rooms, stairs, windows) in an object of its own, as `KeepPlan` does, and let builder, furniture and tests all ask it.
- Reserve ways before windows and furniture are placed (`KeepKit.way` and `keep`, then `put` and `stand` stay off them). `KeepRooms` has newel stairs, groined vaults and wall galleries to borrow.
- Check even widths and every floor-to-floor height: most blocked doors showed only at 13, 14, 17 or 26 broad.
- The first picture after placing or after `--keep` may be taken before the land has loaded: repeat it.
- Different rooms on every floor did more for the keep than any detail outside.
### Castle towers ([towers.md](towers.md))
- `TowerRoom` furnishes any storey by use and keeps the floor in one piece; `RoundStair`, `ViceStair` and `CompactTower` are reusable.
- The ruin setting is `ruination=`; a wrong key is silently ignored, so check the picture shows a ruin.
- In rooms under 10 wide the planned inside shots look out of the window: give `--cam` from a corner.
- `Style.Mix.without` calms one building's walls without moving the shared palettes.

### Gabled keep, tiered spire, stately tower
- `GabledKeepRooms` furnishes any stack of blocks built as shells; `NewelStair` and `GrandStair` are reusable. See [parts.md](parts.md) for what is left.
- The point of a lower roof can stand inside the block above. Outside pictures of tall buildings may show chunks not yet drawn.

### Bell tower and great towers ([greattowers.md](greattowers.md))
- Fill the inside before `Detailer` runs and restore it afterwards: the outside is dressed and the rooms stay clear (`GreatTower.build`).
- An open roof hatch lets "outside" into a building. Searches for the inside should not go downwards.
- Small clock faces need hands only; make them of stone, as stained glass turns clear.
- Walk the finished building in tests, not the plan: parapets and hoods had closed the crown's walk.

### Courtyards ([courtyards.md](courtyards.md))
- Slanted roofs leak between stair tiles: fill under any tile whose lower neighbour faces another way (`Courtyard.roof`).
- A roof raised one block over its ceiling turns a dead void into a loft; slits under the eaves and dormers light it.
- `CourtyardFittings` furnishes any wall by bay, side and storey, on curves too, and leaves the walk clear.
- `ingame.py` needs `--cam="-8,..."` with the equals sign when the first number is negative.

### Bridges ([bridges.md](bridges.md))
- Turned off the grid (`Mason.rotatedHeading`), a column one block wide can vanish: hang lamps again afterwards, as `GothicBridge.settle` does.
- Off the grid make ways two wide and climb by half blocks; build one-wide spirals after the turn, as `GothicBridge.turret` does for any list of floors.
- Look at slender piers from outside: an arch order one block larger had eaten them, and the arches hung in the air unnoticed.
- `BridgeHouses` has a timber-framed house seven deep with a stair walkable in any direction; `BridgeTower` a gate tower to put on any pier.

### Ships ([ships.md](ships.md))
- If furniture will not go where it should, look at what reserved the floor first: ways kept down the middle had emptied every cabin.
- A row of `stripped_*_log` shows sawn ends at every corner; `stripped_*_wood` does not (`ShipHull.lay`).
- Open stairs need an upside-down stair under each tread, or they read as loose steps.
- `ShipFittings` has tables, charts, pike racks, canvas, cable, a hooded hearth and more, each with a way round it.

### Dockyards ([dockyards.md](dockyards.md))
- `YardGear` has a treadwheel, capstan, weighing beam, sail and rowing boat; the first three place nothing where there is no room.
- To fill a wide floor, put goods in the open with a lane all round (`WarehouseStores.islands`), not only along the walls.
- Tall goods in line with a door are taken for a wall by the door tool; houses may not contain fences. Both are tested elsewhere, so run everything.
- `run.sh test` does not compile the main code: run `run.sh compile` first.

### Garrison ([garrison.md](garrison.md))
- `TowerRoom` furnishes any rectangle; give it the cells at both ends as ways, or goods close the way to the next room. `heated()` leaves out the fire.
- `Range` has mirrored bays, room divisions and a folded stair for either corner: a start for any long building.
- Cross walls with a fire in the middle and an arch to each side give cover, two ways round and a reason for a chimney.
- Roofs of slabs in half steps need whole blocks under the ridge and at the gables, or daylight shows.

### Houses ([houses.md](houses.md))
- A floor level with the wall plate turns most roofs into rooms (`Houses.loftFloor`, `steps`, `rail`).
- Hearths back to back need a stack three deep, or one sees through the fire (`Houses.flue`, `hearth`).
- Where two roofs share a wall, check the gable: each can take the other for its inside and leave it open.
- Lofts and furniture close to an outer wall can leave the door tool no place: run `DoorsTest` after changing a plan.

### Lighthouses ([lighthouses.md](lighthouses.md))
- A shaft in a thick wall becomes rooms if you cut into the wall only where the stair is not: `LighthouseRooms.open`, with `SquareStair.crosses`.
- Line walls after cutting: what is outside paint or rough core shows inside otherwise (`LighthouseRooms.line`).
- A low house against a tower spoiled its ruin; `TowerFall` now takes the tower's height alone when told of an `annex`.
- Look at night as well: the lamp of a lighthouse could hardly be seen behind its bars.

### Docks ([docks.md](docks.md))
- `Wares` sets out cargo, boats, lamp posts and bollards on open decks with a lane round each; `VaultRooms.fit` furnishes any vaulted bay from its walls inwards.
- One dark timber along every edge (`Wharf.dark`) did more for the outline of the jetties than any detail.
- `ingame.py` now loads the land before it digs: the far end of anything over 80 long used to stand on dry ground.
- At night lower the lamps to what they should light: over water a lantern at the crown of a vault lights nothing.

### Fountains and wells ([fountains.md](fountains.md))
- `Fountains.flow` runs water to rest for any builder that holds a `Fountains`; lay only springs. `PalaceFountain`, `WallFountain` and `WashHouse` use it.
- The rig places with `strict`, so its water never moves. Place without it, wait and compare to prove that water stays.
- Panes make jets and arcs; gold blocks with yellow concrete stairs make gilding.
- Cellars under paving no longer get a coping round them in Compose (`PieceBuilder`, `finished`).

### Exteriors ([exteriors.md](exteriors.md))
- `HouseTrim` gives any house a plinth, bay, oriel, lintels and a ridge turret; `Houses.verge` gives it barge boards. None of it touches the rooms.
- A plinth, dressed corners and a contrasting verge did most for every house; the walls themselves could stay.
- Chimneys need two blocks of depth. A corbelled head on a stack one block thick looks like a cross from the side.
- `ingame.py --time 18000 --true-light` takes night pictures.

### Fronts, buttresses and walls ([halls.md](halls.md), [walls.md](walls.md))
- A rose reads as glass only with slim bars (wall blocks); full blocks leave a stone disc with holes. `RoseWindow` draws one on any face.
- Floors in multiples of four make a half-slab vice turn once to each, so every door of a stair turret lines up.
- A large blank face wants one order of tall arches from ground to cornice, one block deep, rather than more small windows.
- Set the arch or the middle back between two towers: that depth did more for the gatehouse than any ornament.
