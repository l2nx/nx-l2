/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.vitality.Nevit;
import app.l2nx.highfive.vitality.model.NevitProgress;
import app.l2nx.highfive.vitality.repository.CharacterNevitProgressRepository;
import app.l2nx.highfive.vitality.repository.NevitProgressTable;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class NevitProgressTableTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final NevitProgressTable table =
            new NevitProgressTable(DATA.repository(CharacterNevitProgressRepository.class));
    private final PlayerLifecycle nevit = new Nevit(table);
    private final UUID characterId = insertCharacter();

    private Player load() {
        final Player player = mock(Player.class);
        when(player.getCharacterId()).thenReturn(characterId);
        nevit.loaded(player, SavedRows.read(List.of(table), characterId));
        return player;
    }

    @Test
    void progress_shouldComeBackAsItWasSaved() {
        WorldLoopExtension.runInPass(() -> {
            final NevitProgress progress = new NevitProgress(3_600, 900, 45);
            final Player player = load();
            assertThat(table.rows(player)).as("not begun").isEmpty();
            NevitProgress.KEY.attach(player, progress);
            DATA.template().insertAll(table.rows(player));

            assertThat(NevitProgress.KEY.require(load())).isEqualTo(progress);
        });
    }
}
