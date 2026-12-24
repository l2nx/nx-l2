#!/usr/bin/env bash
# exits.sh <summons> <gc|none> <order of the forms>
set -u
export CROWD=2500 SUMMONS=$1 GC=$2
for FORM in $(echo $3 | sed 's/./& /g'); do export FORM CODE=$2-$FORM
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in|end)|LEAVE |LOST |PASS us)|error:|^BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-420 | sed "s/^ */FORM $FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
