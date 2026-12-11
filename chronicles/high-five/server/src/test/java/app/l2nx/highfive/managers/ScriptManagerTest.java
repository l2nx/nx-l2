/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptManagerTest {
    private final ScriptManager manager = new ScriptManager();

    private static Quest quest(String name) {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn(name);
        return quest;
    }

    @Nested
    class GetScripts {
        @Test
        void getScripts_shouldReturnACopy_whenTheScriptsAreUnloadedAfterwards() {
            final Quest script = quest("Script");

            final Map<String, Quest> actual = WorldLoopExtension.callInPass(() -> {
                manager.addScript(script);
                final Map<String, Quest> scripts = manager.getScripts();
                manager.unloadAllScripts();
                return scripts;
            });

            assertThat(actual).containsValue(script);
        }

        @Test
        void getScripts_shouldBeReadOnly() {
            final Quest script = quest("Script");

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getScripts().put("Script", script)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class AddQuest {
        @Test
        void addQuest_shouldKeepTheNewQuest_whenTheReplacedOneUnloads() {
            final Quest replaced = quest("Q1");
            final Quest replacement = quest("Q1");
            doAnswer(_ -> manager.removeScript(replaced)).when(replaced).unload();

            final Quest actual = WorldLoopExtension.callInPass(() -> {
                manager.addQuest(replaced);
                manager.addQuest(replacement);
                return manager.getScript("Q1");
            });

            assertThat(actual).isSameAs(replacement);
        }
    }

    @Nested
    class UnloadAllScripts {
        @Test
        void unloadAllScripts_shouldSkipAQuest_whenAnEarlierUnloadRemovedIt() {
            final Quest first = quest("Q1");
            final Quest second = quest("Q2");
            doAnswer(_ -> manager.removeScript(second)).when(first).unload(false);

            WorldLoopExtension.runInPass(() -> {
                manager.addQuest(first);
                manager.addQuest(second);
                manager.unloadAllScripts();
            });

            verify(first).unload(false);
            verify(second, never()).unload(false);
        }
    }

    @Nested
    class Save {
        @Test
        void save_shouldSkipAQuest_whenAnEarlierSaveRemovedIt() {
            final Quest first = quest("Q1");
            final Quest second = quest("Q2");
            doAnswer(_ -> manager.removeScript(second)).when(first).onSave();

            WorldLoopExtension.runInPass(() -> {
                manager.addQuest(first);
                manager.addQuest(second);
                manager.save();
            });

            verify(first).onSave();
            verify(second, never()).onSave();
        }
    }

    @Nested
    class ForEachScript {
        @Test
        void forEachScript_shouldSkipAScript_whenAnEarlierOneRemovedIt() {
            final Quest first = mock(FirstScript.class);
            final Quest second = mock(SecondScript.class);
            when(second.getName()).thenReturn(second.getClass().getSimpleName());
            final List<Quest> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                manager.addScript(first);
                manager.addScript(second);
                manager.forEachScript(script -> {
                    actual.add(script);
                    manager.removeScript(second);
                });
            });

            assertThat(actual).containsExactly(first);
        }
    }

    // A script registers under its class name, so two scripts need two classes.
    abstract static class FirstScript extends Quest {
        FirstScript() {
            super(-1);
        }
    }

    abstract static class SecondScript extends Quest {
        SecondScript() {
            super(-1);
        }
    }
}
