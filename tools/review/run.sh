#!/bin/bash
# tools/review/run.sh compile                 compiles core without Gradle, in seconds
# tools/review/run.sh audit|plan|function|hash ...   see Review.java
cd "$(dirname "$0")/../.."
bin="${JAVA_HOME:+$JAVA_HOME/bin/}"
if [ "$1" = compile ]; then
  mkdir -p core/build/classes/java/main core/build/resources/main
  cp -r core/src/main/resources/. core/build/resources/main/
  "${bin}javac" -nowarn --release 21 -d core/build/classes/java/main $(find core/src/main/java -name '*.java') 2> >(grep -v "^Picked up" >&2)
  exit
fi
exec "${bin}java" -Xmx3g -cp core/build/classes/java/main:core/build/resources/main tools/review/Review.java "$@" 2> >(grep -v "^Picked up" >&2)
