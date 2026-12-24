#!/usr/bin/env bash
# viewers.sh units | <new|old>...: the tests of the views, or the begin of a siege around 2,500, both forms by turns on one machine
set -u
if [ $1 = units ]; then
  ./gradlew :chronicles:high-five:server:test --tests '*highfive.entity.*' --tests '*highfive.replication.*' > /tmp/t.log 2>&1
  grep -E " FAILED$|error:|^BUILD|tests completed" /tmp/t.log | cut -c1-300 | sed 's/^ */FORM units /'; grep -A25 -m4 -E "Error:|Exception:" /tmp/t.log | cut -c1-220 | head -80; exit 0
fi
E=chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity
for FORM in "$@"; do export CODE=$FORM
git checkout -q $GITHUB_SHA -- $E; [ $FORM = new ] || git checkout -q 1a3603941a -- $E/Viewers.java $E/Crowd.java $E/WorldObject.java
timeout 600 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in)|ACCEPT )|error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-420 | sed "s/^ */FORM $FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A40 -m3 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | head -90; tail -5 /tmp/t.log; }
done
