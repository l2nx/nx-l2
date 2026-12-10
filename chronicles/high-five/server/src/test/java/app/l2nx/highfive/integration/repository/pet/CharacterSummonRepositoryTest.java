/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.pet;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.model.CharacterSummon;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterSummonRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterSummonRepository repository = DATA.repository(CharacterSummonRepository.class);

    private static CharacterSummon summon(UUID characterId, int summonSkillId) {
        return CharacterSummon.builder()
                .id(new CharacterSummon.Key(characterId, summonSkillId))
                .currentHp(300)
                .currentMp(100)
                .lifeRemainingMs(60_000)
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadTheServitorsOfTheCharacter() {
            final UUID characterId = insertCharacter();
            DATA.template().insertAll(List.of(summon(characterId, 1129), summon(insertCharacter(), 1129)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(summon(characterId, 1129));
        }
    }
}
