#!/usr/bin/env bash
set -u
D=chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/Disconnection.java
BASE=d6126be9a5
if [ $1 = 1 ]; then
  git checkout -q $BASE -- $D
  ./gradlew :chronicles:high-five:server:test --tests '*DisconnectionTest' > /tmp/red.log 2>&1
  grep -E "FAILED|BUILD|tests completed|Expecting|error:" /tmp/red.log | sed 's/^ */RED /' | head -20
  git checkout -q HEAD -- $D
  ./gradlew :chronicles:high-five:server:test --tests '*DisconnectionTest' > /tmp/green.log 2>&1
  grep -E "FAILED|BUILD|tests completed|error:" /tmp/green.log | sed 's/^ */GREEN /' | head -20
fi
export CROWD=2500
case $1 in 1|3) O="old new";; *) O="new old";; esac
for CODE in $O; do export CODE
git checkout -q HEAD -- $D
[ $CODE = new ] || git checkout -q $BASE -- $D
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "CROWD (some|in|end)|LEAVE |LOST |error:|BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-600 | sed "s/^ */FORM $CODE /" | head -40
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
