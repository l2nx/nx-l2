/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ComponentKeyTest {
    private static final ComponentKey<String> NAME = ComponentKey.of(String.class);
    private static final ComponentKey<String> OTHER_NAME = ComponentKey.of(String.class);
    private static final ComponentKey<Integer> COUNT = ComponentKey.of(Integer.class);

    private final WorldObject object = WorldTestObjects.player(1);

    private Iterable<Object> components() {
        return Arrays.asList(NAME.get(object), OTHER_NAME.get(object), COUNT.get(object));
    }

    /** Any order of comings and goings, with the first and the last number of each word. */
    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {1, 2, 3, 4, 5})
    void components_shouldBeThoseOfAMap_howeverTheyComeAndGo(long seed) {
        final int[] numbers = {0, 1, 31, 62, 63, 64, 65, 100, 126, 127, 128, 129, 160, 190, 191, 192, 193, 254, 255};
        final List<ComponentKey<Integer>> keys = new ArrayList<>();
        for (int number : numbers) {
            final ComponentKey<Integer> key = ComponentKey.of(Integer.class);
            key.number(number);
            keys.add(key);
        }
        final Map<ComponentKey<Integer>, Integer> expected = new HashMap<>();
        final SplittableRandom random = new SplittableRandom(seed);

        WorldLoopExtension.runInPass(() -> {
            for (int turn = 0; turn < 2_000; turn++) {
                final ComponentKey<Integer> key = keys.get(random.nextInt(keys.size()));
                if (random.nextBoolean()) {
                    key.attach(object, turn);
                    expected.put(key, turn);
                } else {
                    key.detach(object);
                    expected.remove(key);
                }

                keys.forEach(asked -> assertThat(asked.get(object)).isEqualTo(expected.get(asked)));
                if (random.nextInt(50) == 0) {
                    // Few of them at times: none, one and two are kept in ways of their own.
                    keys.forEach(gone -> gone.detach(object));
                    expected.clear();
                    assertThat(object.components).isNull();
                }
            }
        });
    }

    @Test
    void number_shouldNotGoBeyondTheLast() {
        final ComponentKey<Integer> key = ComponentKey.of(Integer.class);

        assertThatThrownBy(() -> key.number(ComponentKey.MOST)).isInstanceOf(IllegalStateException.class);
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
