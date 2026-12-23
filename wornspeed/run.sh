#!/bin/bash
# run.sh <old sha> <new sha>, in CI: both in turns on one machine
R=$PWD; git config advice.detachedHead false
for v in old:$1 new:$2; do n=${v%%:*}; git fetch -q --depth 1 origin ${v#*:}; git worktree add -q --detach ../v-$n ${v#*:}; (cd ../v-$n && python3 $R/wornspeed/patch.py) && [ "$(git -C ../v-$n rev-parse HEAD)" = "${v#*:}" ] || { echo "error: $n is not there"; exit 1; }; done
for t in 1 2 3 4 5 6; do for n in $([ $((t % 2)) = 1 ] && echo old new || echo new old); do rm -f $R/out.log; (cd ../v-$n && ./gradlew :chronicles:high-five:boot:measureFights --tests '*measureWorn*' --console=plain > $R/out.log 2>&1; echo "TURN $t $n $(grep -c 'BUILD SUCCESSFUL' $R/out.log)"; grep -oE "WORN .*|SPEED .*|error: .*|IllegalState.*" $R/out.log | sed "s/^/$t $n /" | head -30; ./gradlew --stop >/dev/null); done; done
