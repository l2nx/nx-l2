#!/usr/bin/env bash
# turns: all kinds take turns, as before; quarter, half: a fight first, that much for the others while it lasts. A minute each in a process of its own.
set -uf
M=chronicles/high-five/server/src/main/java/app/l2nx/highfive/partition/MassWork.java
S=:chronicles:high-five:server:test
case "$1" in
arch) exec bash bench/part.sh green 200 :chronicles:high-five:boot:test '*architecture*' ;;
server) exec bash bench/part.sh green 3000 $S '*' ;;
esac
BAD=0
for PART in "$@"; do
export STORM_SECONDS=${SECONDS_OF:-60} SCENE=storm PASS_FORM=$PART
git checkout -q $GITHUB_SHA -- $M
case $PART in half*) export OTHERS_PART=2 ;; *) export OTHERS_PART=4 ;; esac
case $PART in turns*) sed -i 's/new Turns(EnumSet.of(Kind.HIT, Kind.FLAG, Kind.WAY))/new Turns(EnumSet.allOf(Kind.class))/' $M ;; esac
echo "FORM == $PART $(grep -c 'EnumSet.allOf' $M)"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *SCENE |error:|^BUILD|FAILED|OutOfMemory|IllegalState" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE storm END" /tmp/t.log || { BAD=1; grep -A20 -m2 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | sed "s/^/FORM   /"; }
done
exit $BAD
