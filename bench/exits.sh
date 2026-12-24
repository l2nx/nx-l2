#!/usr/bin/env bash
# exits.sh <summons> <sent|quiet> <new|old>...
set -u
export CROWD=2500 SUMMONS=$1 GC=gc SENT=$2; shift 2
W="chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity/Viewers.java chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/GameClientGroup.java libs/network/src/main/java/app/l2nx/network/channel/outbound/OutboundGroup.java"
for FORM in "$@"; do export CODE=$SENT-$FORM
git checkout -q HEAD -- $W; [ $FORM = new ] || git checkout -q d6126be9a5 -- $W
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in|end)|LEAVE |LOST |PASS us)|error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-420 | sed "s/^ */FORM $FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
