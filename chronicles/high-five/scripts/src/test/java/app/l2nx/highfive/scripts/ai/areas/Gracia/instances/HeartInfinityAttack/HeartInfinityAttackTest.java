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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.SystemGameClock;
import app.l2nx.engine.core.session.outbound.Broadcast;
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.templates.DoorTemplate;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.SeedOfInfinityManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntCollection;
import java.lang.reflect.Method;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

// A tumor's onSpawn runs on the next pass, as in the engine. Quest statics are mocked, so getRandom answers 0.
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(ClockBridgeExtension.LOCK)
class HeartInfinityAttackTest {
    private static final int EKIMUS = 29150;
    private static final int HOUND = 29151;
    private static final int ALIVE_TUMOR = 18708;
    private static final int DEAD_TUMOR = 32535;
    private static final int SOUL_COFFIN = 18711;
    private static final int TEAR = 13797;
    private static final Duration TUMOR_REVIVAL = Duration.ofSeconds(180);
    private static final Duration SOUL_COFFIN_DELAY = Duration.ofSeconds(8);
    private static final Duration ENTRANCE_MOVIE = Duration.ofSeconds(20);
    private static final Duration ENTRANCE_CONQUEST = Duration.ofMillis(62_500);
    private static final Duration IDLE_ANNOUNCEMENT = Duration.ofSeconds(8);
    private static final Duration EKIMUS_IDLE_LIMIT = Duration.ofSeconds(180);

    // A loop per test: the conquest leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final HeartInfinityAttack script = mock(HeartInfinityAttack.class, CALLS_REAL_METHODS);
    private final RandomGenerator random =
            RandomGeneratorFactory.of("L64X128MixRandom").create(WorldLoopExtension.SEED);
    private final Map<Integer, InstanceWorld> worlds = new HashMap<>();
    private final Map<Integer, Instance> instances = new HashMap<>();
    private final Map<Npc, InstanceWorld> spawnedIn = new IdentityHashMap<>();
    private final Map<InstanceWorld, List<Npc>> tumors = new IdentityHashMap<>();
    private final Map<InstanceWorld, Npc> ekimus = new IdentityHashMap<>();
    private final Map<InstanceWorld, List<Npc>> hounds = new IdentityHashMap<>();
    private final InstanceManager manager = mock(InstanceManager.class);
    private HeldItems items;
    private InstanceWorld world;
    private double[] ekimusBase;
    private FixedClockBinding clock;
    private MockedStatic<Quest> quests;
    private MockedStatic<InstanceManager> instanceManager;

    @BeforeEach
    void stubTheInstance() throws ReflectiveOperationException {
        items = new HeldItems();
        clock = FixedClockBinding.bind(
                new SystemGameClock(Clock.fixed(WorldLoopExtension.WALL_START, ZoneOffset.UTC)), () -> random);

        when(manager.getWorld(any(Npc.class))).thenAnswer(invocation -> spawnedIn.get(invocation.getArgument(0)));
        when(manager.getInstance(anyInt())).thenAnswer(invocation -> instances.get(invocation.<Integer>getArgument(0)));
        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        instanceManager = mockStatic(InstanceManager.class);
        instanceManager.when(InstanceManager::getInstance).thenReturn(manager);
        world = newWorld(1);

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
                .thenAnswer(invocation -> spawn(
                        invocation.getArgument(0),
                        new Location(invocation.getArgument(1), invocation.getArgument(2), invocation.getArgument(3)),
                        invocation.getArgument(8)));
        doAnswer(invocation -> spawn(invocation.getArgument(0), invocation.getArgument(1), invocation.getArgument(2)))
                .when(script)
                .addSpawn(anyInt(), any(), anyInt());
    }

    @AfterEach
    void closeStatics() {
        quests.close();
        instanceManager.close();
        clock.close();
        items.close();
    }

    @Nested
    class HandleEkimusStats {
        @ParameterizedTest(name = "{0} of 6 tumors killed")
        @CsvSource({"0, 1, 2, 4", "3, 0.4, 1.0, 2.5", "6, 0.06, 0.12, 0.25"})
        void handleEkimusStats_shouldScaleDefenceAndHpRegen_byTheLivingTumors(
                int killed, double pDef, double mDef, double hpRegen) {
            beginConquest(world);
            killTumors(world, killed);

            final double[] actual = WorldLoopExtension.callInPass(() -> stats(ekimus.get(world)));

            assertThat(actual).containsExactly(expected(pDef, mDef, hpRegen), within(1e-6));
        }

        @Test
        void handleEkimusStats_shouldGiveTheFullScaleBack_whenATumorRevives() {
            beginConquest(world);
            killTumors(world, 1);
            passFighting(TUMOR_REVIVAL, world);

            final double[] actual = WorldLoopExtension.callInPass(() -> stats(ekimus.get(world)));

            assertThat(tumors.get(world)).hasSize(7);
            assertThat(actual).containsExactly(expected(1, 2, 4), within(1e-6));
        }
    }

    @Nested
    class InstanceState {
        @Test
        void notifyEchmusEntrance_shouldBeginTheConquest_inEverySecondInstance() throws ReflectiveOperationException {
            final InstanceWorld second = newWorld(2);
            enterEkimusRoom(world);

            enterEkimusRoom(second);

            assertThat(ekimus).containsKeys(world, second);
        }

        @Test
        void onKill_shouldLeaveOtherInstancesRunning_whenEkimusDies() throws ReflectiveOperationException {
            final InstanceWorld ended = newWorld(2);
            try (MockedStatic<SeedOfInfinityManager> seed = mockStatic(SeedOfInfinityManager.class)) {
                beginConquest(world);
                beginConquest(ended);
                killTumors(world, 1);
                WorldLoopExtension.runInPass(() -> script.onKill(ekimus.get(ended), mock(Player.class), false));
            }

            passFighting(TUMOR_REVIVAL, world);

            assertThat(tumors.get(world)).hasSize(7);
        }

        @Test
        void onKill_shouldDelayTheRevivalOfItsOwnInstanceOnly_whenASoulCoffinDies()
                throws ReflectiveOperationException {
            final InstanceWorld other = newWorld(2);
            beginConquest(world);
            beginConquest(other);
            WorldLoopExtension.runInPass(() -> script.onKill(npc(SOUL_COFFIN, world), mock(Player.class), false));
            killTumors(world, 1);
            killTumors(other, 1);

            passFighting(TUMOR_REVIVAL, world, other);
            final int delayed = tumors.get(world).size();
            final int undelayed = tumors.get(other).size();
            passFighting(SOUL_COFFIN_DELAY, world, other);

            assertThat(undelayed).as("tumors of the other instance at 180 s").isEqualTo(7);
            assertThat(delayed).as("tumors of the delayed instance at 180 s").isEqualTo(6);
            assertThat(tumors.get(world))
                    .as("tumors of the delayed instance at 188 s")
                    .hasSize(7);
        }
    }

    @Nested
    class FeralHounds {
        @Test
        void onKill_shouldLeaveTheHoundsHelplessAndMortal_whenNoTumorLives() {
            beginConquest(world);
            killTumors(world, 6);

            final List<List<Boolean>> actual = WorldLoopExtension.callInPass(() -> houndStates(world));

            assertThat(actual).hasSize(2).containsOnly(List.of(true, true, true, false));
        }

        @Test
        void notifyTumorRevival_shouldReleaseTheHounds_whenNoTumorLived() {
            beginConquest(world);
            killTumors(world, 6);
            passFighting(TUMOR_REVIVAL, world);

            final List<List<Boolean>> actual = WorldLoopExtension.callInPass(() -> houndStates(world));

            assertThat(actual).hasSize(2).containsOnly(List.of(false, false, false, false));
        }

        private List<List<Boolean>> houndStates(InstanceWorld target) {
            return hounds.get(target).stream()
                    .map(hound -> List.of(
                            hound.isMovementDisabled(),
                            hound.isAllSkillsDisabled(),
                            hound.isAttackDisabled(),
                            hound.isInvul()))
                    .toList();
        }
    }

    @Nested
    class DeadHounds {
        /** A dead one in the list of those that think would stay there until the server stops. */
        @Test
        void onAttack_shouldCallOnlyTheHoundThatLives() {
            beginConquest(world);
            final Monster dead = mock(Monster.class);
            when(dead.isDead()).thenReturn(true);
            when(dead.asMonster()).thenReturn(dead);
            final Monster alive = mock(Monster.class);
            final CreatureAI mind = mock(CreatureAI.class);
            when(alive.getAI()).thenReturn(mind);
            when(alive.asMonster()).thenReturn(alive);
            ReflectionTestUtils.setField(world, "hounds", List.of(dead, alive));
            final Player attacker = mock(Player.class);

            WorldLoopExtension.runInPass(() -> script.onAttack(ekimus.get(world), attacker, 1, false, null));

            verify(mind).setIntentionAttack(attacker);
            verify(dead, never()).getAI();
        }
    }

    @Nested
    class Lines {
        @Test
        void lines_shouldNameTheHallTheSideAndTheParty() {
            final Player inside = partyLeader(world);
            when(inside.getName()).thenReturn("Leader");
            when(inside.getInstanceId()).thenReturn(1);
            final Instance instance = instances.get(1);
            doAnswer(call -> call.<IntCollection>getArgument(0).add(inside.getObjectId()))
                    .when(instance)
                    .collectPlayers(any());

            try (MockedStatic<World> online = mockStatic(World.class, CALLS_REAL_METHODS)) {
                online.when(() -> World.getPlayer(inside.getObjectId())).thenReturn(inside);
                beginConquest(world);
                killTumors(world, 1);
                WorldLoopExtension.runInPass(() -> script.onEvent("warp", null, inside));
            }

            final ArgumentCaptor<Broadcast> told = ArgumentCaptor.forClass(Broadcast.class);
            verify(inside.getPort(), atLeastOnce()).emitShared(told.capture());
            assertThat(told.getAllValues())
                    .extracting(Broadcast::event)
                    .filteredOn(ScreenLineShown.class::isInstance)
                    .extracting(event -> ((NpcLine.Localized) ((ScreenLineShown) event).line()).parameters())
                    .containsExactly(
                            List.of("Heart of Immortality", "Attack"),
                            List.of("Heart of Immortality"),
                            List.of("Leader"));
        }
    }

    @Nested
    class Warp {
        @Test
        void onEvent_shouldWarpToADeadTumor_whenAnotherOneRevived() {
            final Player leader = partyLeader(world);
            beginConquest(world);
            killTumors(world, 1);
            WorldLoopExtension.runInPass(() -> script.onEvent("warp", null, leader));
            passFighting(TUMOR_REVIVAL.minusSeconds(60), world);
            WorldLoopExtension.runInPass(() -> script.onKill(tumors.get(world).get(1), mock(Player.class), false));
            passFighting(Duration.ofSeconds(60), world);

            WorldLoopExtension.runInPass(() -> script.onEvent("warp", null, leader));

            final ArgumentCaptor<ILocational> actual = ArgumentCaptor.forClass(ILocational.class);
            verify(leader, times(2)).teleToLocation(actual.capture(), eq(true));
            assertThat(actual.getValue()).isEqualTo(tumors.get(world).get(1).getLocation());
        }
    }

    @Nested
    class EkimusIdle {
        @Test
        void conquestBegins_shouldFailTheConquest_whenNobodyAttacksEkimusInTime() {
            final Instance instance = instances.get(1);
            beginConquest(world);
            WorldLoopExtension.passAfter(IDLE_ANNOUNCEMENT);
            WorldLoopExtension.passAfter(EKIMUS_IDLE_LIMIT.minusSeconds(1));
            verify(instance, never()).removeNpcs();

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            verify(instance).removeNpcs();
            verify(instance).setDuration(5 * 60_000);
        }

        @Test
        void onAttack_shouldRestartTheIdleLimit() {
            final Instance instance = instances.get(1);
            beginConquest(world);
            WorldLoopExtension.passAfter(IDLE_ANNOUNCEMENT);
            WorldLoopExtension.passAfter(EKIMUS_IDLE_LIMIT.minusSeconds(60));

            hitEkimus(world);

            WorldLoopExtension.passAfter(EKIMUS_IDLE_LIMIT.minusSeconds(1));
            verify(instance, never()).removeNpcs();
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            verify(instance).removeNpcs();
        }

        @Test
        void onAttack_shouldNotEndTheConquestAgain_whenAHitArrivesAfterItsEnd() {
            final Instance instance = instances.get(1);
            beginConquest(world);
            WorldLoopExtension.passAfter(IDLE_ANNOUNCEMENT);
            WorldLoopExtension.passAfter(EKIMUS_IDLE_LIMIT);

            hitEkimus(world);
            WorldLoopExtension.passAfter(EKIMUS_IDLE_LIMIT);

            verify(instance).removeNpcs();
        }
    }

    // Ekimus is hit halfway through the step, so the conquest does not fail on his idle limit meanwhile.
    private void passFighting(Duration step, InstanceWorld... fought) {
        final Duration half = step.dividedBy(2);
        WorldLoopExtension.passAfter(half);
        for (InstanceWorld target : fought) {
            hitEkimus(target);
        }
        WorldLoopExtension.passAfter(step.minus(half));
    }

    private void hitEkimus(InstanceWorld target) {
        WorldLoopExtension.runInPass(() -> script.onAttack(ekimus.get(target), mock(Player.class), 1, false, null));
    }

    private Player partyLeader(InstanceWorld target) {
        final Player leader = items.player(80, 20, 1_000);
        final Party party = mock(Party.class);
        when(leader.getParty()).thenReturn(party);
        when(party.getLeader()).thenReturn(leader);
        doAnswer(invocation -> invocation.<List<Player>>getArgument(0).add(leader))
                .when(party)
                .collectMembers(any());
        when(leader.isInsideRadius3D(any(ILocational.class), anyInt())).thenReturn(true);
        WorldLoopExtension.runInPass(
                () -> items.hold(leader.getInventory(), items.template(TEAR, "is_stackable", true), 10));
        when(manager.getPlayerWorld(leader)).thenReturn(target);
        return leader;
    }

    private void enterEkimusRoom(InstanceWorld target) {
        final Player leader = mock(Player.class);
        final Party party = mock(Party.class);
        when(party.getLeader()).thenReturn(leader);
        when(leader.getParty()).thenReturn(party);
        when(manager.getPlayerWorld(leader)).thenReturn(target);
        WorldLoopExtension.runInPass(() -> script.onEvent("warpechmus", null, leader));
        WorldLoopExtension.passAfter(ENTRANCE_MOVIE);
        WorldLoopExtension.passAfter(ENTRANCE_CONQUEST);
    }

    private void beginConquest(InstanceWorld target) {
        WorldLoopExtension.runInPass(() -> {
            try {
                final Method begin =
                        HeartInfinityAttack.class.getDeclaredMethod("conquestBegins", target.getClass(), String.class);
                begin.setAccessible(true);
                begin.invoke(script, target, "Challenger");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void killTumors(InstanceWorld target, int count) {
        final Player killer = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            for (Npc tumor : tumors.get(target).subList(0, count)) {
                script.onKill(tumor, killer, false);
            }
        });
    }

    private double[] expected(double pDef, double mDef, double hpRegen) {
        return new double[] {ekimusBase[0] * pDef, ekimusBase[1] * mDef, ekimusBase[2] * hpRegen};
    }

    private Npc spawn(int id, Location location, int instanceId) {
        final InstanceWorld target = worlds.get(instanceId);
        final Npc npc;
        // Base stats from the datapack (stats/npcs/29100-29199.xml).
        if (id == EKIMUS) {
            npc = new Npc(npcTemplate(EKIMUS, 1_178_416.99, 1_754.5, 12_734, 8_471));
            ekimus.put(target, npc);
            ekimusBase = stats(npc);
        } else if (id == HOUND) {
            npc = new Monster(npcTemplate(HOUND, 4_234.06, 8.5, 361, 264));
            hounds.computeIfAbsent(target, key -> new ArrayList<>()).add(npc);
        } else {
            npc = npc(id, target);
            when(npc.getSpawn()).thenReturn(mock(Spawn.class));
            when(npc.getLocation()).thenReturn(location);
        }

        spawnedIn.put(npc, target);
        if (id == ALIVE_TUMOR) {
            tumors.get(target).add(npc);
        }

        if ((id == ALIVE_TUMOR) || (id == DEAD_TUMOR)) {
            WorldPartition.loop().execute(() -> script.onSpawn(npc));
        }

        return npc;
    }

    private Npc npc(int id, InstanceWorld target) {
        final Npc npc = StandIns.withVitals(mock(Npc.class));
        when(npc.getId()).thenReturn(id);
        spawnedIn.put(npc, target);
        return npc;
    }

    private InstanceWorld newWorld(int instanceId) throws ReflectiveOperationException {
        final Class<?> type = Class.forName(HeartInfinityAttack.class.getName() + "$HIAWorld");
        final var constructor = type.getDeclaredConstructor(HeartInfinityAttack.class);
        constructor.setAccessible(true);
        final InstanceWorld created = (InstanceWorld) constructor.newInstance(script);
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(instanceId);
        final Door door = mock(Door.class);
        when(door.getTemplate()).thenReturn(mock(DoorTemplate.class));
        when(instance.getDoor(anyInt())).thenReturn(door);
        WorldLoopExtension.runInPass(() -> created.setInstance(instance));
        worlds.put(instanceId, created);
        instances.put(instanceId, instance);
        tumors.put(created, new ArrayList<>());
        return created;
    }

    // HP regen as its stat: Formulas.calcHpRegen also applies the config regen multipliers, unloaded in tests.
    private static double[] stats(Npc npc) {
        return new double[] {
            npc.getStat().getPDef(null),
            npc.getStat().getMDef(null, null),
            npc.calcStat(Stat.REGENERATE_HP_RATE, npc.getTemplate().getBaseHpReg())
        };
    }

    private static NpcTemplate npcTemplate(int id, double hpMax, double hpReg, int pDef, int mDef) {
        final NpcTemplate template = new NpcTemplate(new StatSet(Map.of(
                "id", id, "level", 82, "baseHpMax", hpMax, "baseHpReg", hpReg, "basePDef", pDef, "baseMDef", mDef)));
        template.setSkills(Map.of());
        template.setParameters(new StatSet());
        return template;
    }
}
