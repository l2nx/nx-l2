#!/usr/bin/env bash
set -uf
H=app.l2nx.highfive.boot.integration.HighFiveApplicationTest
case "$1" in
engine) bash bench/part.sh green 2 :engine:core:test '*LinkedClassesTest*' ;;
play) bash bench/part.sh green 200 :chronicles:high-five:boot:test "$H" "$H\$*" ;;
red) git show 351d018117:engine/core/src/main/java/app/l2nx/engine/core/partition/LinkedClasses.java > engine/core/src/main/java/app/l2nx/engine/core/partition/LinkedClasses.java
  bash bench/part.sh red loop_shouldLoadNoClass_onceTheServerHasStarted :chronicles:high-five:boot:test "$H" "$H\$*" ;;
esac; CODE=$?
[ -f /tmp/inplay.txt ] && { echo "FORM classes $(wc -l < /tmp/inplay.txt)"; sed 's/^/FORM   class /' /tmp/inplay.txt; }
[ -f /tmp/meta.txt ] && sed "s/^/FORM /" /tmp/meta.txt; grep -rhoE "lambdas made by the loop[^0-9]*[0-9]+|Linked [0-9]+ classes in [0-9]+ ms" chronicles/high-five/boot/build/test-results | sort -u | head -4 | sed "s/^/FORM /"
exit $CODE
