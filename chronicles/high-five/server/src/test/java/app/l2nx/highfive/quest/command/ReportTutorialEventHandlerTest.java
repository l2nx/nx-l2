/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.quest.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.TutorialEventReported;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReportTutorialEventHandlerTest {
    private final Player player = mock(Player.class);
    private final ReportTutorialEventHandler handler = new ReportTutorialEventHandler();

    /** The client names the number, so the scripts hear of any. */
    @ParameterizedTest
    @ValueSource(ints = {1, 1_048_576, 7})
    void handle_shouldTellTheScriptsWhatTheClientReports(int number) {
        try (MockedStatic<DomainEvents> facts = mockStatic(DomainEvents.class)) {
            WorldLoopExtension.runInPass(() -> handler.handle(player, new ReportTutorialEvent(number)));

            facts.verify(() -> DomainEvents.publish(new TutorialEventReported(player, number)));
        }
    }
}
