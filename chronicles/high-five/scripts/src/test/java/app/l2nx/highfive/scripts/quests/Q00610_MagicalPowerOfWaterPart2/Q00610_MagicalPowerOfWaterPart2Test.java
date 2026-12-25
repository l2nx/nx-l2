/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00610_MagicalPowerOfWaterPart2;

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
import app.l2nx.highfive.scripts.quests.altar.SoulAltarCourse;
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

/** What the course does beyond the numbers of a quest is tested here for 616 as well. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
@ResourceLock("GameSettings.RAID_BOSS")
class Q00610_MagicalPowerOfWaterPart2Test {
    private static final String NAME = "Q00610_MagicalPowerOfWaterPart2";
    private static final int ASEFA = 31372;
    private static final int ALTAR = 31560;
    private static final int ASHUTAR = 25316;
    private static final int TOTEM = 7238;
    private static final int HEART = 7239;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private AltarStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new AltarStage(around -> new Q00610_MagicalPowerOfWaterPart2(new SoulAltarCourse(
                around.quests, around.bag, around.spawns, around.speech, ScriptPlay.timers(), ScriptPlay.dates())));
        play = stage.play;
        player = stage.person(75);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0} with {1} totems")
    @CsvSource({"74, 1, 31372-00b.html", "75, 0, 31372-00a.html", "75, 1, 31372-01.htm"})
    void asefa_shouldOfferTheQuest_fromLevel75_forTheTotem(int level, int totems, String page) {
        final Player other = stage.person(level);
        if (totems > 0) {
            stage.bag.with(TOTEM, totems);
        }

        play.talk(other, ASEFA);

        assertThat(play.pagesOf(other)).containsExactly(page);
    }

    @Test
    void quest_shouldLeadFromTheTotemToTheExperience_andPayOnce() {
        play.start();
        stage.bag.with(TOTEM, 1);

        play.click(player, ASEFA, "31372-02.html");
        play.talk(player, ASEFA);
        play.talk(player, altar());
        assertHeldAt(1, Map.of(TOTEM, 1L));
        play.click(player, altar(), "spawn_totem");
        assertHeldAt(2, Map.of());
        play.talk(player, ASEFA);
        stage.slay(player, ashutar());
        assertHeldAt(3, Map.of(HEART, 1L));
        play.talk(player, ALTAR);
        play.talk(player, ASEFA);
        play.click(player, ASEFA, "give_heart");
        play.click(player, ASEFA, "give_heart");
        stage.bag.takeAll(player, HEART);
        play.talk(player, ASEFA);

        verify(stage.quests).rewardExperience(player, 10_000, 0);
        verify(stage.spawns).spawn(ASHUTAR, new Location(104825, -36926, -1136));
        verify(stage.speech)
                .say(
                        ashutar(),
                        NpcStringId
                                .THE_MAGICAL_POWER_OF_WATER_COMES_FROM_THE_POWER_OF_STORM_AND_HAIL_IF_YOU_DARE_TO_CONFRONT_IT_ONLY_DEATH_WILL_AWAIT_YOU);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31372-02.html",
                        "31372-03.html",
                        "31560-01.html",
                        "31560-02.html",
                        "31372-05.html",
                        "31560-05.html",
                        "31372-04.html",
                        "31372-06.html",
                        "31372-00a.html");
    }

    @Test
    void altar_shouldStandFromTheStart_andVanishWhenTheSoulComes() {
        play.start();
        verify(stage.spawns).spawn(ALTAR, new Location(105452, -36775, -1050, 34000));

        call();

        verify(stage.spawns).despawn(altar());
        assertThat(stage.came(ALTAR)).hasSize(1);
    }

    @ParameterizedTest(name = "the longest absence {0}: {1} hours")
    @CsvSource({"false, 12", "true, 36"})
    void altar_shouldComeBackAfterTheDeathOfTheSoul(boolean longest, int hours) {
        play.start();
        call();
        if (longest) {
            stage.drawLongest();
        }

        stage.slay(player, ashutar());
        play.pass(Duration.ofHours(hours).minusMillis(1));
        assertThat(stage.came(ALTAR)).hasSize(1);
        play.pass(Duration.ofMillis(1));

        assertThat(stage.came(ALTAR)).hasSize(2);
    }

    @Test
    void altar_shouldStayAway_afterARestartToo() {
        AltarStage.comeAgainIn(NAME, Duration.ofHours(1));

        play.start();
        play.pass(Duration.ofHours(1).minusSeconds(1));
        assertThat(stage.came(ALTAR)).isEmpty();
        play.pass(Duration.ofSeconds(1));

        assertThat(stage.came(ALTAR)).hasSize(1);
    }

    @Test
    void soul_shouldLeaveAfterTwentyQuietMinutes_andBeCalledAgainWithoutATotem() {
        play.start();
        call();
        final Attackable first = ashutar();
        stage.passMinutes(18);
        when(first.isInCombat()).thenReturn(true);
        stage.passMinutes(1);
        when(first.isInCombat()).thenReturn(false);

        stage.passMinutes(19);
        assertThat(stage.came(ALTAR)).hasSize(1);
        stage.passMinutes(1);
        verify(stage.speech).say(first, NpcStringId.THE_POWER_OF_CONSTRAINT_IS_GETTING_WEAKER_YOUR_RITUAL_HAS_FAILED);
        verify(stage.spawns).despawn(first);
        assertThat(stage.came(ALTAR)).hasSize(2);
        play.talk(player, stage.came(ALTAR).getLast());

        assertThat(stage.came(ASHUTAR)).hasSize(2);
        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("31560-02.html", "31560-02.html");
    }

    /** The kill is told to the scripts up to seconds after the death. */
    @ParameterizedTest(name = "dead: {0}")
    @CsvSource({"false", "true"})
    void soul_shouldNotComeTwice(boolean dead) {
        play.start();
        call();
        when(ashutar().isDead()).thenReturn(dead);
        when(ashutar().isKillUntold()).thenReturn(dead);
        final Player second = stage.person(75);
        play.startQuest(second, NAME, 1);
        stage.bag.with(TOTEM, 1);

        play.click(second, ALTAR, "spawn_totem");
        play.talk(player, ALTAR);

        assertThat(stage.came(ASHUTAR)).hasSize(1);
        assertThat(stage.bag.content()).isEqualTo(Map.of(TOTEM, 1L));
        assertThat(play.stepOf(second, NAME)).isEqualTo(1);
        assertThat(play.pagesOf(second)).containsExactly("31560-03.html");
        assertThat(play.pagesOf(player)).endsWith("31560-03.html");
    }

    @Test
    void lostTotem_shouldComeFromAsefa_beforeItIsBroken() {
        play.start();
        play.startQuest(player, NAME, 1);

        play.click(player, altar(), "spawn_totem");
        play.talk(player, ASEFA);
        play.talk(player, ASEFA);
        assertHeldAt(1, Map.of(TOTEM, 1L));
        play.click(player, altar(), "spawn_totem");
        play.talk(player, ASEFA);

        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player))
                .containsExactly("31560-04.html", "31372-03.html", "31372-03.html", "31560-02.html", "31372-05.html");
    }

    @Test
    void lostHeart_shouldBeWonAgain() {
        play.start();
        play.startQuest(player, NAME, 3);

        play.talk(player, ASEFA);
        play.click(player, ASEFA, "give_heart");
        play.talk(player, altar());
        stage.slay(player, ashutar());
        play.kill(player, ASHUTAR);

        assertHeldAt(3, Map.of(HEART, 1L));
        verify(stage.quests, never()).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.pagesOf(player)).containsExactly("31372-05.html", "31372-07.html", "31560-02.html");
    }

    @Test
    void altar_shouldHaveNothing_forWhoHasNotTakenTheQuest() {
        play.start();
        stage.bag.with(TOTEM, 1);

        play.talk(player, altar());
        play.click(player, altar(), "spawn_totem");

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(stage.came(ASHUTAR)).isEmpty();
    }

    @ParameterizedTest(name = "at the step {0}, {1} units away")
    @CsvSource({"1, 0, 3", "2, 0, 3", "1, 5000, 1", "2, 5000, 2"})
    void victory_shouldCountForEveryMemberWhoIsThere(int step, int distance, int after) {
        final Player killer = stage.person(80);
        AltarStage.formAParty(killer, player);
        play.startQuest(player, NAME, step);
        when(player.getX()).thenReturn(distance);

        play.kill(killer, ASHUTAR);

        assertHeldAt(after, after == 3 ? Map.of(HEART, 1L) : Map.of());
    }

    @Test
    void victory_shouldTakeTheTotem_ofWhoHasNotBrokenIt() {
        play.startQuest(player, NAME, 1);
        stage.bag.with(TOTEM, 1);

        play.kill(player, ASHUTAR);

        assertHeldAt(3, Map.of(HEART, 1L));
    }

    @Test
    void victory_shouldGiveEachMemberAHeart() {
        final Player member = stage.person(75);
        AltarStage.formAParty(player, member);
        play.startQuest(player, NAME, 2);
        play.startQuest(member, NAME, 2);
        // The bag of the test is one for both.
        doReturn(false).when(stage.bag).has(any(), eq(HEART));

        play.kill(player, ASHUTAR);

        verify(stage.bag).give(player, HEART, 1);
        verify(stage.bag).give(member, HEART, 1);
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(TOTEM, HEART);
    }

    private void call() {
        play.startQuest(player, NAME, 1);
        stage.bag.with(TOTEM, 1);
        play.click(player, altar(), "spawn_totem");
    }

    private Attackable altar() {
        return stage.came(ALTAR).getFirst();
    }

    private Attackable ashutar() {
        return stage.came(ASHUTAR).getFirst();
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(stage.bag.content()).isEqualTo(items);
    }
}
