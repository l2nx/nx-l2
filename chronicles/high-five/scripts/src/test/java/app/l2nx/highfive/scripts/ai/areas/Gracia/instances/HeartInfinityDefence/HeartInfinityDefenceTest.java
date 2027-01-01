/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityDefence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.ScriptZone;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.message.MessageKey;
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
import app.l2nx.highfive.scripts.quests.Q00698_BlockTheLordsEscape.Q00698_BlockTheLordsEscape;
import app.l2nx.highfive.scripts.quests.seeddefence.SeedDefenceCourse;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class HeartInfinityDefenceTest {
    private static final int TEMPLATE = 122;
    private static final int ABYSS_GAZE = 32_539;
    private static final int PRE_AWAKENED_EKIMUS = 29_161;
    private static final int SOUL_DEVOURER = 22_523;
    private static final int TUMOR = 18_708;
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int WARD = 18_668;
    private static final int SOUL_COFFIN = 18_711;
    private static final int COFFIN_OF_A_TUMOR = 18_709;
    private static final int UNDEAD = 22_532;
    private static final int BOSS = 25_637;
    private static final int ARRIVAL = 200_032;

    private static final int BEGINNING = 20;
    private static final int TUMORS_REVIVED = 200;
    private static final int LENGTH_OF_A_RUN = 1_498;
    private static final Duration LINE_STAYS = Duration.ofSeconds(8);
    private static final int LIFE = 1_000;
    private static final String HALL = "Heart of Immortality";
    private static final String SIDE = "Defend";

    private final ManualGameClock clock = new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC);
    private final Quests quests = mock(Quests.class);
    private final Speech speech = mock(Speech.class);
    private final Scene screen = mock(Scene.class);
    private final Death death = mock(Death.class);
    private final ScriptZone arrival = mock(ScriptZone.class);
    private final ListenersContainer visits = new ListenersContainer();
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final Map<Player, QuestProgress> progress = new HashMap<>();
    private final Map<Object, Double> lives = new HashMap<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(_ -> draws.isEmpty() ? 0 : draws.remove());
        bindings.add(FixedClockBinding.bind(clock, () -> dice));
        bindings.add(
                ChangedSetting.of(GameSettings.GRACIA, "heart-defence.min-players=2", "heart-defence.max-players=2"));
        final MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class);
        walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
        bindings.add(walking);
        final MockedStatic<Health> health = mockStatic(Health.class);
        health.when(() -> Health.setHp(any(), anyDouble()))
                .thenAnswer(call -> lives.put(call.getArgument(0), call.getArgument(1)));
        bindings.add(health);
        when(arrival.addListener(any())).thenAnswer(added -> visits.addListener(added.getArgument(0)));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(ARRIVAL)).thenReturn(arrival);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        bindings.add(zoneManager);
        stage = new DungeonStage();
        bindings.add(stage);
        final Scenes scenes = mock(Scenes.class);
        when(scenes.forPlayers(any())).thenReturn(screen);
        final TumorHalls halls =
                new TumorHalls(new Parties(), stage.spawns(), mock(Drops.class), mock(Movements.class), scenes);
        play = stage.play(new HeartInfinityDefence(new Reflections(), halls, quests, stage.spawns(), speech, death));
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
        stageTheHalls();
        leader = person("Leona");
        member = person("Marcus");
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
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
        // Both are entered at the beginning of a test.
        final long madeAt = clock.gameMillis();
        when(hall.getInstanceStartTime()).thenReturn(madeAt);
        when(hall.spawnGroup("hall"))
                .thenAnswer(_ -> bring(
                        run,
                        UNDEAD,
                        WARD,
                        SOUL_COFFIN,
                        DESTROYED_TUMOR,
                        DESTROYED_TUMOR,
                        DESTROYED_TUMOR,
                        DESTROYED_TUMOR,
                        DESTROYED_TUMOR,
                        DESTROYED_TUMOR,
                        PRE_AWAKENED_EKIMUS));
        when(hall.spawnGroup("tumors")).thenAnswer(_ -> bring(run, TUMOR, TUMOR, TUMOR, TUMOR, TUMOR, TUMOR));
        when(hall.spawnGroup("bosses")).thenAnswer(_ -> bring(run, BOSS));
        doAnswer(_ -> {
                    everything(run).forEach(npc -> when(npc.isSpawned()).thenReturn(false));
                    return null;
                })
                .when(hall)
                .removeNpcs();
        return hall;
    }

    private List<Npc> bring(int run, int... npcIds) {
        final List<Npc> brought = new ArrayList<>();
        for (int npcId : npcIds) {
            final Attackable npc = stand(stage.bring(npcId, run));
            final Location place = new Location(npc.getObjectId(), 2, 3, 4, run);
            when(npc.getLocation()).thenReturn(place);
            brought.add(npc);
        }
        return brought;
    }

    private static Attackable stand(Attackable npc) {
        final AttackableAI own = mock(AttackableAI.class);
        final Spawn spawn = mock(Spawn.class);
        when(npc.isSpawned()).thenReturn(true);
        when(npc.getMaxHp()).thenReturn(LIFE);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getAI()).thenReturn(own);
        when(npc.getSpawn()).thenReturn(spawn);
        return npc;
    }

    private Player person(String name) {
        final Player person = stage.player(name);
        final QuestProgress own = mock(QuestProgress.class);
        when(own.isAtStep(1)).thenReturn(true);
        when(quests.of(person, Q00698_BlockTheLordsEscape.class)).thenReturn(own);
        progress.put(person, own);
        return person;
    }

    private void channel(Player... raiders) {
        final Party party = stage.party(raiders[0], Stream.of(raiders).skip(1).toArray(Player[]::new));
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.isLeader(raiders[0])).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(raiders)))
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
        play.talk(first, ABYSS_GAZE);
        assertThat(first.getInstanceId()).isPositive();
        return first.getInstanceId();
    }

    private static Instance hallOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private List<Attackable> everything(int run) {
        return all(
                run,
                UNDEAD,
                WARD,
                SOUL_COFFIN,
                COFFIN_OF_A_TUMOR,
                TUMOR,
                DESTROYED_TUMOR,
                PRE_AWAKENED_EKIMUS,
                SOUL_DEVOURER,
                BOSS);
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
            clock.advance(Duration.ofSeconds(1));
            play.pass(Duration.ofSeconds(1));
        }
    }

    /** @return the seconds after now at which a Soul Devourer appears */
    private List<Integer> devourersWithin(int seconds, int run) {
        final List<Integer> comings = new ArrayList<>();
        for (int second = 1; second <= seconds; second++) {
            final int before = all(run, SOUL_DEVOURER).size();
            passSeconds(1);
            if (all(run, SOUL_DEVOURER).size() > before) {
                comings.add(second);
            }
        }
        return comings;
    }

    private void arrive(Npc npc) {
        WorldLoopExtension.runInPass(() -> visits.getListeners(EventType.ON_CREATURE_ZONE_ENTER)
                .forEach(listener -> listener.executeEvent(new OnCreatureZoneEnter(npc, arrival), null)));
    }

    /** Ahead of the Devourers the run sends itself. */
    private void arriveDevourers(int run, int count) {
        for (int number = 0; number < count; number++) {
            arrive(bring(run, SOUL_DEVOURER).getFirst());
        }
    }

    private void assertShown(int times, NpcStringId line, String... parameters) {
        verify(screen, times(times)).screenLine(line, LINE_STAYS, parameters);
    }

    private void assertClosed(int run) {
        verify(hallOf(run)).setDuration(300_000);
        assertThat(everything(run)).noneMatch(Npc::isSpawned);
    }

    @Nested
    class Entry {
        @Test
        void channel_shouldTakeTheRunOfTheDay_fromTheBeginning() {
            final int run = enter();
            passSeconds(1);

            final Location entrance = new Location(-179_284, 205_990, -15_520);
            verify(leader).teleToLocation(entrance, run, 0);
            verify(member).teleToLocation(entrance, run, 0);
            locks.verify(() -> Reentries.lockAll(InstanceManager.getInstance().getWorld(run)));
        }

        @ParameterizedTest(name = "{0} players: {1}")
        @CsvSource({"17, false", "18, true", "27, true", "28, false"})
        void channel_shouldBeOf18To27Players(int players, boolean enters) {
            bindings.add(ChangedSetting.of(GameSettings.GRACIA, new String[0]));
            channel(Stream.concat(
                            Stream.of(leader),
                            IntStream.range(1, players).mapToObj(number -> stage.player("raider" + number)))
                    .toArray(Player[]::new));

            play.talk(leader, ABYSS_GAZE);

            assertThat(leader.getInstanceId() > 0).isEqualTo(enters);
        }

        @Test
        void leaderOfAParty_shouldReadThatOnlyALeaderMayAsk_withoutAChannel() {
            stage.party(leader, member);

            play.talk(leader, ABYSS_GAZE);

            verify(leader).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
            assertThat(leader.getInstanceId()).isZero();
        }

        @Test
        void leader_shouldComeBackToTheRun_withoutMakingItAnew() {
            final int run = enter();
            stage.put(leader, 0);

            play.talk(leader, ABYSS_GAZE);
            passSeconds(BEGINNING);

            assertThat(leader.getInstanceId()).isEqualTo(run);
            assertThat(all(run, PRE_AWAKENED_EKIMUS)).hasSize(1);
        }

        @Test
        void hall_shouldAppear_whenEverybodyHasLeftBefore() {
            final int run = enter();
            stage.put(leader, 0);
            stage.put(member, 0);

            passSeconds(BEGINNING);

            assertThat(npcs(run, PRE_AWAKENED_EKIMUS)).hasSize(1);
        }
    }

    @Nested
    class Times {
        @Test
        void hall_shouldAppearAfter20Seconds_andItsTumorsReviveThreeMinutesLater() {
            final int run = enter();
            passSeconds(BEGINNING - 1);
            assertThat(everything(run)).isEmpty();
            passSeconds(1);
            assertThat(npcs(run, DESTROYED_TUMOR)).hasSize(6);
            assertShown(
                    1,
                    NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                    HALL,
                    SIDE);

            passSeconds(59);
            assertThat(npcs(run, COFFIN_OF_A_TUMOR)).isEmpty();
            passSeconds(1);
            final List<Location> places =
                    npcs(run, DESTROYED_TUMOR).stream().map(Npc::getLocation).toList();
            assertThat(npcs(run, COFFIN_OF_A_TUMOR))
                    .extracting(Npc::getLocation)
                    .containsExactlyElementsOf(places);

            passSeconds(TUMORS_REVIVED - 81);
            assertThat(npcs(run, TUMOR)).isEmpty();
            passSeconds(1);
            assertThat(npcs(run, TUMOR))
                    .hasSize(6)
                    .allSatisfy(tumor -> assertThat(lives).containsEntry(tumor, LIFE * 0.5));
            assertThat(npcs(run, DESTROYED_TUMOR)).isEmpty();
            assertThat(npcs(run, COFFIN_OF_A_TUMOR)).hasSize(6);
            assertRevived(1);
        }

        @Test
        void bosses_shouldComeOnce_andTheRunBeWonInTheLastMinute() {
            final int run = enter();
            passSeconds(597);
            assertThat(all(run, BOSS)).isEmpty();
            passSeconds(1);
            assertThat(all(run, BOSS)).hasSize(1);

            passSeconds(LENGTH_OF_A_RUN - 599);
            verify(progress.get(member), never()).set(any(), anyInt());
            passSeconds(1);

            verify(progress.get(member)).set(SeedDefenceCourse.DEFENCE_DONE, 1);
            assertThat(all(run, BOSS)).hasSize(1);
        }

        @Test
        void devourer_shouldComeEachMinute_atOneOfTheEightPlaces() {
            final int run = enter();
            draws.add(7);

            assertThat(devourersWithin(TUMORS_REVIVED, run)).containsExactly(21, 81, 141);

            assertThat(all(run, SOUL_DEVOURER))
                    .extracting(Npc::getLocation)
                    .containsExactly(
                            new Location(-179_329, 205_916, -15_532),
                            new Location(-180_003, 206_703, -15_520),
                            new Location(-180_003, 206_703, -15_520));
        }

        @Test
        void devourer_shouldWalkToEkimus_andGoOnEachSecond() {
            final int run = enter();
            passSeconds(21);
            final Attackable devourer = all(run, SOUL_DEVOURER).getFirst();
            clearInvocations(devourer.getAI());

            passSeconds(3);

            verify(devourer.getAI(), times(3)).setIntentionMoveTo(new Location(-179_553, 207_400, -15_496));
        }

        @Test
        void devourers_shouldComeMoreSlowly_forEachTumorThatIsDestroyed() {
            final int run = enter();
            passSeconds(TUMORS_REVIVED + 1);

            play.kill(member, npcs(run, TUMOR).getFirst());
            passSeconds(30);
            play.kill(member, npcs(run, TUMOR).getFirst());

            // The one at 261 was planned before; the tumors are destroyed from 201 and 231 to 381 and 411.
            assertThat(devourersWithin(369, run)).containsExactly(30, 110, 190, 250, 310);
        }
    }

    private void assertRevived(int times) {
        assertShown(
                times,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NEKIMUS_STARTED_TO_REGAIN_HIS_ENERGY_AND_IS_DESPERATELY_LOOKING_FOR_HIS_PREY,
                HALL);
    }

    @Nested
    class Tumors {
        @Test
        void tumor_shouldReviveInItsPlace_withAQuarterOfItsLife() {
            final int run = enter();
            passSeconds(TUMORS_REVIVED);
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            final Location place = tumor.getLocation();

            play.kill(member, tumor);

            assertThat(npcs(run, DESTROYED_TUMOR)).extracting(Npc::getLocation).containsExactly(place);
            assertShown(
                    1,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_SPEED_THAT_EKIMUS_CALLS_OUT_HIS_PREY_HAS_SLOWED_DOWN,
                    HALL);
            passSeconds(179);
            assertThat(npcs(run, TUMOR)).hasSize(5);
            passSeconds(1);
            assertThat(npcs(run, TUMOR)).hasSize(6);
            assertThat(npcs(run, TUMOR).getLast().getLocation()).isEqualTo(place);
            assertThat(lives).containsEntry(npcs(run, TUMOR).getLast(), LIFE * 0.25);
            assertThat(npcs(run, DESTROYED_TUMOR)).isEmpty();
            // No new ones have grown.
            assertThat(npcs(run, COFFIN_OF_A_TUMOR)).hasSize(6);
            assertRevived(2);
        }

        @Test
        void tumor_shouldStayDestroyedFiveSecondsLonger_forACoffinKilledBefore() {
            final int run = enter();
            passSeconds(BEGINNING);
            play.kill(member, npcs(run, SOUL_COFFIN).getFirst());
            passSeconds(TUMORS_REVIVED - BEGINNING);
            play.kill(member, npcs(run, TUMOR).getFirst());

            passSeconds(184);
            assertThat(npcs(run, TUMOR)).hasSize(5);
            passSeconds(1);

            assertThat(npcs(run, TUMOR)).hasSize(6);
        }

        @Test
        void ward_shouldDieOfItself_andLeaveMonsters() {
            final int run = enter();
            passSeconds(BEGINNING);
            final Attackable ward = npcs(run, WARD).getFirst();

            play.approach(member, ward, false);

            assertThat(npcs(run, 22_516)).hasSize(1);
            verify(death).kill(ward, ward);
        }
    }

    @Nested
    class Arrivals {
        private static final NpcStringId MORE_ARE_LEFT = NpcStringId
                .THE_SOUL_COFFIN_HAS_AWAKENED_EKIMUS_IF_S1_MORE_SOUL_COFFIN_S_ARE_CREATED_THE_DEFENSE_OF_THE_HEART_OF_IMMORTALITY_WILL_FAIL;

        @Test
        void devourer_shouldVanish_andEkimusAskForMore() {
            final int run = enter();
            passSeconds(21);
            final Attackable devourer = npcs(run, SOUL_DEVOURER).getFirst();

            arrive(devourer);

            assertThat(npcs(run, SOUL_DEVOURER)).isEmpty();
            verify(speech).sayInShoutChat(npcs(run, PRE_AWAKENED_EKIMUS).getFirst(), NpcStringId.BRING_MORE_MORE_SOULS);
            assertShown(1, MORE_ARE_LEFT, "19");
        }

        @ParameterizedTest(name = "{0} have reached him, won: {1}")
        @CsvSource({"19, true", "20, false"})
        void run_shouldBeLost_withTheTwentiethOfThem(int arrived, boolean won) {
            final int run = enter();
            passSeconds(BEGINNING);

            arriveDevourers(run, arrived);

            assertShown(won ? 0 : 1, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
            verify(speech, times(19)).sayInShoutChat(any(), any());
            passSeconds(LENGTH_OF_A_RUN);
            verify(progress.get(member), times(won ? 1 : 0)).set(SeedDefenceCourse.DEFENCE_DONE, 1);
            assertClosed(run);
        }

        @Test
        void arrival_shouldCountNothing_ofAnotherMonsterOrOutside() {
            final int run = enter();
            passSeconds(BEGINNING);
            final Attackable undead = npcs(run, UNDEAD).getFirst();
            final Npc outside = bring(0, SOUL_DEVOURER).getFirst();

            arrive(undead);
            arrive(outside);

            assertThat(undead.isSpawned()).isTrue();
            assertThat(outside.isSpawned()).isTrue();
            verifyNoInteractions(speech);
        }

        @Test
        void arrival_shouldCountNothing_afterTheEnd() {
            final int run = enter();
            passSeconds(LENGTH_OF_A_RUN);

            arriveDevourers(run, 20);

            verifyNoInteractions(speech);
            assertShown(0, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
        }
    }

    @Nested
    class End {
        @Test
        void run_shouldBeWon_byWhoIsInsideAndHasToDefend() {
            final int run = enter();
            when(progress.get(leader).isAtStep(1)).thenReturn(false);
            final Player visitor = person("Petra");
            stage.put(visitor, run);

            passSeconds(LENGTH_OF_A_RUN);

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
            stage.put(member, 0);

            passSeconds(LENGTH_OF_A_RUN);

            verify(progress.get(leader)).set(SeedDefenceCourse.DEFENCE_DONE, 1);
            verify(progress.get(member), never()).set(any(), anyInt());
            assertClosed(run);
        }

        @Test
        void run_shouldPlanNothingMore_whenItIsOver() {
            final int run = enter();
            passSeconds(TUMORS_REVIVED);
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            final int sent = all(run, SOUL_DEVOURER).size();
            arriveDevourers(run, 20);

            play.kill(member, tumor);
            passSeconds(LENGTH_OF_A_RUN);

            assertThat(npcs(run, TUMOR, BOSS, SOUL_DEVOURER)).isEmpty();
            assertThat(all(run, SOUL_DEVOURER)).hasSize(sent + 20);
            assertThat(npcs(run, DESTROYED_TUMOR)).hasSize(1);
        }

        @Test
        void run_shouldPlanNothingMore_whenItsHallIsClosed() {
            final int run = enter();
            passSeconds(TUMORS_REVIVED + 1);
            stage.close(hallOf(run));
            clearInvocations(stage.spawns(), screen);

            passSeconds(LENGTH_OF_A_RUN);

            verifyNoInteractions(stage.spawns(), screen);
        }

        @Test
        void tumorsOfARun_shouldRevive_whenAnotherIsLost() {
            final int lost = enter();
            final int other = enter(person("Petra"), person("Quentin"));
            passSeconds(BEGINNING);
            arriveDevourers(lost, 20);

            passSeconds(TUMORS_REVIVED - BEGINNING);

            assertThat(npcs(lost, TUMOR)).isEmpty();
            assertThat(npcs(other, TUMOR)).hasSize(6);
        }
    }
}
