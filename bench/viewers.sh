#!/usr/bin/env bash
# viewers.sh units | seeds | red
set -u
E=chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity
T=chronicles/high-five/server/src/test/java/app/l2nx/highfive/entity/CrowdViewsTest.java
case $1 in
  units) A="--tests *highfive.entity.* --tests *highfive.replication.*" ;;
  seeds) A="--tests *CrowdViewsTest"; sed -i "s/longs = {1, 2, 3, 4, 5, 6, 7, 8}/longs = {$(seq -s, 1 300)}/" $T; grep -c "299,300" $T ;;
  # Without the cure of #699: the test of two crowds and some seeds have to fail.
  red) A="--tests *CrowdViewsTest"; git checkout -q feb8765089 -- $E/ClientView.java $E/Parting.java ;;
esac
set -f
./gradlew :chronicles:high-five:server:test $A > /tmp/t.log 2>&1
grep -E " FAILED$|error:|^BUILD|tests completed" /tmp/t.log | cut -c1-300 | sed "s/^ */FORM $1 /"; grep -A14 -m3 -E "Error:|Exception:" /tmp/t.log | cut -c1-240 | sed "s/^/FORM $1   /" | head -45
