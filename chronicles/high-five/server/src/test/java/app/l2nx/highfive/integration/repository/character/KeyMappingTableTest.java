/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shortcut.KeyMappingSettings;
import app.l2nx.highfive.shortcut.KeyMappings;
import app.l2nx.highfive.shortcut.repository.CharacterKeyMapping;
import app.l2nx.highfive.shortcut.repository.CharacterKeyMappingRepository;
import app.l2nx.highfive.shortcut.repository.KeyMappingTable;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.KEY_MAPPING")
class KeyMappingTableTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final KeyMappingTable table = new KeyMappingTable(DATA.repository(CharacterKeyMappingRepository.class));
    private final KeyMappings keyMappings = new KeyMappings(table);
    private final Player player = mock(Player.class);
    private final UUID characterId = insertCharacter();
    private final ChangedSetting<KeyMappingSettings> configured =
            ChangedSetting.of(GameSettings.KEY_MAPPING, "kept=true");

    @BeforeEach
    void setUp() {
        when(player.getCharacterId()).thenReturn(characterId);
    }

    @AfterEach
    void tearDown() {
        configured.close();
    }

    private CharacterKeyMapping row(String clientFormat, byte... mapping) {
        return new CharacterKeyMapping(new CharacterKeyMapping.Key(characterId, clientFormat), mapping);
    }

    private void load() {
        keyMappings.loaded(player, SavedRows.read(List.of(table), characterId));
    }

    /** Read twice, the arrays are different objects: a save that told them apart would write every row again. */
    @Test
    void rows_shouldEqualTheStoredOnes_whenNothingChanged() {
        DATA.template().insertAll(List.of(row("p267", (byte) 1), row("p557", (byte) 2, (byte) 3)));

        WorldLoopExtension.runInPass(() -> {
            load();

            assertThat(table.rows(player)).containsExactlyInAnyOrderElementsOf(table.read(characterId));
            assertThat(keyMappings.find(player, "p557")).containsExactly(2, 3);
        });
    }

    @Test
    void rows_shouldFollowTheStoredMappings_andNotAnEmptyOne() {
        DATA.template().insertAll(List.of(row("p267", (byte) 1), row("p557", (byte) 2)));

        WorldLoopExtension.runInPass(() -> {
            load();
            keyMappings.store(player, "p267", new byte[] {9});
            keyMappings.store(player, "p557", new byte[0]);

            assertThat(table.rows(player)).containsExactlyInAnyOrder(row("p267", (byte) 9), row("p557", (byte) 2));
        });
    }

    @Test
    void table_shouldHoldAMappingUpToTheLimitOfTheGame() {
        DATA.template().insert(row("p557", new byte[KeyMappings.MAX_BYTES]));

        assertThatThrownBy(() -> DATA.template().insert(row("p267", new byte[KeyMappings.MAX_BYTES + 1])))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
