> Current handover (2026-11-11): [INGAME_VERIFICATION_HANDOVER.md](INGAME_VERIFICATION_HANDOVER.md).
> It supersedes historical branch, artifact and verification details below.

# Handoff

Current castle work and the requested next-session client/UI pass are documented in
[CASTLE_HANDOFF.md](CASTLE_HANDOFF.md). Its newer user requirements supersede the historical
castle exclusion below. The remainder of this file describes the original release.

Capella-fabric is a Fabric mod (Minecraft 26.4) that generates a single gothic church or
cathedral, previews it in a GUI modelled on Sylvan (`tjhgibbs-git/tree-generator-fabric`), builds
it where you stand, or saves it as `.schem` / 14erEdit / `.nbt`. The generator in `core/` is a
faithful Java port of the cathedral path of Capella (`tjhgibbs-git/mc-gothic-generator`); read
`docs/PORTING.md` before touching it.

## Decisions (from the user, 2026-10-30)

- Single church/cathedral only. No crypt (neither the structure nor the cathedral's undercroft),
  no castle, citadel, street, site or multi-structure scenes.
- **Pristine only.** Rubble was bad and greenery was bloat: neither is ported. **Ruin**
  has since been added as a setting of every building, see [RUINATION.md](RUINATION.md).
- **No terrain** in the generator: the building floats, as Sylvan's trees do. Compose mode (below) reverses this and the
  single-building rule, in a mode of its own.
- **Floor tiers are wanted later**: an option for a nave floor that is not one flat plate
  (different tiers, for gameplay). Capella's `cathedral/platform.ts` and `mezzanine.ts` implement
  this from a painted `platform` field; the port would drive them from a param instead.
- GUI: low cognitive load, Sylvan's layout. Output `.schem` and 14erEdit, reusing Sylvan's code.
- Work in gated blocks with a commit per gate.

## State (v1.0.0, 2026-10-30)

All gates are done. Every gate (port, oracle, shell, generator, fabric build, docs) is committed.
After gate 5 the port deliberately diverged from Capella, so `OracleTest` is disabled.

- **Small churches** (`core/small/SmallChurch`, `Style`): chapel, parish church and a free-standing
  tower, built block by block. Tower tops are spire (inside a pinnacled parapet), saddleback, or
  parapet; the windows are plain lancets or traceried lights. `Params.choices` lists the values
  that mean something for each type; the GUI and Variations use it.
- **Cathedrals** fit Capella's plan to the Length/Width/Height sliders.
- **GUI**: presets grouped into Churches and Cathedrals; settings filtered by type; the info line
  shows footprint, height and block count; Variations vary sizes across the type's own range.
  Build here on anything over 120³ of bounding box (`BigBuildScreen`) asks first and offers
  Save .schem / Build anyway / Cancel; pressed mid-generation, it waits for the building.
- **Verified**: `./gradlew build` (core JUnit and 3 GameTests) passes. In a dev client driven by
  block-scraper (`shots/*.sh`), the presets were placed and inspected, and the GUI, saddleback
  and Variations were exercised.

### Known issue

- Once, in a dev client, a building placed just after `/capella undo` rendered with one chunk
  section missing (the tower's belfry stage). The server had the blocks: they reappeared after the
  chunk was resent. It did not happen again on a retry. If players report holes that vanish on
  relog, look at `BuildingPlacer` sending 25k changes per tick with `UPDATE_CLIENTS`.

### Not yet checked by hand

- `.schem` pastes in Axiom and WorldEdit (door at the paste point).
- Placement speed for colossal (~500k blocks).

## Unreleased: harbours (2026-12)

Docks, ships and dockyards: nine building types in three groups, `BuildingType.harbour()`.

- **Datum** (`small/Harbour`): y=0 is the first block of air above the water, y=-1 the top layer of water. x runs from the shore
  out to sea, or stern to bow. The working level is *Quay height*, shared by every type so that decks and gangplanks meet.
- **Water** (`small/Tide`): the last step floods from outside. Shaped blocks the sea reaches are waterlogged; empty space it cannot
  reach becomes `cave_air`, so rooms below the waterline are cleared and stay dry. A leak therefore shows up as a wet room in
  the tests, not only in the game.
- **Loose ends** (`small/Loose`): ladders and hanging lanterns with nothing to hold them come down before the flood.
  `Finish` clears lamps removed below the water, so *Lighting: None* does not let the sea in.
- **Hulls** (`small/HullLines`) are one set of curves, used by the ships and by the hull on the stocks.
- **Placing**: `CapellaMod.surface` lifts a harbour building from under the water to its surface; the screens aim at fluids for these
  types. Compose floats them at the waterline.
- **Tests**: `HarbourTest` (no wet rooms, datum), `DockTest`, `ShipTest`, `DockyardTest` (walk the routes over many sizes and
  seeds) and `HarbourGameTests`, which builds in a tank of real water and lets it tick.
- `BuildingPlacer` sends finished chunks again a second after building. Tall masts and cranes could otherwise be left black on
  the client until relog.
- **Not checked**: two players placing at once; pasting the exports with Axiom or WorldEdit. Exports carry their own waterlogging but no sea.

## Unreleased: Compose mode (2026-12)

A separate mode for laying out many buildings on real land. The generator screen gains only the button that opens it.

- `core/compose` is free of Minecraft. `Project` holds `Piece`s and `Link`s; `Composer` turns it into `Cells` (one block per
  place, highest `Layer` wins) from a `Ground`. `PieceBuilder` does earthworks, `LinkBuilder` links, `Sockets` finds doors,
  walks and floors to connect to. Same project and land, same blocks: the client's ghosts rely on it.
- `fabric` keeps the project and the land it replaced in the world folder, and applies only the difference, a slice per tick.
- Links are built last, on the land as the pieces leave it (`Site`): piers avoid buildings and other links, steps leave a yard
  through its edge, and a corner look-out is dropped if anything else stands in its place.
- `Doors` changes doorways on the finished blocks of a piece, so every building has them and no generator knows about them. A
  `Door` says where one *was* and where it *is* (either may be missing), unturned and by height above the floor there; it is part of the
  piece, so undo, saving and copying needed nothing new. `Doors.aim` works out which wall was meant by what the mouse hit; `fit` finds
  room near it or says why there is none (`capella.compose.door.problem.*`). A door that stops fitting after the building changes is
  kept, marked red, and comes back when there is room again.
- A door that was put in is a socket ending in `.d<id>`, which links find on whatever floor it is now. Ids are never used
  again (`nextDoor` in the piece), so a link that lost its door does not take the next one. Where a new door takes the place of a
  connection point, `Shape.replaced` sends the links joined there to the door. `Composer.Shape.end` answers all of this. `PieceBuilder` hangs the
  balcony, unless there is ground less than three below or a link has arrived.
- `GeneratorScreen` has a second constructor for a building in a project: same screen, but it hands back the settings instead of
  placing, and leaves the remembered ones alone.
- `Masses` builds the parts, `Grid` the many-naved minster, `Courtyard` the courts. Chalk stone, roof colours, sparse windows
  and outside lights are ordinary settings.
- `Walker` (tests) walks as a player does. Keep using it: most real faults were stairs cut by a neighbour, not ugly walls.
- Not split: a yard is one level. Vary height by giving neighbours different levels.
- Not checked: two players composing at once; locking and *Finish* by hand in the screen.

## Unreleased: cathedrals to play in (2026-12)

The aim is survival (CTM) maps: spaces to fight and climb through, symmetrical where it shows, and
nothing handed to the player that the map maker did not choose.

- **Seams and symmetry**: west towers stand on the church's own wall lines, the nave roof dies into
  them, and openings, piers and buttresses are set out from the axis. Nave widths are even.
  `cathedral/Symmetry` mirrors the finished north half on to the south.
- **Outside** (`cathedral/Facade`): stepped and gabled portals, a rose with niches below it, coped
  gables, crested ridges, banded slates, and octagonal ribbed spires with crockets and lucarnes.
  `Detailer.Options.GRAND` keeps to panels big enough to read. Lancet tracery, one west tower or a
  small front keeps a pointed west window instead of the rose.
- **Inside** (`CathedralRooms`, `NaveTiers`): stairs and rooms up every tower, a bridge behind the
  west front, doors to the aisle roofs and the roof space, sunk nave bays and transepts.
- **Great towers**: one wall stair replaces the ladder; whole floors alternate with galleries.
- **New settings**: *Tower rooms and stairs*, *Nave floor* (tiered or level) and *Usable blocks*.
  The last is off by default: `Finish.plain` swaps beds, chests, barrels, workstations, bells and
  the like for plain blocks, in every building.
- **Old settings still decode**, but the same seed no longer gives the same building.
- `CathedralRoutesTest` checks mirror symmetry and walks every route on foot.

## v1.4.0 (2026-11-06): preset collections, towers and walls (PRs #3 + #4)

- **Castle towers and walls** come from PR #4 (`core/small/Fortification`, `TowerInterior`); see
  `docs/CASTLE_HANDOFF.md`. An earlier, separate wall generator on PR #3 was dropped in its favour.
- **Preset list**: five foldable collections (`Params.Group`, a field on every `BuildingType`):
  Churches, Abbey churches, Cathedrals, Towers (bell tower, the three great towers, and the square
  keep, round watchtower and Gothic turret) and Walls (curtain, high curtain, arcaded, low
  enclosure). This replaces PR #4's single Castles group and the old `large()`/`group()` helpers.
  Folds persist in `config/capella-client.properties` (`presets.collapsed`); the current preset's
  collection is always open on arrival.
- **Fixed**: picking a preset of another type ran the type-change reset, so its sizes were replaced
  by the type's defaults (Norman priory came up at 90×40×44, Reset lit). Hidden before because the
  Cathedral preset uses the default sizes.
- **Basic settings**: abbey churches show East end and West towers (what tells the presets apart)
  instead of Storeys and Transepts; cathedrals add West towers. Labels can be overridden per type
  (`capella.param.<key>.<type>`, `capella.value.<key>.<value>.<type>`): a wall's Width reads
  *Thickness*.
- block-scraper now renders 12 chunks (was Fabric's 5), so whole buildings are visible in shots.

## Follow-ups the user has asked for (not started)

- **Floor tiers**: a nave floor that is not one flat plate. Capella drives this from a painted
  `platform` field (`cathedral/platform.ts`, `mezzanine.ts`); the port would drive it from a param.
  The shell's floors are `Parts.floorSlab` today, exactly where the TS called `levelledSlab`.

## Environment

- **Cloud**: run `./gradlew :core:test -PcoreOnly --max-workers=1`. Maven Central rate-limits
  parallel downloads (HTTP 429); serial works. `maven.fabricmc.net` is blocked, so `fabric/`
  cannot be built there.
- **Oracle**: needs the gothic checkout with `pnpm install`; see `docs/PORTING.md`. `blocks.txt` is
  not committed (up to 26 MB). Regenerate it with `dump.mts` when a digest mismatches, then diff it
  with `tools/oracle/compare.py blocks`.
