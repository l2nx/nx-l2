/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.partition;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.EngineProperties;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopBinding;
import app.l2nx.engine.core.partition.PartitionRuntime;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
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

/** One hit on an NPC that some scripts listen to, the most frequent event of a script, by the API of the scripts. */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
@State(Scope.Thread)
public class ScriptHookBenchmark {
    private static final int NPC = 1;

    @Param({"QUEST", "SCRIPT"})
    private Api api;

    @Param({"1", "4"})
    private int scripts;

    private Loop previous;
    private NpcTemplate template;
    private OnAttackableAttack hit;
    private long damage;

    public enum Api {
        QUEST,
        SCRIPT
    }

    @Setup
    public void setUp() throws ReflectiveOperationException {
        final ManualGameClock clock = new ManualGameClock(Instant.parse("2026-10-26T12:00:00Z"), ZoneOffset.UTC);
        final Loop loop =
                new Loop(PartitionRuntime.WORLD, clock, 1L, EngineProperties.defaults(), new SimpleMeterRegistry());
        LoopBinding.bindToCurrentThread(loop);
        previous = WorldPartition.swap(loop);

        template = new NpcTemplate(new StatSet(Map.of("id", NPC, "baseHpMax", 1_000)));
        final Field npcs = NpcData.class.getDeclaredField("npcs");
        npcs.setAccessible(true);
        npcs.set(new NpcData(), Map.of(NPC, template));
        for (int i = 0; i < scripts; i++) {
            switch (api) {
                case QUEST -> new CountingQuest(i + 1).register();
                case SCRIPT -> ScriptPlay.register(new CountingScript("Script" + i));
            }
        }
        hit = OnAttackableAttack.builder().damage(1).build();
    }

    @TearDown
    public void tearDown() {
        WorldPartition.swap(previous);
    }

    @Benchmark
    public long hit() {
        EventDispatcher.getInstance().notifyEvent(hit, template);
        return damage;
    }

    private final class CountingQuest extends Quest {
        CountingQuest(int number) {
            super(number, "Q" + number);
            addAttackId(NPC);
        }

        @Override
        public void onAttack(Npc npc, Player attacker, int points, boolean isSummon, Skill skill) {
            damage += points;
        }
    }

    @RequiredArgsConstructor
    private final class CountingScript implements Script {
        private final String name;

        @Override
        public String name() {
            return name;
        }

        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).attack(attack -> damage += attack.damage());
        }
    }
}
