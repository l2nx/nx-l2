/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.character.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.repository.character.model.CharacterTeleportBookmark;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CharacterTeleportBookmarkRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CharacterTeleportBookmarkRepository repository =
            DATA.repository(CharacterTeleportBookmarkRepository.class);

    private static CharacterTeleportBookmark bookmark(UUID characterId, int bookmarkId, String tag) {
        return CharacterTeleportBookmark.builder()
                .id(new CharacterTeleportBookmark.Key(characterId, bookmarkId))
                .x(1)
                .y(2)
                .z(3)
                .icon(4)
                .tag(tag)
                .name("Gate")
                .build();
    }

    @Nested
    class FindAllByCharacterId {
        @Test
        void findAllByCharacterId_shouldReadEveryColumn_inBookmarkOrder() {
            final UUID characterId = insertCharacter();
            final CharacterTeleportBookmark second = bookmark(characterId, 2, null);
            final CharacterTeleportBookmark first = bookmark(characterId, 1, "GT");
            DATA.template().insertAll(List.of(second, first, bookmark(insertCharacter(), 1, null)));

            assertThat(repository.findAllByCharacterId(characterId)).containsExactly(first, second);
        }
    }
}
