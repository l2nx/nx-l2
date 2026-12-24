#!/usr/bin/env bash
# accept.sh <new|old>...: what the looks of 2,500 cost, both forms by turns on one machine
set -u
P=chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/protocol/p267/P267StatePackets.java
for FORM in "$@"; do export CODE=$FORM
git checkout -q $GITHUB_SHA -- $P; [ $FORM = new ] || git checkout -q d0005e74dc -- $P
timeout 600 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in)|ACCEPT )|error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-420 | sed "s/^ */FORM $FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A40 -m3 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | head -90; tail -5 /tmp/t.log; exit 1; }
done
