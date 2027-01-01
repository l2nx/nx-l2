/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.NornilsGardenQuest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.reflection.ReflectionScope;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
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
class NornilsGardenQuestTest {
    private static final int MAO = 32190;
    private static final int RODENPICULA = 32237;
    private static final int MOTHER_NORNIL = 32239;
    private static final int GARDEN = 12;
    private static final int OTHER_DUNGEON = 158;
    private static final int OPEN_WORLD = 0;
    private static final String SEEDS_OF_CHAOS = "Q00236_SeedsOfChaos";
    private static final Location START = new Location(-119538, 87177, -12592);
    private static final Location BEFORE_MAO = new Location(-120_000, 44_500, 360, 1_000);
    private static final Location BESIDE_MAO = new Location(-120_050, 44_450, 360, 2_000);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private DungeonStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new DungeonStage();
        play = stage.play(new NornilsGardenQuest(new Reflections(), new Quests()));
        player = stage.player("Leona");
        when(player.getLocation()).thenReturn(BEFORE_MAO);
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(236, SEEDS_OF_CHAOS)));
    }

    @AfterEach
    void close() {
        stage.close();
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"15, 16", "16, 16", "17, 17", "18, 18", "19, 19", "20, 20"})
    void mao_shouldLetIn_whomTheGardenExpects(int step, int stepInside) {
        play.startQuest(player, SEEDS_OF_CHAOS, step);

        play.click(player, MAO, "enter");

        assertThat(stage.templatesOfTheRuns()).containsExactly(GARDEN);
        verify(player).teleToLocation(START, stage.dungeon().getId(), 0);
        assertThat(play.pagesOf(player)).containsExactly("32190-02.html");
        assertThat(play.stepOf(player, SEEDS_OF_CHAOS)).isEqualTo(stepInside);
    }

    @Test
    void mao_shouldLetNobodyIn_beforeTheStepsOfTheGarden() {
        play.startQuest(player, SEEDS_OF_CHAOS, 14);

        play.click(player, MAO, "enter");

        assertThatMaoRefused();
        assertThat(play.stepOf(player, SEEDS_OF_CHAOS)).isEqualTo(14);
    }

    @ParameterizedTest(name = "completed: {0}")
    @ValueSource(booleans = {false, true})
    void mao_shouldLetNobodyIn_withoutTheQuestOrAfterIt(boolean completed) {
        if (completed) {
            play.finishQuest(player, SEEDS_OF_CHAOS);
        }

        play.click(player, MAO, "enter");

        assertThatMaoRefused();
    }

    private void assertThatMaoRefused() {
        assertThat(stage.templatesOfTheRuns()).isEmpty();
        verify(player, never()).teleToLocation(any(ILocational.class), anyInt(), anyInt());
        assertThat(play.pagesOf(player)).containsExactly("32190-03.html");
    }

    @Test
    void mao_shouldOpenNoGarden_toWhoBelongsToAnotherOccupiedRun() {
        play.startQuest(player, SEEDS_OF_CHAOS, 15);
        WorldLoopExtension.runInPass(() -> scopeOf(OTHER_DUNGEON).enter(player, BESIDE_MAO));
        stage.put(stage.player("Friend"), stage.dungeon().getId());
        stage.put(player, OPEN_WORLD);

        play.click(player, MAO, "enter");

        assertThat(stage.templatesOfTheRuns()).containsExactly(OTHER_DUNGEON);
        verify(player, never()).teleToLocation(eq(START), anyInt(), anyInt());
        assertThat(play.pagesOf(player)).containsExactly("32190-03.html");
        assertThat(play.stepOf(player, SEEDS_OF_CHAOS)).isEqualTo(15);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(ints = {RODENPICULA, MOTHER_NORNIL})
    void firstClick_shouldOpenAnotherPage_afterTheQuest(int npcId) {
        play.startQuest(player, SEEDS_OF_CHAOS, 20);
        play.click(player, MAO, "enter");

        play.firstTalk(player, play.npc(npcId));
        play.firstTalk(player, inTheGarden(npcId));
        play.finishQuest(player, SEEDS_OF_CHAOS);
        play.firstTalk(player, play.npc(npcId));
        play.firstTalk(player, inTheGarden(npcId));

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32190-02.html",
                        npcId + "-01.html",
                        npcId + "-01.html",
                        npcId + "-02.html",
                        npcId + "-02.html");
    }

    @Test
    void wayOut_shouldLeadBackForGood_andCloseTheGarden() {
        enterAndCompleteTheQuest();

        play.click(player, inTheGarden(MOTHER_NORNIL), "exit");

        verify(player).teleToLocation(BEFORE_MAO, OPEN_WORLD, 0);
        verify(stage.dungeon()).setDuration(5_000);
        verify(stage.dungeon()).setEmptyDestroyTime(0);
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> scopeOf(GARDEN).hasRun(player)))
                .isFalse();
        assertThat(play.pagesOf(player)).containsExactly("32190-02.html", "32239-03.html");
    }

    @Test
    void wayOut_shouldLeadToThePlaceOfTheLastEntry() {
        play.startQuest(player, SEEDS_OF_CHAOS, 15);
        play.click(player, MAO, "enter");
        stage.put(player, OPEN_WORLD);
        when(player.getLocation()).thenReturn(BESIDE_MAO);
        play.click(player, MAO, "enter");
        play.finishQuest(player, SEEDS_OF_CHAOS);

        play.click(player, inTheGarden(MOTHER_NORNIL), "exit");

        assertThat(stage.templatesOfTheRuns()).containsExactly(GARDEN);
        verify(player).teleToLocation(BESIDE_MAO, OPEN_WORLD, 0);
    }

    @Test
    void wayOut_shouldStayShut_beforeTheQuestIsCompleted() {
        play.startQuest(player, SEEDS_OF_CHAOS, 20);
        play.click(player, MAO, "enter");

        play.click(player, inTheGarden(MOTHER_NORNIL), "exit");

        assertNobodyWasLetOut();
    }

    @Test
    void wayOut_shouldStayShut_outsideTheGarden() {
        enterAndCompleteTheQuest();

        play.click(player, play.npc(MOTHER_NORNIL), "exit");

        assertNobodyWasLetOut();
    }

    private void assertNobodyWasLetOut() {
        verify(player, never()).teleToLocation(any(ILocational.class), eq(OPEN_WORLD), anyInt());
        verify(stage.dungeon(), never()).setDuration(anyInt());
        assertThat(play.pagesOf(player)).containsExactly("32190-02.html");
    }

    private void enterAndCompleteTheQuest() {
        play.startQuest(player, SEEDS_OF_CHAOS, 15);
        play.click(player, MAO, "enter");
        play.finishQuest(player, SEEDS_OF_CHAOS);
    }

    private Npc inTheGarden(int npcId) {
        return stage.bring(npcId, stage.dungeon().getId());
    }

    private static ReflectionScope<Object> scopeOf(int template) {
        return new Reflections().of(template, Object.class, Object::new);
    }
}
