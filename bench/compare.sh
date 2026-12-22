#!/usr/bin/env bash
set -eu
mkdir -p /tmp/r; git worktree add -f --detach /tmp/before "$1" > /dev/null; git worktree add -f --detach /tmp/after "$2" > /dev/null
shot() { (cd "/tmp/$1"; ./gradlew :chronicles:high-five:boot:measureFights > "/tmp/r/$1-$2.log" 2>&1) || { tail -60 "/tmp/r/$1-$2.log"; exit 1; }; }
for n in $(seq 1 "$3"); do if ((n % 2)); then shot before $n; shot after $n; else shot after $n; shot before $n; fi; done
python3 bench/report.py "$3"
