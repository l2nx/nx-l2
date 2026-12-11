/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.mechanics.krateisCube.KrateiArena;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.w3c.dom.Document;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class KrateisCubeManagerTest {
    private static final String ARENAS = """
            <list>
                <arena id="1" manager="32504" minLevel="70" maxLevel="75" minPlayers="2" maxPlayers="25" />
            </list>
            """;

    @Nested
    class GetArenas {
        @Test
        void getArenas_shouldBeReadOnly_whenArenasAreLoaded() {
            try (MockedStatic<SpawnTable> spawns = mockStatic(SpawnTable.class)) {
                spawns.when(SpawnTable::getInstance).thenReturn(mock(SpawnTable.class));

                final Map<Integer, KrateiArena> actual =
                        WorldLoopExtension.callInPass(() -> manager().getArenas());

                assertThat(actual).containsOnlyKeys(1);
                assertThatThrownBy(() -> actual.remove(1)).isInstanceOf(UnsupportedOperationException.class);
            }
        }
    }

    private static KrateisCubeManager manager() {
        return new KrateisCubeManager() {
            @Override
            public void parseDatapackFile(String path) {
                parseDocument(arenas(), null);
            }
        };
    }

    private static Document arenas() {
        try {
            return DocumentBuilderFactory.newInstance()
                    .newDocumentBuilder()
                    .parse(new ByteArrayInputStream(ARENAS.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
