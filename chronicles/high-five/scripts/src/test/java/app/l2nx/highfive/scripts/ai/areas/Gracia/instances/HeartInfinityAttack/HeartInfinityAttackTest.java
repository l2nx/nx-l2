/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityAttack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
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
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.StatChanges;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.Movie;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.ai.areas.Gracia.instances.TumorHalls;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.combat.Death;
import app.l2nx.highfive.world.movement.Movements;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
class HeartInfinityAttackTest {
    private static final int TEMPLATE = 121;
    private static final int ABYSS_GAZE = 32_539;
    private static final int PASSAGE = 32_536;
    private static final int EKIMUS = 29_150;
    private static final int HOUND = 29_151;
    private static final int TUMOR = 18_708;
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int WARD = 18_668;
    private static final int SOUL_COFFIN = 18_711;
    private static final int COFFIN_OF_A_TUMOR = 18_710;
    private static final int UNDEAD = 22_532;
    private static final int BOSS = 25_637;
    private static final int TEAR_OF_A_FREED_SOUL = 13_797;
    private static final int ROOM_OF_EKIMUS = 200_033;

    private static final Duration UNTIL_THE_FIGHT = Duration.ofMillis(82_500);
    private static final int IDLE_LINE = 8;
    private static final int IDLE_LIMIT = 180;
    private static final int UNTIL_A_TUMOR_REVIVES = 180;
    private static final int END_OF_THE_FIGHT = 1_498;
    private static final Duration LINE_STAYS = Duration.ofSeconds(8);
    private static final int LIFE = 1_000;
    private static final String HALL = "Heart of Immortality";
    private static final String SIDE = "Attack";

    private final SeedOfInfinity seed = mock(SeedOfInfinity.class);
    private final Speech speech = mock(Speech.class);
    private final Scene screen = mock(Scene.class);
    private final Movements movements = mock(Movements.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final Death death = mock(Death.class);
    private final ZoneType room = mock(ZoneType.class);
    private final Map<Object, Map<Object, List<Modifier>>> strengths = new HashMap<>();
    private final Map<Object, Double> lives = new HashMap<>();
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
        bindings.add(
                ChangedSetting.of(GameSettings.GRACIA, "heart-attack.min-players=2", "heart-attack.max-players=2"));
        payment = mockStatic(Items.class);
        bindings.add(payment);
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(ROOM_OF_EKIMUS)).thenReturn(room);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        bindings.add(zoneManager);
        final MockedStatic<StatChanges> stats = mockStatic(StatChanges.class);
        stats.when(() -> StatChanges.put(any(), any(), any()))
                .thenAnswer(call -> strengths
                        .computeIfAbsent(call.getArgument(0), _ -> new HashMap<>())
                        .put(call.getArgument(1), call.getArgument(2)));
        bindings.add(stats);
        final MockedStatic<Health> health = mockStatic(Health.class);
        health.when(() -> Health.setHp(any(), anyDouble()))
                .thenAnswer(call -> lives.put(call.getArgument(0), call.getArgument(1)));
        bindings.add(health);
        stage = new DungeonStage();
        bindings.add(stage);
        final Scenes scenes = mock(Scenes.class);
        when(scenes.forPlayers(any())).thenReturn(screen);
        final TumorHalls halls = new TumorHalls(new Parties(), stage.spawns(), mock(Drops.class), movements, scenes);
        play = stage.play(new HeartInfinityAttack(
                new Reflections(), halls, seed, stage.spawns(), speech, scenes, movements, ai, death));
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
        stageTheHalls();
        leader = stage.player("Leona");
        member = stage.player("Marcus");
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
        when(hall.spawnGroup("passage")).thenAnswer(_ -> bring(run, PASSAGE));
        when(hall.spawnGroup("tumors")).thenAnswer(_ -> bring(run, TUMOR, TUMOR, TUMOR, TUMOR, TUMOR, TUMOR));
        when(hall.spawnGroup("hall")).thenAnswer(_ -> bring(run, UNDEAD, WARD, SOUL_COFFIN));
        when(hall.spawnGroup("ekimus")).thenAnswer(_ -> bring(run, EKIMUS, HOUND, HOUND));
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
        when(npc.isSpawned()).thenReturn(true);
        when(npc.getMaxHp()).thenReturn(LIFE);
        return npc;
    }

    /** One party of them all; its leader leads the channel. */
    private void channel(Player... raiders) {
        final Party party = stage.party(raiders[0], Stream.of(raiders).skip(1).toArray(Player[]::new));
        final CommandChannel channel = mock(CommandChannel.class);
        when(channel.isLeader(raiders[0])).thenReturn(true);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(raiders)))
                .when(channel)
                .collectMembers(any());
        when(party.isInCommandChannel()).thenReturn(true);
        when(party.getCommandChannel()).thenReturn(channel);
        when(party.membersNear(eq(raiders[0]), anyInt())).thenReturn(List.of());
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

    private int fight() {
        return fight(leader, member);
    }

    private int fight(Player first, Player second) {
        final int run = enter(first, second);
        play.click(first, only(run, PASSAGE), "warpechmus");
        play.pass(UNTIL_THE_FIGHT);
        clearInvocations(screen);
        return run;
    }

    private static Instance hallOf(int run) {
        return InstanceManager.getInstance().getInstance(run);
    }

    private List<Attackable> everything(int run) {
        return all(
                run,
                PASSAGE,
                TUMOR,
                DESTROYED_TUMOR,
                UNDEAD,
                WARD,
                SOUL_COFFIN,
                COFFIN_OF_A_TUMOR,
                EKIMUS,
                HOUND,
                BOSS);
    }

    private List<Attackable> all(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    /** Those that stand there now. */
    private List<Attackable> npcs(int run, int... npcIds) {
        return all(run, npcIds).stream().filter(Npc::isSpawned).toList();
    }

    private Attackable only(int run, int npcId) {
        assertThat(npcs(run, npcId)).hasSize(1);
        return npcs(run, npcId).getFirst();
    }

    private void destroy(int run, int tumors) {
        npcs(run, TUMOR).stream().limit(tumors).forEach(tumor -> play.kill(member, tumor));
    }

    private void strikeEkimus(int run) {
        play.attack(member, only(run, EKIMUS), false);
    }

    private void passSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    /** Ekimus is struck often enough, so that the run is not lost meanwhile. */
    private void passFighting(int seconds, int... runs) {
        for (int second = 0; second < seconds; second++) {
            if (second % 60 == 0) {
                IntStream.of(runs).forEach(this::strikeEkimus);
            }
            passSeconds(1);
        }
    }

    private void assertShown(int times, NpcStringId line, String... parameters) {
        verify(screen, times(times)).screenLine(line, LINE_STAYS, parameters);
    }

    private void assertLost(int run) {
        assertShown(1, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
        verify(hallOf(run)).setDuration(300_000);
        assertThat(npcs(run, EKIMUS, HOUND, TUMOR, DESTROYED_TUMOR, UNDEAD)).isEmpty();
    }

    private void assertNotLocked() {
        locks.verify(() -> Reentries.lockRunOf(any()), never());
        locks.verify(() -> Reentries.lockAll(any()), never());
    }

    private void assertNotLost() {
        assertShown(0, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
    }

    @Nested
    class Entry {
        @Test
        void channel_shouldFindThePassage_andReadWhatComes() {
            final int run = enter();

            final Location entrance = new Location(-179_284, 205_990, -15_520);
            verify(leader).teleToLocation(entrance, run, 0);
            verify(member).teleToLocation(entrance, run, 0);
            assertThat(everything(run)).extracting(Npc::getId).containsExactly(PASSAGE);
            assertShown(1, NpcStringId.YOU_WILL_PARTICIPATE_IN_S1_S2_SHORTLY_BE_PREPARED_FOR_ANYTHING, HALL, SIDE);
            assertNotLocked();
        }

        @ParameterizedTest(name = "{0} players: {1}")
        @CsvSource({"17, false", "18, true", "27, true", "28, false"})
        void channel_shouldBeOf18To27Players(int players, boolean enters) throws Exception {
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

            assertThat(leader.getInstanceId()).isEqualTo(run);
            assertThat(all(run, PASSAGE)).hasSize(1);
        }
    }

    @Nested
    class Challenge {
        private static final Location IN_THE_ROOM = new Location(-179_548, 209_584, -15_504);

        private static Location inTheRoomOf(int run) {
            return new Location(IN_THE_ROOM.getX(), IN_THE_ROOM.getY(), IN_THE_ROOM.getZ(), 0, run);
        }

        @Test
        void challenge_shouldBeMadeOnce_whileAnotherPartyFollows() {
            final int run = enter();
            when(leader.getParty().membersNear(leader, 800)).thenReturn(List.of(leader));
            final Attackable passage = only(run, PASSAGE);

            play.click(leader, passage, "warpechmus");
            passSeconds(10);
            stage.party(member);
            when(member.getParty().membersNear(member, 800)).thenReturn(List.of(member));
            play.click(member, passage, "warpechmus");

            verify(movements).teleportNear(leader, inTheRoomOf(run));
            verify(movements).teleportNear(member, inTheRoomOf(run));
            assertShown(
                    1,
                    NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                    "Leona");
            assertShown(
                    1,
                    NpcStringId.S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR,
                    "Marcus");
            payment.verifyNoInteractions();
            passSeconds(9);
            verify(screen, never()).movie(any());
            passSeconds(1);
            verify(screen).movie(Movie.SC_ECHMUS_OPENING);
            passSeconds(62);
            assertThat(everything(run)).extracting(Npc::getId).containsExactly(PASSAGE);

            passSeconds(30);

            verify(screen).movie(any());
            assertThat(only(run, EKIMUS)).isNotNull();
            verify(speech)
                    .sayInShoutChat(
                            only(run, EKIMUS),
                            NpcStringId.I_SHALL_ACCEPT_YOUR_CHALLENGE_S1_COME_AND_DIE_IN_THE_ARMS_OF_IMMORTALITY,
                            "Leona");
        }

        @Test
        void fight_shouldBeginWithHalfTheLifeOfTheTumors_inPlaceOfThePassage() {
            final int run = enter();
            play.click(leader, only(run, PASSAGE), "warpechmus");

            play.pass(UNTIL_THE_FIGHT);

            assertThat(npcs(run, PASSAGE)).isEmpty();
            assertThat(npcs(run, UNDEAD, WARD, SOUL_COFFIN, EKIMUS, HOUND)).hasSize(6);
            assertThat(npcs(run, TUMOR))
                    .hasSize(6)
                    .allSatisfy(tumor -> assertThat(lives).containsEntry(tumor, LIFE * 0.5));
            assertShown(
                    1,
                    NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN,
                    HALL,
                    SIDE);
            verify(speech, never()).sayInShoutChat(any(), any());
        }

        @Test
        void member_shouldGoNowhere() {
            final int run = enter();

            play.click(member, only(run, PASSAGE), "warpechmus");
            play.pass(UNTIL_THE_FIGHT);

            verifyNoInteractions(movements);
            assertThat(everything(run)).extracting(Npc::getId).containsExactly(PASSAGE);
        }

        @Test
        void challenge_shouldBeginTheFight_inEachOfTwoRuns() {
            final int first = fight();

            final int second = fight(stage.player("Petra"), stage.player("Quentin"));

            assertThat(npcs(first, EKIMUS)).hasSize(1);
            assertThat(npcs(second, EKIMUS)).hasSize(1);
        }
    }

    @Nested
    class Strength {
        private void assertStrength(int run, double pDef, double mDef, double regeneration) {
            // One source, so that each strength takes the place of the one before.
            assertThat(strengths.get(only(run, EKIMUS)).values())
                    .containsExactly(List.of(
                            Modifier.always(Stat.POWER_DEFENCE, Op.MUL, pDef),
                            Modifier.always(Stat.MAGIC_DEFENCE, Op.MUL, mDef),
                            Modifier.always(Stat.REGENERATE_HP_RATE, Op.MUL, regeneration)));
        }

        @ParameterizedTest(name = "{0} of 6 tumors destroyed")
        @CsvSource({
            "0, 1, 2, 4",
            "1, 0.9, 1.9, 3.5",
            "2, 0.6, 1.5, 3.0",
            "3, 0.4, 1.0, 2.5",
            "4, 0.3, 0.7, 2.0",
            "5, 0.15, 0.3, 1.0",
            "6, 0.06, 0.12, 0.25"
        })
        void ekimus_shouldBeAsStrongAsTheLivingTumorsMakeHim(
                int destroyed, double pDef, double mDef, double regeneration) {
            final int run = fight();

            destroy(run, destroyed);

            assertStrength(run, pDef, mDef, regeneration);
        }

        @Test
        void ekimus_shouldBeStrongAgain_whenTheTumorRevives() {
            final int run = fight();
            destroy(run, 1);

            passFighting(UNTIL_A_TUMOR_REVIVES, run);

            assertStrength(run, 1, 2, 4);
        }
    }

    @Nested
    class Tumors {
        @Test
        void tumor_shouldGrowCoffins_andReviveInItsPlaceWithAQuarterOfItsLife() {
            final int run = fight();
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            final Location place = tumor.getLocation();

            play.kill(member, tumor);

            assertThat(only(run, DESTROYED_TUMOR).getLocation()).isEqualTo(place);
            assertShown(1, NpcStringId.THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED, HALL);
            passSeconds(19);
            assertThat(npcs(run, COFFIN_OF_A_TUMOR)).isEmpty();
            passSeconds(1);
            assertThat(npcs(run, COFFIN_OF_A_TUMOR))
                    .hasSize(4)
                    .allSatisfy(coffin -> assertThat(coffin.getLocation()).isEqualTo(place));
            passFighting(UNTIL_A_TUMOR_REVIVES - 21, run);
            assertThat(npcs(run, TUMOR)).hasSize(5);
            passSeconds(1);
            assertThat(npcs(run, DESTROYED_TUMOR)).isEmpty();
            assertThat(npcs(run, TUMOR)).hasSize(6);
            assertThat(npcs(run, TUMOR).getLast().getLocation()).isEqualTo(place);
            assertThat(lives).containsEntry(npcs(run, TUMOR).getLast(), LIFE * 0.25);
            assertShown(
                    1,
                    NpcStringId
                            .THE_TUMOR_INSIDE_S1_HAS_BEEN_COMPLETELY_RESURRECTED_N_AND_STARTED_TO_ENERGIZE_EKIMUS_AGAIN,
                    HALL);
        }

        @Test
        void coffin_shouldDelayTheTumorsOfItsOwnRun() {
            final int delayed = fight();
            final int other = fight(stage.player("Petra"), stage.player("Quentin"));
            play.kill(member, only(delayed, SOUL_COFFIN));
            destroy(delayed, 1);
            destroy(other, 1);

            passFighting(UNTIL_A_TUMOR_REVIVES + 7, delayed, other);

            assertThat(npcs(other, TUMOR)).hasSize(6);
            assertThat(npcs(delayed, TUMOR)).hasSize(5);
            passSeconds(1);
            assertThat(npcs(delayed, TUMOR)).hasSize(6);
        }

        @Test
        void ward_shouldDieOfItself_andLeaveMonsters() {
            final int run = fight();
            final Attackable ward = only(run, WARD);

            play.approach(member, ward, false);

            assertThat(npcs(run, 22_516)).hasSize(1);
            verify(death).kill(ward, ward);
        }

        @Test
        void tumor_shouldLeaveOnlyItsPlace_whenItsDeathIsToldAfterTheEnd() {
            final int run = fight();
            final Attackable tumor = npcs(run, TUMOR).getFirst();
            stage.dieUntold(tumor);
            passSeconds(IDLE_LINE + IDLE_LIMIT);
            strengths.clear();

            play.kill(member, tumor);
            passSeconds(UNTIL_A_TUMOR_REVIVES);

            assertShown(1, NpcStringId.THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED, HALL);
            assertThat(npcs(run, DESTROYED_TUMOR)).hasSize(1);
            assertThat(npcs(run, COFFIN_OF_A_TUMOR, TUMOR)).isEmpty();
            assertThat(strengths).isEmpty();
        }
    }

    @Nested
    class Hounds {
        private void verifyHelpless(Npc hound) {
            verify(ai).breakOff(hound);
            verify(movements).halt(hound);
            verify(ai).pause(hound);
            verify(movements).immobilize(hound);
        }

        @Test
        void hounds_shouldStandHelpless_untilATumorLivesAgain() {
            final int run = fight();
            final Attackable dead = npcs(run, HOUND).getFirst();
            final Attackable living = npcs(run, HOUND).getLast();
            stage.dieUntold(dead);
            destroy(run, 5);
            passSeconds(10);
            verifyNoInteractions(ai);

            destroy(run, 1);

            verifyHelpless(living);
            verifyNoMoreInteractions(ai);
            verify(death, never()).prevent(any());
            assertShown(
                    1,
                    NpcStringId
                            .WITH_ALL_CONNECTIONS_TO_THE_TUMOR_SEVERED_EKIMUS_HAS_LOST_ITS_POWER_TO_CONTROL_THE_FERAL_HOUND);
            passFighting(UNTIL_A_TUMOR_REVIVES - 10, run);
            verify(ai).resume(living);
            verify(movements).letGo(living);
            verify(ai, never()).resume(dead);
            assertShown(
                    1,
                    NpcStringId
                            .WITH_THE_CONNECTION_TO_THE_TUMOR_RESTORED_EKIMUS_HAS_REGAINED_CONTROL_OVER_THE_FERAL_HOUND);
        }

        @Test
        void hounds_shouldAttackWhoStrikesEkimus_whileTheyLive() {
            final int run = fight();
            final Attackable living = npcs(run, HOUND).getLast();
            stage.dieUntold(npcs(run, HOUND).getFirst());

            strikeEkimus(run);

            verify(ai).attack(living, member, 500);
            verifyNoMoreInteractions(ai);
        }
    }

    @Nested
    class Times {
        @Test
        void bosses_shouldComeFourTimes_andTheRunBeLostInTheLastMinute() {
            final int run = fight();
            final List<Integer> comings = new ArrayList<>();

            for (int second = 1; second < END_OF_THE_FIGHT; second++) {
                final int before = all(run, BOSS).size();
                passFighting(1, run);
                if (all(run, BOSS).size() > before) {
                    comings.add(second);
                }
            }

            assertThat(comings).containsExactly(298, 598, 898, 1_198);
            assertNotLost();
            passSeconds(1);
            assertLost(run);
            assertThat(all(run, BOSS)).hasSize(4);
        }

        @Test
        void run_shouldBeLost_whenNobodyStrikesEkimusForThreeMinutes() {
            final int run = fight();
            passSeconds(IDLE_LINE);
            assertShown(
                    1,
                    NpcStringId
                            .THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_N_IF_NO_PARTY_ENTERS_WITHIN_S1_SECONDS_THE_ATTACK_ON_THE_HEART_OF_IMMORTALITY_WILL_FAIL,
                    "180");
            passSeconds(IDLE_LIMIT - 1);
            assertNotLost();

            passSeconds(1);

            assertLost(run);
            assertNotLocked();
            verifyNoInteractions(seed);
        }

        @Test
        void blow_shouldBeginTheIdleLimitAnew() {
            final int run = fight();
            passSeconds(IDLE_LINE + IDLE_LIMIT - 1);

            strikeEkimus(run);

            passSeconds(IDLE_LIMIT - 1);
            assertNotLost();
            passSeconds(1);
            assertLost(run);
        }

        @Test
        void blow_shouldTakeTheLineAway_whenItComesBeforeIt() {
            final int run = fight();

            strikeEkimus(run);
            passSeconds(IDLE_LIMIT - 1);

            assertShown(
                    0,
                    NpcStringId
                            .THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_N_IF_NO_PARTY_ENTERS_WITHIN_S1_SECONDS_THE_ATTACK_ON_THE_HEART_OF_IMMORTALITY_WILL_FAIL,
                    "180");
            assertNotLost();
            passSeconds(1);
            assertLost(run);
        }

        @Test
        void blow_shouldNotEndTheRunAgain_whenItIsToldAfterTheEnd() {
            final int run = fight();
            final Attackable ekimus = only(run, EKIMUS);
            passSeconds(IDLE_LINE + IDLE_LIMIT);

            play.attack(member, ekimus, false);
            passSeconds(IDLE_LIMIT);

            assertLost(run);
            verifyNoInteractions(ai);
        }

        @Test
        void firstBlowAtEkimus_shouldTakeTheRunOfTheDay() {
            final int run = fight();
            destroy(run, 1);
            assertNotLocked();

            strikeEkimus(run);
            strikeEkimus(run);

            locks.verify(() -> Reentries.lockRunOf(only(run, EKIMUS)));
        }
    }

    @Nested
    class Ways {
        private static final Location BEFORE_THE_ROOM = new Location(-179_537, 211_233, -15_472);

        private void payWith(boolean enough) {
            payment.when(() -> Items.charge(any(ItemProcessType.class), any(), anyInt(), anyLong(), any()))
                    .thenReturn(enough);
        }

        private static Location in(Location place, int run) {
            return new Location(place.getX(), place.getY(), place.getZ(), 0, run);
        }

        @Test
        void way_shouldLeadToADestroyedTumor_forATear() {
            final int run = fight();
            destroy(run, 1);
            payWith(true);
            when(leader.getParty().membersNear(leader, 500)).thenReturn(List.of(leader));
            final Attackable destroyed = only(run, DESTROYED_TUMOR);
            final Location place = destroyed.getLocation();

            play.click(leader, destroyed, "warp");

            verify(movements).teleportNear(leader, place);
            payment.verify(() -> Items.charge(ItemProcessType.FEE, leader, TEAR_OF_A_FREED_SOUL, 1, leader));
        }

        @Test
        void party_shouldTakeThePlaceOfThoseWithEkimus_forThreeTears() {
            final int run = fight();
            final Player neighbour = stage.player("Petra");
            final int other = fight(neighbour, stage.player("Quentin"));
            destroy(run, 1);
            payWith(true);
            when(leader.getParty().membersNear(leader, 400)).thenReturn(List.of(leader));
            when(room.getPlayersInside()).thenReturn(List.of(member, neighbour));
            assertThat(other).isNotEqualTo(run);

            play.click(leader, only(run, DESTROYED_TUMOR), "reenterechmus");

            payment.verify(() -> Items.charge(ItemProcessType.FEE, leader, TEAR_OF_A_FREED_SOUL, 3, leader));
            verify(movements).teleportNear(member, in(BEFORE_THE_ROOM, run));
            verify(movements).teleportNear(leader, in(new Location(-179_548, 209_584, -15_504), run));
            verifyNoMoreInteractions(movements);
        }

        @Test
        void ekimus_shouldSpeakOfTheExpelledTenSecondsLater_alsoWhenTheRunIsOverByThen() {
            final int run = fight();
            payWith(true);
            passSeconds(IDLE_LINE + IDLE_LIMIT - 5);
            destroy(run, 1);
            play.click(leader, only(run, DESTROYED_TUMOR), "reenterechmus");
            passSeconds(5);
            assertLost(run);
            passSeconds(4);
            assertShown(0, NpcStringId.EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED);

            passSeconds(1);

            assertShown(1, NpcStringId.EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED);
        }

        @Test
        void nobody_shouldBePutOut_withoutEnoughTears() {
            final int run = fight();
            destroy(run, 1);
            payWith(false);
            when(room.getPlayersInside()).thenReturn(List.of(member));

            play.click(leader, only(run, DESTROYED_TUMOR), "reenterechmus");
            passSeconds(10);

            verifyNoInteractions(movements);
            assertShown(0, NpcStringId.EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED);
        }

        @ParameterizedTest
        @CsvSource({"warp", "reenterechmus"})
        void reader_shouldPayNothing_afterLeavingTheParty(String link) {
            final int run = fight();
            destroy(run, 1);
            payWith(true);
            when(leader.getParty()).thenReturn(null);

            play.click(leader, only(run, DESTROYED_TUMOR), link);

            payment.verifyNoInteractions();
            verifyNoInteractions(movements);
        }
    }

    @Nested
    class Victory {
        private void assertWon(int run, int ends) {
            assertShown(
                    1,
                    NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE,
                    HALL,
                    SIDE);
            verify(seed).countEkimus();
            verify(screen).movie(Movie.SC_ECHMUS_SUCCESS);
            verify(hallOf(run), times(ends)).setDuration(300_000);
            assertThat(npcs(run, EKIMUS, HOUND, TUMOR, UNDEAD)).isEmpty();
        }

        @Test
        void deathOfEkimus_shouldWinTheRun_andNothingMoreHappens() {
            final int run = fight();
            destroy(run, 1);
            passSeconds(1);

            stage.kill(member, only(run, EKIMUS));

            assertWon(run, 1);
            passSeconds(END_OF_THE_FIGHT);
            assertNotLost();
            assertThat(npcs(run, TUMOR, BOSS, COFFIN_OF_A_TUMOR)).isEmpty();
        }

        @Test
        void deathOfEkimus_shouldWinTheRun_whenTheTimeRunsOutBeforeItIsTold() {
            final int run = fight();
            final Attackable ekimus = only(run, EKIMUS);
            passSeconds(IDLE_LINE + IDLE_LIMIT - 1);
            stage.dieUntold(ekimus);
            passSeconds(1);

            play.kill(member, ekimus);

            assertWon(run, 2);
        }

        @Test
        void tumorsOfARun_shouldRevive_whenAnotherRunIsWon() {
            final int won = fight();
            final int other = fight(stage.player("Petra"), stage.player("Quentin"));
            destroy(other, 1);

            stage.kill(member, only(won, EKIMUS));
            passFighting(UNTIL_A_TUMOR_REVIVES, other);

            assertThat(npcs(other, TUMOR)).hasSize(6);
        }
    }
}
