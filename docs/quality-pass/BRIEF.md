# Brief for each part of the quality pass

You own one group of buildings. Make each one good enough that someone who loves castles and builds in Minecraft would keep it, inside and
out, at every size and setting its sliders allow. The owner reviews the pull request from pictures and by playing.

## What the owner cares about
- These are for survival (CTM) maps: spaces to fight and climb through, on foot, with cover, more than one way round, and something to find
  on every floor. No dead boxes, no floor that is a copy of the one below.
- Symmetry where it shows. Broad surfaces read calmly; depth comes from structure (buttresses, strings, reveals, corbels), not noise.
- Nothing usable unless *Usable blocks* is on: use barrels, beds, chests and so on freely, `Finish.plain` swaps them.
- No greenery, no terrain, no rubble in an intact building. Dim light is the default and deliberate, but rooms must not be pitch dark.
- Plausible building: every thing is held up, roofs shed water, rooms say what they are for. Historic models help; name them in comments briefly.

## How to look
```
. /tmp/claude-0/s/080808184749/scratchpad/env.sh && cd <your worktree>     # JAVA_HOME and BLOCK_SCRAPER_DIR
export BLOCK_SCRAPER_PORT=<yours>
tools/review/run.sh compile                                  # 5 s, no Gradle
tools/review/run.sh audit squarekeep 1,2,3 width=13          # findings in text; groups work too: walls, houses, all
tools/review/ingame.py squarekeep --out $S/<group>           # contact sheet, outside and every floor: READ it
tools/review/ingame.py squarekeep --keep --cam "x,y,z,yaw,pitch" --out $S/<group>   # one more look at the last one placed
tools/review/run.sh test TowerTraversalTest                  # test classes by simple name; no name runs all
```
Every command starts with the two lines above: the shell forgets its folder between calls. `run.sh` prints the checkout it works in; if that is not
yours, what you saw was not your work. `audit` is a lead, not a verdict: harbour buildings start from water, sills and roof edges show as unreached. Coordinates are for a player facing
south, the building running to +z with its front at z = 0; most builder code works in its own frame with the front to the west (+x in).
Never run Gradle, start, stop or restart a client, or kill processes you did not start; the clients are shared and locked per building.

## Work
1. Look at every building of the group in game first, as it is. Save the sheets as your *before*. List what is wrong, worst first.
2. Fix in that order. Look again after every change; do not trust the code. Aim for real improvement, not touch-ups, but keep what already works.
3. Check the smallest, largest and an odd/even width, other stones (sandstone at least), two or three seeds, and the settings that apply.
   Also `ruination=ruined` (an unknown setting is ignored without a word) once per building, and a turned one is covered by tests.
4. Add or extend tests for what you fixed (reachability on foot with `Walker`, nothing floating). Do not weaken or delete a test to pass; if one
   pins behaviour you deliberately changed, update it and say so.
5. Keep saved settings readable: new settings need defaults, a `Params` entry, the lists that say which types they apply to, and en_us.json strings.
   Presets keep their ids. Compose finds doors and walks through `compose/Sockets`; keep the front door at the origin.
6. Match the code around you: small classes, plain comments that say why. Put a big new builder in its own file. No model names or tool names in code.

## Commit often
Work can stop without warning, and only what is pushed is safe: commit every step that compiles, and push about every
15 minutes and before any long look or test run. A half-finished building may be pushed if it compiles and its tests pass; say so in the message.
Small commits, each compiling, pushed straight to the pull request:
`git fetch -q origin claude/optimistic-meitner-9mxdzh && git rebase FETCH_HEAD && git push origin HEAD:claude/optimistic-meitner-9mxdzh`
(retry if somebody was faster; never force). Only touch files of your group, plus the few shared lists. End commit messages with:
```
Co-Authored-By: Claude Opus 5.6 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01JXEpxUNpJFZXzo1wRJPGyd
```
Do not open or edit the pull request, and post nothing on GitHub.

## Proof and notes
- Pictures were taken out of the repository before merging; see PR #19. While working: Pictures go in `docs/images/pr-quality/<group>/` as `<building>-before.jpg` / `<building>-after.jpg` from the same camera where possible, and the best inside
  views as `<building>-<what>.jpg`. Single game pictures (not sheets), 1280 wide, JPEG quality 85, about 15 to 25 for the group.
- `docs/quality-pass/<group>.md`: a table of building / what was wrong / what changed; then *Learnings* (things the next person should know); then *Not done*.
- Your final message: what changed per building, the picture file names with a caption each, tests added and the result of the full test run,
  anything you could not fix or check. Say plainly what is not verified.

## One section at a time
Every section has its own agent, and they work one after another (the first six overlapped). So that each starts where the last left off:
- **Starting**: read [LEARNINGS.md](LEARNINGS.md), and the page here of any finished section close to yours, before you touch code. Rebase. Reuse the
  stairs, rooms and fittings others have built rather than writing your own. If `wip/<group>.patch` exists it is a copy of your own uncommitted
  work, kept in case the machine is lost: your worktree has the original, so just delete the patch in your first commit.
- **Finishing**: add what the next one should know to LEARNINGS.md under your section's name, five lines at most, the most useful first: reusable classes
  by name, traps, what looked good or bad in game, limits of the rig. Detail belongs on your own page.

## Outside as much as inside
The owner asks for exteriors to get as much attention as interiors. For every building:
- Look from a distance, from the approach and close up, from at least two sides, by day and once at night. Judge silhouette, proportions, the foot on the ground,
  wall depth and material, window rhythm, roof line, and the way in.
- Fix what is plain, flat or clumsy, at the smallest and largest sizes too. Depth and shape come before added detail; no random patches.
- Show an outside before and after pair from the same camera for every building, and say in the notes what changed outside. If it was already good, say why it was left.

## Extra for fountains and wells
The owner asked for **three more presets** in this section. Each gets its name and description strings, a place in the preset list and the tests, and the same
quality and pictures as the rest. None may be a recoloured version of one that exists.
1. **Palace fountain** (asked for by the owner): a very grand one with many spouts, such as stands before a palace of King Ludwig II of Bavaria. Models: the
   Latona fountain and the Fama and Fortuna basins at Herrenchiemsee, and the gilded Flora group with its tall jet at Linderhof. A broad, shaped basin with a
   moulded rim; a stepped centrepiece in pale stone with gilded figures; rings of jets, arcs of water playing inwards, and one tall jet in the middle;
   smaller basins or corner groups; lit at night. Clearly the largest in the range, symmetrical on both axes, and good from a distance and from the rim.
   Water must stay where it is put: no flooding of the square, checked in game after the water has run for a while.
2. **Wall fountain** (suggestion): a small carved one against a wall, its spout pouring into a trough; for streets, courts and the sides of buildings.
3. **Wash house** (suggestion): a long roofed pool where a village does its washing, open at the sides, with sloping stone edges and benches.

## Exterior pass
After the fountains, one agent goes back over the outsides of buildings whose first pass was mostly indoors: **manor house, coaching inn, cabin, fisherman's cottage,
warehouse, granary, boathouse, and the fronts of four and five storey stables**. The rule is *Outside as much as inside* above. Rooms, stairs and ways stay as they are:
the tests that walk them must pass unchanged. Pictures go in `docs/images/pr-quality/exteriors/`, notes in `exteriors.md`.

