#!/usr/bin/env bash
# boss-local.sh <order>: boss.sh for the machine of the owner (Windows, Git Bash, Docker Desktop), nothing of the kernel but the counters of the pass.
# <order, letters o and n>: load-boss with real connections, a fresh server for each letter. o: before #757, n: the top of 53.
set -u
cd "$(dirname "$0")/.." || exit 1
BOTS=${BOTS:-1000}
W=${W:?where the worktrees and the logs go, a full path with a drive letter}; mkdir -p "$W"
export L2NX_GEODATA_DIR=${L2NX_GEODATA_DIR:-F:/projects/nx-l2/geodata} L2NX_LOAD_GAME_SERVER_OPTS=
[ -n "$(ls "$L2NX_GEODATA_DIR" | head -1)" ] || { echo "FORM no geodata"; exit 1; }
mkdir -p build/load
C="docker compose -f compose.yaml -f docker/compose.boss.yaml -f docker/compose.measure.yaml --profile load"
OLD=${OLD:-94ce20572a} NEW=${NEW:-56f62e661a}
build() { # letter commit
  git worktree add -f $W/$1 $2 > /dev/null 2>&1; PYTHONUTF8=1 python bench/patch.py $W/$1
  (cd $W/$1 && timeout 1200 ./gradlew :chronicles:high-five:boot:installDist $3 -x test > $W/build-$1.log 2>&1) || { echo "FORM build $1 FAILED"; grep -E "error:|went wrong" -A5 $W/build-$1.log | head -20 | sed 's/^/FORM /'; exit 1; }
  docker build -q -t l2nx/game-server:$1 $W/$1/chronicles/high-five/boot > /dev/null || { echo "FORM image $1 FAILED"; exit 1; }
}
build n $NEW ":login:boot:installDist :tools:load:app:installDist"
docker build -q -t l2nx/login-server $W/n/login/boot > /dev/null; docker build -q -t l2nx/load $W/n/tools/load/app > /dev/null
case $1 in *o*) build o $OLD "" ;; esac
docker tag l2nx/game-server:n l2nx/game-server
echo "FORM built $(date -u +%T)"
step() { "$@" > $W/step.log 2>&1 || { echo "FORM FAILED: ${*: -6}"; tail -25 $W/step.log | cut -c1-300 | sed 's/^/FORM   /'; docker logs --tail 20 l2nx-game-server 2>&1 | cut -c1-300 | sed 's/^/FORM   server: /'; exit 1; }; }
step $C up -d --wait load-db prometheus
step $C run --rm harness db-create
L2NX_LOAD_SPRING_PROFILES=load,load-seed step $C up -d --no-build --wait login-server game-server
step $C run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=$((BOTS + 1)) --l2nx.load.ramp=240s --l2nx.load.intent-timeout=30s
$C rm -sf game-server login-server > /dev/null 2>&1
step $C run --rm harness db-snapshot
echo "FORM seeded $(date -u +%T)"
docker run --rm --pid=host alpine ps -o comm | sort | uniq -c | sort -rn | head -40 | sed 's/^/FORM process of the VM /'
ROUND=0
for L in $(echo "$1" | tr -d 0-9 | grep -o .); do
  ROUND=$((ROUND + 1)); echo "FORM == $L round $ROUND $(date -u +%T)"
  docker tag l2nx/game-server:$L l2nx/game-server
  $C rm -sf game-server login-server > /dev/null 2>&1
  step $C run --rm harness db-reset
  step $C up -d --no-build --wait login-server game-server
  $C run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-boss --l2nx.load.bots=$BOTS --l2nx.load.ramp=60s \
    --l2nx.load.warm-up=10s --l2nx.load.steady=${STEADY:-150s} --l2nx.load.seed=42 --l2nx.load.server-commit=$L > $W/run.log 2>&1
  echo "FORM harness exit $?"; grep -iE "bots|error|lag|FAILED|pass " $W/run.log | tail -12 | cut -c1-260 | sed 's/^/FORM   harness: /'
  docker logs l2nx-game-server > $W/server-$ROUND-$L.log 2>&1
  python bench/aslocks.py $W/server-$ROUND-$L.log | sed "s/^/FORM WAITED /"
  MSYS_NO_PATHCONV=1 docker exec l2nx-game-server cat /dev/shm/classes.log > $W/classes-$ROUND-$L.log
  PYTHONUTF8=1 python bench/passes.py $W/server-$ROUND-$L.log $W/classes-$ROUND-$L.log | sed 's/^/FORM /'
done
$C rm -sf game-server login-server load-db prometheus > /dev/null 2>&1
echo "FORM done $(date -u +%T)"
