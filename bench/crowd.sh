#!/usr/bin/env bash
# turns: all kinds take turns, as before; quarter, half: a fight first, that much for the others while it lasts. A minute each in a process of its own.
set -uf
M=chronicles/high-five/server/src/main/java/app/l2nx/highfive/partition/MassWork.java
S=:chronicles:high-five:server:test
case "$1" in
arch) exec bash bench/part.sh green 200 :chronicles:high-five:boot:test '*architecture*' ;;
green) exec bash bench/part.sh green 20 $S '*MassWorkTest*' ;;
red) git show 7c1db333ce:$M > $M; exec bash bench/part.sh red whatItDidWhileNothingWaited $S '*MassWorkTest*' ;;
esac
BAD=0
for PART in "$@"; do
export STORM_SECONDS=${SECONDS_OF:-55} SCENE=storm PASS_FORM=$PART
H=chronicles/high-five/server/src/main/java/app/l2nx/highfive/skill/CrowdHit.java
git checkout -q $GITHUB_SHA -- $M $H
[[ "$PART" == blow-old* ]] && git show 6ec917d829:$H > $H
echo "FORM == $PART "
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *SCENE |error:|^BUILD|FAILED|OutOfMemory|IllegalState" /tmp/t.log | cut -c1-1100 | sed "s/^ */FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE storm END" /tmp/t.log || { BAD=1; grep -A20 -m2 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | sed "s/^/FORM   /"; }
done
exit $BAD
