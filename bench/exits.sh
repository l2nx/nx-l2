#!/usr/bin/env bash
# exits.sh <true|false summons> <gc|none>
set -u
export CROWD=2500 SUMMONS=$1 GC=$2 CODE=$2
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "CROWD (some|in|end)|LEAVE |LOST |PASS us|error:|BUILD|FAILED|OutOfMemory|budget" /tmp/t.log | cut -c1-420 | sed "s/^ */FORM $CODE /" | head -160
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
