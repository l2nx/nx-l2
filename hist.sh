#!/bin/bash
# What lives in the JVM of the tests, every 40 seconds
mkdir -p hist
while sleep 40; do
  for p in $(jps -l | grep GradleWorkerMain | cut -d' ' -f1); do
    if tr '\0' ' ' < /proc/$p/cmdline | grep -q 'gc.log'; then jcmd "$p" GC.class_histogram | head -90 > "hist/$(date +%H%M%S).txt"; fi
  done
done
