#!/usr/bin/env bash
# The scene of the order with the class as it is handed over; green and red of its two last faults.
set -uf
M=chronicles/high-five/server/src/main/java/app/l2nx/highfive/partition/MassWork.java
case "$1" in green|red)
  cp bench/part.sh /tmp/part.sh; git checkout -qf 1cc94f69ab
  [ "$1" = red ] && git checkout -q d2cc9f47cc -- $M
  WHAT=40; [ "$1" = red ] && WHAT=begin_shouldLeaveToItsTurn
  exec bash /tmp/part.sh "$1" $WHAT :chronicles:high-five:server:test '*MassWorkTest*' '*ClanHallSiegeTest*' ;;
esac
BAD=0
for PART in "$@"; do
export STORM_SECONDS=${SECONDS_OF:-55} SCENE=storm PASS_FORM=$PART
echo "FORM == $PART"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *SCENE |error:|^BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE storm END" /tmp/t.log || { BAD=1; grep -A20 -m2 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | sed "s/^/FORM   /"; }
done
exit $BAD
