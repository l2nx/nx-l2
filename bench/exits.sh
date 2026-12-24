#!/usr/bin/env bash
# exits.sh red | green | summons <machine> | alone <machine>
set -u
D=chronicles/high-five/server/src/main/java/app/l2nx/highfive/network/Disconnection.java
BASE=d6126be9a5
if [ $1 = red ] || [ $1 = green ]; then
  [ $1 = green ] || git checkout -q $BASE -- $D
  ./gradlew :chronicles:high-five:server:test --tests '*DisconnectionTest' > /tmp/test.log 2>&1
  grep -E "FAILED|BUILD|tests completed|Expecting|error:" /tmp/test.log | sed "s/^ */TEST $1 /" | head -20
  exit 0
fi
export CROWD=2500 SUMMONS=$([ $1 = summons ] && echo true || echo false)
[ $(($2 % 2)) = 1 ] && O="old new" || O="new old"
for CODE in $O; do export CODE
git checkout -q HEAD -- $D
[ $CODE = new ] || git checkout -q $BASE -- $D
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "CROWD (some|in|end)|LEAVE |LOST |error:|BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM $CODE /" | head -40
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
