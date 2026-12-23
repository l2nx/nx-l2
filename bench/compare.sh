#!/usr/bin/env bash
set -eu
mkdir -p /tmp/r; git worktree add -f --detach /tmp/before "$1" > /dev/null; git worktree add -f --detach /tmp/after "$2" > /dev/null
# For a pair that stands out: what the machine and the JVM did meanwhile (WHY lines).
steal() { awk '/^cpu /{print $9}' /proc/stat; }
for d in before after; do sed -i "s#^    jvmArgs(memoryFlags)\$#    jvmArgs(memoryFlags + listOf(\"-Xlog:gc,safepoint=info,jit+compilation=debug:file=/tmp/r/jvm-%p.log\"))#" "/tmp/$d/chronicles/high-five/boot/build.gradle.kts"; done
shot() { rm -f /tmp/r/jvm-*.log; s=$(steal); t=$SECONDS; (cd "/tmp/$1"; ./gradlew :chronicles:high-five:boot:measureFights > "/tmp/r/$1-$2.log" 2>&1) || { tail -60 "/tmp/r/$1-$2.log"; exit 1; }
  J=$(ls -S /tmp/r/jvm-*.log 2>/dev/null | head -1); echo "WHY $1 $2: $((SECONDS - t)) s, stolen $(( $(steal) - s )) ticks, collections $(grep -c '\[gc' "$J"), stalls $(grep -c 'Allocation Stall' "$J"), safepoints over 5 ms $(grep -oE 'Total: +[0-9]+' "$J" | awk '$2>5000000' | wc -l), compiled $(grep -c 'jit,compilation' "$J"), made not entrant $(grep -c 'made not entrant' "$J")"; }
for n in $(seq 1 "$3"); do if ((n % 2)); then shot before $n; shot after $n; else shot after $n; shot before $n; fi; done
python3 bench/report.py "$3"
