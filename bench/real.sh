#!/usr/bin/env bash
set -u
S=chronicles/high-five/server/src/main/java/app/l2nx/highfive; export CODE=$1
[ "$1" = part-and-walk ] || git checkout befad5d0d1 -- $S/entity/World.java $S/ai/CreatureAI.java
[ "$1" != accepted ] || git checkout befad5d0d1 -- $S/entity/Parting.java $S/entity/ClientView.java
sed -i 's/^    jvmArgs(memoryFlags)$/    jvmArgs(memoryFlags + listOf("-Xms8g", "-Xmx8g"))/' chronicles/high-five/boot/build.gradle.kts
nproc; free -g | head -2
for c in 450 2500; do export CROWD=$c
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "CROWD |LEAVE |error:|BUILD|FAILED|OutOfMemory" /tmp/t.log | cut -c1-300 | sed "s/^/$c /" | head -40
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A7 -m3 "Exception" /tmp/t.log | cut -c1-250; exit 1; }
grep -m1 -A7 -E "ERROR|mass work failed" /tmp/t.log | cut -c1-250; done
