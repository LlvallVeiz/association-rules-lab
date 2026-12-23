#!/usr/bin/env bash
# Compile and run the Apriori vs FP-Growth demo. Extra args go to Main,
# e.g. ./demo.sh --classic --minsup 0.6   or   ./demo.sh --help
# Requires JDK 21 (javac/java on PATH, or JAVA_HOME pointing at a JDK 21).
set -euo pipefail
cd "$(dirname "$0")"

if [ -n "${JAVA_HOME:-}" ]; then
  JAVAC="$JAVA_HOME/bin/javac"
  JAVA="$JAVA_HOME/bin/java"
else
  JAVAC=javac
  JAVA=java
fi

mkdir -p out
find src -name '*.java' > out/main-sources.txt
"$JAVAC" -d out @out/main-sources.txt
"$JAVA" -cp out lab.association.Main "$@"
