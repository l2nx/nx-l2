#!/usr/bin/env bash
# boss.sh <order, letters o and n>: load-boss with real connections, a fresh server for each letter. o: before #757, n: the top of 53.
set -u
BOTS=${BOTS:-500}
export L2NX_LOAD_GAME_CPUSET=${L2NX_LOAD_GAME_CPUSET:-0-2} L2NX_LOAD_GAME_CPUS=${L2NX_LOAD_GAME_CPUS:-3}
export L2NX_LOAD_HARNESS_CPUSET=${L2NX_LOAD_HARNESS_CPUSET:-3} L2NX_LOAD_HARNESS_CPUS=${L2NX_LOAD_HARNESS_CPUS:-1} L2NX_LOAD_SHARED_CPUSET=${L2NX_LOAD_SHARED_CPUSET:-3}
export L2NX_GEODATA_DIR=${L2NX_GEODATA_DIR:-/tmp/geodata} L2NX_LOAD_GAME_SERVER_OPTS=
mkdir -p "$L2NX_GEODATA_DIR" build/load; chmod 777 build/load
C="docker compose -f compose.yaml -f docker/compose.boss.yaml -f docker/compose.measure.yaml --profile load"
OLD=${OLD:-94ce20572a} NEW=${NEW:-56f62e661a}
build() { # letter commit
  git worktree add -f /tmp/$1 $2 > /dev/null 2>&1; python3 bench/patch.py /tmp/$1
  (cd /tmp/$1 && timeout 1200 ./gradlew :chronicles:high-five:boot:installDist $3 -x test > /tmp/build-$1.log 2>&1) || { echo "FORM build $1 FAILED"; grep -E "error:|went wrong" -A5 /tmp/build-$1.log | head -20 | sed 's/^/FORM /'; exit 1; }
  docker build -q -t l2nx/game-server:$1 /tmp/$1/chronicles/high-five/boot > /dev/null || { echo "FORM image $1 FAILED"; exit 1; }
}
build n $NEW ":login:boot:installDist :tools:load:app:installDist"
docker build -q -t l2nx/login-server /tmp/n/login/boot > /dev/null; docker build -q -t l2nx/load /tmp/n/tools/load/app > /dev/null
case $1 in *o*) build o $OLD "" ;; esac
sudo sysctl -q kernel.task_delayacct=1; sync; echo 3 | sudo tee /proc/sys/vm/drop_caches > /dev/null
free -m | sed "s/^/FORM /"
docker tag l2nx/game-server:n l2nx/game-server
echo "FORM built $(date -u +%T)"
step() { "$@" > /tmp/step.log 2>&1 || { echo "FORM FAILED: ${*: -6}"; tail -25 /tmp/step.log | cut -c1-300 | sed 's/^/FORM   /'; docker logs --tail 20 l2nx-game-server 2>&1 | cut -c1-300 | sed 's/^/FORM   server: /'; exit 1; }; }
step $C up -d --wait load-db prometheus
step $C run --rm harness db-create
L2NX_LOAD_SPRING_PROFILES=load,load-seed step $C up -d --no-build --wait login-server game-server
step $C run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=$((BOTS + 1)) --l2nx.load.ramp=240s --l2nx.load.intent-timeout=30s
$C rm -sf game-server login-server > /dev/null 2>&1
step $C run --rm harness db-snapshot
echo "FORM seeded $(date -u +%T)"
sudo apt-get install -y -q bpftrace 2>&1 | tail -1
ROUND=0
for L in $(echo "$1" | tr -d 0-9 | grep -o .); do
  ROUND=$((ROUND + 1)); echo "FORM == $L round $ROUND $(date -u +%T)"
  # t: one arena of malloc that takes 64 MB at a time. p: 64 MB at a time, as many arenas as glibc likes. a: one arena.
  case $L in t) T=glibc.malloc.arena_max=1:glibc.malloc.top_pad=67108864 ;; p) T=glibc.malloc.top_pad=67108864 ;; a) T=glibc.malloc.arena_max=1 ;; *) T= ;; esac; export BOSS_TUNABLES=$T
  docker tag l2nx/game-server:${IMAGE:-$([ "$L" = o ] && echo o || echo n)} l2nx/game-server
  $C rm -sf game-server login-server > /dev/null 2>&1
  step $C run --rm harness db-reset
  step $C up -d --no-build --wait login-server game-server
  # w: every file of the server and of the JVM is in memory before the first player.
  [ "$L" = w ] && docker exec l2nx-game-server bash -c 'cat lib/*.jar /opt/java/openjdk/lib/modules $(find /opt/java/openjdk/lib -name "*.so" -o -name "*.jsa") > /dev/null; du -shc lib /opt/java/openjdk/lib | tail -1' | sed 's/^/FORM read before /'
  P=$(docker inspect -f '{{.State.Pid}}' l2nx-game-server); sudo cat /proc/$P/maps > /tmp/maps
  # Who holds the memory lock of the server, and what the loop sleeps on: tools of l2_2 (#708).
  sudo python3 bench/watch.py /tmp/watch-$ROUND-$L.log & WATCH=$!
  python3 -c "import time; print(time.time_ns(), time.clock_gettime_ns(time.CLOCK_MONOTONIC))" > /tmp/clock
  sudo sh -c "BPFTRACE_MAX_MAP_KEYS=100000 bpftrace bench/locks.bt $P > /tmp/locks-$ROUND-$L.log 2> /tmp/locks.err" &
  $C run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-boss --l2nx.load.bots=$BOTS --l2nx.load.ramp=60s \
    --l2nx.load.warm-up=10s --l2nx.load.steady=${STEADY:-150s} --l2nx.load.seed=42 --l2nx.load.server-commit=$L > /tmp/run.log 2>&1
  echo "FORM harness exit $?"; grep -iE "bots|error|lag|FAILED|pass " /tmp/run.log | tail -12 | cut -c1-260 | sed 's/^/FORM   harness: /'
  sudo pkill -INT bpftrace; sleep 2; sudo pkill -f bench/watch.py; tail -2 /tmp/locks.err | cut -c1-200 | sed 's/^/FORM bpftrace /'
  grep -E "^@asks" /tmp/locks-$ROUND-$L.log | sed 's/^@asks/FORM asks/'; grep -E "VmRSS|VmHWM|Threads" /proc/$P/status | tr '\n' ' ' | sed 's/^/FORM memory /'; echo
  docker logs l2nx-game-server > /tmp/server-$ROUND-$L.log 2>&1
  python3 bench/aslocks.py /tmp/server-$ROUND-$L.log > /tmp/slow.log
  python3 bench/locks.py /tmp/slow.log /tmp/locks-$ROUND-$L.log /tmp/clock /tmp/maps | cut -c1-1900 | sed 's/^/FORM /'
  docker exec l2nx-game-server cat /dev/shm/classes.log > /tmp/classes-$ROUND-$L.log
  python3 bench/passes.py /tmp/server-$ROUND-$L.log /tmp/classes-$ROUND-$L.log | sed 's/^/FORM /'
done
mkdir -p /tmp/kept; cp /tmp/watch-*.log /tmp/locks-*.log /tmp/server-*.log /tmp/classes-*.log /tmp/kept/; free -m | sed "s/^/FORM /"
