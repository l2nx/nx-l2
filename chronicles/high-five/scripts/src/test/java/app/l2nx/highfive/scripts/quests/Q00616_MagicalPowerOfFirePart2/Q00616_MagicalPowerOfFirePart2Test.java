/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00616_MagicalPowerOfFirePart2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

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

/** The rest of the course is tested with {@code Q00610_MagicalPowerOfWaterPart2}. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
@ResourceLock("GameSettings.RAID_BOSS")
class Q00616_MagicalPowerOfFirePart2Test {
    private static final String NAME = "Q00616_MagicalPowerOfFirePart2";
    private static final int UDAN = 31379;
    private static final int ALTAR = 31558;
    private static final int NASTRON = 25306;
    private static final int TOTEM = 7243;
    private static final int HEART = 7244;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private AltarStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new AltarStage(around -> new Q00616_MagicalPowerOfFirePart2(new SoulAltarCourse(
                around.quests, around.bag, around.spawns, around.speech, ScriptPlay.timers(), ScriptPlay.dates())));
        play = stage.play;
        player = stage.person(75);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0} with {1} totems")
    @CsvSource({"74, 1, 31379-00b.html", "75, 0, 31379-00a.html", "75, 1, 31379-01.htm"})
    void udan_shouldOfferTheQuest_fromLevel75_forTheTotem(int level, int totems, String page) {
        final Player other = stage.person(level);
        if (totems > 0) {
            stage.bag.with(TOTEM, totems);
        }

        play.talk(other, UDAN);

        assertThat(play.pagesOf(other)).containsExactly(page);
    }

    @Test
    void quest_shouldLeadFromTheTotemToTheExperience_andPayOnce() {
        play.start();
        stage.bag.with(TOTEM, 1);

        play.click(player, UDAN, "31379-02.html");
        play.talk(player, UDAN);
        play.talk(player, altar());
        play.click(player, altar(), "spawn_totem");
        assertHeldAt(2, Map.of());
        play.talk(player, UDAN);
        play.talk(player, ALTAR);
        stage.slay(player, nastron());
        assertHeldAt(3, Map.of(HEART, 1L));
        play.talk(player, ALTAR);
        play.talk(player, UDAN);
        play.click(player, UDAN, "give_heart");
        play.click(player, UDAN, "give_heart");

        verify(stage.quests).rewardExperience(player, 10_000, 0);
        verify(stage.spawns).spawn(ALTAR, new Location(142368, -82512, -6487, 58000));
        verify(stage.spawns).spawn(NASTRON, new Location(142528, -82528, -6496));
        verify(stage.speech)
                .say(
                        nastron(),
                        NpcStringId
                                .THE_MAGICAL_POWER_OF_FIRE_IS_ALSO_THE_POWER_OF_FLAMES_AND_LAVA_IF_YOU_DARE_TO_CONFRONT_IT_ONLY_DEATH_WILL_AWAIT_YOU);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31379-02.html",
                        "31379-03.html",
                        "31558-01.html",
                        "31558-02.html",
                        "31379-05.html",
                        "31558-03.html",
                        "31558-05.html",
                        "31379-04.html",
                        "31379-06.html");
    }

    @Test
    void soul_shouldLeaveAfterTwentyQuietMinutes_andTheAltarComeBack() {
        play.start();
        play.startQuest(player, NAME, 2);
        play.talk(player, altar());

        stage.passMinutes(20);

        verify(stage.speech)
                .say(nastron(), NpcStringId.THE_POWER_OF_CONSTRAINT_IS_GETTING_WEAKER_YOUR_RITUAL_HAS_FAILED);
        assertThat(stage.came(ALTAR)).hasSize(2);
    }

    @Test
    void altar_shouldStayAway_afterARestartToo() {
        AltarStage.comeAgainIn(NAME, Duration.ofHours(1));

        play.start();
        assertThat(stage.came(ALTAR)).isEmpty();
        play.pass(Duration.ofHours(1));

        assertThat(stage.came(ALTAR)).hasSize(1);
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(TOTEM, HEART);
    }

    private Attackable altar() {
        return stage.came(ALTAR).getFirst();
    }

    private Attackable nastron() {
        return stage.came(NASTRON).getFirst();
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(stage.bag.content()).isEqualTo(items);
    }
}
