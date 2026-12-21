/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataAccessResourceFailureException;

// The constructor replaces the static instance that CharacterLoopJdbcTest reads under the same lock.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharInfoTableTest {
    private static final int OBJECT_ID = 268_435_457;
    private static final int UNKNOWN_ID = 268_435_458;

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final CharInfoTable table = new CharInfoTable(characters);

    @Nested
    class Lookups {
        @BeforeEach
        void load() {
            when(characters.findAllAccess()).thenReturn(List.of(new CharacterAccess(OBJECT_ID, "Stored", 0)));
            WorldLoopExtension.runInPass(table::load);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("misses")
        void lookup_shouldAnswerNoCharacterWithoutAReadOfItsOwn_whenTheTableDoesNotKnowIt(
                String lookup, Function<CharInfoTable, Object> call, Object expected) {
            final Object actual = WorldLoopExtension.callInPass(() -> call.apply(table));

            assertThat(actual).isEqualTo(expected);
            verify(characters).findAllAccess();
            verifyNoMoreInteractions(characters);
        }

        static Stream<Arguments> misses() {
            return Stream.of(
                    Arguments.of("getIdByName", (Function<CharInfoTable, Object>) t -> t.getIdByName("Unknown"), -1),
                    Arguments.of("getNameById", (Function<CharInfoTable, Object>) t -> t.getNameById(UNKNOWN_ID), null),
                    Arguments.of(
                            "doesCharNameExist",
                            (Function<CharInfoTable, Object>) t -> t.doesCharNameExist("Unknown"),
                            false));
        }

        @Test
        void doesCharNameExist_shouldFindTheNameInAnotherCase_whenTheTableKnowsIt() {
            final boolean actual = WorldLoopExtension.callInPass(() -> table.doesCharNameExist("STORED"));

            assertThat(actual).isTrue();
        }

        @Test
        void name_shouldBeFreeAgain_afterARenameOrADeletion() {
            final Player renamed = mock(Player.class);
            when(renamed.getObjectId()).thenReturn(OBJECT_ID);
            when(renamed.getName()).thenReturn("Renamed");
            when(renamed.getAccessLevel()).thenReturn(mock(AccessLevel.class));

            WorldLoopExtension.runInPass(() -> table.addName(renamed));
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> table.getIdByName("stored")))
                    .isEqualTo(-1);
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> table.getIdByName("renamed")))
                    .isEqualTo(OBJECT_ID);

            WorldLoopExtension.runInPass(() -> table.removeName(OBJECT_ID));
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> table.getIdByName("renamed")))
                    .isEqualTo(-1);
        }
    }

    @Nested
    class Load {
        @Test
        void load_shouldFail_whenTheCharactersCannotBeRead() {
            when(characters.findAllAccess()).thenThrow(new DataAccessResourceFailureException("characters"));

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(table::load))
                    .isInstanceOf(DataAccessResourceFailureException.class);
        }
    }
}
