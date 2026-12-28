#!/bin/bash
# Compose without the game. Heights come from heightmap.py; HX, HZ are the map's corner, SIZE its side.
#   HM=land.bin HX=-2960 HZ=0 tools/compose/run.sh scene spec.txt out.json out.png
#   HM=land.bin HX=-2960 HZ=0 tools/compose/run.sh play out.json x [y] z
set -e
cd "$(dirname "$0")/../.."
what=$1; shift
java -Xmx5g -Dhm="$HM" -Dhx="${HX:-0}" -Dhz="${HZ:-0}" -Dsize="${SIZE:-512}" -Dyaws="${YAWS:--1.57/0.1}" -Dzoom="${ZOOM:-1.3}" -Dname="${NAME:-Scene}" \
  -cp core/build/classes/java/main:core/build/resources/main:core/build/classes/java/test \
  "tools/compose/$([ "$what" = play ] && echo Play || echo Scene).java" "$@"
