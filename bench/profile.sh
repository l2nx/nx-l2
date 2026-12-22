#!/usr/bin/env bash
set -eu
mkdir -p /tmp/r; git worktree add -f --detach /tmp/before "$1" > /dev/null; git worktree add -f --detach /tmp/after "$2" > /dev/null
jfr configure --input profile.jfc --output /tmp/alloc.jfc jdk.CPUTimeSample#enabled=true jdk.CPUTimeSample#throttle=1ms > /dev/null
I=$PWD/bench/profile.init.gradle
for n in 1 2 3 4; do for v in before after; do
  (cd /tmp/$v; JFR_FILE=/tmp/r/$v$n.jfr ./gradlew -I "$I" :chronicles:high-five:boot:measureFights > /tmp/r/$v.log 2>&1) || { tail -60 /tmp/r/$v.log; exit 1; }
done; done
grep -h 'SPEED ' /tmp/r/before.log | sed 's/^/RESULT before /'; grep -h 'SPEED ' /tmp/r/after.log | sed 's/^/RESULT after /'
java bench/Prof.java
