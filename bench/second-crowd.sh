#!/usr/bin/env bash
# second-crowd.sh units | seeds | red-two | red-seeds
set -eu
S=:chronicles:high-five:server:test
E=chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity
T=chronicles/high-five/server/src/test/java/app/l2nx/highfive/entity/CrowdViewsTest.java
many() { sed -i "s/longs = {1, 2, 3, 4, 5, 6, 7, 8}/longs = {$(seq -s, 1 300)}/" $T; grep -q "299,300" $T; }
old() { git checkout -q feb8765089 -- $E/ClientView.java $E/Parting.java; ! grep -q "part(Parting" $E/ClientView.java; }
case $1 in
  units) bash bench/part.sh green 500 $S '*highfive.entity.*' '*highfive.replication.*' ;;
  seeds) many; bash bench/part.sh green 300 $S '*CrowdViewsTest' ;;
  red-two) old; bash bench/part.sh red whoLeavesWithASecondCrowd_shouldBeNobodysViewer $S '*CrowdViewsTest' ;;
  red-seeds) old; many; bash bench/part.sh red numbersOfAnObject_shouldBeThoseOfItsViewers $S '*CrowdViewsTest' ;;
esac
