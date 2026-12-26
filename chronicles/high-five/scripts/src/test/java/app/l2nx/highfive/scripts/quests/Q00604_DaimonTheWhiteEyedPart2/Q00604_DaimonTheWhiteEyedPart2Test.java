/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00604_DaimonTheWhiteEyedPart2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.altar.AltarStage;
import app.l2nx.highfive.scripts.quests.altar.OfferingCourse;
import java.time.Duration;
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

/** What the course does beyond the numbers of a quest is tested here for 625 as well. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
@ResourceLock("GameSettings.RAID_BOSS")
class Q00604_DaimonTheWhiteEyedPart2Test {
    private static final String NAME = "Q00604_DaimonTheWhiteEyedPart2";
    private static final int EYE_OF_ARGOS = 31683;
    private static final int ALTAR = 31541;
    private static final int DAIMON = 25290;
    private static final int UNFINISHED_CRYSTAL = 7192;
    private static final int CRYSTAL = 7193;
    private static final int ESSENCE = 7194;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private AltarStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new AltarStage(around -> new Q00604_DaimonTheWhiteEyedPart2(
                new OfferingCourse(around.quests, around.bag, around.spawns, around.speech, ScriptPlay.timers())));
        play = stage.play;
        player = stage.person(73);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0} with {1} unfinished crystals")
    @CsvSource({"72, 1, 31683-01.htm", "73, 0, 31683-02.htm", "73, 1, 31683-03.htm"})
    void eye_shouldOfferTheQuest_fromLevel73_forTheUnfinishedCrystal(int level, int crystals, String page) {
        final Player other = stage.person(level);
        giveUnfinishedCrystals(crystals);

        play.talk(other, EYE_OF_ARGOS);

        assertThat(play.pagesOf(other)).containsExactly(page);
    }

    /** The conditions are asked again at the yes. */
    @ParameterizedTest(name = "level {0} with {1} unfinished crystals")
    @CsvSource({"72, 1, 31683-01.htm", "73, 0, 31683-02.htm"})
    void yes_shouldCountForNothing_whenAConditionIsNoLongerMet(int level, int crystals, String page) {
        final Player other = stage.person(level);
        giveUnfinishedCrystals(crystals);

        play.click(other, EYE_OF_ARGOS, "31683-04.htm");
        play.talk(other, ALTAR);

        assertThat(play.pagesOf(other)).containsExactly(page, "noquest.htm");
        assertThat(stage.bag.has(other, CRYSTAL)).isFalse();
    }

    @Test
    void quest_shouldLeadFromTheCrystalToTheDyes_andPayOnce() {
        stage.bag.with(UNFINISHED_CRYSTAL, 2);

        play.click(player, EYE_OF_ARGOS, "31683-04.htm");
        play.click(player, EYE_OF_ARGOS, "31683-04.htm");
        assertHeldAt(1, Map.of(UNFINISHED_CRYSTAL, 1L, CRYSTAL, 1L));
        play.talk(player, EYE_OF_ARGOS);
        play.talk(player, ALTAR);
        play.click(player, ALTAR, "31541-02.html");
        play.click(player, ALTAR, "31541-02.html");
        assertHeldAt(2, Map.of(UNFINISHED_CRYSTAL, 1L));
        play.talk(player, EYE_OF_ARGOS);
        play.talk(player, ALTAR);
        stage.slay(player, daimon());
        assertHeldAt(3, Map.of(UNFINISHED_CRYSTAL, 1L, ESSENCE, 1L));
        play.talk(player, ALTAR);
        play.talk(player, EYE_OF_ARGOS);
        play.click(player, EYE_OF_ARGOS, "31683-07.html");
        play.click(player, EYE_OF_ARGOS, "31683-07.html");
        play.talk(player, EYE_OF_ARGOS);

        verify(stage.spawns).spawn(DAIMON, new Location(186320, -43904, -3175));
        verify(stage.speech).say(daimon(), NpcStringId.WHO_IS_CALLING_ME);
        verify(stage.bag).reward(any(), anyInt(), anyLong());
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31683-04.htm",
                        "31683-05.html",
                        "31541-01.html",
                        "31541-02.html",
                        "31541-04.html",
                        "31683-09.html",
                        "31541-03.html",
                        "31541-05.html",
                        "31683-06.html",
                        "31683-07.html",
                        "31683-03.htm");
    }

    @ParameterizedTest(name = "{0} of 1000")
    @CsvSource({
        "0, 4595",
        "166, 4595",
        "167, 4596",
        "333, 4596",
        "334, 4597",
        "500, 4597",
        "501, 4598",
        "667, 4598",
        "668, 4599",
        "834, 4599",
        "835, 4600",
        "999, 4600"
    })
    void essence_shouldBringFiveDyesOfOneKind(int draw, int dye) {
        play.startQuest(player, NAME, 3);
        stage.bag.with(ESSENCE, 1);
        stage.drawNext(draw);

        play.click(player, EYE_OF_ARGOS, "31683-07.html");

        verify(stage.bag).reward(player, dye, 5);
    }

    @Test
    void altar_shouldHaveNothing_forWhoHasNotTakenTheQuest() {
        stage.bag.with(UNFINISHED_CRYSTAL, 1).with(CRYSTAL, 1);

        play.talk(player, ALTAR);
        play.click(player, ALTAR, "31541-02.html");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(stage.came(DAIMON)).isEmpty();
    }

    @Test
    void daimon_shouldNotComeTwice_andTheSecondCrystalWaitsUntilHeHasLeft() {
        call();
        final Player second = stage.person(73);
        play.startQuest(second, NAME, 1);
        stage.bag.with(CRYSTAL, 1);

        play.talk(second, ALTAR);
        play.click(second, ALTAR, "31541-02.html");
        play.talk(second, ALTAR);
        assertThat(stage.came(DAIMON)).hasSize(1);
        assertThat(stage.bag.content()).isEqualTo(Map.of(CRYSTAL, 1L));
        stage.passMinutes(20);
        play.talk(second, ALTAR);

        assertThat(stage.came(DAIMON)).hasSize(2);
        assertThat(stage.bag.content()).isEmpty();
        assertThat(play.pagesOf(second))
                .containsExactly("31541-05.html", "31541-03.html", "31541-03.html", "31541-02.html");
    }

    /** The kill is told to the scripts up to seconds after the death. */
    @Test
    void daimon_shouldNotComeTwice_whileTheScriptHasNotHeardOfTheKill() {
        call();
        when(daimon().isDead()).thenReturn(true);
        when(daimon().isKillUntold()).thenReturn(true);
        stage.bag.with(CRYSTAL, 1);

        play.talk(player, ALTAR);
        stage.passMinutes(21);

        assertThat(stage.came(DAIMON)).hasSize(1);
        verify(stage.spawns, never()).despawn(any());
        assertThat(play.pagesOf(player)).endsWith("31541-03.html");
    }

    @ParameterizedTest(name = "the longest absence {0}: {1} hours")
    @CsvSource({"false, 12", "true, 36"})
    void daimon_shouldStayAwayAfterHisDeath(boolean longest, int hours) {
        call();
        if (longest) {
            stage.drawLongest();
        }
        when(daimon().isDead()).thenReturn(true);
        play.die(daimon());
        final Player next = stage.person(73);
        play.startQuest(next, NAME, 1);
        stage.bag.with(CRYSTAL, 1);

        play.pass(Duration.ofHours(hours).minusMillis(1));
        play.click(next, ALTAR, "31541-02.html");
        assertThat(stage.came(DAIMON)).hasSize(1);
        play.pass(Duration.ofMillis(1));
        play.click(next, ALTAR, "31541-02.html");

        assertThat(stage.came(DAIMON)).hasSize(2);
        assertThat(play.pagesOf(next)).containsExactly("31541-03.html", "31541-02.html");
    }

    @Test
    void daimon_shouldStayAway_afterARestartToo() {
        AltarStage.comeAgainIn(NAME, Duration.ofMinutes(1));
        play.startQuest(player, NAME, 1);
        stage.bag.with(CRYSTAL, 1);

        play.talk(player, ALTAR);
        play.pass(Duration.ofMinutes(1));
        play.talk(player, ALTAR);

        assertThat(play.pagesOf(player)).containsExactly("31541-05.html", "31541-01.html");
    }

    @Test
    void daimon_shouldLeave_afterTwentyMinutesWithoutAFight() {
        call();
        final Attackable daimon = daimon();
        stage.passMinutes(18);
        when(daimon.isInCombat()).thenReturn(true);
        stage.passMinutes(1);
        when(daimon.isInCombat()).thenReturn(false);

        stage.passMinutes(19);
        verify(stage.spawns, never()).despawn(any());
        stage.passMinutes(1);

        verify(stage.speech).say(daimon, NpcStringId.CAN_LIGHT_EXIST_WITHOUT_DARKNESS);
        verify(stage.spawns).despawn(daimon);
        play.talk(player, ALTAR);
        assertThat(play.pagesOf(player)).endsWith("31541-04.html");
        assertHeldAt(2, Map.of());
    }

    @ParameterizedTest(name = "at the step {0}, {1} units away")
    @CsvSource({"1, 0, 3", "2, 0, 3", "1, 5000, 1", "2, 5000, 2"})
    void victory_shouldCountForEveryMemberWhoIsThere(int step, int distance, int after) {
        final Player killer = stage.person(80);
        AltarStage.formAParty(killer, player);
        play.startQuest(player, NAME, step);
        when(player.getX()).thenReturn(distance);

        play.kill(killer, DAIMON);

        assertThat(play.stepOf(player, NAME)).isEqualTo(after);
        assertThat(stage.bag.content()).isEqualTo(after == 3 ? Map.of(ESSENCE, 1L) : Map.of());
    }

    @Test
    void victory_shouldGiveEachMemberAnEssence() {
        final Player member = stage.person(73);
        AltarStage.formAParty(player, member);
        play.startQuest(player, NAME, 2);
        play.startQuest(member, NAME, 1);
        // The bag of the test is one for both.
        doReturn(false).when(stage.bag).has(any(), eq(ESSENCE));

        play.kill(player, DAIMON);

        verify(stage.bag).give(player, ESSENCE, 1);
        verify(stage.bag).give(member, ESSENCE, 1);
    }

    @Test
    void essence_shouldBeWonAgain_onlyByWhoHasLostIt() {
        play.startQuest(player, NAME, 3);
        stage.bag.with(ESSENCE, 1);

        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(3, Map.of(ESSENCE, 1L));
        stage.bag.takeAll(player, ESSENCE);
        play.click(player, EYE_OF_ARGOS, "31683-07.html");
        play.talk(player, EYE_OF_ARGOS);
        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(3, Map.of(CRYSTAL, 1L));
        play.talk(player, ALTAR);
        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(3, Map.of());
        play.kill(player, daimon());
        play.kill(player, daimon());

        assertHeldAt(3, Map.of(ESSENCE, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31683-06.html",
                        "31683-08.html",
                        "31683-09.html",
                        "31683-09.html",
                        "31541-02.html",
                        "31683-09.html");
        verify(stage.bag, never()).reward(any(), anyInt(), anyLong());
    }

    @Test
    void crystal_shouldBeGivenAgain_untilItIsOnTheAltar() {
        play.startQuest(player, NAME, 1);

        play.talk(player, EYE_OF_ARGOS);
        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(1, Map.of(CRYSTAL, 1L));
        play.click(player, ALTAR, "31541-02.html");
        play.talk(player, EYE_OF_ARGOS);

        assertThat(stage.came(DAIMON)).hasSize(1);
        assertHeldAt(2, Map.of());
    }

    @Test
    void crystal_shouldBeGivenAgain_whenDaimonWasThereAlready() {
        final Player first = stage.person(73);
        play.startQuest(first, NAME, 1);
        stage.bag.with(CRYSTAL, 1);
        play.click(first, ALTAR, "31541-02.html");
        play.startQuest(player, NAME, 1);
        stage.bag.with(CRYSTAL, 1);
        play.click(player, ALTAR, "31541-02.html");
        stage.bag.takeAll(player, CRYSTAL);

        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(2, Map.of(CRYSTAL, 1L));
        stage.passMinutes(20);
        play.talk(player, ALTAR);
        play.talk(player, EYE_OF_ARGOS);

        assertThat(stage.came(DAIMON)).hasSize(2);
        assertHeldAt(2, Map.of());
    }

    @Test
    void crystal_shouldBeGivenAgain_onceDaimonHasLeft() {
        call();
        stage.passMinutes(20);

        play.talk(player, EYE_OF_ARGOS);
        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(2, Map.of(CRYSTAL, 1L));
        play.talk(player, ALTAR);

        assertThat(stage.came(DAIMON)).hasSize(2);
        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player))
                .containsExactly("31541-02.html", "31683-09.html", "31683-09.html", "31541-02.html");
    }

    @Test
    void crystal_shouldBeGivenAgain_onlyWhenDaimonMayComeAgain() {
        call();

        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(2, Map.of());
        when(daimon().isDead()).thenReturn(true);
        play.die(daimon());
        play.pass(Duration.ofHours(12).minusMillis(1));
        play.talk(player, EYE_OF_ARGOS);
        assertHeldAt(2, Map.of());
        play.pass(Duration.ofMillis(1));
        play.talk(player, EYE_OF_ARGOS);

        assertHeldAt(2, Map.of(CRYSTAL, 1L));
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(CRYSTAL, ESSENCE);
    }

    private void giveUnfinishedCrystals(int count) {
        if (count > 0) {
            stage.bag.with(UNFINISHED_CRYSTAL, count);
        }
    }

    private void call() {
        play.startQuest(player, NAME, 1);
        stage.bag.with(CRYSTAL, 1);
        play.click(player, ALTAR, "31541-02.html");
    }

    private Attackable daimon() {
        return stage.came(DAIMON).getFirst();
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(stage.bag.content()).isEqualTo(items);
    }
}
