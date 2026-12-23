/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.CreatureStat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.partition.BenchmarkLoop;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.Strings;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** What finding one page costs, without its up to 16 rooms or 64 players written down. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@State(Scope.Thread)
public class MatchingListBenchmark {
    private static final int ROOMS = 1_000;
    private static final int SEEKERS = 10_000;
    private static final int LEVELS = 85;

    private final PartySeekers seekers = new PartySeekers();
    private final MatchingRooms rooms = new MatchingRooms(seekers);
    private Loop previous;
    private Player viewer;

    @Setup
    public void setUp() {
        final Loop loop = new Loop(
                PartitionRuntime.WORLD,
                new ManualGameClock(Instant.parse("2026-12-23T12:00:00Z"), ZoneOffset.UTC),
                1L,
                EngineProperties.defaults(),
                new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = BenchmarkLoop.swap(loop);
        viewer = player(0);
        final Int2ObjectMap<MatchingRoom> opened = Bare.get(MatchingRooms.class, rooms, "rooms");
        for (int i = 1; i <= ROOMS; i++) {
            final int level = 1 + (i % LEVELS);
            opened.put(
                    i,
                    new MatchingRoom(
                            i,
                            RoomSettings.builder()
                                    .title("Hunters")
                                    .minLevel(level)
                                    .maxLevel(level + 20)
                                    .maxMembers(9)
                                    .build(),
                            player(i)));
        }
        for (int i = 1; i <= SEEKERS; i++) {
            seekers.add(player(i));
        }
    }

    private static Player player(int id) {
        final Player player = Bare.of(Player.class);
        final PlayerStat stat = Bare.of(PlayerStat.class);
        Bare.set(CreatureStat.class, stat, "level", (byte) (1 + (id % LEVELS)));
        Bare.set(CreatureStat.class, stat, "activeChar", player);
        Bare.set(Creature.class, player, "stat", stat);
        Bare.set(WorldObject.class, player, "objectId", id);
        Bare.set(WorldObject.class, player, "name", "Player" + id);
        return player;
    }

    @TearDown
    public void tearDown() {
        BenchmarkLoop.swap(previous);
    }

    @Benchmark
    public Page<MatchingRoom> roomsOfTheLevel() {
        return rooms.page(1, new RoomSearch(RoomSearch.EVERYWHERE, false).by(viewer));
    }

    @Benchmark
    public Page<Player> seekersByLevelAndName() {
        return seekers.page(
                1,
                seeker -> (seeker != viewer)
                        && (seeker.getLevel() >= 40)
                        && (seeker.getLevel() <= 60)
                        && Strings.CI.contains(seeker.getName(), "AYER7"));
    }
}
