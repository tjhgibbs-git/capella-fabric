# Capella: gothic church generator for Fabric (Minecraft 26.4)

Generate a wayside chapel, a village church with its west tower, an abbey church, a full cathedral,
a free-standing tower or castle keep, or a stretch of castle wall. Preview it
live in a GUI, then **build it where you stand** or **save it as a schematic** for Axiom,
WorldEdit or 14erEdit.

![The generator](docs/images/gui.png)

![A village church, built in the world](docs/images/village.png)

Small churches (chapel, parish church, bell tower) are built block by block: two-thick walls with
buttresses, a plinth and a cornice, coped gables with crosses, steep roofs, a chancel, a porch, a
bellcote or a staged west tower with a louvred belfry and a bell, and a spire, saddleback or
parapet on top. The seed also chooses the interior: conventional or facing seating, patterned floors,
raised sanctuaries with one to three steps, sunken naves two or three blocks below the doorway,
and west balconies reached by stairs. Compact buildings use arrangements that fit their size.
Porches vary in side, bay, width and depth, while the west door remains the placement origin.

![Seeded interiors, shown with the roofs removed](docs/images/interior-variants.png)

Great towers (west tower, spire tower, belfry) are cathedral-scale and also built block by block:
three-thick walls, stepped angle buttresses rising into pinnacles, stages spaced to the tower width, with more floors as height increases, a deep
stepped portal, a louvred belfry with several bells, and battlements, a needle spire or a
saddleback.

Every building is then dressed by a detail pass (`core/detail/Detailer`) that works on the blocks:
a plinth and pier bases, string courses and capitals, corbel-table cornices, hood moulds, shafts
in re-entrant corners, blind arcading carved one deep into flat walls, quoins and set-off
weatherings. The off-centre stair turret beside a cathedral's west front is now off by default
(*Stair turret* under All settings).

Cathedrals are furnished inside: a stone runner up the nave, pews with transverse passages, a
pulpit and a font, a screen with a loft across the entrance to the choir, stepped choir stalls
under a canopy, the altar on a
dais, low chandeliers, aisle lamps and stone candlestands. Seeded side bays provide quiet reading,
votive and memorial spaces while keeping the main routes open. Switchback stairs at the
west end of the outer aisles climb to guarded galleries, with supported bridges across the
transepts. The galleries are roofed at the clerestory sill, and carved bosses mark where the vault
ribs cross. Furnishings, gallery stairs and bosses can each be turned off under *Interior* in
All settings. An east end with an ambulatory has a ring of walk for
every aisle, vaulted, leaded and glazed, so the aisles run on round the apse.

Every tower can be climbed, with rooms and galleries on the way to the bells. A bridge crosses behind
the west front, doors lead out to the aisle roofs and up into the roof space, and the nave floor
steps down between its piers. *Tower rooms and stairs* and *Nave floor* turn these off.

Buildings come without usable blocks: no beds, chests, barrels, workstations or bells, only plain
blocks in the same shapes. *Usable blocks* puts the real ones back.

Abbey churches sit between the two: the cathedral generator on a compact section (one-block arch
rings, three-block galleries and wall passages, slimmer piers and buttresses), so a nave of twelve
to twenty blocks still has an arcade, a gallery with balcony arches onto the nave, a clerestory wall
passage, a vault, and flying buttresses with pinnacles. Single-file switchback stairs climb to the
galleries in the narrower aisles, and the nave hangs single lanterns instead of chandelier rings. They
take the cathedral settings (storeys, transepts, east end, towers, piers, tracery).

Cathedrals use a faithful Java port of the cathedral path of
[Capella](https://github.com/tjhgibbs-git/mc-gothic-generator), fitted to the size you ask for.
The GUI, placement and export code come from
[Sylvan](https://github.com/tjhgibbs-git/tree-generator-fabric).

Castle towers have distinct silhouettes: a broad keep with four full-height octagonal corner
turrets, a round watchtower with a battered plinth and a corbelled fighting crown, and a Gothic
turret with set-off buttresses, leaded pointed windows, pinnacles, gabled dormers and a tall
copper pavilion roof. Recessed portals, hood moulds, projecting stage strings and restrained
stone mixes give each elevation depth. Walls have splayed buttress feet, arch surrounds,
corbel tables, capped merlons and stone coping.

![Offline geometry previews of the castle presets](docs/images/castles.jpg)

![Tower interiors with the exterior removed](docs/images/tower-interiors.jpg)

**Ruination** lets any building fall into decay, in four seeded states after *Intact*: *Weathered*, *Breached*,
*Ruined* and *Remnants*. Roofs open first, walls break down from their joins in stepped scars, ways in are broken
through at the ground, and what has lost its hold falls. Most of it is simply gone; a little lies as rubble you can
walk over. The same seed always falls the same way, and another seed falls differently. From *Ruined* on, upper floors
may be out of reach and bridges may have gaps too wide to jump: bring blocks.

![The nave of a ruined cathedral](docs/images/pr-ruination/cathedral-nave.jpg)

## Using it

Press **H** to open the generator.

- **Presets** (left), in collections you can fold away by clicking their heading (a folded one
  shows how many presets it holds; the folds are remembered): *Churches* (wayside chapel, chapel,
  village church, parish church, town church, round church, stave church), *Abbey churches* (Norman priory, collegiate church, abbey
  church), *Cathedrals* (Romanesque, cathedral, minster, flamboyant, desert basilica, great church,
  colossal), *Towers* (bell tower, great west tower, spire tower, belfry, square keep, round
  watchtower, Gothic turret) and *Walls* (curtain wall, high curtain wall, arcaded wall, low
  enclosure wall). Hover a preset for a description.
- **Houses**: `townhouse`, `cottage` and `farmhouse`, with their House layout and House roof settings, and four more on
  plans of their own. Two are small: `cabin` (round logs, a fieldstone chimney and a sleeping loft up a ladder) and `fishercottage`
  (rubble net store below, limewashed rooms above, reached by an outside stair). Two are big: `manorhouse` (a Tudor E-plan
  in brick and timber framing, a hall between two wings) and `coachinginn` (an arch through to a galleried
  yard, with taproom, lodgings and stables). House roof and Furnishings apply to all of them.
- **Lighthouse** (`lighthouse`, with the towers). A round tower that narrows from a broad foot, 18 to 80 blocks to its
  gallery and 11 to 25 across, with a room on every floor, and a stair, then a ladder, all the way up to the lamp. **Daymark** is red
  or black bands, a red spiral, white, or bare stone. Each floor has a use, from the oil store to the watch room, and a tall tower has a second gallery. **Keeper's house** adds or leaves out the cottage at its foot.
  `timberlighthouse` is eight-sided, of pale boards and dark posts on a fieldstone storey under a copper cap. `pharos` is an
  ancient one in sandstone: a square stage with a battlemented terrace to walk, an eight-sided stage, a round one, and an open fire on top.
- **Fountains and wells** (`marketfountain`, `grandfountain`, `palacefountain`, `wallfountain`, `washhouse`, `villagewell`, `wellhouse`, a group of their own).
  The market fountain is a stone column with a spout on each side and a lamp in an open tabernacle over them; the grand one is a four-lobed pool with
  bowls that brim over one into the next. Both are up to 33 across. The palace fountain, 37 to 49 across, has three terraces of falling water round a
  tall jet, gilded sea horses and winged figures, swans in its bays and arcs of water from the rim. The wall fountain is a spout in a niche over a trough,
  for a street or a yard, and the wash house a long pool under a tiled roof on posts. They take any stone. The water is placed as it would run, so it
  stays where it is. The village well has a jar on a windlass under a small shingled roof; the well house is an arcaded stone one with four gables. Both are real
  shafts with a ladder, down to a cistern with a walk round its pool: a cool store under the one, a shrine under the other. They go ten blocks down.
  The **Fountain** setting switches between the seven.
- **Side entrance** (wayside chapel, chapel, village and parish church): the door in the side and its porch. Switch it off for a plain
  wall, for instance on a cliff.
- **Town church, round church, stave church.** Larger churches, each on its own plan. The *town church*
  has arcades and aisles under a clerestory, a chapel and vestry beside the chancel, a two-storey
  porch, and a west tower whose stair leads to a ringing chamber, clock, belfry and the aisle, nave
  and chancel roofs. The *round church* is a knights' church: a ring of piers under a drum and cone,
  a gallery over the vaulted aisle, battlements to walk, and a chancel raised over a crypt. The
  *stave church* is tarred timber in stacked roofs with dragon heads, an open gallery round the foot
  and a second gallery among the staves; its Timber setting picks the wood. Every floor and roof walk
  is reached by stairs; one ladder climbs to the stave church's bell.
- **Castle towers and walls** (square keep, round watchtower, Gothic turret; curtain, arcaded and
  enclosure walls). Walls have independent Length (9–160), Width/thickness
  (5–11), Height (5–40) and Wall walk controls. Wall ends have no ladders or access
  structures, so they join cleanly to towers and other wall modules. Towers have Width (13–35),
  Height (12–96) and an Access choice: Stairs (default), Ladder, Stairs and ladder, or None
  (compact towers offer Ladder or None). Stair handrails are off by default.
  Floor spacing sets the approximate storey height (5–12 blocks); Vary floor heights
  redistributes the intervals with the seed while preserving the top deck. Furnishings toggles
  encounter cover, barricades and room lighting. Stair flights and landings keep the same width
  through their exits: two blocks in normal towers, one in compact footprints. Where there is
  room for clear circulation, alternate galleries open firing angles across
  a central shaft, with a narrow guarded bridge and a perimeter stair route. The keep's corner
  turrets have level firing rooms and short climbs to their battlements.
  Height measures to the deck; parapets and roofs rise above it. Wall walks have open ends
  for joining segments. Wall placement starts at the centre of the west end; tower placement
  starts at the west doorway. Stone and seed work as for churches.
- **Lighting** (every building): Dim (default) swaps lanterns, torches and campfires for their
  soul versions and halves each candle cluster (a single candle stays); Bright places them as
  designed; None removes lanterns and torches and leaves candles and campfires unlit.
- **Windows** (towers, the Gothic turret, barracks and stables): Glass panes (default), Stained
  glass (a clustered noise mix of the stone's rich colours), Iron bars, or Empty. Churches keep
  their own glass. Limestone buildings use spruce, not dark oak.
- **Preview** (middle): Above / Level / Plan views, and ◀ ▶ to turn the building.
- **Settings** (right): the main settings for the kind of building you have chosen: Building type,
  Length / Width / Height in blocks, then a few choices (bell, tower top, east end, west towers,
  wall towers, gatehouse, stone).
  **Stone** picks the palette: Limestone (default), Deepslate, Sandstone, Blackstone & basalt, or
  Frost: polished calcite and calcite bricks, snow bricks, packed ice bricks and chiseled packed ice
  (Minecraft 26.4 blocks). No preset uses Frost; choose it here or with `stone=frost` in `/capella build`.
  **All settings** shows everything that applies to that type, grouped, plus the seed.
- **New seed** re-rolls the layout and stone mix. **Variations** shows six versions side by side
  (*Subtle* or *Wild*); click one to use it, right-click to pick several and save them together.
- **Save...** writes native Axiom `.bp` blueprints with thumbnails, `.schem` (WorldEdit),
  14erEdit and/or `.nbt`. Blueprints appear in `config/axiom/blueprints/Capella`.
- **Y − / +** beside Build here adjusts placement by −64 to +64 blocks; scroll over the control
  to change it, or click its value to reset. The offset is remembered between sessions.
- **Build here** (creative only) puts the west door on the block you are looking at, with the
  nave running the way you face. `/capella undo` takes it back. Anything bigger than about
  120×120×120 asks first and suggests saving a `.schem` to paste with Axiom (you can still build it).

Commands:

- `/capella place <preset> [seed]`
- `/capella build <encoded params>`
- `/capella export <preset> <axiom|sponge|structure|14eredit> [seed]`
- `/capella undo`
- `/capella presets`

Buildings include no surrounding terrain or greenery, and stand whole unless you choose a state of *Ruination*. Sunken interiors
extend below the west-door datum and include explicit excavation air in exports, so those rooms
are cleared when pasted into terrain. Smaller buildings omit balconies or sunken areas when
there is insufficient room. Existing saved parameter strings remain readable; the new seeded
layouts change the result when regenerating a small church.

## Harbours: docks, ships and dockyards

![A harbour laid out with the docks, ships and dockyards](docs/images/pr-harbour/harbour.jpg)

Three more collections, all set out from the **water's surface**. Aim at the water (or the bank beside it) and *Build here*
floats the building at the right level whatever the depth; `/capella place carrack` does the same when you stand in the water or level with it.

- **Docks**: `fishingjetty`, `jetty`, `berthedjetty` (timber on driven piles, with finger piers as berths), `quay`,
  `harbourmole` (a stone arm ending in a light tower to climb) and `grandquay`. Large quays are hollow: dry vaults, store rooms
  and a wet canal run under the deck.
- **Ships**: `fishingboat`, `cog`, `caravel`, `carrack` and `greatship`, 13 to 113 blocks long. Decks, castles, cabins, holds
  and fighting tops are all reached on foot or by ladder, and holds below the waterline stay dry. **Sails** are set, furled or
  bare; **Sailcloth** is plain, striped, crossed or tanned; **Timber** picks the planking; **Gangplank** goes out to port or
  starboard and comes down at the *Quay height*.
- **Dockyards**: `slipway` and `greatslip` (a hull on the stocks among climbable staging), `boathall` and `arsenal` (1 to 6
  gabled halls with water gates), `warehouse` and `granary` (goods floors round a hoist well), and
  `boathouse` (a wet berth with a skiff in it, rooms above, and a balcony over the water). **Ship on the stocks** runs from
  an empty slip through keel and frames to a planked hull.

Give neighbours the same **Quay height** (blocks from the water to the deck, 1 to 9) and their decks and gangplanks meet. Docks and yards grow from the shore
out to sea; stand on the bank and face the water. Everything works in Compose mode too, floating at the waterline.
`./gradlew :core:reviewHarbour -PcoreOnly` renders offline sheets to `core/build/harbour-review`.

## Compose mode: many buildings, one site

![A citadel on a sea cliff, laid out and built with Compose mode](docs/images/compose-citadel.jpg)

**Compose mode…** at the foot of the Capella screen opens a second, separate mode for laying out a whole place in the live
world. The generator and its screen are unchanged. Pick a building, see its ghost on the land, click to place it, drag to move
it; everything rebuilds itself round the change, and undo puts the land back, trees included.

- **Meeting the land.** Each building is a *terrace* (a level yard, cut in and built up), a *foundation*, *draped* (walls that
  step with the slope) or *floating*. Its edge is an earth bank, a wall, or whichever suits the drop. Walls hold back cuts
  as well as fills. A tall walled terrace gets a parapet, corner look-outs and, where no link crosses it, a vaulted undercroft.
- **Water.** Buildings take the water as they find it: stairs, slabs and posts under the real surface are waterlogged, those above it
  are dry, and rooms below it stay dry behind their doors and windows. *Stilts to the bottom* carries the piles of a jetty, boathouse or quay down to the sea floor, however
  deep; on any other *floating* building it puts posts under the floor. New docks and dockyards have it on.
- **Joining up.** Doors, wall-walks and upper floors are connection points. Join two with an arcade, roofed gallery, flying
  arch, timber trestle, rope bridge, curtain wall, steps or a lit path. Links work out their own length, slope and piers, open
  a doorway where they arrive, and keep their piers off other buildings and paths.
- **Doors.** The *Doors* tool works on any building, on any floor. Click a wall to cut a single door, double door, open arch or
  great arch; drag one to move it, along the wall, up a floor or round to another side; wall up the ones a building came with, and
  open them again. A door high up can have a balcony, or be where a bridge arrives: the bridge follows when the door moves.
- **Every setting.** The panel has the common settings. *All settings…* opens that building in the full Capella screen (tower tops,
  vaults, windows and the rest) and *Back to Compose* rebuilds it where it stands, doors and links included.
- **Parts.** Great hall, palace hall, gatehouse front, rose front, spire tower, stately tower, tiered spire and gabled keep; flying
  buttresses to set against any wall (keeps and halls can also grow their own); a minster grid
  of any number of naves and transepts, each crossing with its tower, stepping down a hillside; and courtyards: square,
  round, hexagonal or octagonal, of one or more storeys. Courtyards are in the ordinary generator too; the rest are only
  offered here.
- **Good to know.** A project is a file in the world folder (`capella/compose`). Moving or removing a building discards blocks
  changed by hand inside it: lock it to guard them, or choose *Finish* to turn the whole project into ordinary blocks.

To lay out a scene from a text file and check that players can get round it, see [docs/CLOUD_SETUP.md](docs/CLOUD_SETUP.md).

## Fabric multiplayer and dedicated servers

The same Fabric mod JAR can be installed in a Minecraft 26.4 Fabric **client** or **dedicated Fabric server**. Install Fabric API alongside it on the side(s) using the mod. The `core` generator is bundled in the mod JAR; no separate core installation is needed.

- **Client only, vanilla server, or server without Capella:** press **H** to generate, preview, change settings/variations and save local Axiom blueprints or schematics. **Build here** and its Y-offset controls are greyed out because the server does not advertise the mod's placement networking payload.
- **Client plus Fabric server with Capella:** **Build here** sends the chosen parameters to the server, which generates and places the blocks. Creative mode is required. Placement and `/capella undo` run on the server.
- **Dedicated Fabric server:** put the same built JAR in the server's `mods/` folder alongside Fabric API. Client-only GUI/keybinding classes stay in the client source set and are not loaded on the dedicated server. Players need the client JAR for the generator GUI; server-side `/capella` commands are registered by the server mod.
- **Saving:** the GUI's **Save...** exports files to the player's own computer even when connected to a server. `/capella export` writes to the server's filesystem instead.

The disabled controls use Fabric's custom-payload availability check, not just whether the client has the mod installed. A server lacking the corresponding networking hook cannot accept direct-placement requests. This does not grant block-placement rights on vanilla/Paper servers, and it does not bypass server permissions.

### Multiplayer smoke test

1. Start a dedicated Fabric 26.4 server with Fabric API and this JAR installed, join with the matching mod on a Fabric client in creative mode, and verify **Build here**, Y offset, and `/capella undo`.
2. Join an otherwise identical Fabric server without the mod, then a vanilla server. Verify **Build here** and Y-offset controls are disabled, while previews, variations and local **Save...** still work.
3. On the modded server, switch to survival and confirm placement is disabled; switch back to creative and confirm it is enabled.
4. Confirm `/capella export` saves on the dedicated server, whereas GUI **Save...** saves on the client.

## Building

```
./gradlew build                                   # everything (needs Fabric maven + Mojang)
./gradlew :core:test -PcoreOnly                   # core only, any JDK 21+, no Minecraft
./gradlew :core:renderPreviews -PcoreOnly         # PNG of every preset -> core/build/previews
./gradlew :core:renderPreviews -PcoreOnly -Ppreset=cathedral -Pseed=7
./gradlew :core:reviewTowers -PcoreOnly           # shell-free tower cutaways, floor plans and height CSV
./gradlew :core:reviewInteriors -PcoreOnly -Ppreset=cathedral,minster -Pseed=1  # -> core/build/interior-review
```

Read [docs/PORTING.md](docs/PORTING.md) before changing anything under `core/`. It covers the
porting conventions and how to regenerate the oracle from the TypeScript.

`reviewInteriors` renders player-eye views of a cathedral's generated blocks, a contact sheet,
floor and gallery clearance maps and a camera CSV. It is an offline geometry check (average block
colours, flat lighting), not a Minecraft screenshot. For a like-for-like before/after, pass the
earlier run's CSV with `-PreviewCameras=<file>` and choose the output with `-PreviewDir=<dir>`.

### Castle garrison additions

The Towers collection also includes **Sentry tower** (`sentrytower`) and **Timber watchtower**
(`timberwatchtower`). These use 7–13 block bodies and heights of 8–32 blocks, with compact
portals and optional ladder access. The stone sentry has a corbelled fighting deck; the timber
lookout has a projecting guarded gallery under a gabled roof. They do not use the large towers'
floor-spacing controls. The listed width is the body: crowns and eaves project beyond it.

The **Garrison** collection adds **Barracks** (`barracks`) and **Stables** (`stables`), with independent
Length (15–65), Width (9–21) and wall Height (5–24) controls. Storeys are five blocks floor to
floor, so raising the height adds whole storeys (two at 9, three at 14, four at 19).

The two are deliberately different buildings. The barracks is a buttressed stone block set out from
the middle of its long sides: barred lights below, shuttered ones on the first floor, crow-stepped
gables, dormers, and yard doors in both long sides from 21 blocks long. From that length stone cross
walls divide every storey into rooms; from 13 wide they carry fireplaces with an arch to either side.
Each floor has its own use: guardroom, mess, armoury and kitchen; bunks; drill floor, stores and
chapel; lodgings and lock-up; and officers at the top of three storeys or more. A stair at both ends
climbs them all, and from 11 wide ladders go on to a store in the roof. The stables have a stone
ground storey, plastered timber-framed lofts and a gambrel roof with a louvred lantern and hay doors.
Barn doors open at both gables, and the loose boxes have their own yard doors under a pentice. Above
are a hayloft, then grooms' rooms and workshops, and platforms on the tie beams joined by a walk over
the hay. Ladders (and a stair from 13 wide and 21 long) lead up. Furnishings switches off everything loose. Every storey is tested to be reachable on foot.
These are structure exports; no horses or other entities spawn.

Castle masonry now follows the storeys rather than arbitrary horizontal stripes. Keeps have
blind-arched wall panels and entrance gables, curtain walls have recessed bays and lower capped
merlons, and Gothic turret roofs have hollow interiors. Existing parameter strings remain valid.

For close inspection of keep windows, run `./gradlew :core:reviewKeepWindows -PcoreOnly`
(optionally `-PreviewDir=<directory>`). This writes close exterior and room-side views, two
successive masonry cutaways, and horizontal sill/opening slices for four keep widths. These
views use the finished generated blocks, including any overlapping stairs and furnishings.
Keep windows now use flush dressed jambs, shallow projecting sills and hoods, and reveals
that widen inward. Larger keeps have paired upper lights with stone mullions; narrower keeps
use single loops sized to fit between the corner drums. Entrance gables stay below upper windows.

### Gatehouses and wall joins

Enable **Gatehouse** on any wall type, or start with the **Square gatehouse**, **Round gatehouse**
or **Roofed gatehouse** wall presets. **Gate towers** selects square, round or roofed flanking
towers; **Gate arch** selects a flat lintel, round arch or pointed arch. **Gate** selects open,
raised portcullis, closed portcullis or closed timber. Gates are static generated blocks, so
select Open or Raised portcullis for a traversable gateway.

The gateway defaults to the centre of the wall, with a 3-, 5- or 7-block passage according to length.
Tower footprints fit the remaining space without extending past the modular wall ends. Very
short walls use compact gate piers; round profiles appear once the towers have enough width.
Low walls reduce the arch rise to preserve at least three blocks of clear height. Wall height
still measures to the wall-walk deck; tower crowns and roofs extend above it. The origin stays
at the centre of the west wall end. Tower chambers have internal floors and ladders where their
size allows, with ground doors off the gate passage. Enabling Wall walk connects the curtain
through both tower chambers and across the gateway; disabling it closes the outer walk doors.

Buttresses now have full-width capitals bonded into the cornice, exposed weathering caps and
continuous supported ledges. The cornice aligns with a gatehouse abutment collar before round
towers curve away. Layered geometry reviews are available with
`./gradlew :core:reviewWallJoins :core:reviewGatehouses -PcoreOnly`.

**Gatehouse position** moves the complete gatehouse along the wall: 0% towards the placement
end, 50% centred, 100% towards the far end. Both towers retain their size and leave a wall-end
column for joining. Short modules with no spare length have no travel. The setting is saved as
`gate_position` (0–1); older parameter strings retain the centred default.

Gothic turret dormers now have recessed cyan panes, pointed heads and a stone mullion, with
open reveals through the roof into the attic. Their gabled caps and cheeks return into the
sloping roof. Use `./gradlew :core:reviewGothicDormers -PcoreOnly` for close and layered views.

### Bridges and sentry detail review

The **Bridges** collection offers `suspensionbridge` (tapered stone pylons, swept timber cables and chain hangers),
`gothicbridge` (ribbed pointed arches on cutwater piers with refuges), `stoneviaduct` (round arches and dressed rings),
and `timbertrestle` (cross-braced timber bents, zigzag side bracing and stone feet). All use the selected stone's
matching material suite. Length ranges from 17–129, width from 5–17 and height from 5–32 blocks
(5–48 for the Gothic bridge).
**Height measures support depth below the deck**; suspension pylons also rise that far above it.
The placement point is the first landing's centre at walking level, so place it at bank/deck
height. Supports extend down into the valley; these are fixed-depth structures, not terrain-adaptive.
There is a one-block landing apron at each end.

**Heading (x 22.5°)** selects 0–15 relative to the usual player-facing placement direction.
For example, 0 is straight ahead, 2 adds 45°, 4 adds 90°, and 15 adds 337.5°.
**Slope (%)** ranges from -25 to +25. Positive climbs from the starting landing toward the far
end; negative descends, and zero stays level. A 65-block bridge at +25% rises 16 blocks.
The deck uses half-block terraces so players can walk up or down without jumping; the final
rise is rounded to the nearest half block. Rails, arches, cables, lighting and supports follow
the grade. The origin remains at the starting landing, and both end aprons stay level with
their landing. The slope limit keeps the terraces walkable at all sixteen headings.

The heading and slope are saved in parameter strings and shared by previews, placement and exports.
Diagonal structures are rasterised onto Minecraft's block grid; stairs, logs and other directional
states use their nearest supported cardinal orientation. Decks follow the selected grade with continuous railings
and two blocks of clear headroom through the roadway.

#### Gothic bridge options

The Gothic bridge has its own builder (`core/small/GothicBridge`) and four more presets:
`fortifiedbridge` (lancets, battlements, pinnacled cutwaters), `arcadedviaduct` (three tiers
with gallery walks), `townbridge` (broad drop arches, raised footways, pierced parapet) and
`tudorfootbridge` (narrow, four-centred arches). Arches are true struck curves: the face order is
one block larger and the soffit ribs one block smaller, all concentric, with upturned stairs
smoothing every step of the intrados. Crowns sit level under each tier.

- **Arcade tiers** (1–3) stack arcades. Upper tiers stand on the lower piers; the top tier
  always splits each lower bay into a finer arcade. Tiers that would be under 7 blocks are dropped.
- **Upper tier height** (7–24) sets the height of every tier above the lowest. The lowest arcade
  takes the rest, and keeps at least 8 blocks.
- **Arch span** (5–25) is the target clear span of the lowest arches. The count is fitted to the
  length, and spans are evened out symmetrically about mid-span. If an arch would not fit the
  tier's height, the bay is split more finely.
- **Arch form**: equilateral, lancet, drop or four-centred (Tudor).
- **Walkways**: deck only, raised kerbed footways (width 9+), tier galleries, or both. Galleries
  run along the top of each lower tier, under the arches above and through the piers. A spiral
  stair turret at each end, on the downstream face, links every gallery to the deck. The turret
  is built square to the world grid after the bridge is turned, so it climbs cleanly at all
  sixteen headings; a short passage joins it to the turned bridge.
- **Parapet**: solid, pierced (an arcaded course of little stepped arches at eye level) or battlemented.
- **Cutwaters**: capped (stepped weathering below the deck), refuges (pointed recesses in the
  parapet, for piers 5 wide) or pinnacles. Above a multi-tier bridge's lowest tier, buttress
  strips carry these up to the deck on corbels.

`./gradlew :core:reviewGothicBridges -PcoreOnly` renders offline sheets of the presets, arch forms,
deck options and the tiered viaduct to `core/build/gothic-bridge-review`. In-game review images
are in `docs/reviews/gothic-bridge/`.

The sentry tower now has two-course masonry, splayed arrow-loop reveals, stepped angle piers,
a framed level entrance and a corbelled crown. The ladder still reaches every five-block floor
and exits onto the fighting deck; compact towers keep ladder/none access choices.

Generate close-ups, cutaways (including the floors and ladder), bridge sections, uphill/downhill views and all sixteen
heading contact sheets without launching Minecraft:

```sh
./gradlew :core:reviewSentryBridges -PcoreOnly
```

Output: `core/build/sentry-bridge-review`. These use finished block geometry and average colours;
Minecraft texture, collision and lighting checks remain part of the in-game review.
