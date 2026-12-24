/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Arrays;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ComponentKeyTest {
    // Of one type, so of one mark: each has to answer for itself all the same.
    private static final ComponentKey<String> NAME = ComponentKey.of(String.class);
    private static final ComponentKey<String> OTHER_NAME = ComponentKey.of(String.class);
    private static final ComponentKey<Integer> COUNT = ComponentKey.of(Integer.class);

    private final WorldObject object = WorldTestObjects.player(1);

    private Iterable<Object> components() {
        return Arrays.asList(NAME.get(object), OTHER_NAME.get(object), COUNT.get(object));
    }

    @Nested
    class Require {
        @Test
        void require_shouldGiveTheComponent_orNameWhatIsMissingAndWhere() {
            WorldLoopExtension.runInPass(() -> {
                NAME.attach(object, "first");

                assertThat(NAME.require(object)).isEqualTo("first");
                assertThatThrownBy(() -> COUNT.require(object))
                        .isInstanceOf(IllegalStateException.class)
                        .hasMessage(object + " has no Integer");
            });
        }
    }

    @Nested
    class Get {
        @Test
        void get_shouldFindTheComponentOfItsOwnKeyOnly() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(components()).containsOnlyNulls();

                NAME.attach(object, "first");
                COUNT.attach(object, 7);

                assertThat(components()).containsExactly("first", null, 7);
            });
        }
    }

    @Nested
    class Attach {
        @Test
        void attach_shouldReplaceTheComponentOfTheKey() {
            WorldLoopExtension.runInPass(() -> {
                NAME.attach(object, "first");
                COUNT.attach(object, 7);

                NAME.attach(object, "second");

                assertThat(components()).containsExactly("second", null, 7);
            });
        }
    }

    @Nested
    class Detach {
        @Test
        void detach_shouldKeepTheOtherComponents() {
            WorldLoopExtension.runInPass(() -> {
                NAME.attach(object, "first");
                OTHER_NAME.attach(object, "other");
                COUNT.attach(object, 7);

                NAME.detach(object);
                NAME.detach(object);

                assertThat(components()).containsExactly(null, "other", 7);
            });
        }

        @Test
        void detach_shouldChangeNothing_onAnObjectWithoutComponents() {
            WorldLoopExtension.runInPass(() -> {
                NAME.detach(object);

                assertThat(components()).containsOnlyNulls();
            });
        }

        @Test
        void detach_shouldLetTheKeyBeAttachedAgain() {
            WorldLoopExtension.runInPass(() -> {
                COUNT.attach(object, 7);
                NAME.attach(object, "first");
                NAME.detach(object);

                NAME.attach(object, "second");

                assertThat(components()).containsExactly("second", null, 7);
            });
        }

        @Test
        void detach_shouldFreeTheSlots_whenTheLastComponentGoes() {
            WorldLoopExtension.runInPass(() -> {
                NAME.attach(object, "first");

                NAME.detach(object);

                assertThat(object.components).isNull();
            });
        }
    }
}
