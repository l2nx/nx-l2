/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00625_TheFinestIngredientsPart2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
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

/** The rest of the course is tested with {@code Q00604_DaimonTheWhiteEyedPart2}. */
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PARTY")
@ResourceLock("GameSettings.RAID_BOSS")
class Q00625_TheFinestIngredientsPart2Test {
    private static final String NAME = "Q00625_TheFinestIngredientsPart2";
    private static final int JEREMY = 31521;
    private static final int TABLE = 31542;
    private static final int BUMBALUMP = 25296;
    private static final int SOY_SAUCE_JAR = 7205;
    private static final int FOOD = 7209;
    private static final int MEAT = 7210;

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private AltarStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new AltarStage(around -> new Q00625_TheFinestIngredientsPart2(
                new OfferingCourse(around.quests, around.bag, around.spawns, around.speech, ScriptPlay.timers())));
        play = stage.play;
        player = stage.person(73);
    }

    @AfterEach
    void tearDown() {
        stage.close();
    }

    @ParameterizedTest(name = "level {0} with {1} jars")
    @CsvSource({"72, 1, 31521-03.htm", "73, 0, 31521-02.htm", "73, 1, 31521-01.htm"})
    void jeremy_shouldAskForTheSauce_fromLevel73(int level, int jars, String page) {
        final Player other = stage.person(level);
        if (jars > 0) {
            stage.bag.with(SOY_SAUCE_JAR, jars);
        }

        play.talk(other, JEREMY);

        assertThat(play.pagesOf(other)).containsExactly(page);
    }

    @Test
    void quest_shouldLeadFromTheSauceToTheDyes_andPayOnce() {
        stage.bag.with(SOY_SAUCE_JAR, 2);

        play.click(player, JEREMY, "31521-04.htm");
        play.click(player, JEREMY, "31521-04.htm");
        assertHeldAt(1, Map.of(SOY_SAUCE_JAR, 1L, FOOD, 1L));
        play.talk(player, JEREMY);
        play.talk(player, TABLE);
        play.click(player, TABLE, "31542-02.html");
        play.click(player, TABLE, "31542-02.html");
        assertHeldAt(2, Map.of(SOY_SAUCE_JAR, 1L));
        play.talk(player, JEREMY);
        play.talk(player, TABLE);
        stage.slay(player, bumbalump());
        assertHeldAt(3, Map.of(SOY_SAUCE_JAR, 1L, MEAT, 1L));
        play.talk(player, TABLE);
        play.talk(player, JEREMY);
        play.click(player, JEREMY, "31521-08.html");
        play.click(player, JEREMY, "31521-08.html");
        play.talk(player, JEREMY);

        verify(stage.spawns).spawn(BUMBALUMP, new Location(158240, -121536, -2222));
        verify(stage.speech).say(bumbalump(), NpcStringId.I_SMELL_SOMETHING_DELICIOUS);
        verify(stage.bag).reward(any(), anyInt(), anyLong());
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31521-04.htm",
                        "31521-05.html",
                        "31542-01.html",
                        "31542-02.html",
                        "31542-04.html",
                        "31521-06.html",
                        "31542-03.html",
                        "31542-05.html",
                        "31521-07.html",
                        "31521-08.html",
                        "31521-01.htm");
    }

    @ParameterizedTest(name = "{0} of 1000")
    @CsvSource({
        "0, 4589",
        "166, 4589",
        "167, 4590",
        "333, 4590",
        "334, 4591",
        "500, 4591",
        "501, 4592",
        "667, 4592",
        "668, 4593",
        "834, 4593",
        "835, 4594",
        "999, 4594"
    })
    void meat_shouldBringFiveDyesOfOneKind(int draw, int dye) {
        play.startQuest(player, NAME, 3);
        stage.bag.with(MEAT, 1);
        stage.drawNext(draw);

        play.click(player, JEREMY, "31521-08.html");

        verify(stage.bag).reward(player, dye, 5);
    }

    /** Who has not been at the table yet gets no meat. */
    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({"1, 1", "2, 3"})
    void victory_shouldCountForMembersWhoHaveBeenAtTheTable(int step, int after) {
        final Player killer = stage.person(80);
        AltarStage.formAParty(killer, player);
        play.startQuest(player, NAME, step);

        play.kill(killer, BUMBALUMP);

        assertHeldAt(after, after == 3 ? Map.of(MEAT, 1L) : Map.of());
    }

    @Test
    void food_shouldBeKept_whileBumbalumpIsThere_andTheHuntCount() {
        call(stage.person(73));
        play.startQuest(player, NAME, 1);
        stage.bag.with(FOOD, 1);

        play.click(player, TABLE, "31542-02.html");
        assertHeldAt(2, Map.of(FOOD, 1L));
        play.kill(player, bumbalump());

        assertHeldAt(3, Map.of(FOOD, 1L, MEAT, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31542-03.html");
    }

    @Test
    void lostMeat_shouldBeAskedFor_andWonAgain() {
        play.startQuest(player, NAME, 3);

        play.click(player, JEREMY, "31521-08.html");
        play.talk(player, JEREMY);
        play.kill(player, BUMBALUMP);

        assertHeldAt(3, Map.of(FOOD, 1L, MEAT, 1L));
        assertThat(play.pagesOf(player)).containsExactly("31521-09.html", "31521-06.html");
    }

    @Test
    void bumbalump_shouldStayUntilKilled() {
        call(player);
        final Npc bumbalump = bumbalump();

        stage.passMinutes(60);

        verify(stage.speech).say(bumbalump, NpcStringId.OOOH);
        verify(stage.spawns, never()).despawn(bumbalump);
    }

    @Test
    void bumbalump_shouldStayAway_afterARestartToo() {
        AltarStage.comeAgainIn(NAME, Duration.ofMinutes(1));
        play.startQuest(player, NAME, 1);
        stage.bag.with(FOOD, 1);

        play.talk(player, TABLE);
        play.pass(Duration.ofMinutes(1));
        play.talk(player, TABLE);

        assertThat(play.pagesOf(player)).containsExactly("31542-05.html", "31542-01.html");
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(FOOD, MEAT);
    }

    private void call(Player caller) {
        play.startQuest(caller, NAME, 1);
        stage.bag.with(FOOD, 1);
        play.click(caller, TABLE, "31542-02.html");
    }

    private Attackable bumbalump() {
        return stage.came(BUMBALUMP).getFirst();
    }

    private void assertHeldAt(int step, Map<Integer, Long> items) {
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(stage.bag.content()).isEqualTo(items);
    }
}
