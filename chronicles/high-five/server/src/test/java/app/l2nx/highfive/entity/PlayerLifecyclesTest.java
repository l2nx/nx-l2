/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerLifecyclesTest {
    private static final RuntimeException FAILURE = new IllegalStateException("broken slice");
    private static final ComponentKey<String> KEY = ComponentKey.of(String.class);

    private final Player player = WorldTestObjects.player(1);
    private final PlayerLifecycle failing = mock(PlayerLifecycle.class);
    private final PlayerLifecycle next = mock(PlayerLifecycle.class);
    private final PlayerLifecycles lifecycles = new PlayerLifecycles(List.of(failing, next));

    @Nested
    class Loaded {
        @Test
        void loaded_shouldFail_whenASliceFails() {
            doThrow(FAILURE).when(failing).loaded(player);

            assertThatThrownBy(() -> lifecycles.loaded(player)).isSameAs(FAILURE);
        }
    }

    @Nested
    class Entered {
        @Test
        void entered_shouldRunTheOtherSlices_whenOneFails() {
            doThrow(FAILURE).when(failing).entered(player);

            WorldLoopExtension.runInPass(() -> lifecycles.entered(player));

            verify(next).entered(player);
        }
    }

    @Nested
    class Leaving {
        @Test
        void leaving_shouldRunTheOtherSlicesAndKeepTheComponents_whenOneFails() {
            doThrow(FAILURE).when(failing).leaving(player);

            WorldLoopExtension.runInPass(() -> {
                KEY.attach(player, "state");
                lifecycles.entered(player);
                lifecycles.leaving(player);

                assertThat(KEY.get(player)).isEqualTo("state");
            });

            verify(next).leaving(player);
        }

        @Test
        void leaving_shouldRunOnce_whenThePlayerLeavesTwice() {
            WorldLoopExtension.runInPass(() -> {
                lifecycles.entered(player);
                lifecycles.leaving(player);
                lifecycles.leaving(player);
            });

            verify(next).leaving(player);
        }

        @Test
        void leaving_shouldDoNothing_whenThePlayerNeverEntered() {
            WorldLoopExtension.runInPass(() -> lifecycles.leaving(player));

            verify(next, never()).leaving(player);
        }
    }

    @Nested
    class Switching {
        @Test
        void switching_shouldCollectTheComponentsWithoutAttachingThem() {
            final ComponentKey.Attachment<String> built = KEY.with("class 1");
            when(next.switching(player, 1)).thenReturn(List.of(built));

            assertThat(lifecycles.switching(player, 1)).hasValue(List.of(built));
            assertThat(WorldLoopExtension.callInPass(() -> KEY.get(player))).isNull();
        }

        @Test
        void switching_shouldBeEmpty_whenASliceFails() {
            when(failing.switching(player, 1)).thenThrow(FAILURE);

            assertThat(lifecycles.switching(player, 1)).isEmpty();
        }
    }

    @Nested
    class ClassChanged {
        @Test
        void classChanged_shouldRunTheOtherSlices_whenOneFails() {
            doThrow(FAILURE).when(failing).classChanged(player);

            lifecycles.classChanged(player);

            verify(next).classChanged(player);
        }
    }
}
