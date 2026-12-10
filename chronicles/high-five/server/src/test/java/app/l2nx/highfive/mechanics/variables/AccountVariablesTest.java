/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.variables;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AccountVariablesTest {
    private static final UUID ACCOUNT_ID = UUID.fromString("0192f0c4-7a3e-7c1d-9d2a-3b4c5d6e7f80");

    private static AccountVariables load(Map<String, String> stored) {
        return WorldLoopExtension.callInPass(() -> new AccountVariables(ACCOUNT_ID, stored));
    }

    @Nested
    class Constructor {
        @Test
        void new_shouldLeaveVariableUnset_whenStoredValueIsEmpty() {
            final Map<String, String> stored = new HashMap<>();
            stored.put("HWID", null);
            stored.put("PRIME_POINTS", "15");

            final AccountVariables actual = load(stored);

            WorldLoopExtension.runInPass(() -> {
                assertThat(actual.hasVariable("HWID")).isFalse();
                assertThat(actual.getString("HWID", null)).isNull();
                assertThat(actual.getInt("PRIME_POINTS", 0)).isEqualTo(15);
            });
        }
    }

    @Nested
    class Rows {
        @Test
        void rows_shouldCarryEveryVariableOfMemory_withAnEmptyValueAsNull() {
            final AccountVariables variables = load(Map.of("OLD", "1", "KEPT", "2"));

            final List<AccountVariable> actual = WorldLoopExtension.callInPass(() -> {
                variables.set("NEW", 3);
                variables.set("EMPTY", "");
                variables.remove("OLD");
                return variables.rows();
            });

            assertThat(actual).containsExactlyInAnyOrder(row("KEPT", "2"), row("NEW", "3"), row("EMPTY", null));
        }

        private static AccountVariable row(String name, String content) {
            return AccountVariable.builder()
                    .id(new AccountVariable.Key(ACCOUNT_ID, name))
                    .content(content)
                    .build();
        }
    }
}
