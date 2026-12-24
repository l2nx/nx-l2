#!/usr/bin/env bash
set -uf
C=chronicles/high-five/server/src/test/java/app/l2nx/highfive/entity/CrowdViewsTest.java
case "$1" in
arch) bash bench/part.sh green 200 :chronicles:high-five:boot:test '*architecture*' ;;
server) bash bench/part.sh green 3000 :chronicles:high-five:server:test '*' ;;
seeds) L=$(seq -s ', ' 1 300); sed -i "s/@ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})/@ValueSource(longs = {$L})/" $C; grep -c "299, 300" $C
  bash bench/part.sh green 300 :chronicles:high-five:server:test '*CrowdViewsTest*' ;;
red) sed -i 's/clientView().address()/getPort()/' chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity/Viewers.java; git diff --stat | cat
  bash bench/part.sh red broadcast_shouldReachTheOthers :chronicles:high-five:server:test '*CrowdViewsTest*' ;;
esac
