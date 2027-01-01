/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionAttack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.gracia.GraciaSettings;
import app.l2nx.highfive.gracia.SeedOfInfinity;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.loot.Drops;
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
import app.l2nx.highfive.scripts.quests.Q00696_ConquerTheHallOfErosion.Q00696_ConquerTheHallOfErosion;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRACIA")
class HallOfErosionAttackTest {
    private static final int TEMPLATE = 119;
    private static final int MOUTH_OF_EKIMUS = 32_537;
    private static final int TUMOR = 18_708;
    private static final int DESTROYED_TUMOR = 32_535;
    private static final int WARD = 18_668;
    private static final int SYMBOL = 18_780;
    private static final int COFFIN = 18_710;
    private static final int UNDEAD = 22_532;
    private static final int COHEMENES = 25_634;
    private static final Duration LINE_STAYS = Duration.ofSeconds(8);
    private static final String HALL = "Hall of Erosion";
    private static final String SIDE = "Attack";
    private static final int UNTIL_COFFINS_GROW = 20;
    private static final int UNTIL_A_TUMOR_REVIVES = 180;

    private final Quests quests = mock(Quests.class);
    private final SeedOfInfinity seed = mock(SeedOfInfinity.class);
    private final Speech speech = mock(Speech.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene screen = mock(Scene.class);
    private final Death death = mock(Death.class);
    private final Movements movements = mock(Movements.class);
    private final Map<Player, QuestProgress> progress = new HashMap<>();
    private final Queue<Integer> draws = new ArrayDeque<>();
    private final List<AutoCloseable> bindings = new ArrayList<>();
    private MockedStatic<Reentries> locks;
    private MockedStatic<Items> payment;
    private ChangedSetting<GraciaSettings> settings;
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player member;

    @BeforeEach
    void setUp() {
        final RandomGenerator dice = mock(RandomGenerator.class);
        when(dice.nextInt(anyInt())).thenAnswer(_ -> draws.isEmpty() ? 0 : draws.remove());
        bindings.add(
                FixedClockBinding.bind(new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC), () -> dice));
        settings =
                ChangedSetting.of(GameSettings.GRACIA, "erosion-attack.min-players=2", "erosion-attack.max-players=2");
        bindings.add(settings);
        payment = mockStatic(Items.class);
        bindings.add(payment);
        stage = new DungeonStage();
        bindings.add(stage);
        when(scenes.forPlayers(any())).thenReturn(screen);
        final TumorHalls halls = new TumorHalls(new Parties(), stage.spawns(), mock(Drops.class), movements, scenes);
        play = stage.play(
                new HallOfErosionAttack(new Reflections(), halls, quests, seed, stage.spawns(), speech, death));
        locks = mockStatic(Reentries.class);
        bindings.add(locks);
        when(stage.spawns().spawn(anyInt(), any(), anyInt())).thenAnswer(call -> {
            final Attackable npc = stage.bring(call.getArgument(0), call.getArgument(2));
            when(npc.getLocation()).thenReturn(call.getArgument(1));
            return stand(npc);
        });
        doAnswer(call -> when(call.<Npc>getArgument(0).isSpawned()).thenReturn(false))
                .when(stage.spawns())
                .despawn(any());
        stage.group("hall", UNDEAD, SYMBOL, WARD, TUMOR, TUMOR, TUMOR, TUMOR);
        leader = person("Leona");
        member = person("Marcus");
    }

    @AfterEach
    void tearDown() throws Exception {
        for (AutoCloseable binding : bindings.reversed()) {
            binding.close();
        }
    }

    private static Npc stand(Attackable npc) {
        when(npc.isSpawned()).thenReturn(true);
        return npc;
    }

    private Player person(String name) {
        final Player person = stage.player(name);
        final QuestProgress own = mock(QuestProgress.class);
        when(own.isAtStep(1)).thenReturn(true);
        when(quests.of(person, Q00696_ConquerTheHallOfErosion.class)).thenReturn(own);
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
        final int run = stage.dungeon().getId();
        all(run, UNDEAD, SYMBOL, WARD, TUMOR).forEach(npc -> {
            final Location place = new Location(npc.getObjectId(), 2, 3, 4);
            when(npc.getLocation()).thenReturn(place);
            stand(npc);
        });
        return run;
    }

    /** Those that stand there now. */
    private List<Attackable> npcs(int run, int... npcIds) {
        return all(run, npcIds).stream().filter(Npc::isSpawned).toList();
    }

    private List<Attackable> all(int run, int... npcIds) {
        return stage.npcs(npcIds).filter(npc -> npc.getInstanceId() == run).toList();
    }

    private void destroy(int run, int tumors) {
        npcs(run, TUMOR).stream().limit(tumors).forEach(tumor -> play.kill(member, tumor));
    }

    private Attackable drawOutCohemenes(int run) {
        destroy(run, 4);
        return npcs(run, COHEMENES).getFirst();
    }

    private void passSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            play.pass(Duration.ofSeconds(1));
        }
    }

    private void assertShown(int times, NpcStringId line, String... parameters) {
        verify(screen, times(times)).screenLine(line, LINE_STAYS, parameters);
    }

    @Test
    void channel_shouldBeginARun_whichSaysSo() {
        final int run = enter();

        final Location entrance = new Location(-179_659, 211_061, -12_784);
        assertThat(stage.templatesOfTheRuns()).containsExactly(TEMPLATE);
        verify(leader).teleToLocation(entrance, run, 0);
        verify(member).teleToLocation(entrance, run, 0);
        assertThat(stage.calledGroups()).containsExactly("hall");
        verify(scenes).forPlayers(List.of(leader, member));
        assertShown(
                1, NpcStringId.YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN, HALL, SIDE);
    }

    @Test
    void channel_shouldStayOutside_whenAMemberIsNotAtTheFirstStepOfTheQuest() {
        when(progress.get(member).isAtStep(1)).thenReturn(false);
        channel(leader, member);

        play.talk(leader, MOUTH_OF_EKIMUS);

        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    @Test
    void channel_shouldBeOfTheSizeOfTheSettings() {
        settings.close();
        settings = ChangedSetting.of(GameSettings.GRACIA, "erosion-attack.min-players=3");
        bindings.add(settings);
        channel(leader, member);

        play.talk(leader, MOUTH_OF_EKIMUS);

        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }

    @Test
    void leader_shouldComeBackToTheRun_withoutMakingItAnew() {
        final int run = enter();
        stage.put(leader, 0);

        play.talk(leader, MOUTH_OF_EKIMUS);

        assertThat(leader.getInstanceId()).isEqualTo(run);
        assertThat(stage.calledGroups()).containsExactly("hall");
    }

    @Test
    void ward_shouldDieOfItself_andLeaveMonsters() {
        final int run = enter();
        final Attackable ward = npcs(run, WARD).getFirst();
        draws.addAll(List.of(0, 3, 0));

        play.approach(member, ward, false);

        assertThat(npcs(run, 22_524)).hasSize(1);
        verify(death).kill(ward, ward);
    }

    @Test
    void ward_shouldLeaveTheMonstersOfOne_whenTwoPlayersReachItTogether() {
        final int run = enter();
        final Attackable ward = npcs(run, WARD).getFirst();
        doAnswer(_ -> when(ward.isDead()).thenReturn(true)).when(death).kill(ward, ward);

        play.approach(leader, ward, false);
        play.approach(member, ward, false);

        assertThat(npcs(run, 22_516)).hasSize(1);
    }

    @Test
    void tumor_shouldGrowCoffins_andReviveInItsPlace() {
        final int run = enter();
        final Attackable tumor = npcs(run, TUMOR).getFirst();
        final Location place = tumor.getLocation();

        play.kill(member, tumor);
        assertThat(npcs(run, DESTROYED_TUMOR)).extracting(Npc::getLocation).containsExactly(place);
        assertShown(
                1,
                NpcStringId
                        .THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NIN_ORDER_TO_DRAW_OUT_THE_COWARDLY_COHEMENES_YOU_MUST_DESTROY_ALL_THE_TUMORS,
                HALL);
        passSeconds(UNTIL_COFFINS_GROW - 1);
        assertThat(npcs(run, COFFIN)).isEmpty();
        passSeconds(1);
        assertThat(npcs(run, COFFIN))
                .hasSize(4)
                .allSatisfy(coffin -> assertThat(coffin.getLocation()).isEqualTo(place));

        passSeconds(UNTIL_A_TUMOR_REVIVES - UNTIL_COFFINS_GROW - 1);
        assertThat(npcs(run, TUMOR)).hasSize(3);
        passSeconds(1);
        assertThat(npcs(run, TUMOR)).hasSize(4);
        assertThat(npcs(run, TUMOR).getLast().getLocation()).isEqualTo(place);
        assertThat(npcs(run, DESTROYED_TUMOR)).isEmpty();
    }

    @ParameterizedTest(name = "a draw of {0}: {1}, {2}")
    @CsvSource({
        "0, -178472, 211823, -12025",
        "1, -180926, 211887, -12029",
        "2, -180906, 206635, -12032",
        "3, -178492, 206426, -12023"
    })
    void cohemenes_shouldComeWithTheFourthTumor_toOneOfFourPlaces(int draw, int x, int y, int z) {
        final int run = enter();
        destroy(run, 3);
        assertThat(npcs(run, COHEMENES)).isEmpty();

        draws.addAll(List.of(0, draw));
        destroy(run, 1);

        final Attackable cohemenes = npcs(run, COHEMENES).getFirst();
        assertThat(cohemenes.getLocation()).isEqualTo(new Location(x, y, z));
        verify(speech)
                .sayInShoutChat(
                        cohemenes,
                        NpcStringId
                                .C_MON_C_MON_SHOW_YOUR_FACE_YOU_LITTLE_RATS_LET_ME_SEE_WHAT_THE_DOOMED_WEAKLINGS_ARE_SCHEMING);
        assertShown(
                1,
                NpcStringId
                        .ALL_THE_TUMORS_INSIDE_S1_HAVE_BEEN_DESTROYED_DRIVEN_INTO_A_CORNER_COHEMENES_APPEARS_CLOSE_BY,
                HALL);
    }

    @Test
    void cohemenes_shouldComeOnce_whenTheLastTwoTumorsDieTogether() {
        final int run = enter();
        destroy(run, 2);
        final List<Attackable> lastTwo = npcs(run, TUMOR);
        lastTwo.forEach(stage::dieUntold);

        play.kill(member, lastTwo.getFirst());
        assertThat(npcs(run, COHEMENES)).isEmpty();
        play.kill(member, lastTwo.getLast());

        assertThat(npcs(run, COHEMENES)).hasSize(1);
    }

    @Test
    void cohemenes_shouldNotComeAgain_whenHeIsGone() {
        final int run = enter();
        destroy(run, 3);
        passSeconds(100);
        final Attackable cohemenes = drawOutCohemenes(run);
        when(cohemenes.isSpawned()).thenReturn(false);
        passSeconds(UNTIL_A_TUMOR_REVIVES - 100);

        destroy(run, 3);

        assertThat(npcs(run, DESTROYED_TUMOR)).hasSize(4);
        assertThat(all(run, COHEMENES)).hasSize(1);
    }

    @Test
    void firstBlowAtCohemenes_shouldTakeTheRunOfTheDay() {
        final Attackable cohemenes = drawOutCohemenes(enter());
        locks.verify(() -> Reentries.lockRunOf(any()), never());

        play.attack(member, cohemenes, false);
        play.attack(member, cohemenes, false);

        locks.verify(() -> Reentries.lockRunOf(cohemenes));
    }

    private void assertClosing(Instance hall) {
        verify(hall).setDuration(300_000);
        verify(hall).setEmptyDestroyTime(0);
    }

    @Test
    void run_shouldBeLost_whenAllTumorsLiveAgain() {
        final int run = enter();
        drawOutCohemenes(run);

        passSeconds(UNTIL_A_TUMOR_REVIVES);

        assertThat(npcs(run, COHEMENES, TUMOR, WARD, SYMBOL, COFFIN)).isEmpty();
        assertThat(npcs(run, UNDEAD)).hasSize(1);
        assertShown(1, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
        assertClosing(stage.dungeon());
        locks.verify(() -> Reentries.lockRunOf(any()));
        verify(progress.get(leader), never()).set(any(), anyInt());
        verify(seed, never()).countCohemenes();
    }

    @Test
    void run_shouldNotBeLost_whileTheDeathOfCohemenesIsUntold() {
        final int run = enter();
        final Attackable cohemenes = drawOutCohemenes(run);
        passSeconds(UNTIL_A_TUMOR_REVIVES - 1);
        stage.dieUntold(cohemenes);

        passSeconds(1);
        play.kill(member, cohemenes);

        assertShown(0, NpcStringId.YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE, HALL, SIDE);
        verify(seed).countCohemenes();
    }

    @Test
    void run_shouldBeWon_withTheDeathOfCohemenes() {
        final int run = enter();
        final Attackable cohemenes = drawOutCohemenes(run);
        when(progress.get(member).isAtStep(1)).thenReturn(false);

        stage.kill(member, cohemenes);

        verify(speech)
                .sayInShoutChat(
                        cohemenes,
                        NpcStringId
                                .KEU_I_WILL_LEAVE_FOR_NOW_BUT_DON_T_THINK_THIS_IS_OVER_THE_SEED_OF_INFINITY_CAN_NEVER_DIE);
        verify(progress.get(leader)).set(Q00696_ConquerTheHallOfErosion.COHEMENES, 1);
        verify(progress.get(member), never()).set(any(), anyInt());
        assertShown(
                1,
                NpcStringId.CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE,
                HALL,
                SIDE);
        assertClosing(stage.dungeon());
        locks.verify(() -> Reentries.lockRunOf(cohemenes));
        verify(seed).countCohemenes();
        assertThat(npcs(run, TUMOR, WARD, SYMBOL, COFFIN)).isEmpty();
        assertThat(npcs(run, UNDEAD, DESTROYED_TUMOR)).hasSize(5);
    }

    @Test
    void victory_shouldCountOnlyForMembersWhoAreInside() {
        final int run = enter();
        final Attackable cohemenes = drawOutCohemenes(run);
        final Player visitor = person("Petra");
        stage.put(visitor, run);
        stage.put(member, 0);

        stage.kill(leader, cohemenes);

        verify(progress.get(leader)).set(Q00696_ConquerTheHallOfErosion.COHEMENES, 1);
        verify(progress.get(member), never()).set(any(), anyInt());
        verify(progress.get(visitor), never()).set(any(), anyInt());
    }

    @Test
    void tumor_shouldOnlyLeaveADestroyedOne_whenItsKillIsToldAfterTheEnd() {
        final int run = enter();
        final Attackable cohemenes = drawOutCohemenes(run);
        passSeconds(UNTIL_A_TUMOR_REVIVES - 1);
        final Attackable late = (Attackable) stage.spawns().spawn(TUMOR, new Location(1, 2, 3), run);
        stage.kill(member, cohemenes);

        play.kill(member, late);
        passSeconds(UNTIL_A_TUMOR_REVIVES);

        assertThat(npcs(run, DESTROYED_TUMOR)).hasSize(5);
        assertThat(npcs(run, TUMOR, COFFIN)).isEmpty();
        assertThat(all(run, COHEMENES)).hasSize(1);
        verify(seed).countCohemenes();
    }

    @ParameterizedTest(name = "{0} destroyed")
    @ValueSource(ints = {1, 2})
    void way_shouldNeedTwoDestroyedTumors(int destroyed) {
        final int run = enter();
        final Party party = leader.getParty();
        when(party.membersNear(leader, 500)).thenReturn(List.of(leader));
        payment.when(() -> Items.charge(any(ItemProcessType.class), any(), anyInt(), anyLong(), any()))
                .thenReturn(true);
        destroy(run, destroyed);

        play.click(leader, npcs(run, DESTROYED_TUMOR).getFirst(), "warp");

        verify(movements, times(destroyed - 1)).teleportNear(eq(leader), any());
    }

    @Test
    void tumorsOfARun_shouldRevive_whenAnotherRunIsWon() {
        final int first = enter();
        final int second = enter(person("Petra"), person("Quentin"));
        destroy(second, 1);

        stage.kill(member, drawOutCohemenes(first));
        passSeconds(UNTIL_A_TUMOR_REVIVES);

        assertThat(npcs(second, TUMOR)).hasSize(4);
        assertThat(npcs(first, TUMOR)).isEmpty();
    }
}
