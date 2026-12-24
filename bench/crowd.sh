#!/usr/bin/env bash
# crowd.sh <scene>...: each scene in a process of its own; fails unless each has been played to its end
set -u
BAD=0
N=chronicles/high-five/server/src/main/java/app/l2nx/highfive
P=chronicles/high-five/scripts/src/main/java/app/l2nx/highfive/scripts
case "$1" in
arch) exec bash bench/part.sh green 60 :chronicles:high-five:boot:test '*architecture*' ;;
stance) exec bash bench/part.sh green 5 :chronicles:high-five:server:test '*taskmanagers*' ;;
esac
for PART in "$@"; do export STORM_SECONDS=12; export SCENE=${PART%@*}; export PASS_FORM=${PART#*@}; FORM=new
git checkout -q $GITHUB_SHA -- $N $P; [ $FORM = new ] || { git rm -rq --cached $N $P; find $N $P -name '*.java' -delete; git checkout -q 2759b5c5cd -- $N $P; }
echo "FORM == $PART $(grep -c DueInTurns $N/taskmanagers/AttackStanceTaskManager.java)"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(SCENE|COLD) |error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-900 | sed "s/^ */FORM /"
# What holds a thread without the log of the passes seeing it.
grep -iE "stall" /tmp/jvm.log | cut -c1-200 | sed "s/^/FORM GC /" | head -40
awk '/Safepoint/ {for (i = 1; i < NF; i++) if ($i == "Total:" && $(i + 1) > 10000000) print}' /tmp/jvm.log | cut -c1-260 | sed "s/^/FORM PAUSE /" | tail -12
mkdir -p /tmp/kept; K=$(ls /tmp/kept | wc -l); gzip -c /tmp/jvm.log > /tmp/kept/$K-$SCENE-jvm.log.gz; gzip -c /tmp/t.log > /tmp/kept/$K-$SCENE-scene.log.gz
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE $SCENE END" /tmp/t.log || { BAD=1; grep -A40 -m3 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | head -60 | sed "s/^/FORM   /"; tail -3 /tmp/t.log; }
done
exit $BAD
