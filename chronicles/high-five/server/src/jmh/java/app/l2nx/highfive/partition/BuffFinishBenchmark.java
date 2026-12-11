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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.SkillOperateType;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Param;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Warmup;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@State(Scope.Thread)
public class BuffFinishBenchmark {
    private static final int NPC_ID = 20_545;
    private static final int FIRST_SKILL_ID = 1_000;
    private static final int MAX_BUFFS = 40;
    // About 63 years in seconds: no buff expires during the run.
    private static final int ABNORMAL_TIME = 2_000_000_000;

    @Param({"100"})
    private int creatures;

    @Param({"20"})
    private int buffs;

    private Loop loop;
    private Loop previous;
    private ManualGameClock clock;
    private FixedClockBinding clockBinding;

    // JMH runs a thread-scoped setup on the benchmark thread, which therefore owns the world loop.
    @Setup
    public void setUp() {
        clock = new ManualGameClock(Instant.parse("2026-10-26T12:00:00Z"), ZoneOffset.UTC);
        loop = new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);
        final SplittableRandom random = new SplittableRandom(42L);
        clockBinding = FixedClockBinding.bind(clock, () -> random);

        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        new InstanceManager();

        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", NPC_ID, "baseHpMax", 1_000)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        final AbnormalType[] types = AbnormalType.values();
        final Skill[] skills = new Skill[buffs];
        for (int i = 0; i < buffs; i++) {
            skills[i] = buff(FIRST_SKILL_ID + i, types[i + 1]);
        }

        for (int c = 0; c < creatures; c++) {
            final Attackable mob = new Attackable(template);
            // The player config is not loaded here; without a limit every add would evict the previous buff.
            mob.getStat().setMaxBuffCount(MAX_BUFFS);
            for (Skill skill : skills) {
                mob.getEffectList().add(new BuffInfo(mob, mob, skill));
            }
        }

        loop.runPass(clock.gameMillis());
    }

    @TearDown
    public void tearDown() {
        clockBinding.close();
        WorldPartition.swap(previous);
    }

    @Benchmark
    public void walkNoneExpired() {
        clock.advance(Duration.ofSeconds(1));
        loop.runPass(clock.gameMillis());
    }

    // A real skill: its constructor reads the skill trees, which load from the datapack in the working directory.
    private static Skill buff(int id, AbnormalType type) {
        return new Skill(new StatSet(Map.of(
                "skill_id",
                id,
                "level",
                1,
                "operateType",
                SkillOperateType.A2,
                "abnormalType",
                type,
                "abnormalLevel",
                1,
                "abnormalTime",
                ABNORMAL_TIME)));
    }
}
