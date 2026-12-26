/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.SSQHideoutOfTheDawn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.warden.DungeonStage;
import app.l2nx.highfive.world.movement.Movements;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SSQHideoutOfTheDawnTest {
    private static final int WOOD = 32593;
    private static final int JAINA = 32617;
    private static final int HIDEOUT = 113;
    private static final int ANOTHER_TEMPLATE = 112;
    private static final Location INSIDE = new Location(-23758, -8959, -5384);
    private static final Location OUTSIDE = new Location(147072, 23743, -1984);
    private static final String ENTER = "32593-01.html";
    private static final String LEAVE = "32617-02.html";

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private DungeonStage stage;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        stage = new DungeonStage();
        play = stage.play(new SSQHideoutOfTheDawn(new Reflections(), new Movements()));
        player = stage.player("Leona");
    }

    @AfterEach
    void close() {
        stage.close();
    }

    @Test
    void wood_shouldLetIn_withAPage() {
        play.click(player, WOOD, ENTER);

        assertThat(stage.templatesOfTheRuns()).containsExactly(HIDEOUT);
        verify(player).teleToLocation(INSIDE, stage.dungeon().getId(), 0);
        assertThat(play.pagesOf(player)).containsExactly(ENTER);
    }

    @Test
    void wood_shouldOpenHisPage_alsoToAPlayerWhoIsRefused() {
        play.click(player, WOOD, ENTER);
        when(stage.dungeon().getTemplateId()).thenReturn(ANOTHER_TEMPLATE);

        play.click(player, WOOD, ENTER);

        verify(player).teleToLocation(any(ILocational.class), anyInt(), anyInt());
        assertThat(play.pagesOf(player)).containsExactly(ENTER, ENTER);
    }

    @Test
    void firstClickOnJaina_shouldOpenHerPage() {
        play.firstTalk(player, jainaOfANewHideout());

        assertThat(play.pagesOf(player)).containsExactly(ENTER, "32617.html");
    }

    @ParameterizedTest
    @ValueSource(strings = {"32617-01.html", "32617-02a.html"})
    void jaina_shouldAsk_beforeSheLetsOut(String page) {
        play.click(player, jainaOfANewHideout(), page);

        assertThat(play.pagesOf(player)).containsExactly(ENTER, page);
        verify(player, never()).teleToLocation(any(ILocational.class), anyBoolean());
    }

    @Test
    void jaina_shouldLetOut_andThePlayerMayComeBackIntoTheSameHideout() {
        play.click(player, jainaOfANewHideout(), LEAVE);

        verify(player).teleToLocation(OUTSIDE, true);
        assertThat(play.pagesOf(player)).containsExactly(ENTER, LEAVE);

        stage.put(player, 0);
        play.click(player, WOOD, ENTER);
        assertThat(stage.templatesOfTheRuns()).containsExactly(HIDEOUT);
        verify(player, times(2)).teleToLocation(INSIDE, stage.dungeon().getId(), 0);
    }

    private Npc jainaOfANewHideout() {
        play.click(player, WOOD, ENTER);
        return stage.bring(JAINA, stage.dungeon().getId());
    }
}
