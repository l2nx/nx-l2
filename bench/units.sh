#!/usr/bin/env bash
set -eu
S=:chronicles:high-five:server:test
T=chronicles/high-five/server/src/test/java/app/l2nx/highfive/entity/CrowdViewsTest.java
case $1 in
  units) bash bench/part.sh green 2500 $S '*highfive.entity.*' '*highfive.replication.*' '*highfive.network.*' '*highfive.character.*' '*highfive.partition.*' ;;
  seeds) sed -i "s/longs = {1, 2, 3, 4, 5, 6, 7, 8}/longs = {$(seq -s, 1 300)}/" $T; grep -q "299,300" $T; bash bench/part.sh green 300 $S '*CrowdViewsTest' ;;
esac
