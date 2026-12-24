#!/usr/bin/env bash
# exits.sh race <ok|broken> | units | <summons> <sent|quiet> <n>
set -u
show() { grep -E "FAILED|BUILD|tests completed|Expecting|AssertionError|error:|Exception" /tmp/t.log | cut -c1-220 | sed "s/^ */TEST $1 /" | head -40; }
if [ $1 = race ]; then
  [ $2 != broken ] || sed -i 's/if (readToTheEnd != null \&\& !readToTheEnd.getAsBoolean()) {/if (size < 0) {/' libs/network/src/main/java/app/l2nx/network/channel/outbound/Members.java
  # says that it has read the arrays before it does
  [ $2 != early ] || python3 - <<'P'
p='libs/network/src/main/java/app/l2nx/network/channel/outbound/OutboundBatch.java'; s=open(p).read()
s=s.replace('        reading.over = true;\n','',1).replace('        final List<Receiver> touched = new ArrayList<>();\n','        reading.over = true;\n        final List<Receiver> touched = new ArrayList<>();\n',1); open(p,'w').write(s)
P
  git diff --stat
  ./gradlew :libs:network:test --tests '*OutboundGroupConcurrencyTest' --tests '*MembersTest' --tests '*Outbound*' > /tmp/t.log 2>&1; show "race-$2"; exit 0
fi
if [ $1 = units ]; then
  ./gradlew :chronicles:high-five:server:test --tests '*ViewersTest' --tests '*DisconnectionTest' --tests '*SelectCharacterHandlerTest' --tests '*Crowd*Test' --tests '*GameClientAdapterTest' --tests '*ClientViewTest' > /tmp/t.log 2>&1; show units; exit 0
fi
if [ $1 = arrive ]; then export SCENE=arrive CROWD=2296 SUMMONS=$2 GC=$3 SENT=quiet CODE=$3; else export CROWD=2500 SUMMONS=$1 GC=gc SENT=$2 CODE=$2; fi
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in|end)|LEAVE |LOST |ARRIVE |PASS us)|error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-900 | sed "s/^ */FORM new /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
