/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestTest {
    @Nested
    class CancelQuestTimers {
        @Test
        void cancelQuestTimers_shouldCancelEveryTimerOfTheName() {
            final Npc first = mock(Npc.class);
            final Npc second = mock(Npc.class);

            final List<Boolean> actual = callOnQuest(quest -> {
                quest.startQuestTimer("a", 60_000, first, null);
                quest.startQuestTimer("a", 60_000, second, null);
                quest.startQuestTimer("b", 60_000, null, null);
                quest.cancelQuestTimers("a");
                return List.of(
                        quest.getQuestTimer("a", first, null) == null,
                        quest.getQuestTimer("a", second, null) == null,
                        quest.getQuestTimer("b", null, null) == null);
            });

            assertThat(actual).containsExactly(true, true, false);
        }
    }

    @Nested
    class CancelAllQuestTimers {
        @Test
        void cancelAllQuestTimers_shouldCancelEveryTimer() {
            final List<Boolean> actual = callOnQuest(quest -> {
                quest.startQuestTimer("a", 60_000, null, null);
                quest.startQuestTimer("b", 60_000, null, null, true);
                final List<QuestTimer> started = quest.getQuestTimers();
                quest.cancelAllQuestTimers();
                return List.of(
                        started.get(0).isActive(),
                        started.get(1).isActive(),
                        quest.getQuestTimers().isEmpty());
            });

            assertThat(actual).containsExactly(false, false, true);
        }
    }

    @Nested
    class GetListeners {
        @Test
        void getListeners_shouldReturnACopy_whenAListenerIsAddedAfterwards() {
            final List<AbstractEventListener> actual = callOnQuest(quest -> {
                quest.registerRunnable(() -> {}, EventType.ON_DAILY_RESET, ListenerRegisterType.GLOBAL);
                final List<AbstractEventListener> listeners = quest.getListeners();
                quest.registerRunnable(() -> {}, EventType.ON_DAILY_RESET, ListenerRegisterType.GLOBAL);
                return listeners;
            });

            assertThat(actual).hasSize(1);
        }
    }

    // A quest registers itself with the script manager on construction, so the manager is a mock here.
    private static <T> T callOnQuest(Function<Quest, T> body) {
        try (MockedStatic<ScriptManager> scriptManager = mockStatic(ScriptManager.class)) {
            scriptManager.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            return WorldLoopExtension.callInPass(() -> {
                final Quest quest = new Quest(-1);
                quest.register();
                try {
                    return body.apply(quest);
                } finally {
                    quest.cancelAllQuestTimers();
                    quest.getListeners().forEach(AbstractEventListener::unregisterMe);
                }
            });
        }
    }
}
