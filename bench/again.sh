#!/usr/bin/env bash
# again.sh <new|old> <part>: the class four times, each in a fresh JVM
set -u
T=chronicles/high-five/boot/src/test/java/app/l2nx/highfive/boot/integration/HighFiveApplicationTest.java
[ $1 = new ] || git checkout -q 849ec49bc9 -- $T
for i in 1 2 3 4; do
./gradlew :chronicles:high-five:boot:test --rerun --tests '*HighFiveApplicationTest$SentAwayWithACrowd' > /tmp/t.log 2>&1
grep -E "SentAwayWithACrowd.*FAILED|^BUILD|tests completed|error:|is saved" /tmp/t.log | cut -c1-200 | sed "s/^ */TEST $1 $i /"
done
