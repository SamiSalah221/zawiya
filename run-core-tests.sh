#!/bin/bash
# Runs the rule tests without Android. Needs kotlinc on PATH or KOTLINC set.
set -e; cd "$(dirname "$0")"; K=${KOTLINC:-$(dirname "$(which kotlinc)")}; T=$(mktemp -d)
javac -nowarn -d $T/j $(find app/src/main/java -name '*.java')
$K/kotlinc -cp $T/j -d $T/k app/src/main/kotlin/com/samisalah/zawiya/core/*.kt app/src/test/kotlin/CoreTest.kt $(ls app/src/test/kotlin/*Rules.kt 2>/dev/null)
$K/kotlin -cp $T/k:$T/j CoreTestKt app/src/main/assets/masajid/icc-tempe.csv
