#!/usr/bin/env bash
# load-boss with real connections on the machine of the owner (Windows, Git Bash, Docker Desktop), beside the stands of others:
# everything has the name l2nx-boss. o: before #757, n: the top of 53.
#   boss-local.sh build        both builds, their images
#   boss-local.sh run onno     a fresh server for each letter
#   boss-local.sh clean        containers, network, data, images, worktrees of this stand
set -u
cd "$(dirname "$0")/.." || exit 1
S=F:/infra/temp/claude/s/975797421989/scratchpad; W=$S/boss-w; mkdir -p $W build/load
BOTS=${BOTS:-1000} OLD=${OLD:-0e2391dd15} NEW=${NEW:-20e70708f2}
export L2NX_GEODATA_DIR=F:/projects/nx-l2/geodata L2NX_LOAD_GAME_SERVER_OPTS= PYTHONUTF8=1
C="docker compose -p l2nx-boss -f compose.yaml -f docker/compose.boss.yaml -f docker/compose.measure.yaml -f docker/compose.local.yaml --profile load"
step() { "$@" > $W/step.log 2>&1 || { echo "FORM FAILED: ${*: -6}"; tail -25 $W/step.log | cut -c1-300 | sed 's/^/FORM   /'; docker logs --tail 20 l2nx-boss-game 2>&1 | cut -c1-300 | sed 's/^/FORM   server: /'; exit 1; }; }
build() { # letter, commit, tasks beside the server
  [ -d $W/$1 ] || step git worktree add --detach $W/$1 $2
  grep -q tellOfThePass $W/$1/engine/core/src/main/java/app/l2nx/engine/core/loop/Loop.java || step python bench/patch.py $W/$1
  (cd $W/$1 && step ./gradlew :chronicles:high-five:boot:installDist $3 -x test) || exit 1
  step docker build -q -t l2nx/boss-game:$1 $W/$1/chronicles/high-five/boot
}
case $1 in
build)
  build n $NEW ":login:boot:installDist :tools:load:app:installDist"
  step docker build -q -t l2nx/boss-login $W/n/login/boot; step docker build -q -t l2nx/boss-load $W/n/tools/load/app
  build o $OLD ""; echo "FORM built $(date +%T)"; exit ;;
clean)
  # By name, never "down -v": the compose file also describes the shared database of the developers.
  $C rm -sf game-server login-server load-db prometheus; docker network rm l2nx-boss
  docker volume rm l2nx-boss-db l2nx-boss-state l2nx-boss-prometheus; docker rmi l2nx/boss-game:n l2nx/boss-game:o l2nx/boss-login l2nx/boss-load
  git worktree remove --force $W/n; git worktree remove --force $W/o; exit ;;
esac
sed 's/10\.89\.7\./10.89.8./g' docker/game-server/ipconfig.xml > build/ipconfig-boss.xml
step $C up -d --wait load-db prometheus
step $C run --rm harness db-create
L2NX_LOAD_SPRING_PROFILES=load,load-seed step $C up -d --no-build --wait login-server game-server
step $C run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=$((BOTS + 1)) --l2nx.load.ramp=${SEED_RAMP:-240s} --l2nx.load.intent-timeout=30s
$C rm -sf game-server login-server > /dev/null 2>&1
step $C run --rm harness db-snapshot
echo "FORM seeded $(date +%T)"
docker run --rm --pid=host alpine ps -o comm | sort | uniq -c | sort -rn | head -40 | sed 's/^/FORM process of the VM /'
ROUND=0
for L in $(echo "$2" | grep -o .); do
  ROUND=$((ROUND + 1)); echo "FORM == $L round $ROUND $(date +%T)"; export L2NX_BOSS_BUILD=$L
  $C rm -sf game-server login-server > /dev/null 2>&1
  step $C run --rm harness db-reset
  step $C up -d --no-build --wait login-server game-server
  $C run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-boss --l2nx.load.bots=$BOTS --l2nx.load.ramp=60s \
    --l2nx.load.warm-up=10s --l2nx.load.steady=${STEADY:-180s} --l2nx.load.seed=42 --l2nx.load.server-commit=$L > $W/run-$ROUND-$L.log 2>&1
  echo "FORM harness exit $?"; grep -iE "bots|error|lag|FAILED|pass " $W/run-$ROUND-$L.log | tail -12 | cut -c1-260 | sed 's/^/FORM   harness: /'
  echo "FORM image $(docker inspect -f '{{.Config.Image}}' l2nx-boss-game)"
  docker logs l2nx-boss-game > $W/server-$ROUND-$L.log 2>&1
  python bench/aslocks.py $W/server-$ROUND-$L.log | sed "s/^/FORM WAITED /"
  MSYS_NO_PATHCONV=1 docker exec l2nx-boss-game cat /dev/shm/classes.log > $W/classes-$ROUND-$L.log
  python bench/passes.py $W/server-$ROUND-$L.log $W/classes-$ROUND-$L.log | sed 's/^/FORM /'
done
$C rm -sf game-server login-server load-db prometheus > /dev/null 2>&1
echo "FORM done $(date +%T)"
