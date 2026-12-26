/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.Sirra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reflections;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class SirraTest {
    private static final int SIRRA = 32_762;
    private static final int RUN = 300_001;

    private final InstanceManager manager = mock(InstanceManager.class);
    private MockedStatic<InstanceManager> instances;
    private ScriptPlay play;
    private Player player;
    private Npc sirra;

    @BeforeEach
    void setUp() {
        instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        play = new ScriptPlay(new Sirra(new Reflections()));
        player = play.player();
        sirra = play.npc(SIRRA);
    }

    @AfterEach
    void tearDown() {
        play.close();
        instances.close();
    }

    @ParameterizedTest(name = "template {0}, status {1}")
    @CsvSource({
        "139, 0, 32762-easy.html",
        "139, 1, 32762-easyfight.html",
        "139, 4, 32762-easyfight.html",
        "144, 0, 32762-hard.html",
        "144, 1, 32762-hardfight.html",
        "144, 4, 32762-hardfight.html",
        "137, 0, 32762.html",
        "137, 1, 32762.html"
    })
    void firstTalk_shouldSpeakByTheDifficulty_andByWhetherTheBattleHasBegun(int template, int status, String page) {
        final Instance reflection = mock(Instance.class);
        when(reflection.getTemplateId()).thenReturn(template);
        final InstanceWorld run = mock(InstanceWorld.class);
        when(run.getStatus()).thenReturn(status);
        when(manager.getInstance(RUN)).thenReturn(reflection);
        when(manager.getWorld(RUN)).thenReturn(run);
        when(sirra.getInstanceId()).thenReturn(RUN);

        play.firstTalk(player, sirra);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void firstTalk_shouldOpenHerCommonPage_whenSheIsInNoReflection() {
        play.firstTalk(player, sirra);

        assertThat(play.pagesOf(player)).containsExactly("32762.html");
    }
}
