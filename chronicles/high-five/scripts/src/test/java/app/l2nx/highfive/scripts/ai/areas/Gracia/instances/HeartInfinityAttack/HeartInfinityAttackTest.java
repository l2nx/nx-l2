/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityAttack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.random.RandomGeneratorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

// The script runs on a mock with its real handlers: spawns answer with mock npcs and a real Ekimus, and fire onSpawn
// for the ids the script subscribes to, as the engine does.
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(ClockBridgeExtension.LOCK)
class HeartInfinityAttackTest {
    private static final int EKIMUS = 29150;
    private static final int ALIVE_TUMOR = 18708;
    private static final int DEAD_TUMOR = 32535;
    private static final Duration TUMOR_REVIVAL = Duration.ofSeconds(180);

    // A loop per test: the conquest leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final HeartInfinityAttack script = mock(HeartInfinityAttack.class, CALLS_REAL_METHODS);
    private final RandomGenerator random =
            RandomGeneratorFactory.of("L64X128MixRandom").create(WorldLoopExtension.SEED);
    private final List<Npc> tumors = new ArrayList<>();
    private InstanceWorld world;
    private Npc ekimus;
    private double[] ekimusBase;
    private FixedClockBinding clock;
    private MockedStatic<Quest> quests;
    private MockedStatic<InstanceManager> instances;

    @BeforeEach
    void stubTheInstance() throws ReflectiveOperationException {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> random);
        final Field respawn = HeartInfinityAttack.class.getDeclaredField("tumorRespawnTime");
        respawn.setAccessible(true);
        respawn.setLong(script, TUMOR_REVIVAL.toMillis());

        world = newWorld();
        final Instance instance = mock(Instance.class);
        when(instance.getDoor(anyInt())).thenReturn(mock(Door.class));
        WorldLoopExtension.runInPass(() -> world.setInstance(instance));
        final InstanceManager manager = mock(InstanceManager.class);
        when(manager.getWorld(any(Npc.class))).thenReturn(world);
        when(manager.getInstance(anyInt())).thenReturn(instance);
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);

        quests = mockStatic(Quest.class);
        quests.when(() -> Quest.addSpawn(
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyBoolean(),
                        anyLong(),
                        anyBoolean(),
                        anyInt()))
                .thenAnswer(invocation -> spawn(invocation.getArgument(0)));
        doAnswer(invocation -> spawn(invocation.getArgument(0))).when(script).addSpawn(anyInt(), any(), anyInt());
    }

    @AfterEach
    void closeStatics() {
        quests.close();
        instances.close();
        clock.close();
    }

    @Nested
    class HandleEkimusStats {
        @ParameterizedTest(name = "{0} of 6 tumors killed")
        @CsvSource({"0, 1, 2, 4", "3, 0.4, 1.0, 2.5", "6, 0.06, 0.12, 0.25"})
        void handleEkimusStats_shouldScaleDefenceAndHpRegen_byTheLivingTumors(
                int killed, double pDef, double mDef, double hpRegen) {
            WorldLoopExtension.runInPass(() -> beginConquest());
            WorldLoopExtension.runInPass(() -> killTumors(killed));

            final double[] actual = WorldLoopExtension.callInPass(() -> stats(ekimus));

            assertThat(actual).containsExactly(expected(pDef, mDef, hpRegen), within(1e-6));
        }

        @Test
        void handleEkimusStats_shouldGiveTheFullScaleBack_whenATumorRevives() {
            WorldLoopExtension.runInPass(() -> beginConquest());
            WorldLoopExtension.runInPass(() -> killTumors(1));
            WorldLoopExtension.passAfter(TUMOR_REVIVAL);

            final double[] actual = WorldLoopExtension.callInPass(() -> stats(ekimus));

            assertThat(tumors).hasSize(7);
            assertThat(actual).containsExactly(expected(1, 2, 4), within(1e-6));
        }
    }

    private void beginConquest() {
        try {
            final Method begin = HeartInfinityAttack.class.getDeclaredMethod("conquestBegins", world.getClass());
            begin.setAccessible(true);
            begin.invoke(script, world);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private void killTumors(int count) {
        final Player killer = mock(Player.class);
        for (Npc tumor : tumors.subList(0, count)) {
            script.onKill(tumor, killer, false);
        }
    }

    private double[] expected(double pDef, double mDef, double hpRegen) {
        return new double[] {ekimusBase[0] * pDef, ekimusBase[1] * mDef, ekimusBase[2] * hpRegen};
    }

    private Npc spawn(int id) {
        final Npc npc;
        if (id == EKIMUS) {
            npc = new Npc(ekimusTemplate());
            ekimus = npc;
            ekimusBase = stats(npc);
        } else {
            npc = mock(Npc.class);
            when(npc.getId()).thenReturn(id);
            when(npc.getSpawn()).thenReturn(mock(Spawn.class));
        }

        if (id == ALIVE_TUMOR) {
            tumors.add(npc);
        }

        if ((id == ALIVE_TUMOR) || (id == DEAD_TUMOR)) {
            WorldPartition.loop().execute(() -> script.onSpawn(npc));
        }

        return npc;
    }

    private InstanceWorld newWorld() throws ReflectiveOperationException {
        final Class<?> type = Class.forName(HeartInfinityAttack.class.getName() + "$HIAWorld");
        final var constructor = type.getDeclaredConstructor(HeartInfinityAttack.class);
        constructor.setAccessible(true);
        return (InstanceWorld) constructor.newInstance(script);
    }

    // HP regen as its stat: Formulas.calcHpRegen also applies the config regen multipliers, unloaded in tests.
    private static double[] stats(Npc npc) {
        return new double[] {
            npc.getStat().getPDef(null),
            npc.getStat().getMDef(null, null),
            npc.calcStat(Stat.REGENERATE_HP_RATE, npc.getTemplate().getBaseHpReg())
        };
    }

    // Ekimus' base stats from the datapack (stats/npcs/29100-29199.xml).
    private static NpcTemplate ekimusTemplate() {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of(
                "id",
                EKIMUS,
                "level",
                82,
                "baseHpMax",
                1_178_416.99,
                "baseHpReg",
                1_754.5,
                "basePDef",
                12_734,
                "baseMDef",
                8_471)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return template;
    }
}
