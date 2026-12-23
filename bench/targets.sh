#!/usr/bin/env bash
set -u
S=chronicles/high-five/server/src/main/java/app/l2nx/highfive
[ "$1" = after ] || git checkout 44b3dbc729~1 -- $S/entity/World.java $S/ai/CreatureAI.java
git diff --cached --stat | cat
./gradlew :chronicles:high-five:boot:test --tests '*HighFiveApplicationTest$TargetsOfWhoLeaves' > /tmp/t.log 2>&1
grep -E "error:|BUILD|FAILED|Exception" /tmp/t.log | head -12
grep -hoE '"[a-z]+ [a-z]+ / (leaver|monster):[^"&]*' -r chronicles/high-five/boot/build/test-results/test/*.xml /tmp/t.log | sort -u | sed "s/^/ROW $1 /"
grep -E " / (leaver|monster):|by a teleport|is in the world|Expecting" /tmp/t.log | sed "s/^/LOG $1 /" | head -110
exit 0
