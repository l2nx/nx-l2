/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.config.custom.SchemeBufferConfig;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.BufferSchemeRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("SchemeBufferConfig")
class SchemeBufferTableTest {
    private static final int PLAYER = 268_435_457;

    private final SchemeBufferTable table = new SchemeBufferTable(mock(BufferSchemeRepository.class));
    private int maxSchemes;

    @BeforeEach
    void allowSchemes() {
        maxSchemes = SchemeBufferConfig.BUFFER_MAX_SCHEMES;
        SchemeBufferConfig.BUFFER_MAX_SCHEMES = 4;
    }

    @AfterEach
    void restoreConfig() {
        SchemeBufferConfig.BUFFER_MAX_SCHEMES = maxSchemes;
    }

    @Nested
    class GetPlayerSchemes {
        @Test
        void getPlayerSchemes_shouldFindASchemeInAnotherCase() {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                table.setScheme(PLAYER, "Buffs", List.of(1204));
                return table.getPlayerSchemes(PLAYER).get("buffs");
            });

            assertThat(actual).containsExactly(1204);
        }
    }
}
