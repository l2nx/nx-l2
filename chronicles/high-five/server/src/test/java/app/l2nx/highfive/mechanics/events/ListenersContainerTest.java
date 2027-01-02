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

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ListenersContainerTest {
    private static final IBaseEvent SOMETHING = new OnNpcSpawn(null);

    @Nested
    class Dispatch {
        @Test
        void notifyEvent_shouldReachTheListenersInTheOrderTheyCame() {
            final List<String> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                container.addListener(listener(container, () -> actual.add("first")));
                container.addListener(listener(container, () -> actual.add("second")));
                container.addListener(listener(container, () -> actual.add("third")));
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
            });

            assertThat(actual).containsExactly("first", "second", "third");
        }

        @Test
        void notifyEvent_shouldReachEveryListener_whenOneUnregistersItselfWhileNotified() {
            final List<String> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                final AtomicReference<AbstractEventListener> once = new AtomicReference<>();
                once.set(container.addListener(listener(container, () -> {
                    actual.add("once");
                    once.get().unregisterMe();
                })));
                container.addListener(listener(container, () -> actual.add("always")));
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
                EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
            });

            assertThat(actual).containsExactly("once", "always", "always");
        }
    }

    @Nested
    class Answer {
        @Test
        void notifyEvent_shouldReturnTheFirstAnswerThatIsGiven_andStillAskTheOthers() {
            final TerminateReturn expected = new TerminateReturn(false);
            final List<String> asked = new ArrayList<>();

            final TerminateReturn actual = WorldLoopExtension.callInPass(() -> {
                final ListenersContainer container = new ListenersContainer();
                container.addListener(answering(container, () -> {
                    asked.add("gives none");
                    return null;
                }));
                container.addListener(answering(container, () -> {
                    asked.add("goes on");
                    return expected;
                }));
                container.addListener(answering(container, () -> {
                    asked.add("ends it");
                    return new TerminateReturn(true);
                }));
                return EventDispatcher.getInstance().notifyEvent(SOMETHING, container);
            });

            assertThat(actual).isSameAs(expected);
            assertThat(asked).containsExactly("gives none", "goes on", "ends it");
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
                container.addListener(listener(container, null));
                final List<AbstractEventListener> listeners = container.getListeners(EventType.ON_NPC_SPAWN);
                container.addListener(listener(container, null));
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
                final AbstractEventListener removed = container.addListener(listener(container, null));
                removed.unregisterMe();
                removed.unregisterMe();
                container.addListener(listener(container, null));
                removed.unregisterMe();
                return container.getListeners(EventType.ON_NPC_SPAWN);
            });

            assertThat(actual).hasSize(1);
        }
    }

    private static AbstractEventListener listener(ListenersContainer container, Runnable onEvent) {
        return new AbstractEventListener(container, EventType.ON_NPC_SPAWN, null) {
            @Override
            public TerminateReturn executeEvent(IBaseEvent event) {
                if (onEvent != null) {
                    onEvent.run();
                }

                return null;
            }
        };
    }
}
