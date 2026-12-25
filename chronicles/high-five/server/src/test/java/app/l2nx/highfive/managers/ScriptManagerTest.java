/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.handler.IHandler;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.handler.VoicedCommandHandler;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import app.l2nx.highfive.mechanics.script.Script;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.script.GlobalVariablesManager;
import app.l2nx.highfive.script.repository.GlobalVariableRepository;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptManagerTest {
    private static final EventType EVENT = EventType.ON_DAILY_RESET;

    private final ScriptManager manager = new ScriptManager();
    private final ScriptEngine engine = mock(ScriptEngine.class);
    private MockedStatic<ScriptManager> scriptManager;
    private MockedStatic<ScriptEngine> scriptEngine;
    private Runnable scriptList = () -> {};

    @BeforeEach
    void setUp() {
        scriptManager = mockStatic(ScriptManager.class);
        scriptManager.when(ScriptManager::getInstance).thenReturn(manager);
        scriptEngine = mockStatic(ScriptEngine.class);
        scriptEngine.when(ScriptEngine::getInstance).thenReturn(engine);
        doAnswer(_ -> {
                    scriptList.run();
                    return null;
                })
                .when(engine)
                .executeScriptList();
        Spawning.npc = null;
        Spawning.swallowing = false;
        Scheduling.ran = false;
        Scheduling.swallowing = false;
        Early.sawLate = false;
        Handling.registry = mock(IHandler.class);
    }

    @AfterEach
    void tearDown() {
        try {
            WorldLoopExtension.runInPass(() -> manager.forEachScript(script -> {
                script.cancelAllQuestTimers();
                script.getListeners().forEach(AbstractEventListener::unregisterMe);
            }));
        } finally {
            scriptEngine.close();
            scriptManager.close();
        }
    }

    private void loadAll(Runnable list) {
        loadAll(list, _ -> {});
    }

    private void loadAll(Runnable list, Consumer<Map<String, String>> newScripts) {
        scriptList = list;
        WorldLoopExtension.runInPass(() -> manager.loadAllScripts(newScripts));
    }

    private static List<Object> globalListenerOwners() {
        final List<Object> owners = new ArrayList<>();
        for (AbstractEventListener listener : Containers.Global().getListeners(EVENT)) {
            owners.add(listener.getOwner());
        }
        return owners;
    }

    private static Quest quest(String name) {
        final Quest quest = mock(Quest.class);
        when(quest.getName()).thenReturn(name);
        return quest;
    }

    @Nested
    class LoadAllScripts {
        @Test
        void loadAllScripts_shouldRegisterNothing_whenAScriptFails() {
            final Staged[] staged = new Staged[1];

            final Throwable thrown = catchThrowable(() -> loadAll(() -> {
                staged[0] = new Staged();
                throw new IllegalStateException("broken script");
            }));
            final List<Object> owners = WorldLoopExtension.callInPass(ScriptManagerTest::globalListenerOwners);
            final List<Object> loaded = WorldLoopExtension.callInPass(() -> List.of(
                    manager.getScripts().keySet(),
                    staged[0].getQuestTimers().stream().anyMatch(QuestTimer::isActive)));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("broken script");
            assertThat(owners).isEmpty();
            assertThat(loaded).containsExactly(Set.of(), false);
        }

        @Test
        void loadAllScripts_shouldFailAndSpawnNothing_whenAScriptSpawnsWhileStaged() {
            final Npc npc = mock(Npc.class);
            when(npc.spawnMe()).thenCallRealMethod();
            Spawning.npc = npc;

            final Throwable thrown = catchThrowable(() -> loadAll(Spawning::new));
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
            verify(npc, never()).onSpawn();
            assertThat(actual).isEmpty();
        }

        @Test
        void loadAllScripts_shouldFailAndLeaveNoTask_whenAScriptSchedulesWhileStaged() {
            final Throwable thrown = catchThrowable(() -> loadAll(Scheduling::new));
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
            assertThat(Scheduling.ran).isFalse();
            assertThat(actual).isEmpty();
        }

        @Test
        void loadAllScripts_shouldFail_whenAScriptSwallowsTheRefusedSpawn() {
            final Npc npc = mock(Npc.class);
            when(npc.spawnMe()).thenCallRealMethod();
            Spawning.npc = npc;
            Spawning.swallowing = true;

            final Throwable thrown = catchThrowable(() -> loadAll(Spawning::new));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
        }

        @ParameterizedTest
        @MethodSource("swallowingScripts")
        void loadAllScripts_shouldFail_whenAScriptSwallowsTheRefusal(Runnable script) {
            Scheduling.swallowing = true;
            WorldLoopExtension.runInPass(() -> new GlobalVariablesManager(
                    mock(GlobalVariableRepository.class), mock(JdbcAggregateOperations.class)));

            final Throwable thrown = catchThrowable(() -> loadAll(script));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
        }

        static Stream<Named<Runnable>> swallowingScripts() {
            return Stream.of(
                    Named.of("schedule", Scheduling::new),
                    Named.of("handler registration", RegisteringDirectly::new),
                    Named.of("global variable write", WritingVariable::new));
        }

        @Test
        void loadAllScripts_shouldActivateTheRestAndNameEveryFailure_whenActivationsFail() {
            final Throwable thrown = catchThrowable(() -> loadAll(() -> {
                new FailingActivation();
                new Staged();
                new Early();
                new AlsoFailingActivation();
            }));

            assertThat(thrown)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageEndingWith("FailingActivation, AlsoFailingActivation");
            assertThat(Early.sawLate).isTrue();
        }

        @Test
        void loadAllScripts_shouldNotRegisterTheHandler_whenAStagedScriptFails() {
            catchThrowable(() -> loadAll(() -> {
                new Handling();
                throw new IllegalStateException("broken script");
            }));

            verify(Handling.registry, never()).registerHandler(Handling.handler);
        }

        @Test
        void loadAllScripts_shouldRegisterTheHandlerOfAScript() {
            loadAll(Handling::new);

            verify(Handling.registry).registerHandler(Handling.handler);
        }

        @Test
        void loadAllScripts_shouldGiveTheNamesOfTheOldScripts_beforeOneOfThemActivates() {
            final Map<String, String> names = new HashMap<>();
            final boolean[] activated = new boolean[1];

            loadAll(
                    () -> {
                        new Early();
                        new Staged();
                    },
                    oldNames -> {
                        names.putAll(oldNames);
                        activated[0] = Early.sawLate;
                    });

            assertThat(names).isEqualTo(Map.of("Early", Early.class.getName(), "Staged", Staged.class.getName()));
            assertThat(activated[0]).isFalse();
        }

        @Test
        void loadAllScripts_shouldRegisterEveryScript_beforeAnyActivates() {
            loadAll(() -> {
                new Early();
                new Staged();
            });

            assertThat(Early.sawLate).isTrue();
        }
    }

    @Nested
    class GetScripts {
        @Test
        void getScripts_shouldReturnACopy_whenScriptsLoadAfterwards() {
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            loadAll(Live::new);

            assertThat(actual).isEmpty();
        }

        @Test
        void getScripts_shouldBeReadOnly() {
            final Quest script = quest("Script");

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getScripts().put("Script", script)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    static class Live extends Script {
        Live() {
            registerRunnable(() -> {}, EVENT, ListenerRegisterType.GLOBAL);
        }
    }

    static class Staged extends Script {
        Staged() {
            registerRunnable(() -> {}, EVENT, ListenerRegisterType.GLOBAL);
            startQuestTimer("staged", 60_000, null, null);
        }
    }

    static class Spawning extends Script {
        static Npc npc;
        static boolean swallowing;

        Spawning() {
            try {
                npc.spawnMe();
            } catch (IllegalStateException e) {
                if (!swallowing) {
                    throw e;
                }
            }
        }
    }

    static class Scheduling extends Script {
        static boolean ran;
        static boolean swallowing;

        Scheduling() {
            try {
                WorldPartition.loop().schedule(() -> ran = true, 1, TimeUnit.SECONDS);
            } catch (IllegalStateException e) {
                if (!swallowing) {
                    throw e;
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    static class Handling extends Script {
        static IHandler<IVoicedCommandHandler, String> registry;
        static final IVoicedCommandHandler handler = mock(IVoicedCommandHandler.class);

        Handling() {
            addHandler(registry, handler);
        }
    }

    static class RegisteringDirectly extends Script {
        RegisteringDirectly() {
            try {
                final IVoicedCommandHandler handler = mock(IVoicedCommandHandler.class);
                when(handler.getCommandList()).thenReturn(new String[] {"staged"});
                VoicedCommandHandler.getInstance().registerHandler(handler);
            } catch (IllegalStateException e) {
            }
        }
    }

    static class WritingVariable extends Script {
        WritingVariable() {
            try {
                GlobalVariablesManager.getInstance().set("staged", 1);
            } catch (IllegalStateException e) {
            }
        }
    }

    static class FailingActivation extends Script {
        @Override
        public void onActivate() {
            throw new IllegalStateException("broken activation");
        }
    }

    static class AlsoFailingActivation extends FailingActivation {}

    static class Early extends Script {
        static boolean sawLate;

        @Override
        public void onActivate() {
            sawLate = Containers.Global().hasListener(EVENT);
        }
    }
}
