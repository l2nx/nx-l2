/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ScriptRegistration;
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
class AdminShowQuestsTest {
    private static final String ERRAND = "Q00003_Errand";

    private ScriptPlay play;
    private Player master;
    private Player target;

    private record Errand(Quests quests, String name) implements Script {
        @Override
        public void register(ScriptRegistration on) {
            quests.define(on, 3);
        }
    }

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Errand(new Quests(), ERRAND));
        master = play.player();
        target = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void order(String command) {
        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer("Target")).thenReturn(target);
            WorldLoopExtension.runInPass(() -> new AdminShowQuests().onCommand(command, master));
        }
    }

    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(() -> QuestLog.isCompleted(target, ERRAND));
    }

    @Test
    void createAndComplete_shouldLeaveTheQuestDone() {
        order("admin_setcharquest Target 3 state CC");

        assertThat(isCompleted()).isTrue();
    }

    /** Without the last word the quest is done for good. */
    @ParameterizedTest(name = "state COMPLETED{0}")
    @CsvSource({"'', true", "' 0', true", "' 1', false"})
    void completed_shouldEndTheQuest_whichStaysDoneUnlessItIsRepeatable(String repeatable, boolean done) {
        play.startQuest(target, ERRAND, 2);

        order("admin_setcharquest Target " + ERRAND + " state COMPLETED" + repeatable);

        assertThat(isCompleted()).isEqualTo(done);
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> QuestLog.has(target, ERRAND)))
                .isEqualTo(done);
    }
}
