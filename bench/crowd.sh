#!/usr/bin/env bash
# old: without the cure; new: with it; the scene for 12 s, each in a process of its own
set -uf
E=chronicles/high-five/server/src/main/java/app/l2nx/highfive
V=$E/entity/ClientView.java; F=$E/replication/system/ViewFilling.java
undo_view() { git show 10bfb9ba6e:$V > $V; }
undo_time() { git show 10bfb9ba6e:$F > $F; }
S=:chronicles:high-five:server:test
case "$1" in
arch) exec bash bench/part.sh green 200 :chronicles:high-five:boot:test '*architecture*' ;;
server) exec bash bench/part.sh green 3000 $S '*' ;;
red) undo_view; undo_time; BAD=0
  bash bench/part.sh red newcomer_shouldNoLongerWait_whenItHasGotTheLastOnes $S '*CrowdViewsTest*' || BAD=1
  bash bench/part.sh red run_shouldLeaveSearchesToLaterIntervals $S '*ViewFillingTest*' || BAD=1
  exit $BAD ;;
esac
BAD=0
for PART in "$@"; do
export STORM_SECONDS=12 SCENE=storm PASS_FORM=$PART
git checkout -q $GITHUB_SHA -- $V $F; [ $PART != old ] || { undo_view; undo_time; }
echo "FORM == $PART $(grep -c moreThanAsked $V)"
timeout 900 ./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *SCENE |error:|^BUILD|FAILED|OutOfMemory|IllegalState" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log && grep -q "SCENE storm END" /tmp/t.log || { BAD=1; grep -A20 -m2 -E "Caused by|error:" /tmp/t.log | cut -c1-250 | sed "s/^/FORM   /"; }
done
exit $BAD
