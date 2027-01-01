# Ships

Fishing boat, cog, caravel, carrack and great ship. Pictures: `docs/images/pr-quality/ships/`.

| Ship | What was wrong | What changed |
|---|---|---|
| All decked ships | Open stairs were rows of loose steps. Strakes of stripped log showed sawn ends at the stern, the bow and every step of the side. Nothing to anchor with | A string under every flight. Planking in wood without end grain. An anchor on each bow from 25 long. Longer streamers |
| Fishing boat | Tanned sail was terracotta with speckled granite steps; the "net locker" of its description was missing | Sail all of brown wool. A net locker with a coiled line, a lantern on the sternpost, a lower stem |
| Cog | Shrouds were a single wandering fence; plain sides | Shrouds two wide, standing abreast of the castle stairs. Deck beams run through the planking, as on the Bremen cog |
| Caravel | Poop cabin empty; white sills like loose planks across the stern; bare foredeck | Bunk, chest and books right aft in a narrow poop. Sills of the ship's own oak. A windlass on the foredeck where there is a way past it (seen at 50x13 and 65x17; the preset is too narrow) |
| Carrack, great ship | Cabins, forecastles and berth deck were long bare halls; two cargo decks alike; berths without a window | Every deck has a use (below), the long cabins are divided, lidded side lights along the berth deck |

Uses of the big ships' decks: casks aft, cargo and cable in the hold; on the great ship an orlop with armourer, boatswain, carpenter and sickbay; hammocks and
mess tables; the whipstaff and officers' cabins in the steerage; charts, tables and arms in the council cabin; the captain's cabin; a hooded
brick hearth in the forecastle; pikes and butts above it.

Checked in game: smallest and largest of the boat, cog and caravel, the smallest carrack, the presets, each choice of sails, sailcloth, timber and gangplank on at least one ship,
and a ruined cog and carrack. Tests added to `ShipTest`: `stairsAreCarried`, `noDeckOfABigShipIsABareHall`, `berthDecksHaveLights`.

## Learnings
- `joinGoals` used to reserve its ways down the centreline, so the tables that were meant to stand there never fitted. Ways now follow the lanes.
- `ShipFittings.row` and `sides` set out pieces that always leave a way round; they need |z| 3 to 4 kept as lanes, so ships under 19 wide do without.
- The cameras `ingame.py` picks miss the cabins. At level y use `--cam=3.5,y,<fore end>,160,10`, which looks aft past the mast.
- Big ships photograph half drawn: take every picture again with `--keep`.

## For the dockyards
- `ShipHull.lay` now turns `_log` into `_wood`. `ShipHull.plank` still returns `_log`, so `Stocks`, which sets its own planks, still shows end grain.
- `ShipTimbers` for spruce has oak carving instead of birch. `HullLines` and `HarbourKit` are unchanged.

## Not done
- The hull curves themselves: they read well. The cog keeps a flat transom, where the real ones were sharp at both ends.
- The brown of a tanned sail has no reef bands: every second colour tried looked garish.
- The largest carrack (121 long) was not looked at in game, only tested; the great ship preset is 113.
