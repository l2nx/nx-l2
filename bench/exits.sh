#!/usr/bin/env bash
# exits.sh race <ok|broken|early> | units | kick <summons> | teleport <gc|none> <new|old>...
set -u
show() { grep -E "FAILED|BUILD|tests completed|Expecting|AssertionError|error:|Exception" /tmp/t.log | cut -c1-220 | sed "s/^ */TEST $1 /" | head -40; }
O=libs/network/src/main/java/app/l2nx/network/channel/outbound
if [ $1 = race ]; then
  [ $2 != broken ] || sed -i 's/if (readToTheEnd != null \&\& !readToTheEnd.getAsBoolean()) {/if (size < 0) {/' $O/Members.java
  [ $2 != early ] || python3 - <<'P'
p='libs/network/src/main/java/app/l2nx/network/channel/outbound/OutboundBatch.java'; s=open(p).read(); a='        reading.over = true;\n'; b='        final List<Receiver> touched = new ArrayList<>();\n'
assert s.count(a)==1 and s.count(b)==1
s=s.replace(a,'').replace(b,a+b); open(p,'w').write(s)
P
  git diff --stat
  ./gradlew :libs:network:test --tests '*OutboundGroupConcurrencyTest' --tests '*MembersTest' > /tmp/t.log 2>&1; show "race-$2"; exit 0
fi
if [ $1 = units ]; then
  ./gradlew :chronicles:high-five:server:test --tests '*DisconnectionTest' --tests '*SummonArrivalTest' --tests '*MassWorkTest' --tests '*CompleteTeleport*' --tests '*PlayerTeleport*' > /tmp/t.log 2>&1; show units; exit 0
fi
export CROWD=2500 SENT=quiet SCENE=$1
if [ $1 = cold ]; then export KIND=$2 RECORD=$3 SUMMONS=false GC=none; set -- new; elif [ $1 = kick ] || [ $1 = close ]; then export SUMMONS=$2 GC=gc; shift 2; set -- new; else export SUMMONS=true GC=$2; shift 2; fi
P=chronicles/high-five/server/src/main/java/app/l2nx/highfive/entity/actor/Player.java
for FORM in "$@"; do export CODE=$GC-$FORM
git checkout -q HEAD -- $P; [ $FORM = new ] || git checkout -q 81a3d28f0b -- $P
./gradlew :chronicles:high-five:boot:measureFights --tests '*HighFiveApplicationTest$CrowdSpeed' > /tmp/t.log 2>&1
grep -E "^ *(CROWD (some|in|end)|KICK |COLD |TELEPORT |PASS us)|Loop world pass [0-9]+ took|error:|^BUILD|FAILED|OutOfMemory|non-zero" /tmp/t.log | cut -c1-700 | sed "s/^ */FORM $FORM /"
grep -q "BUILD SUCCESSFUL" /tmp/t.log || { grep -A9 -m3 -E "Exception|error:" /tmp/t.log | cut -c1-250; exit 1; }
done
