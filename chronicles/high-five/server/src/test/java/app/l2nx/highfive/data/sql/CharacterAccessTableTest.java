/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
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
class CharacterAccessTableTest {
    private static final int OBJECT_ID = 268_435_457;

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final CharInfoTable names = new CharInfoTable(characters);
    private final CharacterAccessTable table = new CharacterAccessTable(characters, names);

    @Nested
    class SetAccessLevel {
        @Test
        void setAccessLevel_shouldKeepTheCharacterKnownWithTheNewLevel_whenTheRowIsUpdated() {
            when(characters.findAllAccess()).thenReturn(List.of(new CharacterAccess(OBJECT_ID, "Stored", 0)));
            WorldLoopExtension.runInPass(names::load);
            when(characters.updateAccessLevelByName("stored", 5)).thenReturn(true);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                table.setAccessLevel("stored", 5);
                return List.of(names.getIdByName("Stored"), names.getAccessLevelById(OBJECT_ID));
            });

            assertThat(actual).containsExactly(OBJECT_ID, 5);
        }
    }
}
