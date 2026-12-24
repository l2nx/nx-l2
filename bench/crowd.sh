#!/usr/bin/env bash
# old: as before the change; new: exits behind each other end together. 300: a town instead of a crowd of 2,500; alone: forty leave one by one.
set -uf
D=chronicles/high-five/server/src/main/java/app/l2nx/highfive
FILES="$D/partition/MassWork.java $D/entity/ClientView.java $D/network/Disconnection.java $D/network/GameClient.java"
BAD=0
for PART in "$@"; do
export STORM_SECONDS=${SECONDS_OF:-45} SCENE=storm PASS_FORM=$PART
git checkout -q $GITHUB_SHA -- $FILES
[[ "$PART" == old* ]] && git checkout -q 032ddcd93ac3c7fbec75036b0b5c6d48f3196830 -- $FILES
echo "FORM == $PART $(grep -c letNextExitGoFirst $D/partition/MassWork.java)"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *SCENE |error:|^BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE storm END" /tmp/t.log || { BAD=1; grep -A20 -m2 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | sed "s/^/FORM   /"; }
done
exit $BAD
