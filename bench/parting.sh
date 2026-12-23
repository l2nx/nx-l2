#!/usr/bin/env bash
set -eu
R=$PWD; J=build/libs/chronicles-high-five-server-jmh.jar
(./gradlew :chronicles:high-five:server:jmhJar > /tmp/build.log 2>&1) || { tail -60 /tmp/build.log; exit 1; }; ./gradlew --stop > /dev/null
cd chronicles/high-five/server
java -jar $J 'PartingBenchmark.sendAwayInPasses' -f 1 -wi 1 -i 1 -w 1 -r 1 -p crowd=100 -p stay=50 -p way=TOGETHER -p before=TOUCHED -jvmArgs "-XX:+UseZGC -Xms4g -Xmx4g -XX:+AlwaysPreTouch" > /tmp/smoke.log 2>&1 || true
if grep -qE "A piece of mass work failed|<failure>|ERROR|IllegalState" /tmp/smoke.log || ! grep -q "^PASS" /tmp/smoke.log; then echo "SMOKE FAILED"; grep -v NetworkMetrics /tmp/smoke.log | head -150; exit 1; fi; echo "SMOKE OK"
for stay in 50 20; do for summons in false true; do for before in TOUCHED COLLECTED; do
  rm -f /tmp/jvm.log*
  java -jar $J 'PartingBenchmark.sendAwayInPasses' -f 1 -wi 1 -i 5 -w 1 -r 1 -p crowd=2500 -p stay=$stay -p summons=$summons -p way=TOGETHER -p before=$before \
    -jvmArgs "-XX:+UseZGC -Xms6g -Xmx6g -XX:+AlwaysPreTouch -Xlog:gc*,safepoint,deoptimization=debug:file=/tmp/jvm.log:uptimemillis:filecount=0" > /tmp/one.log 2>&1 || tail -40 /tmp/one.log
  grep -E "^PASS|<failure>|A piece of mass" /tmp/one.log | sed "s/^/after $stay /" | head -80; python3 $R/bench/why.py /tmp/one.log /tmp/jvm.log
done; done; done
