/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.events;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.FunctionEventListener;
import app.l2nx.highfive.mechanics.events.returns.AbstractEventReturn;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ListenersContainerTest {
    private static final IBaseEvent SOMETHING = new OnNpcSpawn(null);

    @Nested
    class Dispatch {
        @Test
        void notifyEvent_shouldCallHigherPriorityFirst_andKeepRegistrationOrder_whenPrioritiesTie() {
            final List<String> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                container.addListener(listener(container, 0, () -> actual.add("low-first")));
                container.addListener(listener(container, 5, () -> actual.add("high")));
                container.addListener(listener(container, 0, () -> actual.add("low-second")));
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
            });

            assertThat(actual).containsExactly("high", "low-first", "low-second");
        }

        @Test
        void notifyEvent_shouldReachEveryListener_whenOneUnregistersItselfWhileNotified() {
            final List<String> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                final AtomicReference<AbstractEventListener> once = new AtomicReference<>();
                once.set(container.addListener(listener(container, 0, () -> {
                    actual.add("once");
                    once.get().unregisterMe();
                })));
                container.addListener(listener(container, 0, () -> actual.add("always")));
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
            });

            assertThat(actual).containsExactly("once", "always", "always");
        }
    }

    @Nested
    class Abort {
        /** An answer that takes the place of an earlier one ends the round as well. */
        @ParameterizedTest(name = "the first answers {0}, the second aborts and overrides {1}: {2}")
        @CsvSource({"abort, false, first", "go on, false, first second", "go on, true, first second"})
        void notifyEvent_shouldAskNobodyAfterTheListenerThatAborts(String answer, boolean overrides, String asked) {
            final List<String> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                container.addListener(answering(container, () -> {
                    actual.add("first");
                    return new TerminateReturn(false, false, answer.equals("abort"));
                }));
                container.addListener(answering(container, () -> {
                    actual.add("second");
                    return new TerminateReturn(false, overrides, true);
                }));
                container.addListener(answering(container, () -> {
                    actual.add("third");
                    return null;
                }));
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container, TerminateReturn.class);
            });

            assertThat(String.join(" ", actual)).isEqualTo(asked);
        }

        private static AbstractEventListener answering(ListenersContainer container, Supplier<TerminateReturn> answer) {
            return new FunctionEventListener(
                    container, EventType.ON_NPC_SPAWN, (OnNpcSpawn _) -> answer.get(), container);
        }
    }

    @Nested
    class GetListeners {
        @Test
        void getListeners_shouldReturnReadOnlySnapshot() {

            final List<AbstractEventListener> actual = WorldLoopExtension.callInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                container.addListener(listener(container, 0, null));
                final List<AbstractEventListener> listeners = container.getListeners(EventType.ON_NPC_SPAWN);
                container.addListener(listener(container, 0, null));
                return listeners;
            });

            assertThat(actual).hasSize(1);
            assertThatThrownBy(() -> actual.clear()).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class RemoveListener {
        @Test
        void removeListener_shouldLeaveTheOthersRegistered_whenTheListenerWasRemovedBefore() {
            final List<AbstractEventListener> actual = WorldLoopExtension.callInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                final AbstractEventListener removed = container.addListener(listener(container, 0, null));
                removed.unregisterMe();
                removed.unregisterMe();
                container.addListener(listener(container, 0, null));
                removed.unregisterMe();
                return container.getListeners(EventType.ON_NPC_SPAWN);
            });

            assertThat(actual).hasSize(1);
        }
    }

    private static AbstractEventListener listener(ListenersContainer container, int priority, Runnable onEvent) {
        return new AbstractEventListener(container, EventType.ON_NPC_SPAWN, null, priority) {
            @Override
            public <R extends AbstractEventReturn> R executeEvent(IBaseEvent event, Class<R> returnBackClass) {
                if (onEvent != null) {
                    onEvent.run();
                }

                return null;
            }
        };
    }
}
