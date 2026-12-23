#!/usr/bin/env bash
# Temporary: the hit at a crowd, with the collector of the first measurement and with that of the server.
nproc | sed 's/^/RESULT cores /'
for gc in "g1 -XX:+UseG1GC" "zgc -XX:+UseZGC" "zgcfull -XX:+UseZGC -Xms4g -XX:+AlwaysPreTouch"; do
  n=${gc%% *}; f=${gc#* }
  J="-XX:StartFlightRecording:filename=/tmp/$n.jfr,settings=default,maxsize=500m,jdk.ZPageAllocation#enabled=true,jdk.ZPageAllocation#threshold=1ms,jdk.ZAllocationStall#enabled=true,jdk.ClassLoad#enabled=true,jdk.ClassLoad#threshold=1ms"
  ./gradlew :chronicles:high-five:boot:measureFights --tests '*FightSpeed.crowd*' "-Pfight.jvm=$f $J" > c.log 2>&1
  grep -aE 'CROWD (skill|SLOW)|BUILD|FAILED$|error:|OutOfMemory' c.log | cut -c1-330 | sed "s/^ */RESULT $n /"
  grep -a 'What went wrong' -A8 c.log | cut -c1-250 | sed "s/^/RESULT $n /"
  grep -aoE 'ended [0-9T:.-]+' c.log | cut -c7-25 | sort -u | while read -r at; do
    jfr print --events jdk.ZPageAllocation,jdk.ZAllocationStall,jdk.GCPhasePause,jdk.ClassLoad,jdk.SafepointBegin --stack-depth 6 /tmp/$n.jfr | awk -v RS= -v at="${at#*T}" 'index($0, at)' | head -60 | sed "s/^/RESULT $n at $at /"
  done
done
