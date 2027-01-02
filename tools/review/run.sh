#!/bin/bash
# tools/review/run.sh compile                 compiles core without Gradle, in seconds
# tools/review/run.sh test [Class ...]        core's tests, or some of them, without Gradle (compile first)
# tools/review/run.sh audit|plan|function|hash ...   see Review.java
cd "$(dirname "$0")/../.."
echo "checkout: $PWD ($(git rev-parse --abbrev-ref HEAD))" >&2
# At most two of these at once on one machine, however many checkouts are at work.
while :; do
  for slot in 1 2; do
    exec 9>"/tmp/capella-slot-$slot"
    flock -n 9 && break 2
  done
  sleep 0.5
done
bin="${JAVA_HOME:+$JAVA_HOME/bin/}"
if [ "$1" = compile ]; then
  mkdir -p core/build/classes/java/main core/build/resources/main
  cp -r core/src/main/resources/. core/build/resources/main/
  "${bin}javac" -nowarn --release 21 -d core/build/classes/java/main $(find core/src/main/java -name '*.java') 2> >(grep -v "^Picked up" >&2)
  exit
fi
if [ "$1" = test ]; then
  shift
  jar=~/.cache/capella/junit.jar
  [ -f "$jar" ] || { mkdir -p ~/.cache/capella; curl -sSf -o "$jar" https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.13.4/junit-platform-console-standalone-1.13.4.jar; }
  mkdir -p core/build/classes/java/test core/build/resources/test
  [ -d core/src/test/resources ] && cp -r core/src/test/resources/. core/build/resources/test/
  cp=core/build/classes/java/main:core/build/resources/main
  "${bin}javac" -nowarn --release 21 -d core/build/classes/java/test -cp "$cp:$jar" $(find core/src/test/java -name '*.java') 2> >(grep -v "^Picked up" >&2) || exit 1
  pick=(); for c in "$@"; do pick+=(--include-classname ".*\\.$c"); done
  [ $# = 0 ] && pick=(--include-classname '.*Test')
  cd core && exec "${bin}java" -Xmx2g -jar "$jar" execute -cp "build/classes/java/main:build/resources/main:build/classes/java/test:build/resources/test" \
    --scan-classpath build/classes/java/test "${pick[@]}" --details=summary --disable-banner \
    --config junit.jupiter.execution.parallel.enabled=true --config junit.jupiter.execution.parallel.mode.default=same_thread \
    --config junit.jupiter.execution.parallel.mode.classes.default=concurrent --config junit.jupiter.execution.parallel.config.strategy=fixed \
    --config junit.jupiter.execution.parallel.config.fixed.parallelism=3 2> >(grep -v "^Picked up" >&2)
fi
exec "${bin}java" -Xmx2g -cp core/build/classes/java/main:core/build/resources/main tools/review/Review.java "$@" 2> >(grep -v "^Picked up" >&2)
