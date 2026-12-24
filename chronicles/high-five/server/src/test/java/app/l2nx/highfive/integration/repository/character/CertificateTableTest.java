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
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Certificate;
import app.l2nx.highfive.skill.CertificateProof;
import app.l2nx.highfive.skill.Certificates;
import app.l2nx.highfive.skill.repository.CertificateTable;
import app.l2nx.highfive.skill.repository.CharacterCertificateRepository;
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
class CertificateTableTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final CertificateTable table = new CertificateTable(DATA.repository(CharacterCertificateRepository.class));
    private final PlayerLifecycle certificates = new Certificates(table);
    private final UUID characterId = insertCharacter();

    private Player load() {
        final Player player = mock(Player.class);
        when(player.getCharacterId()).thenReturn(characterId);
        certificates.loaded(player, SavedRows.read(List.of(table), characterId));
        return player;
    }

    @Test
    void certificates_shouldComeBackAsTheyWereSaved_theLowestLevelFirst() {
        final Item book = mock(Item.class);
        final UUID bookId = UUID.randomUUID();
        when(book.getPersistentId()).thenReturn(bookId);
        WorldLoopExtension.runInPass(() -> {
            final Player player = load();
            Certificates.take(player, new Certificate(80, 1), book);
            Certificates.take(player, new Certificate(65, 2), book);
            Certificates.take(player, new Certificate(65, 1), book);
            Certificates.giveFor(player, new Certificate(65, 1), 631);
            DATA.template().insertAll(table.rows(player));

            final Player loaded = load();

            assertThat(Certificates.of(loaded).keySet())
                    .containsExactly(new Certificate(65, 1), new Certificate(65, 2), new Certificate(80, 1));
            assertThat(Certificates.of(loaded).values())
                    .containsExactly(
                            new CertificateProof.Taught(631),
                            new CertificateProof.Book(bookId),
                            new CertificateProof.Book(bookId));
            Certificates.cancelAll(loaded);
            assertThat(table.rows(loaded)).isEmpty();
        });
    }
}
