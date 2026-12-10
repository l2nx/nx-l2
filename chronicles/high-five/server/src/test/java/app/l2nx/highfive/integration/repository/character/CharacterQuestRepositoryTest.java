/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterQuestRepository;
import app.l2nx.highfive.repository.character.model.CharacterQuestVariable;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterQuestRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final String STATE = "<state>";

    private final CharacterQuestRepository repository = DATA.repository(CharacterQuestRepository.class);
    private UUID characterId;
    private CharacterQuestVariable startedState;
    private CharacterQuestVariable cond;
    private CharacterQuestVariable completedState;

    @BeforeEach
    void setUp() {
        characterId = insertCharacter();
        startedState = variable("Q00001_A", STATE, "Started");
        cond = variable("Q00001_A", "cond", "2");
        completedState = variable("Q00002_B", STATE, "Completed");
        DATA.template().insertAll(List.of(completedState, cond, startedState));
        DATA.template()
                .insert(CharacterQuestVariable.builder()
                        .id(CharacterQuestVariable.Key.builder()
                                .characterId(insertCharacter())
                                .questName("Q00001_A")
                                .name(STATE)
                                .build())
                        .content("Started")
                        .build());
    }

    private CharacterQuestVariable variable(String questName, String name, String content) {
        return CharacterQuestVariable.builder()
                .id(CharacterQuestVariable.Key.builder()
                        .characterId(characterId)
                        .questName(questName)
                        .name(name)
                        .build())
                .content(content)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadEveryRowOfTheCharacter() {
            assertThat(repository.findAllByCharacterId(characterId))
                    .containsExactlyInAnyOrder(startedState, cond, completedState);
        }
    }

    @Nested
    class FindStates {
        @Test
        void findStates_shouldReturnTheStateOfEveryQuest_inQuestNameOrder() {
            assertThat(repository.findStates(characterId)).containsExactly(startedState, completedState);
        }
    }

    @Nested
    class FindVariables {
        @Test
        void findVariables_shouldLeaveTheStatesOut() {
            assertThat(repository.findVariables(characterId)).containsExactly(cond);
        }
    }
}
