#!/usr/bin/env bash
set -eu
R=$PWD; J=build/libs/chronicles-high-five-server-jmh.jar; nproc
(./gradlew :chronicles:high-five:server:jmhJar > /tmp/build.log 2>&1) || { tail -60 /tmp/build.log; exit 1; }; ./gradlew --stop > /dev/null
cd chronicles/high-five/server
run() { java -jar $J 'PartingBenchmark.sendAwayInPasses' -f 1 -wi 1 -i "$1" -w 1 -r 1 -p crowd=2500 -p stay=50 -p summons=$2 -p way=TOGETHER -p before=TOUCHED -jvmArgs "-XX:+UseZGC -Xms6g -Xmx6g -XX:+AlwaysPreTouch $3" > /tmp/one.log 2>&1 || { tail -40 /tmp/one.log; exit 1; }
  if grep -qE "A piece of mass work failed|<failure>" /tmp/one.log; then grep -m3 -A12 -E "A piece of mass|<failure>" /tmp/one.log; exit 1; fi; }
LOG="-Xlog:gc*,safepoint,class+load:file=/tmp/jvm.log:uptimemillis,level,tags:filecount=0"
for n in 1 2 3; do for s in false true; do run 1 $s "$LOG"; grep "^PASS" /tmp/one.log | cut -c1-160; python3 $R/bench/why2.py /tmp/one.log /tmp/jvm.log "fork$n-summons-$s"; done; done
# Fewer threads that compile take less from the loop.
for s in false true; do run 1 $s "-XX:CICompilerCount=2 $LOG"; python3 $R/bench/why2.py /tmp/one.log /tmp/jvm.log "2compilers-summons-$s"; done
printf '<?xml version="1.0"?><configuration version="2.0"><event name="jdk.CPUTimeSample"><setting name="enabled">true</setting><setting name="throttle">5 ms</setting><setting name="stackTrace">true</setting></event></configuration>' > /tmp/p.jfc
for s in true false; do run 12 $s "-XX:StartFlightRecording=filename=/tmp/p-$s.jfr,settings=/tmp/p.jfc -XX:FlightRecorderOptions=stackdepth=96"; jfr summary /tmp/p-$s.jfr | grep -E "CPUTimeSample |ExecutionSample "
  jfr print --stack-depth 96 --events CPUTimeSample /tmp/p-$s.jfr > /tmp/p.txt; python3 $R/bench/prof.py /tmp/p.txt "summons-$s"; done
