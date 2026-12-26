/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Chest;
import app.l2nx.highfive.entity.actor.instance.FeedableBeast;
import app.l2nx.highfive.entity.actor.instance.Folk;
import app.l2nx.highfive.entity.actor.instance.Guard;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.world.combat.Hostility;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OperationsPerInvocation;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;
import sun.reflect.ReflectionFactory;

/** What the question "does a click attack" costs: it is asked per viewer, per hit and per target an AI looks at. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Thread)
public class HostilityBenchmark {
    private static final int PAIRS = 1_024;
    private static final int CLANS = 8;

    public enum Crowd {
        /** Players in the open field, one in ten flagged. */
        FIELD,
        /** Players of clans at war with each other. */
        WAR,
        /** Players in an arena. */
        ARENA,
        /** Players looking at the NPCs around them, classes mixed. */
        NPCS
    }

    @Param
    private Crowd crowd;

    private Loop previous;
    private FixedClockBinding clockBinding;
    private Creature[] attackers;
    private WorldObject[] targets;

    // JMH runs a thread-scoped setup on the benchmark thread, which so owns the world loop.
    @Setup
    public void setUp() throws ReflectiveOperationException {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-22T12:00:00Z"), ZoneOffset.UTC);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);
        final SplittableRandom random = new SplittableRandom(42L);
        clockBinding = FixedClockBinding.bind(clock, () -> random);
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        new InstanceManager(null);

        final Clan[] clans = new Clan[CLANS];
        for (int i = 0; i < CLANS; i++) {
            clans[i] = clan(i + 1);
        }
        attackers = new Creature[PAIRS];
        targets = new WorldObject[PAIRS];
        for (int i = 0; i < PAIRS; i++) {
            attackers[i] = player(random, clans);
            targets[i] = crowd == Crowd.NPCS ? npc(random.nextInt(10)) : player(random, clans);
        }
    }

    @TearDown
    public void tearDown() {
        clockBinding.close();
        WorldPartition.swap(previous);
    }

    @Benchmark
    @OperationsPerInvocation(PAIRS)
    public int attacksOnClick() {
        int attacks = 0;
        for (int i = 0; i < PAIRS; i++) {
            if (Hostility.attacksOnClick(attackers[i], targets[i])) {
                attacks++;
            }
        }
        return attacks;
    }

    private Player player(SplittableRandom random, Clan[] clans) throws ReflectiveOperationException {
        final Player player = allocate(Player.class);
        final byte[] zones = new byte[ZoneId.getZoneCount()];
        if (crowd == Crowd.ARENA) {
            zones[ZoneId.PVP.ordinal()] = 1;
        }
        set(player, "zones", zones);
        set(player, "location", new Location(0, 0, 0));
        set(player, "objectId", random.nextInt(1, Integer.MAX_VALUE));
        if (random.nextInt(10) == 0) {
            PvpFlag.set(player, 1);
        }
        if (crowd == Crowd.WAR) {
            set(player, "clan", clans[random.nextInt(CLANS)]);
        }
        return player;
    }

    private static Clan clan(int id) throws ReflectiveOperationException {
        final Clan clan = allocate(Clan.class);
        final IntLinkedOpenHashSet enemies = new IntLinkedOpenHashSet();
        for (int enemy = 1; enemy <= CLANS; enemy++) {
            if (enemy != id) {
                enemies.add(enemy);
            }
        }
        set(clan, "id", id);
        set(clan, "warList", enemies);
        set(clan, "members", new Int2ObjectLinkedOpenHashMap<>());
        return clan;
    }

    private static Creature npc(int kind) {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", 20_545, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return switch (kind) {
            case 0 -> new Guard(template);
            case 1 -> new Chest(template);
            case 2 -> new FeedableBeast(template);
            case 3, 4 -> new Folk(template);
            default -> new Monster(template);
        };
    }

    /** The constructor of a player needs the static data and a database. */
    @SuppressWarnings("unchecked")
    private static <T> T allocate(Class<T> type) throws ReflectiveOperationException {
        final Constructor<?> constructor = ReflectionFactory.getReflectionFactory()
                .newConstructorForSerialization(type, Object.class.getDeclaredConstructor());
        return (T) constructor.newInstance();
    }

    private static void set(Object owner, String name, Object value) throws ReflectiveOperationException {
        for (Class<?> type = owner.getClass(); type != Object.class; type = type.getSuperclass()) {
            for (Field field : List.of(type.getDeclaredFields())) {
                if (field.getName().equals(name)) {
                    field.setAccessible(true);
                    field.set(owner, value);
                    return;
                }
            }
        }
        throw new NoSuchFieldException(name);
    }
}
