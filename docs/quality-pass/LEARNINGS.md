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

(filled in as groups finish)

Small churches ([churches.md](churches.md)):
- Take before pictures from a worktree at the old commit with the same `--cam`: exact pairs, at any time.
- Walk in through every door in a test, not only the front one. A church porch had been blocked at head height all along.
- To tell your failures from other people's, lay only your files over the commit you started from and run all tests there.
- `Detailer` carves at random, so take its work back where a front is drawn to be symmetrical; `SmallChurch.undress` shows how.
- The setting for ruins is `ruination=ruined`. A misspelt one, such as `ruin=`, is ignored silently: compare the block counts.
