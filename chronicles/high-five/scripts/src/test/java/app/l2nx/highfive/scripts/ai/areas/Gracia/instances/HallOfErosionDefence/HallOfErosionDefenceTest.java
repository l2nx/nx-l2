/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionDefence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.Q00697_DefendTheHallOfErosion.Q00697_DefendTheHallOfErosion;
import app.l2nx.highfive.scripts.quests.seeddefence.SeedDefenceCourse;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class HallOfErosionDefenceTest {
    private static final int TEMPLATE = 120;
    private static final int MOUTH_OF_EKIMUS = 32_537;
    private static final int TUMOR = 18_708;
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int WARD = 18_668;
    private static final int COFFIN = 18_711;
    private static final int COFFIN_OF_A_TUMOR = 18_709;
    private static final int UNDEAD = 22_532;
    private static final int SEED = 32_541;
    private static final int DEVOURER = 25_636;
    private static final Duration LINE_STAYS = Duration.ofSeconds(8);
    private static final String HALL = "Hall of Erosion";
    private static final String SIDE = "Defend";
    private static final int UNTIL_TUMORS_REVIVE = 180;
    private static final int LENGTH_OF_A_RUN = 1_200;
    private static final int BETWEEN_TWO_CALLS = 400;

    private final Quests quests = mock(Quests.class);
    private final SeedOfInfinity seedOfInfinity = mock(SeedOfInfinity.class);
    private final Speech speech = mock(Speech.class);
    private final Scene screen = mock(Scene.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Movements movements = mock(Movements.class);
    private final WalkingManager routes = mock(WalkingManager.class);
    private final QuestGuard guard = mock(QuestGuard.class);
    private final Map<Player, QuestProgress> progress = new HashMap<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private MockedStatic<Items> payment;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        bindings.add(FixedClockBinding.bind(
                new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> mock(RandomGenerator.class)));
        bindings.add(ChangedSetting.of(
                GameSettings.GRACIA,
                "erosion-defence.min-players=2",
                "erosion-defence.max-players=2",
                "erosion-defence.undead=2",
                "erosion-defence.undead-interval=" + BETWEEN_TWO_CALLS + "s"));
        payment = mockStatic(Items.class);
        bindings.add(payment);
        final MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
        walking.when(WalkingManager::getInstance).thenReturn(routes);
        bindings.add(walking);
        stage = new DungeonStage();
        bindings.add(stage);
        final Scenes scenes = mock(Scenes.class);
        when(scenes.forPlayers(any())).thenReturn(screen);
        final TumorHalls halls = new TumorHalls(new Parties(), stage.spawns(), mock(Drops.class), movements, scenes);
        play = stage.play(
                new HallOfErosionDefence(new Reflections(), halls, quests, seedOfInfinity, stage.spawns(), speech, ai));
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
        stageTheHalls();
        leader = person("Leona");
        member = person("Marcus");
    }

    private void stageTheHalls() {
        when(stage.spawns().spawn(anyInt(), any(), anyInt())).thenAnswer(call -> {
            final Attackable npc = stand(stage.bring(call.getArgument(0), call.getArgument(2)));
            when(npc.getLocation()).thenReturn(call.getArgument(1));
            return npc;
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isSpawned()).thenReturn(false))
                .when(stage.spawns())
                .despawn(any());
        final InstanceManager manager = InstanceManager.getInstance();
        final Instance first = hall(manager);
        final Instance second = hall(manager);
        doReturn(first, second).when(manager).createDynamicInstance(TEMPLATE);
    }

    private Instance hall(InstanceManager manager) {
        final Instance hall = manager.createDynamicInstance(TEMPLATE);
        final int run = hall.getId();
        when(hall.spawnGroup("hall"))
                .thenAnswer(_ -> Stream.concat(
                                bring(
                                        run,
                                        UNDEAD,
                                        UNDEAD,
                                        UNDEAD,
                                        UNDEAD,
                                        WARD,
                                        COFFIN,
                                        DESTROYED_TUMOR,
                                        DESTROYED_TUMOR,
                                        DESTROYED_TUMOR,
                                        DESTROYED_TUMOR,
                                        SEED,
                                        SEED,
                                        SEED,
                                        SEED),
                                Stream.of(guard))
                        .toList());
        when(hall.spawnGroup("tumors"))
                .thenAnswer(_ -> bring(run, TUMOR, TUMOR, TUMOR, TUMOR).toList());
        doAnswer(_ -> {
                    all(run, UNDEAD, WARD, COFFIN, COFFIN_OF_A_TUMOR, TUMOR, DESTROYED_TUMOR, SEED, DEVOURER)
                            .forEach(npc -> when(npc.isSpawned()).thenReturn(false));
                    return null;
                })
                .when(hall)
                .removeNpcs();
        return hall;
    }

    private Stream<Npc> bring(int run, int... npcIds) {
        final List<Npc> brought = new ArrayList<>();
        for (int npcId : npcIds) {
            final Attackable npc = stand(stage.bring(npcId, run));
            final Location place = new Location(npc.getObjectId(), 2, 3, 4);
            when(npc.getLocation()).thenReturn(place);
            brought.add(npc);
        }
        return brought.stream();
    }

    private static Attackable stand(Attackable npc) {
        final AttackableAI own = mock(AttackableAI.class);
        final Spawn spawn = mock(Spawn.class);
        when(npc.isSpawned()).thenReturn(true);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getAI()).thenReturn(own);
        when(npc.getSpawn()).thenReturn(spawn);
        return npc;
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private Player person(String name) {
        final Player person = stage.player(name);
        final QuestProgress own = mock(QuestProgress.class);
        when(own.isAtStep(1)).thenReturn(true);
        when(quests.of(person, Q00697_DefendTheHallOfErosion.class)).thenReturn(own);
        progress.put(person, own);
        return person;
    }

    private void channel(Player first, Player second) {
        final Party party = stage.party(first, second);
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.isLeader(first)).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(first, second)))
                .when(channel)
                .collectMembers(any());
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
    }

    private int enter() {
        return enter(leader, member);
    }

    private int enter(Player first, Player second) {
        channel(first, second);
        play.talk(first, MOUTH_OF_EKIMUS);
        assertThat(first.getInstanceId()).isPositive();
        return first.getInstanceId();
    }

    private static Instance hallOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private List<Attackable> all(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    /** Those that stand there now. */
    private List<Attackable> npcs(int run, int... npcIds) {
        return all(run, npcIds).stream().filter(Npc::isSpawned).toList();
    }

    private void passSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    private void assertShown(int times, NpcStringId line, String... parameters) {
        verify(screen, times(times)).screenLine(line, LINE_STAYS, parameters);
    }

    @Nested
    class Beginning {
        @Test
        void channel_shouldTakeTheRunOfTheDay_fromTheBeginning() {
            final int run = enter();

            final Location entrance = new Location(-179_659, 211_061, -12_784);
            verify(leader).teleToLocation(entrance, run, 0);
            verify(member).teleToLocation(entrance, run, 0);
            locks.verify(() -> Reentries.lockRunOf(any()));
            assertShown(
                    1,
                    NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                    HALL,
                    SIDE);
            verify(ai).standStill(guard);
            verifyNoMoreInteractions(ai);
        }

        @Test
        void channel_shouldStayOutside_whenAMemberIsNotAtTheFirstStepOfTheQuest() {
            when(progress.get(member).isAtStep(1)).thenReturn(false);
            channel(leader, member);

            play.talk(leader, MOUTH_OF_EKIMUS);

            assertThat(leader.getInstanceId()).isZero();
        }

        @Test
        void channel_shouldBeOfTheSizeOfTheSettings() throws Exception {
            bindings.add(ChangedSetting.of(GameSettings.GRACIA, "erosion-defence.min-players=3"));
            channel(leader, member);

            play.talk(leader, MOUTH_OF_EKIMUS);

            assertThat(leader.getInstanceId()).isZero();
        }

        @Test
        void leader_shouldComeBackToTheRun_withoutMakingItAnew() {
            final int run = enter();
            stage.put(leader, 0);

            play.talk(leader, MOUTH_OF_EKIMUS);

            assertThat(leader.getInstanceId()).isEqualTo(run);
            assertThat(all(run, SEED)).hasSize(4);
        }

        @Test
        void tumors_shouldReviveAfterThreeMinutes_andTheirCoffinsVanish() {
            final int run = enter();
            assertThat(npcs(run, COFFIN_OF_A_TUMOR)).isEmpty();
            passSeconds(1);
            for (Attackable destroyed : npcs(run, DESTROYED_TUMOR)) {
                final Location place = destroyed.getLocation();
                verify(stage.spawns(), times(4)).spawn(COFFIN_OF_A_TUMOR, place, run);
            }

            passSeconds(UNTIL_TUMORS_REVIVE - 2);
            assertThat(npcs(run, DESTROYED_TUMOR, COFFIN_OF_A_TUMOR)).hasSize(20);
            assertThat(npcs(run, TUMOR)).isEmpty();
            passSeconds(1);

            assertThat(npcs(run, DESTROYED_TUMOR, COFFIN_OF_A_TUMOR)).isEmpty();
            assertThat(npcs(run, TUMOR)).hasSize(4);
            assertThat(npcs(run, COFFIN)).hasSize(1);
            assertShown(
                    1,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE,
                    HALL);
        }

        @Test
        void ward_shouldVanish_andLeaveMonsters() {
            final int run = enter();
            final Attackable ward = npcs(run, WARD).getFirst();

            play.approach(member, ward, false);

            assertThat(npcs(run, 22_516)).hasSize(1);
            verify(stage.spawns()).despawn(ward);
        }

        @Test
        void ward_shouldLeaveTheMonstersOfOne_whenTwoPlayersReachItTogether() {
            final int run = enter();
            final Attackable ward = npcs(run, WARD).getFirst();

            play.approach(leader, ward, false);
            play.approach(member, ward, false);

            assertThat(npcs(run, 22_516)).hasSize(1);
        }

        @Test
        void way_shouldBeOpen_withOneDestroyedTumor() {
            final int run = enter();
            final Party party = leader.getParty();
            when(party.membersNear(leader, 500)).thenReturn(List.of(leader));
            payment.when(() -> Items.charge(any(ItemProcessType.class), any(), anyInt(), anyLong(), any()))
                    .thenReturn(true);
            final Attackable left = npcs(run, DESTROYED_TUMOR).getFirst();
            npcs(run, DESTROYED_TUMOR).stream()
                    .skip(1)
                    .forEach(other -> when(other.isSpawned()).thenReturn(false));
            final Location place = left.getLocation();

            play.click(leader, left, "warp");

            verify(movements).teleportNear(leader, place);
        }
    }

    @Nested
    class Marching {
        private int run;
        private List<Attackable> undead;
        private List<Attackable> seeds;

        /** Only the tumor that is killed here and revives has undead near it. */
        private Attackable tumorRevives() {
            run = enter();
            undead = npcs(run, UNDEAD);
            seeds = npcs(run, SEED);
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            when(stage.spawns().spawn(eq(TUMOR), any(), eq(run))).thenAnswer(call -> {
                final Attackable revived = stand(stage.bring(TUMOR, run));
                for (int number = 0; number < undead.size(); number++) {
                    final Attackable near = undead.get(number);
                    final double distance = 1_000 - number;
                    when(revived.calculateDistance2D(near)).thenReturn(distance);
                    when(near.isInsideRadius2D(revived, 1_000)).thenReturn(true);
                }
                for (int number = 0; number < seeds.size(); number++) {
                    final Attackable seed = seeds.get(number);
                    final double distance = number == 2 ? 10 : 20;
                    when(revived.calculateDistance2D(seed)).thenReturn(distance);
                }
                return revived;
            });
            play.kill(member, tumor);
            clearInvocations(routes);
            return tumor;
        }

        private Attackable revived() {
            return npcs(run, TUMOR).getLast();
        }

        private void assertMarching(List<Attackable> marching) {
            for (Attackable one : undead) {
                verify(routes, times(marching.contains(one) ? 1 : 0)).startMoving(one, "hall_of_erosion_defence_3");
            }
            verify(routes, never()).startMoving(any(), eq("hall_of_erosion_defence_1"));
        }

        @Test
        void tumor_shouldSendTheNearestUndead_toTheNearestSeed() {
            tumorRevives();

            passSeconds(UNTIL_TUMORS_REVIVE - 1);
            assertMarching(List.of());
            passSeconds(1);

            assertMarching(List.of(undead.get(3), undead.get(2)));
        }

        @Test
        void tumor_shouldCallAgain_whoDoesNotMarchYet() {
            tumorRevives();
            passSeconds(UNTIL_TUMORS_REVIVE);

            passSeconds(BETWEEN_TWO_CALLS - 1);
            assertMarching(List.of(undead.get(3), undead.get(2)));
            passSeconds(1);

            assertMarching(undead);
        }

        @Test
        void tumor_shouldCallNobody_whoIsTooFarOrDeadOrGone() {
            tumorRevives();
            passSeconds(UNTIL_TUMORS_REVIVE - 1);
            when(undead.get(3).isDead()).thenReturn(true);
            when(undead.get(2).isSpawned()).thenReturn(false);
            when(undead.get(0).isInsideRadius2D(any(), eq(1_000))).thenReturn(false);
            final Attackable calledByAWard = stand(stage.bring(UNDEAD, run));
            when(calledByAWard.isInsideRadius2D(any(), anyInt())).thenReturn(true);
            passSeconds(1);

            verify(routes, never()).startMoving(eq(undead.get(3)), anyString());
            verify(routes, never()).startMoving(eq(undead.get(2)), anyString());
            verify(routes, never()).startMoving(eq(calledByAWard), anyString());
        }

        @Test
        void monster_shouldMarchAgain_onceItHasComeBackToLife() {
            tumorRevives();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Attackable fallen = undead.get(3);
            when(fallen.isDead()).thenReturn(true);
            passSeconds(1);
            when(fallen.isDead()).thenReturn(false);

            passSeconds(BETWEEN_TWO_CALLS);

            verify(routes, times(2)).startMoving(fallen, "hall_of_erosion_defence_3");
        }

        @Test
        void tumor_shouldCallNobodyAnyMore_onceItIsKilled() {
            tumorRevives();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Location home = new Location(7, 8, 9);
            when(undead.get(3).getSpawn().getLocation()).thenReturn(home);
            stage.kill(member, revived());
            clearInvocations(routes);

            verify(undead.get(3)).teleToLocation(home);
            passSeconds(UNTIL_TUMORS_REVIVE - 1);

            verify(routes, never()).startMoving(any(), anyString());
        }
    }

    @Nested
    class Tumors {
        @Test
        void tumor_shouldReviveThreeMinutesAfterItsDeath() {
            final int run = enter();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            final Location place = tumor.getLocation();

            play.kill(member, tumor);
            assertThat(npcs(run, DESTROYED_TUMOR)).extracting(Npc::getLocation).containsExactly(place);
            assertShown(
                    1,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_NEARBY_UNDEAD_THAT_WERE_ATTACKING_SEED_OF_LIFE_START_LOSING_THEIR_ENERGY_AND_RUN_AWAY,
                    HALL);
            passSeconds(UNTIL_TUMORS_REVIVE - 1);
            assertThat(npcs(run, TUMOR)).hasSize(3);
            passSeconds(1);

            assertThat(npcs(run, TUMOR)).hasSize(4);
            assertThat(npcs(run, DESTROYED_TUMOR)).isEmpty();
            assertShown(
                    2,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE,
                    HALL);
        }

        @Test
        void tumor_shouldStayDestroyedFiveSecondsLonger_forEachCoffinKilledBefore() {
            final int run = enter();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Attackable coffin = npcs(run, COFFIN).getFirst();
            play.kill(member, coffin);
            play.kill(member, coffin);

            play.kill(member, npcs(run, TUMOR).getFirst());
            play.kill(member, coffin);
            passSeconds(UNTIL_TUMORS_REVIVE + 9);
            assertThat(npcs(run, TUMOR)).hasSize(3);
            passSeconds(1);

            assertThat(npcs(run, TUMOR)).hasSize(4);
        }

        @Test
        void devourer_shouldComeWithTheFourthKillOnly() {
            final int run = enter();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final List<Attackable> tumors = npcs(run, TUMOR);
            tumors.subList(0, 3).forEach(tumor -> play.kill(member, tumor));
            assertThat(npcs(run, DEVOURER)).isEmpty();
            final Location place = tumors.get(3).getLocation();

            play.kill(member, tumors.get(3));
            verify(stage.spawns()).spawn(DEVOURER, place, run);
            verify(speech).sayInShoutChat(stage.last(DEVOURER), NpcStringId.HA_HA_HA);
            passSeconds(UNTIL_TUMORS_REVIVE);
            play.kill(member, npcs(run, TUMOR).getFirst());

            assertThat(npcs(run, DEVOURER)).hasSize(1);
        }
    }

    @Nested
    class End {
        private void assertClosed(int run) {
            verify(hallOf(run)).setDuration(300_000);
            assertThat(npcs(run, UNDEAD, WARD, COFFIN, COFFIN_OF_A_TUMOR, TUMOR, DESTROYED_TUMOR, SEED))
                    .isEmpty();
        }

        @Test
        void run_shouldBeWonAfter20Minutes_byWhoIsStillInside() {
            final int run = enter();
            when(progress.get(leader).isAtStep(1)).thenReturn(false);
            final Player visitor = person("Petra");
            stage.put(visitor, run);

            passSeconds(LENGTH_OF_A_RUN - 1);
            verify(seedOfInfinity, never()).countDefenceOfErosion();
            passSeconds(1);

            verify(seedOfInfinity).countDefenceOfErosion();
            verify(progress.get(member)).set(SeedDefenceCourse.DEFENCE_DONE, 1);
            verify(progress.get(leader), never()).set(any(), anyInt());
            verify(progress.get(visitor), never()).set(any(), anyInt());
            assertShown(
                    1,
                    NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE,
                    HALL,
                    SIDE);
            assertClosed(run);
        }

        @Test
        void run_shouldCountForNobody_whoHasLeftIt() {
            final int run = enter();
            stage.put(leader, 0);
            stage.put(member, 0);

            passSeconds(LENGTH_OF_A_RUN);

            verify(seedOfInfinity, never()).countDefenceOfErosion();
            verify(progress.get(member), never()).set(any(), anyInt());
            assertClosed(run);
        }

        @Test
        void run_shouldBeLost_withTheDeathOfASeed() {
            final int run = enter();

            play.kill(null, npcs(run, SEED).getLast());

            assertShown(1, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
            assertClosed(run);
            passSeconds(LENGTH_OF_A_RUN);
            verify(seedOfInfinity, never()).countDefenceOfErosion();
            verify(progress.get(member), never()).set(any(), anyInt());
            assertThat(npcs(run, TUMOR)).isEmpty();
        }

        @Test
        void seed_shouldLoseNothing_whenItsDeathIsToldAfterTheVictory() {
            final int run = enter();
            final Attackable seed = npcs(run, SEED).getFirst();
            passSeconds(LENGTH_OF_A_RUN);

            play.kill(null, seed);

            assertShown(0, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
            verify(hallOf(run)).setDuration(300_000);
        }

        @Test
        void run_shouldPlanNothingMore_whenItIsOver() {
            final int run = enter();
            passSeconds(UNTIL_TUMORS_REVIVE);
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            play.kill(null, npcs(run, SEED).getFirst());

            play.kill(member, tumor);
            passSeconds(UNTIL_TUMORS_REVIVE + BETWEEN_TWO_CALLS);

            assertThat(npcs(run, TUMOR, DEVOURER)).isEmpty();
        }

        @Test
        void run_shouldPlanNothingMore_whenItsHallIsClosed() {
            final int run = enter();
            passSeconds(UNTIL_TUMORS_REVIVE);
            stage.close(hallOf(run));
            clearInvocations(stage.spawns(), routes, screen);

            passSeconds(LENGTH_OF_A_RUN);

            verifyNoInteractions(stage.spawns(), routes, screen);
        }

        @ParameterizedTest(name = "the first is won: {0}")
        @ValueSource(booleans = {true, false})
        void tumorsOfARun_shouldRevive_whenAnotherIsOver(boolean won) {
            final int first = enter();
            if (won) {
                passSeconds(LENGTH_OF_A_RUN - 1);
            }
            final int second = enter(person("Petra"), person("Quentin"));

            if (!won) {
                play.kill(null, npcs(first, SEED).getFirst());
            }
            passSeconds(UNTIL_TUMORS_REVIVE);

            assertThat(npcs(first, TUMOR)).isEmpty();
            assertThat(npcs(second, TUMOR)).hasSize(4);
        }
    }
}
