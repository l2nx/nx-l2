/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.model.CharacterAccess;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminCharacterManagerTest {
    private static final String NAME = "Stuck";
    private static final int OBJECT_ID = 268_435_457;
    private static final String QUEST = "Q00001_Letters";
    private static final UUID CHARACTER_ID = UUID.fromString("0192f0c4-7a3e-7c1d-9d2a-3b4c5d6e7f81");

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final CharacterShortcutRepository shortcuts = mock(CharacterShortcutRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);

    private AdminCharacterManager manager;

    @BeforeEach
    void createManager() {
        when(transactions.execute(any()))
                .thenAnswer(invocation ->
                        invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
        manager = new AdminCharacterManager(characters, shortcuts, items, transactions);
    }

    @Nested
    class RepairCharacter {
        @Test
        void repairCharacter_shouldMoveAndClearShortcutsAndUnequip_whenCharacterExists() {
            when(characters.findAccessByName(NAME))
                    .thenReturn(Optional.of(CharacterAccess.builder()
                            .objectId(OBJECT_ID)
                            .name(NAME)
                            .build()));

            final boolean actual = WorldLoopExtension.callInPass(() -> manager.repairCharacter(NAME, 1, 2, 3));

            assertThat(actual).isTrue();
            verify(characters).updatePositionByName(NAME, 1, 2, 3);
            verify(shortcuts).deleteAllByCharacterName(NAME);
            verify(items).unequipAll(OBJECT_ID);
        }

        @Test
        void repairCharacter_shouldWriteNothing_whenCharacterIsMissing() {
            when(characters.findAccessByName(NAME)).thenReturn(Optional.empty());

            final boolean actual = WorldLoopExtension.callInPass(() -> manager.repairCharacter(NAME, 1, 2, 3));

            assertThat(actual).isFalse();
            verify(characters, never()).updatePositionByName(anyString(), anyInt(), anyInt(), anyInt());
            verifyNoInteractions(shortcuts, items);
        }
    }

    @Nested
    class FindQuestVariables {
        @Test
        void findQuestVariables_shouldTakeTheVariablesOfMemory_withoutTheStateOrOtherQuests() {
            final Player target = mock(Player.class);
            when(target.questRows())
                    .thenReturn(List.of(
                            variable(QUEST, "<state>", "Started"),
                            variable(QUEST, "cond", "2"),
                            variable(QUEST, "note", null),
                            variable("Q00002_Other", "cond", "1")));

            final Map<String, String> actual =
                    WorldLoopExtension.callInPass(() -> manager.findQuestVariables(target, QUEST));

            assertThat(actual)
                    .containsOnlyKeys("cond", "note")
                    .containsEntry("cond", "2")
                    .containsEntry("note", null);
        }
    }

    private static CharacterQuestVariable variable(String questName, String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(CHARACTER_ID)
                        .questName(questName)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }
}
