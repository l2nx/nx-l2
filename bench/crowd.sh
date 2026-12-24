#!/usr/bin/env bash
# crowd.sh <scene>...: each scene in a process of its own; fails unless each has been played to its end
set -u
BAD=0
E=chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity
for PART in "$@"; do export SCENE=${PART%@*}; FORM=${PART#*@}
git checkout -q $GITHUB_SHA -- $E; [ $FORM = new ] || git checkout -q a3a531b0ee -- $E/Viewers.java $E/Crowd.java
echo "FORM == $PART $(grep -c 'size++' $E/Viewers.java)"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(SCENE|COLD) |error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-900 | sed "s/^ */FORM /"
# What holds a thread without the log of the passes seeing it.
grep -iE "stall" /tmp/jvm.log | cut -c1-200 | sed "s/^/FORM GC /" | head -40
awk '/Safepoint/ {for (i = 1; i < NF; i++) if ($i == "Total:" && $(i + 1) > 10000000) print}' /tmp/jvm.log | cut -c1-260 | sed "s/^/FORM PAUSE /" | tail -12
mkdir -p /tmp/kept; N=$(ls /tmp/kept | wc -l); gzip -c /tmp/jvm.log > /tmp/kept/$N-$SCENE-jvm.log.gz; gzip -c /tmp/t.log > /tmp/kept/$N-$SCENE-scene.log.gz
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE $SCENE END" /tmp/t.log || { BAD=1; grep -A40 -m3 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | head -60 | sed "s/^/FORM   /"; tail -3 /tmp/t.log; }
done
exit $BAD
