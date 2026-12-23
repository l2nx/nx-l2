#!/bin/bash
# run.sh <old sha> <new sha>, in CI: both jars built, then in turns on one machine
R=$PWD
for v in old:$1 new:$2; do n=${v%%:*}; git fetch -q --depth 1 origin ${v#*:} && git worktree add -q --detach ../s-$n ${v#*:} && [ "$(git -C ../s-$n rev-parse HEAD)" = "${v#*:}" ] && (cd ../s-$n && python3 $R/savebench/patch.py && ./gradlew :chronicles:high-five:server:jmhJar --console=plain 2>&1 | grep -E "error:|BUILD" ; cp chronicles/high-five/server/build/libs/*-jmh.jar $R/$n.jar) || { echo "error: $n is not there"; exit 1; }; done
./gradlew --stop > /dev/null
for t in 1 2 3 4; do for n in $([ $((t % 2)) = 1 ] && echo old new || echo new old); do (cd ../s-$n/chronicles/high-five/datapack && java -jar $R/$n.jar ItemSaveBenchmark -foe true -prof gc -f 1 2>&1 | grep -E "^ItemSave.* avgt|<failure>|Exception" | grep -E "save +|alloc.rate.norm|ailure|xception" | sed "s/^/$t $n /"); done; done
