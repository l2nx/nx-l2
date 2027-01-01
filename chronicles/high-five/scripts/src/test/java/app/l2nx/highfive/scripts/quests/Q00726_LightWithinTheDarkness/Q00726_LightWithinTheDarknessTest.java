/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00726_LightWithinTheDarkness;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.Scene;
import app.l2nx.highfive.script.Scenes;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00727_HopeWithinTheDarkness.Q00727_HopeWithinTheDarkness;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.scripts.quests.warden.FortressWardens;
import app.l2nx.highfive.scripts.quests.warden.Investigators;
import app.l2nx.highfive.world.Neighbours;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.casting.Casting;
import app.l2nx.highfive.world.combat.Death;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00726_LightWithinTheDarknessTest {
    private static final String NAME = "Q00726_LightWithinTheDarkness";
    private static final int WARDEN = 35666;
    private static final int EPAULETTE = 9912;
    private static final int[] INVESTIGATORS = {36562, 36563, 36564, 36565};
    private static final int LAST_GUIDE = 25661;
    private static final Duration UNTIL_THE_FIRST_WAVE = Duration.ofSeconds(20);
    private static final Duration UNTIL_THE_NEXT_WAVE = Duration.ofMinutes(8);
    private static final Duration UNTIL_IT_COUNTS = Duration.ofMillis(2_500);
    private static final Duration UNTIL_THE_OTHERS_FOLLOW = Duration.ofMillis(1_500);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final QuestProgress otherRescue = mock(QuestProgress.class);
    private final Scenes scenes = mock(Scenes.class);
    private final Scene scene = mock(Scene.class);
    private DungeonStage stage;
    private ScriptPlay play;
    private Player leader;
    private Player fighter;
    private Npc warden;

    @BeforeEach
    void setUp() {
        doReturn(otherRescue).when(quests).of(any(), eq(Q00727_HopeWithinTheDarkness.class));
        when(scenes.forPlayers(any())).thenReturn(scene);
        stage = new DungeonStage();
        final Parties parties = new Parties();
        final Investigators investigators = new Investigators(
                ScriptPlay.timers(),
                stage.spawns(),
                mock(Speech.class),
                mock(NpcAi.class),
                mock(Casting.class),
                mock(Death.class),
                mock(Neighbours.class));
        play = stage.play(new Q00726_LightWithinTheDarkness(
                new Reflections(),
                quests,
                bag,
                parties,
                stage.spawns(),
                scenes,
                new FortressWardens(parties),
                investigators));
        leader = stage.player("Leona");
        fighter = stage.player("Marcus");
        warden = stage.warden(WARDEN);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "state {0}, level {1}, on the other rescue: {2}")
    @CsvSource({
        "0, 80, false, FortWarden-07.htm",
        "2, 80, false, FortWarden-08.htm",
        "1, 80, true, FortWarden-01b.htm",
        "1, 69, false, FortWarden-00.htm",
        "1, 70, false, FortWarden-01.htm"
    })
    void warden_shouldOfferTheRescue(int state, int level, boolean onTheOtherRescue, String page) {
        when(warden.getFort().getFortState()).thenReturn(state);
        when(leader.getLevel()).thenReturn(level);
        when(otherRescue.isStarted()).thenReturn(onTheOtherRescue);

        play.talk(leader, warden);
        play.click(leader, warden, "FortWarden-04.htm");

        assertThat(play.pagesOf(leader))
                .containsExactly(page, page.equals("FortWarden-01.htm") ? "FortWarden-04.htm" : page);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {0, 1, 2})
    void stranger_shouldBeSentAway(int step) {
        final Clan strangers = mock(Clan.class);
        when(strangers.getFortId()).thenReturn(DungeonStage.RESIDENCE + 1);
        when(leader.getClan()).thenReturn(strangers);
        if (step > 0) {
            play.startQuest(leader, NAME, step);
        }

        play.talk(leader, warden);
        play.click(leader, warden, "reward");

        assertThat(play.pagesOf(leader)).containsOnly("FortWarden-01a.htm");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void wayIntoTheDungeon_shouldBeShownAgain_untilTheRunIsWon() {
        play.talk(leader, warden);
        for (int page = 2; page <= 4; page++) {
            play.click(leader, warden, "FortWarden-0" + page + ".htm");
        }
        play.talk(leader, warden);

        assertThat(play.pagesOf(leader))
                .containsExactly(
                        "FortWarden-01.htm",
                        "FortWarden-02.htm",
                        "FortWarden-03.htm",
                        "FortWarden-04.htm",
                        "FortWarden-04.htm");
    }

    @Test
    void reward_shouldBePaidOnce_alsoToAVisitorWithoutAParty() {
        play.startQuest(leader, NAME, 2);

        play.talk(leader, warden);
        play.click(leader, warden, "reward");
        play.click(leader, warden, "reward");
        play.talk(leader, warden);

        assertThat(bag.content()).isEqualTo(Map.of(EPAULETTE, 152L));
        assertThat(play.pagesOf(leader)).containsExactly("FortWarden-06.htm", "FortWarden-01.htm");
    }

    @Test
    void reward_shouldNotBePaid_beforeTheRunIsWon() {
        play.startQuest(leader, NAME, 1);

        play.click(leader, warden, "reward");

        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(leader, NAME)).isEqualTo(1);
    }

    @Test
    void entry_shouldBeClosed_toWhoHasNotTakenTheQuest() {
        stage.party(leader, fighter);

        play.click(leader, warden, "Enter");

        assertThat(play.pagesOf(leader)).containsExactly("noquest.htm");
        nobodyEntered();
    }

    @Test
    void entry_shouldBeClosed_toWhoIsAlone() {
        play.startQuest(leader, NAME, 1);

        play.click(leader, warden, "Enter");

        assertThat(play.pagesOf(leader)).containsExactly("FortWarden-10.htm");
        nobodyEntered();
    }

    @Test
    void entry_shouldBeClosed_toAPartyWithAStranger() {
        gather();
        final Clan strangers = mock(Clan.class);
        when(fighter.getClan()).thenReturn(strangers);
        play.write("FortWarden-11.htm", "Not %player%");

        play.click(leader, warden, "Enter");

        assertThat(play.pagesOf(leader)).containsExactly("Not Marcus");
        nobodyEntered();
    }

    @Test
    void entry_shouldOpenAtTheWordOfTheLeaderOnly() {
        gather();

        play.click(fighter, warden, "Enter");

        verify(fighter).tell(MessageKey.ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER);
        nobodyEntered();
    }

    @Test
    void entry_shouldBeClosed_whenAMemberIsFarAway() {
        gather();
        when(fighter.getX()).thenReturn(1_001);

        play.click(leader, warden, "Enter");

        verify(leader)
                .tell(MessageShown.builder(
                                MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED)
                        .player("Marcus")
                        .build());
        nobodyEntered();
    }

    @Test
    void entry_shouldBeClosed_whenAMemberIsBelowLevel70() {
        gather();
        when(fighter.getLevel()).thenReturn(69);

        play.click(leader, warden, "Enter");

        verify(leader)
                .tell(MessageShown.builder(MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY)
                        .player("Marcus")
                        .build());
        nobodyEntered();
    }

    @Test
    void whoWasPutOut_shouldComeBack_whileTheRunGoesOn() {
        enter();
        stage.put(fighter, 0);

        play.talk(fighter, warden);
        play.click(fighter, warden, "Enter");

        assertThat(fighter.getInstanceId()).isEqualTo(run());
        assertThat(stage.templatesOfTheRuns()).containsExactly(89);
    }

    @Test
    void waves_shouldComeEightMinutesAfterOneAnother() {
        enter();
        stage.pass(UNTIL_THE_FIRST_WAVE.minusSeconds(1));
        assertThat(stage.idsOfAll()).isEmpty();

        stage.pass(Duration.ofSeconds(1));
        assertThat(stage.npcs(INVESTIGATORS)).hasSize(4);
        assertThat(count(25659, 25662)).containsExactly(1L, 10L);
        stage.pass(UNTIL_THE_NEXT_WAVE.minusSeconds(1));
        assertThat(count(25660, 25663)).containsExactly(0L, 0L);
        stage.pass(Duration.ofSeconds(1));
        assertThat(count(25660, 25663)).containsExactly(1L, 10L);
        stage.pass(UNTIL_THE_NEXT_WAVE.minusSeconds(1));
        assertThat(count(LAST_GUIDE, 25664)).containsExactly(0L, 0L);
        stage.pass(Duration.ofSeconds(1));
        assertThat(count(LAST_GUIDE, 25664)).containsExactly(2L, 10L);
        stage.pass(UNTIL_THE_NEXT_WAVE);
        assertThat(stage.idsOfAll()).hasSize(4 + 11 + 11 + 12);

        verify(scenes, times(3)).forPlayers(List.of(leader, fighter));
        verify(scene).screenLine(NpcStringId.BEGIN_STAGE_1, Duration.ofSeconds(3));
        verify(scene).screenLine(NpcStringId.BEGIN_STAGE_2, Duration.ofSeconds(3));
        verify(scene).screenLine(NpcStringId.BEGIN_STAGE_3, Duration.ofSeconds(3));
    }

    @Test
    void waves_shouldComeNoMore_whenTheRunIsOver() {
        enter();
        stage.pass(UNTIL_THE_FIRST_WAVE);
        stage.close(stage.dungeon());

        stage.pass(UNTIL_THE_NEXT_WAVE);

        assertThat(count(25660, 25663)).containsExactly(0L, 0L);
    }

    @Test
    void run_shouldBeWon_withTheDeathOfBothLastGuides_whoeverKilledThem() {
        comeToTheLastWave();
        final Attackable follower = stage.last(25664);
        final Attackable deadFollower = stage.last(25663);
        when(deadFollower.isDead()).thenReturn(true);
        final List<Attackable> guides = stage.npcs(LAST_GUIDE).toList();

        stage.dieUntold(guides.getFirst());
        stage.pass(UNTIL_IT_COUNTS);
        assertThat(steps()).containsExactly(1, 1);
        verify(stage.dungeon(), never()).setDuration(anyInt());

        stage.dieUntold(guides.getLast());
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(2, 2);
        verify(stage.dungeon()).setDuration(360_000);
        verify(stage.spawns()).despawn(follower);
        verify(stage.spawns()).despawn(stage.last(INVESTIGATORS[0]));
        verify(stage.spawns(), never()).despawn(deadFollower);
        verify(stage.spawns(), never()).despawn(guides.getLast());
    }

    @Test
    void victory_shouldBeOfEverybodyInside_alsoOfTheDeadAndOfWhoIsFarFromTheGuide() {
        comeToTheLastWave();
        when(leader.isInsideRadius3D(any(ILocational.class), anyInt())).thenReturn(false);
        when(fighter.isDead()).thenReturn(true);

        stage.npcs(LAST_GUIDE).toList().forEach(stage::dieUntold);
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(2, 2);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"outside", "not let in"})
    void victory_shouldNotCount_forWhoIs(String what) {
        comeToTheLastWave();
        Player member = fighter;
        switch (what) {
            case "outside" -> stage.put(fighter, 0);
            default -> {
                member = stage.player("Latecomer");
                play.startQuest(member, NAME, 1);
                stage.put(member, run());
            }
        }

        stage.npcs(LAST_GUIDE).toList().forEach(guide -> stage.kill(leader, guide));
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(play.stepOf(leader, NAME)).isEqualTo(2);
        assertThat(play.stepOf(member, NAME)).isEqualTo(1);
    }

    @Test
    void rescue_shouldBeLost_withTheFirstInvestigatorWhoDies_untilTheNextRun() {
        comeToTheLastWave();
        stage.kill(null, stage.last(INVESTIGATORS[0]));
        stage.pass(UNTIL_THE_OTHERS_FOLLOW);

        stage.npcs(LAST_GUIDE).toList().forEach(stage::dieUntold);
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(1, 1);
        verify(stage.dungeon()).setDuration(300_000);
        verify(stage.dungeon(), never()).setDuration(360_000);

        stage.close(stage.dungeon());
        stage.pass(Duration.ofHours(4));
        play.click(leader, warden, "Enter");
        assertThat(stage.templatesOfTheRuns()).hasSize(2);
        stage.dieUntold(stage.bring(LAST_GUIDE, run()));
        stage.dieUntold(stage.bring(LAST_GUIDE, run()));
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(2, 2);
    }

    @Test
    void deadGuides_shouldBeCountedForEachRunAnew() {
        comeToTheLastWave();
        stage.kill(leader, stage.last(LAST_GUIDE));
        stage.pass(UNTIL_IT_COUNTS);
        stage.close(stage.dungeon());
        stage.pass(Duration.ofHours(4));

        play.click(leader, warden, "Enter");
        assertThat(stage.templatesOfTheRuns()).hasSize(2);
        stage.kill(leader, stage.bring(LAST_GUIDE, run()));
        stage.pass(UNTIL_IT_COUNTS);

        assertThat(steps()).containsExactly(1, 1);
    }

    private void gather() {
        play.startQuest(leader, NAME, 1);
        play.startQuest(fighter, NAME, 1);
        stage.party(leader, fighter);
    }

    private void enter() {
        gather();
        play.click(leader, warden, "Enter");
    }

    private void comeToTheLastWave() {
        enter();
        stage.pass(UNTIL_THE_FIRST_WAVE);
        stage.pass(UNTIL_THE_NEXT_WAVE);
        stage.pass(UNTIL_THE_NEXT_WAVE);
    }

    private int run() {
        return stage.dungeon().getId();
    }

    private List<Integer> steps() {
        return List.of(play.stepOf(leader, NAME), play.stepOf(fighter, NAME));
    }

    private List<Long> count(int... npcIds) {
        return Arrays.stream(npcIds)
                .mapToObj(npcId -> stage.npcs(npcId).count())
                .toList();
    }

    private void nobodyEntered() {
        assertThat(stage.templatesOfTheRuns()).isEmpty();
    }
}
