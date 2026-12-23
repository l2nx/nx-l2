#!/bin/bash
# On a runner with 4 cores and 16 GB, from the root of a built checkout: what the game server holds with so many items and players.
set -u
R=$PWD; O=$R/memout; mkdir -p $O; GAME=$R/chronicles/high-five/boot/build/install/game-server; LOGIN=$R/login/boot/build/install/login-server; LOAD=$R/tools/load/app/build/install/load
export L2NX_GSLINK_SECRET=memory-memory-memory-memory-memory-0 SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5434/l2nx
M=127.0.0.1:8797/actuator
sql() { docker exec -i db psql -v ON_ERROR_STOP=1 -q -U postgres -d l2nx -tA "$@"; }
docker run -d --name db --shm-size=512m -p 127.0.0.1:5434:5432 -e POSTGRES_DB=l2nx -e POSTGRES_USER=postgres -e POSTGRES_PASSWORD=postgres -v $R/docker/postgres-init.sql:/docker-entrypoint-initdb.d/nx-l2.sql:ro postgres:18.7 -c shared_buffers=512MB -c max_wal_size=4GB >/dev/null
for i in $(seq 1 60); do docker exec db psql -h 127.0.0.1 -U postgres -d l2nx -tc "select 1 from pg_namespace where nspname='game'" 2>/dev/null | grep -q 1 && break; sleep 1; done
cat > prom.yml <<'Y'
global: { scrape_interval: 1s }
scrape_configs:
  - { job_name: game, metrics_path: /actuator/prometheus, static_configs: [ { targets: [ '127.0.0.1:8797' ] } ] }
  - { job_name: login, metrics_path: /actuator/prometheus, static_configs: [ { targets: [ '127.0.0.1:8116' ] } ] }
Y
docker run -d --name prom --network host -v $R/prom.yml:/etc/prometheus/prometheus.yml:ro prom/prometheus:v3.13.5 --config.file=/etc/prometheus/prometheus.yml --web.listen-address=127.0.0.1:9091 >/dev/null
sed -i "s#^GameserverPort = .*#GameserverPort = 7797#" $GAME/config/Server.ini; rm -f $GAME/config/hexid.txt
gpid() { pgrep -f HighFiveApplication | head -1; }
stop() { pkill -TERM -f HighFiveApplication; pkill -TERM -f LoginApplication; for i in $(seq 1 90); do pgrep -f 'HighFiveApplication|LoginApplication' >/dev/null || return; sleep 1; done; pkill -KILL -f 'HighFiveApplication|LoginApplication'; sleep 2; }
start() { # name profiles heap
  ( cd $LOGIN && SPRING_PROFILES_ACTIVE=$2 SERVER_PORT=8116 SPRING_GRPC_SERVER_PORT=9024 L2NX_LOGIN_CLIENT_PORTS_0_PORT=2116 L2NX_LOGIN_CLIENT_PORTS_0_VARIANT=c621 ./bin/login-server > $O/login-$1.log 2>&1 & )
  ( cd $GAME && GAME_SERVER_OPTS="-Xms$3 -Xmx$3 -XX:NativeMemoryTracking=summary -Xlog:gc*:file=$O/gc-$1.log:uptime" SERVER_PORT=8797 SPRING_PROFILES_ACTIVE=$2 SPRING_GRPC_CLIENT_CHANNEL_LOGIN_TARGET=static://127.0.0.1:9024 ./bin/game-server > $O/game-$1.log 2>&1 & )
  for i in $(seq 1 240); do [ "$(curl -s -m 2 -o /dev/null -w '%{http_code}' $M/health/readiness)" = 200 ] && grep -q 'Registered on login' $O/game-$1.log && { echo "started $1"; return 0; }; sleep 1; done
  echo "NOT READY $1"; tail -40 $O/game-$1.log | cut -c1-300; return 1
}
metric() { curl -s $M/prometheus | grep -E "$1" | awk '{s+=$NF} END {printf "%.0f", s}'; }
measure() { # label
  local p=$(gpid); jcmd $p GC.run >/dev/null; sleep 2; jcmd $p GC.run >/dev/null; sleep 2
  local h=$(jcmd $p GC.class_histogram | tee $O/histo-"$1".txt | tail -1 | awk '{print $3}')
  jcmd $p VM.native_memory summary scale=MB > $O/nmt-"$1".txt
  curl -s $M/prometheus | grep -E "netty_allocator|jvm_buffer_memory|jvm_threads_live" > $O/metrics-"$1".txt
  echo "MEM $1 | players $(metric '^l2nx_players_online') | items $(metric '^l2nx_items_live') | live heap MB $((h/1048576)) | netty direct MB $(( $(metric '^netty_allocator_memory_used_bytes.*direct')/1048576 )) | jvm direct MB $(( $(metric '^jvm_buffer_memory_used_bytes.*direct')/1048576 )) | nonheap MB $(( $(metric '^jvm_memory_used_bytes.*nonheap')/1048576 )) | rss MB $(( $(awk '/VmRSS/{print $2}' /proc/$p/status)/1024 )) | $(grep -E '^Total' $O/nmt-"$1".txt)"
}
load() { local what=$1; shift; ( cd $LOAD && JAVA_OPTS="-Xmx2g" ./bin/load $what --l2nx.load.protocol=p267 --l2nx.load.c621.login-port=2116 --l2nx.load.output-dir=$O/load --l2nx.load.prometheus.url=http://127.0.0.1:9091 --l2nx.load.prometheus.targets[0].job=game --l2nx.load.prometheus.targets[0].metrics-url=http://127.0.0.1:8797/actuator/prometheus --l2nx.load.prometheus.targets[1].job=login --l2nx.load.prometheus.targets[1].metrics-url=http://127.0.0.1:8116/actuator/prometheus "$@" ); }
play() { # label bots: they walk about; measured when all are in and again after two minutes of play
  load run --l2nx.load.scenario=${SCENE:-load-roam} --l2nx.load.bots=$2 --l2nx.load.ramp=150s --l2nx.load.warm-up=10s --l2nx.load.steady=150s > $O/run-$1.log 2>&1 & local l=$!
  for i in $(seq 1 200); do [ "$(metric '^l2nx_players_online')" -ge $(( $2 * 98 / 100 )) ] && break; sleep 1; done
  local a=$(metric '^jvm_gc_memory_allocated_bytes_total') t=$(date +%s%N); measure "$1-in"; sleep 90
  echo "ALLOC $1 MB/s $(( ( $(metric '^jvm_gc_memory_allocated_bytes_total') - a ) * 1000 / ( ( $(date +%s%N) - t ) / 1000000 ) / 1048576 ))"; measure "$1-played"; wait $l; echo "RUN $1 $(grep -E "^world " $O/run-$1.log | head -1)"; grep -E "^game: GC|FAILED|ERROR|generator" $O/run-$1.log | head -4 | cut -c1-240
}
fill() { # items of each bot's character, characters that stay away with 300 each
  sql <<S
set search_path=game;
delete from items where item_template_id = 1;
insert into items (id, owner_id, item_template_id, count, enchant_level, location, location_slot, custom_type1, custom_type2)
  select gen_random_uuid(), c.id, 1, 1, 0, case when n <= 80 then 'INVENTORY' else 'WAREHOUSE' end, case when n <= 80 then n end, 0, 0 from characters c, generate_series(1, $1) n where c.name collate "C" ~ '^loadh[0-9]+$';
create temp table away as select c.* from characters c where c.name collate "C" ~ '^loadh[0-9]+$' order by c.name collate "C" limit 1;
delete from characters where name collate "C" ~ '^away';
do \$\$ declare n int; begin for n in 1..$2 loop update away set id = gen_random_uuid(), account_id = gen_random_uuid(), name = 'away' || n, platform_id = 1000000 + n; insert into characters select * from away; end loop; end \$\$;
insert into items (id, owner_id, item_template_id, count, enchant_level, location, location_slot, custom_type1, custom_type2)
  select gen_random_uuid(), c.id, 1, 1, 0, 'WAREHOUSE', null, 0, 0 from characters c, generate_series(1, 300) n where c.name collate "C" ~ '^away';
analyze items; select 'FILLED characters ' || (select count(*) from characters) || ' items ' || count(*) from items;
S
}
start seed load,load-seed 6g || exit 1
load seed --l2nx.load.bots=1001 --l2nx.load.ramp=240s --l2nx.load.intent-timeout=30s > $O/seed.log 2>&1; tail -2 $O/seed.log | cut -c1-200
stop
for n in 0 100 1000 3000; do fill $n 0; start i$n load 5g && play i$n 1000; stop
  [ $n = 0 ] || [ $(grep -c . $O/histo-i$n-in.txt) -gt 0 ] && awk -v n=$n '/instance.Item$/ && $2 < n*900 {print "error: the items of i" n " are not loaded: " $2; exit 1}' $O/histo-i$n-in.txt || exit 1
  for l in in played; do awk -v l="HISTO i$n-$l" 'NR>2 && NF>=4 && $1 ~ /:$/ && c++<70 {print l, $2, $3, $4}' $O/histo-i$n-$l.txt; done; done
grep -hE "ERROR|OutOfMemory" $O/game-i*.log | cut -c1-200 | sort | uniq -c | sort -rn | head -5
