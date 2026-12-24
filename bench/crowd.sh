#!/usr/bin/env bash
# The scene of the order with the class as it is handed over; green and red of its two last faults.
set -uf
M=chronicles/high-five/server/src/main/java/app/l2nx/highfive/partition/MassWork.java
case "$1" in green|red)
  cp bench/part.sh /tmp/part.sh; git checkout -qf 8de5e53d0a
  if [ "$1" = red ]; then python3 - $M chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity/ClientView.java <<'P'
import sys
def r(p, a, c):
    s = open(p).read(); assert s.count(a) == 1, (p, a); open(p, 'w').write(s.replace(a, c))
r(sys.argv[1], "while (anyWaits() && (hasTime() || (ofThoseWhoWaited < SHARE.toNanos() / QUARTER))) {", "while (anyWaits() && hasTime()) {")
r(sys.argv[1], "while (!othersWait && (waiting(kind) > 0)", "while ((waiting(kind) > 0)")
r(sys.argv[2], "if (toLeave.isEmpty()) {", "if (false) {")
P
  fi
  WHAT=40; [ "$1" = red ] && WHAT=begin_shouldLeaveToItsTurn
  exec bash /tmp/part.sh "$1" $WHAT :chronicles:high-five:server:test '*MassWorkTest*' '*ClanHallSiegeTest*' '*CrowdViewsTest*' ;;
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
