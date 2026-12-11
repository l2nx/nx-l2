/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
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
import app.l2nx.highfive.repository.world.GlobalVariableRepository;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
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
import org.mockito.InOrder;
import org.mockito.MockedStatic;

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
        Flaky.failing = false;
        Spawning.npc = null;
        Spawning.swallowing = false;
        Scheduling.ran = false;
        Scheduling.swallowing = false;
        Early.sawLate = false;
        FailingActivation.saved = false;
        Handling.registry = mock(IHandler.class);
    }

    @AfterEach
    void tearDown() {
        try {
            WorldLoopExtension.runInPass(manager::unloadAllScripts);
        } finally {
            scriptEngine.close();
            scriptManager.close();
        }
    }

    private void loadAll(Runnable list) {
        scriptList = list;
        WorldLoopExtension.runInPass(manager::reloadAllScripts);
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
    class ReloadAllScripts {
        @Test
        void reloadAllScripts_shouldKeepTheLiveSet_whenAStagedScriptFails() {
            loadAll(Live::new);
            final Staged[] staged = new Staged[1];

            final Throwable thrown = catchThrowable(() -> loadAll(() -> {
                staged[0] = new Staged();
                throw new IllegalStateException("broken script");
            }));
            final List<Object> owners = WorldLoopExtension.callInPass(ScriptManagerTest::globalListenerOwners);
            final List<Object> live = WorldLoopExtension.callInPass(() -> List.of(
                    manager.getScripts().keySet(),
                    staged[0].getQuestTimers().stream().anyMatch(QuestTimer::isActive)));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("broken script");
            assertThat(owners).hasSize(1).first().isInstanceOf(Live.class);
            assertThat(live).containsExactly(Set.of("Live"), false);
        }

        @Test
        void reloadAllScripts_shouldSwapTheSets_whenEveryScriptLoads() {
            loadAll(Live::new);

            loadAll(Staged::new);
            final List<Object> owners = WorldLoopExtension.callInPass(ScriptManagerTest::globalListenerOwners);
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            assertThat(owners).hasSize(1).first().isInstanceOf(Staged.class);
            assertThat(actual).containsOnlyKeys("Staged");
        }

        @Test
        void reloadAllScripts_shouldFailAndSpawnNothing_whenAScriptSpawnsWhileStaged() {
            loadAll(Live::new);
            final Npc npc = mock(Npc.class);
            when(npc.spawnMe()).thenCallRealMethod();
            Spawning.npc = npc;

            final Throwable thrown = catchThrowable(() -> loadAll(Spawning::new));
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
            verify(npc, never()).onSpawn();
            assertThat(actual).containsOnlyKeys("Live");
        }

        @Test
        void reloadAllScripts_shouldFailAndLeaveNoTask_whenAScriptSchedulesWhileStaged() {
            loadAll(Live::new);

            final Throwable thrown = catchThrowable(() -> loadAll(Scheduling::new));
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            final Map<String, Quest> actual = WorldLoopExtension.callInPass(manager::getScripts);

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
            assertThat(Scheduling.ran).isFalse();
            assertThat(actual).containsOnlyKeys("Live");
        }

        @Test
        void reloadAllScripts_shouldFail_whenAScriptSwallowsTheRefusedSpawn() {
            final Npc npc = mock(Npc.class);
            when(npc.spawnMe()).thenCallRealMethod();
            Spawning.npc = npc;
            Spawning.swallowing = true;

            final Throwable thrown = catchThrowable(() -> loadAll(Spawning::new));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
        }

        @ParameterizedTest
        @MethodSource("swallowingScripts")
        void reloadAllScripts_shouldFail_whenAScriptSwallowsTheRefusal(Runnable script) {
            Scheduling.swallowing = true;
            WorldLoopExtension.runInPass(() -> new GlobalVariablesManager(mock(GlobalVariableRepository.class)));

            final Throwable thrown = catchThrowable(() -> loadAll(script));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("onActivate");
        }

        static Stream<Named<Runnable>> swallowingScripts() {
            return Stream.of(
                    Named.of("schedule", Scheduling::new),
                    Named.of("handler registration", RegisteringDirectly::new),
                    Named.of("global variable write", WritingVariable::new),
                    Named.of("unmarked global variable write", WritingRestoredVariable::new));
        }

        @Test
        void reloadAllScripts_shouldFailAndLoadNothing_whenAScriptLoadsScriptsWhileStaged() {
            final Throwable thrown = catchThrowable(() -> loadAll(() -> manager.load(Live::new)));
            final Quest actual = WorldLoopExtension.callInPass(() -> manager.getScript("Live"));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("A script load");
            assertThat(actual).isNull();
        }

        @Test
        void reloadAllScripts_shouldNameTheScript_whenItsActivationFails() {
            final Throwable thrown = catchThrowable(() -> loadAll(FailingActivation::new));

            assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("FailingActivation");
        }

        @Test
        void reloadAllScripts_shouldNotSaveTheScript_whenItsActivationFails() {
            catchThrowable(() -> loadAll(FailingActivation::new));

            assertThat(FailingActivation.saved).isFalse();
        }

        @Test
        void reloadAllScripts_shouldNotRegisterTheHandler_whenAStagedScriptFails() {
            catchThrowable(() -> loadAll(() -> {
                new Handling();
                throw new IllegalStateException("broken script");
            }));

            verify(Handling.registry, never()).registerHandler(Handling.handler);
        }

        @Test
        void reloadAllScripts_shouldRemoveTheReplacedHandler_beforeTheNewOneRegisters() {
            loadAll(Handling::new);

            loadAll(Handling::new);

            final InOrder order = inOrder(Handling.registry);
            order.verify(Handling.registry).registerHandler(Handling.handler);
            order.verify(Handling.registry).removeHandler(Handling.handler);
            order.verify(Handling.registry).registerHandler(Handling.handler);
        }

        @Test
        void reloadAllScripts_shouldRegisterEveryScript_beforeAnyActivates() {
            loadAll(() -> {
                new Early();
                new Staged();
            });

            assertThat(Early.sawLate).isTrue();
        }

        @Test
        void reloadAllScripts_shouldSkipAQuest_whenAnEarlierUnloadRemovedIt() {
            final Quest first = quest("Q1");
            final Quest second = quest("Q2");
            doAnswer(_ -> manager.removeScript(second)).when(first).unload(false);
            loadAll(() -> {
                manager.addQuest(first);
                manager.addQuest(second);
            });

            loadAll(() -> {});

            verify(first).unload(false);
            verify(second, never()).unload(false);
        }
    }

    @Nested
    class Reload {
        @Test
        void reload_shouldKeepTheLiveQuest_whenItsNewInstanceFails() {
            loadAll(Flaky::new);
            final Quest live = WorldLoopExtension.callInPass(() -> manager.getScript("Flaky"));
            Flaky.failing = true;

            final Throwable thrown = catchThrowable(() -> WorldLoopExtension.runInPass(() -> manager.reload("Flaky")));
            final Quest actual = WorldLoopExtension.callInPass(() -> manager.getScript("Flaky"));
            final List<Object> owners = WorldLoopExtension.callInPass(ScriptManagerTest::globalListenerOwners);

            assertThat(thrown).isInstanceOf(IllegalStateException.class);
            assertThat(actual).isSameAs(live);
            assertThat(owners).containsExactly(live);
        }

        @Test
        void reload_shouldReplaceTheLiveQuest_whenItsNewInstanceLoads() {
            loadAll(Flaky::new);
            final Quest live = WorldLoopExtension.callInPass(() -> manager.getScript("Flaky"));

            WorldLoopExtension.runInPass(() -> manager.reload("Flaky"));
            final Quest actual = WorldLoopExtension.callInPass(() -> manager.getScript("Flaky"));
            final List<Object> owners = WorldLoopExtension.callInPass(ScriptManagerTest::globalListenerOwners);

            assertThat(actual).isNotSameAs(live).isInstanceOf(Flaky.class);
            assertThat(owners).containsExactly(actual);
        }
    }

    @Nested
    class GetScripts {
        @Test
        void getScripts_shouldReturnACopy_whenTheScriptsAreUnloadedAfterwards() {
            loadAll(Live::new);

            final Map<String, Quest> actual = WorldLoopExtension.callInPass(() -> {
                final Map<String, Quest> scripts = manager.getScripts();
                manager.unloadAllScripts();
                return scripts;
            });

            assertThat(actual).containsOnlyKeys("Live");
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
    class Save {
        @Test
        void save_shouldSkipAQuest_whenAnEarlierSaveRemovedIt() {
            final Quest first = quest("Q1");
            final Quest second = quest("Q2");
            doAnswer(_ -> manager.removeScript(second)).when(first).onSave();
            loadAll(() -> {
                manager.addQuest(first);
                manager.addQuest(second);
            });

            WorldLoopExtension.runInPass(manager::save);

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
            loadAll(() -> {
                manager.addScript(first);
                manager.addScript(second);
            });
            final List<Quest> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> manager.forEachScript(script -> {
                actual.add(script);
                manager.removeScript(second);
            }));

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

    public static class Flaky extends Script {
        static boolean failing;

        public Flaky() {
            registerRunnable(() -> {}, EVENT, ListenerRegisterType.GLOBAL);
            if (failing) {
                throw new IllegalStateException("broken quest");
            }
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

    static class WritingRestoredVariable extends Script {
        WritingRestoredVariable() {
            try {
                GlobalVariablesManager.getInstance().set("staged", "1", true);
            } catch (IllegalStateException e) {
            }
        }
    }

    static class FailingActivation extends Script {
        static boolean saved;

        @Override
        public void onActivate() {
            throw new IllegalStateException("broken activation");
        }

        @Override
        public void onSave() {
            saved = true;
        }
    }

    static class Early extends Script {
        static boolean sawLate;

        @Override
        public void onActivate() {
            sawLate = Containers.Global().hasListener(EVENT);
        }
    }
}
