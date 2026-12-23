#!/usr/bin/env bash
set -u
S=chronicles/high-five/server/src/main/java/app/l2nx/highfive; W="$S/entity/World.java $S/ai/CreatureAI.java"; P="$S/entity/Parting.java $S/entity/ClientView.java"
sed -i 's/^    jvmArgs(memoryFlags)$/    jvmArgs(memoryFlags + listOf("-Xms9g", "-Xmx9g"))/' chronicles/high-five/boot/build.gradle.kts
export CROWD=2500
case $1 in 1) O="accepted part walk";; 2) O="part walk accepted";; 3) O="walk accepted part";; 4) O="walk part accepted";; 5) O="accepted walk part";; 6) O="part accepted walk";; esac
for CODE in $O; do export CODE
git checkout -q HEAD -- $W $P
[ $CODE = walk ] || git checkout -q befad5d0d1 -- $W
[ $CODE != accepted ] || git checkout -q befad5d0d1 -- $P
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "CROWD (some|in|accepted|part|walk|end)|LEAVE |error:|BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-300 | sed "s/^ */FORM $CODE /" | head -40
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A7 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
