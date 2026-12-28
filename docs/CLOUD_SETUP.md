# Setting up a cloud session

How to get from a bare Linux container to a running Minecraft client that takes screenshots of Capella. Written from a session on
Ubuntu, 4 cores, 15 GB, no GPU. Once downloads are cached, a client starts in about 50 seconds.

## 1. Tools

```sh
sudo apt-get install -y openjdk-25-jdk          # Minecraft 26.4 needs Java 25
export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
```

Hosts the build needs beyond the usual package registries: `maven.fabricmc.net`, `piston-meta.mojang.com`,
`piston-data.mojang.com`, `libraries.minecraft.net`, `resources.download.minecraft.net`, `api.modrinth.com`, `cdn.modrinth.com`.

## 2. block-scraper, 26.4 branch

Capella's client is driven by [block-scraper](https://github.com/tjhgibbs-git/block-scraper). Its default branch is for another
game version, so use a worktree of `26.4`:

```sh
cd block-scraper
git fetch origin 26.4
git worktree add --detach ../block-scraper-26.4 origin/26.4
../block-scraper-26.4/scripts/setup-headless.sh                      # Xvfb and Mesa's software renderer
git -C ../block-scraper-26.4 apply ../capella-fabric/tools/compose/block-scraper-26.4.patch
```

The patch does two things that block-scraper did not when this was written:

- `world --seed N`, so a mountain found once can be gone back to;
- `render-distance` tells the server too. Without it, land more than about five chunks away never arrives.

Tell Gradle where it is, once, in `~/.gradle/gradle.properties`:

```properties
blockscraper.dir=/path/to/block-scraper-26.4
```

## 3. Running

From the worktree, with `JAVA_HOME` set as above and `BLOCK_SCRAPER_PROJECT` pointing at this repository:

```sh
./block-scraper start --project-dir ../capella-fabric --task :fabric:runBlockScraper
./block-scraper world --creative --normal --seed 446462293116007711   # sea cliffs and a ridge near -2700, 290
./block-scraper command "tp @a -2478 112 318 101 -9"
./block-scraper open class:io.github.tjhgibbs.capella.client.ComposeScreen
./block-scraper shot shots/compose.png --wait-frames 30               # then look at the picture
```

- Do not pass `--java-home`; set `JAVA_HOME`.
- `shot` paths are relative to the block-scraper folder. Absolute ones are safer.
- Render distance: 10 to 14 for work on screens, 16 to 24 for scenery. Rendering is on the CPU, so far views are slow.
- `close`, `hud off`, `gamemode spectator` for scenery. For a blue night sky, look west at `time set 22850`.
- `reload` swaps method bodies only. New fields, methods or language strings need `stop` and `start`.
- `wait-for` on something that never comes is slow. Prefer `shot --wait-frames N`.
- Every `world` is a new save under `fabric/run/block-scraper/saves`.

## 4. Tests

```sh
./gradlew :core:test                    # about 1m40 with three forks
./gradlew :fabric:runGameTest           # a headless server, about 40 s
```

Three test forks (`maxParallelForks = 3`, for example from an init script) suit four cores. Never run two Gradle builds of this
project at once, and stop the client before a long test run if memory is short. Maven sometimes answers 429: wait ten seconds
and run again.

## 5. Compose scenes without the game

`tools/compose` lays out a whole scene from a text file on real land, draws it, and checks how it plays, in seconds.

```sh
./gradlew :core:testClasses
python3 tools/compose/heightmap.py "<save folder>" -2960 0 -2449 511 land.bin     # needs numpy; the chunks must have been saved
export HM=$PWD/land.bin HX=-2960 HZ=0
tools/compose/run.sh scene tools/compose/citadel.txt out.json out.png
tools/compose/run.sh play out.json -2619 101 250
```

- `scene` writes a project file. Copy it to `<save folder>/capella/compose/<id>.json` (the id is in `out.json.id`), open Compose,
  and it is built as if it had been placed by hand. The picture is a mirror image of the game; the project is not.
- `play` walks from a point as a player would and prints, for every floor, how much can be reached and how much is dark enough
  for monsters. Run it after moving anything: a building set a few blocks into its neighbour can cut a stair.
- A preset name that does not exist falls back to a church without complaint. Check the names against `Presets.java`.
