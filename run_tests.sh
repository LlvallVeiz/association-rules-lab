#!/usr/bin/env bash
# Compile main + test sources and run the self-contained test harness.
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
find src tests -name '*.java' > out/sources.txt
"$JAVAC" -d out @out/sources.txt
"$JAVA" -cp out lab.association.AssociationRulesTest
