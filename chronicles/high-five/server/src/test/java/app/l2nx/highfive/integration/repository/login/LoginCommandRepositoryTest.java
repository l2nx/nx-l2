/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.login;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.repository.LoginCommandRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LoginCommandRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final LoginCommandRepository repository = DATA.repository(LoginCommandRepository.class);
    // The schema is shared with other tests, so every check looks at this account's rows only.
    private final UUID accountId = EntityIds.next();

    @Nested
    class Save {
        @Test
        void save_shouldStoreEveryFieldOfTheCommand() {
            final LoginCommand expected = LoginCommand.builder()
                    .commandId(EntityIds.next())
                    .accountId(accountId)
                    .kind(LoginCommand.Kind.BANNED_UNTIL)
                    .bannedUntil(NOW.plusSeconds(1800))
                    .ip("10.0.0.7")
                    .issuedAt(NOW)
                    .build();

            final LoginCommand stored = repository.save(expected);

            assertThat(stored.seq()).isNotNull();
            assertThat(ofAccount(repository.findAll())).containsExactly(stored);
            assertThat(stored.toBuilder().seq(null).build()).isEqualTo(expected);
        }
    }

    @Nested
    class FindAll {
        @Test
        void findAll_shouldReadTheCommandsInTheOrderTheyWereStored() {
            // Ids and issue times run against the insert order, so only seq can give it.
            final UUID later = EntityIds.next();
            final UUID earlier = EntityIds.next();
            insertAccessLevel(earlier, 0, NOW);
            insertAccessLevel(later, -1, NOW.minusSeconds(60));

            assertThat(ofAccount(repository.findAll()))
                    .extracting(LoginCommand::commandId)
                    .containsExactly(earlier, later);
        }
    }

    @Nested
    class DeleteByCommandId {
        @Test
        void deleteByCommandId_shouldDeleteOnlyThatCommand() {
            final UUID applied = EntityIds.next();
            final UUID pending = EntityIds.next();
            insertAccessLevel(applied, -1, NOW);
            insertAccessLevel(pending, 0, NOW);

            repository.deleteByCommandId(applied);

            assertThat(ofAccount(repository.findAll()))
                    .extracting(LoginCommand::commandId)
                    .containsExactly(pending);
        }
    }

    private void insertAccessLevel(UUID commandId, int level, Instant issuedAt) {
        JDBC.sql("""
            INSERT INTO login_commands (command_id, account_id, kind, level, issued_at)
            VALUES (?, ?, 'ACCESS_LEVEL', ?, ?)\
            """)
                .param(commandId)
                .param(accountId)
                .param(level)
                .param(JdbcTimes.utc(issuedAt))
                .update();
    }

    private List<LoginCommand> ofAccount(List<LoginCommand> commands) {
        return commands.stream()
                .filter(command -> command.accountId().equals(accountId))
                .toList();
    }
}
