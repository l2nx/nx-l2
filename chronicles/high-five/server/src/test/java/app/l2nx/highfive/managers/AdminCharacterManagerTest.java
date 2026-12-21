/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminCharacterManagerTest {
    private static final String QUEST = "Q00001_Letters";
    private static final UUID CHARACTER_ID = UUID.fromString("0192f0c4-7a3e-7c1d-9d2a-3b4c5d6e7f81");

    private final AdminCharacterManager manager = new AdminCharacterManager(
            mock(CharacterRepository.class),
            mock(CharacterShortcutRepository.class),
            mock(ItemRepository.class),
            mock(TransactionTemplate.class),
            mock(CharInfoTable.class),
            mock(PlayerPersistenceManager.class));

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
