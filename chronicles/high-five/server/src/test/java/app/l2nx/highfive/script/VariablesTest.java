/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.variables;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VariablesTest {
    private static Variables variables() {
        return new Variables() {};
    }

    @Nested
    class TypedGetters {
        @ParameterizedTest(name = "{0}")
        @MethodSource("readsOfStoredValues")
        void get_shouldParseTheStoredValue(
                String name, Object stored, Function<Variables, Object> read, Object expected) {
            final Variables variables = variables();

            final Object actual = WorldLoopExtension.callInPass(() -> {
                variables.set("A", stored);
                return read.apply(variables);
            });

            assertThat(actual).isEqualTo(expected);
        }

        static Stream<Arguments> readsOfStoredValues() {
            return Stream.of(
                    Arguments.of("int as long", 5, read(v -> v.getLong("A")), 5L),
                    Arguments.of("int as String", 5, read(v -> v.getString("A")), "5"),
                    Arguments.of("String as int", "7", read(v -> v.getInt("A")), 7),
                    Arguments.of("String as long", "7", read(v -> v.getLong("A", 0)), 7L),
                    Arguments.of("String as boolean", "true", read(v -> v.getBoolean("A")), true),
                    Arguments.of("long as int", 9L, read(v -> v.getInt("A", 0)), 9),
                    Arguments.of(
                            "String as integer list", "1,2,3", read(v -> v.getIntegerList("A")), List.of(1, 2, 3)));
        }

        private static Function<Variables, Object> read(Function<Variables, Object> read) {
            return read;
        }

        @Test
        void getInt_shouldAnswerTheDefault_whenTheVariableIsMissing() {
            final Variables variables = variables();

            final int actual = WorldLoopExtension.callInPass(() -> variables.getInt("A", 4));

            assertThat(actual).isEqualTo(4);
        }

        @Test
        void getInt_shouldThrow_whenTheVariableIsMissingAndHasNoDefault() {
            final Variables variables = variables();

            assertThatThrownBy(() -> WorldLoopExtension.callInPass(() -> variables.getInt("A")))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class SetIntegerList {
        @Test
        void setIntegerList_shouldStoreCommaSeparatedValues() {
            final Variables variables = variables();

            final String actual = WorldLoopExtension.callInPass(() -> {
                variables.setIntegerList("A", List.of(1, 2, 3));
                return variables.getString("A");
            });

            assertThat(actual).isEqualTo("1,2,3");
        }

        @Test
        void setIntegerList_shouldDeleteTheVariable_whenTheListIsEmpty() {
            final Variables variables = variables();

            WorldLoopExtension.runInPass(() -> {
                variables.set("A", "1,2");
                variables.setIntegerList("A", List.of());
            });

            assertThat(WorldLoopExtension.callInPass(() -> variables.hasVariable("A")))
                    .isFalse();
        }
    }
}
