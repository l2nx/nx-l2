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
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Bare;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.form.ZoneCuboid;
import app.l2nx.highfive.entity.zone.type.EffectZone;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.network.StateViews;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.system.ReplicationMetrics;
import app.l2nx.highfive.replication.system.ReplicationProperties;
import app.l2nx.highfive.replication.system.StateReplication;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.File;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

/** The pass of the world in which zones that strengthen monsters look at everybody inside. */
@BenchmarkMode({Mode.AverageTime, Mode.SampleTime})
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@Fork(
        value = 1,
        jvmArgs = {"-XX:+UseZGC", "-Xms6g", "-Xmx6g", "-XX:+AlwaysPreTouch"})
@Warmup(iterations = 5, time = 2)
@Measurement(iterations = 5, time = 3)
@State(Scope.Thread)
public class EffectZoneBenchmark {
    private static final int NPC_ID = 20_545;
    private static final int FIRST_SKILL = 6_170;

    /** The nest as the datapack fills it; the swamp has three monsters of its own, the others walk in. */
    public enum Scene {
        NEST(1, 172, 1, List.of(Stat.POWER_ATTACK, Stat.MAGIC_ATTACK, Stat.POWER_ATTACK_SPEED), 60, 3),
        SWAMP(26, 10, 3, List.of(Stat.POWER_ATTACK_SPEED), 5, 6);

        private final int zones;
        private final int monsters;
        private final int skills;
        private final List<Stat> stats;
        private final int effectSeconds;
        private final Duration interval;

        Scene(int zones, int monsters, int skills, List<Stat> stats, int effectSeconds, int intervalSeconds) {
            this.zones = zones;
            this.monsters = monsters;
            this.skills = skills;
            this.stats = stats;
            this.effectSeconds = effectSeconds;
            interval = Duration.ofSeconds(intervalSeconds);
        }
    }

    @Param
    private Scene scene;

    @Param({"true", "false"})
    private boolean playerNear;

    private final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-12-23T12:00:00Z"), ZoneOffset.UTC);
    private final List<EffectZone> zones = new ArrayList<>();
    private Loop loop;
    private Loop previous;
    private StateReplication previousReplication;
    private FixedClockBinding clockBinding;
    private Attackable last;

    @Setup
    public void setUp() {
        loop = new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);
        previousReplication = Replication.swap(new StateReplication(
                ReplicationProperties.builder()
                        .interval(Duration.ofMillis(50))
                        .movementInterval(Duration.ofMillis(100))
                        .appearanceInterval(Duration.ofMillis(100))
                        .passBudget(Duration.ofMillis(10))
                        .build(),
                new ReplicationMetrics(new SimpleMeterRegistry()),
                System::nanoTime,
                new StateViews()));
        final SplittableRandom random = new SplittableRandom(42L);
        clockBinding = FixedClockBinding.bind(clock, () -> random);
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        new InstanceManager(null);
        // A real skill reads the skill trees and the table of the basic stats.
        ServerConfig.DATAPACK_ROOT = new File("../datapack");

        final Map<Integer, Skill> skills = new HashMap<>();
        final List<String> ofTheZone = new ArrayList<>();
        for (int i = 0; i < scene.skills; i++) {
            skills.put(SkillData.getSkillHashCode(FIRST_SKILL + i, 1), skill(i));
            ofTheZone.add((FIRST_SKILL + i) + "-1");
        }
        Bare.set(SkillData.class, new SkillData(), "skillsByHash", skills);

        final WorldRegion region = new WorldRegion(0, 0, 0);
        Bare.set(WorldRegion.class, region, "active", playerNear);
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", NPC_ID, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        for (int i = 0; i < scene.zones; i++) {
            final EffectZone zone = new EffectZone(i);
            zone.setZone(new ZoneCuboid(0, 1_000, 0, 1_000, 0, 1_000));
            zone.setParameter("targetClass", "Npc");
            zone.setParameter("skillIdLvl", String.join(";", ofTheZone));
            zone.setParameter("reuse", Long.toString(scene.interval.toMillis()));
            for (int n = 0; n < scene.monsters; n++) {
                last = new Attackable(template);
                Bare.set(WorldObject.class, last, "location", new Location(500, 500, 500));
                Bare.set(WorldObject.class, last, "worldRegion", region);
                zone.revalidateInZone(last);
            }
            zones.add(zone);
        }
    }

    private Skill skill(int number) {
        final Skill skill = new Skill(new StatSet(Map.of(
                "skill_id",
                FIRST_SKILL + number,
                "level",
                1,
                "operateType",
                SkillOperateType.A2,
                "abnormalType",
                AbnormalType.values()[number + 1],
                "abnormalLevel",
                1,
                "abnormalTime",
                scene.effectSeconds)));
        final AbstractEffect effect = new Strength();
        scene.stats.forEach(stat -> effect.addModifier(ModifierTemplate.of(null, null, "mul", stat, 1.05)));
        skill.addEffect(EffectScope.GENERAL, effect);
        return skill;
    }

    private static final class Strength extends AbstractEffect {
        private Strength() {
            super(new StatSet(Map.of("name", "Buff")), new StatSet());
        }

        @Override
        public EffectType getEffectType() {
            return EffectType.BUFF;
        }
    }

    /** Nobody has the effect, and the zones are due. */
    @Setup(Level.Invocation)
    public void switchOffAndOn() {
        zones.forEach(zone -> zone.setEnabled(false));
        zones.forEach(zone -> zone.setEnabled(true));
        clock.advance(scene.interval);
    }

    @Benchmark
    public void giveToEverybody() {
        loop.runPass(clock.gameMillis());
    }

    @TearDown(Level.Invocation)
    public void check() {
        // The loop leaves the zones to the next pass that did not fit into what one pass gives its timers. A pass takes
        // one zone at least, and a JVM that has not warmed up few more.
        for (int more = 0; (more < scene.zones) && (last.isAffectedBySkill(FIRST_SKILL) != playerNear); more++) {
            loop.runPass(clock.gameMillis());
        }
        if (last.isAffectedBySkill(FIRST_SKILL) != playerNear) {
            throw new IllegalStateException("The last monster has the effect: " + !playerNear);
        }
    }

    @TearDown
    public void tearDown() {
        clockBinding.close();
        WorldPartition.swap(previous);
        Replication.swap(previousReplication);
    }
}
