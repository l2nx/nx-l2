/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class AccountVariableRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final String PREFIX = "secauth";

    private final AccountVariableRepository repository = DATA.repository(AccountVariableRepository.class);
    private final UUID accountId = EntityIds.next();

    private AccountVariable variable(String name, String content) {
        return AccountVariable.builder()
                .id(new AccountVariable.Key(accountId, name))
                .content(content)
                .build();
    }

    @BeforeEach
    void setUp() {
        DATA.template().insert(variable("PRIME_POINTS", "15"));
        DATA.template().insert(variable(PREFIX + "pwd", "hash"));
        DATA.template()
                .insert(AccountVariable.builder()
                        .id(new AccountVariable.Key(EntityIds.next(), "PRIME_POINTS"))
                        .content("1")
                        .build());
    }

    @Nested
    class FindAllWithoutPrefix {
        @Test
        void findAllWithoutPrefix_shouldLeaveTheNamesOfThePrefixOut() {
            assertThat(repository.findAllWithoutPrefix(accountId, PREFIX))
                    .containsExactly(variable("PRIME_POINTS", "15"));
        }

        @Test
        void findByNamePrefix_shouldReadOnlyTheNamesOfThePrefix() {
            assertThat(repository.findByNamePrefix(accountId, PREFIX))
                    .containsExactly(variable(PREFIX + "pwd", "hash"));
        }
    }

    @Nested
    class Insert {
        @Test
        void insert_shouldFail_whenTheVariableIsStored() {
            assertThatThrownBy(() -> repository.insert(accountId, PREFIX + "pwd", "other"))
                    .isInstanceOf(DuplicateKeyException.class);
        }
    }

    @Nested
    class Update {
        @Test
        void update_shouldAnswerWhetherTheVariableWasStored() {
            assertThat(repository.update(accountId, PREFIX + "pwd", "other")).isTrue();
            assertThat(repository.update(accountId, PREFIX + "missing", "other"))
                    .isFalse();
            assertThat(repository.findByNamePrefix(accountId, PREFIX))
                    .containsExactly(variable(PREFIX + "pwd", "other"));
        }

        @Test
        void upsert_shouldInsertAMissingVariable_andReplaceAStoredOne() {
            repository.upsert(accountId, PREFIX + "tries", "1");
            repository.upsert(accountId, PREFIX + "tries", "2");

            assertThat(repository.findByNamePrefix(accountId, PREFIX))
                    .containsExactlyInAnyOrder(variable(PREFIX + "pwd", "hash"), variable(PREFIX + "tries", "2"));
        }
    }
}
