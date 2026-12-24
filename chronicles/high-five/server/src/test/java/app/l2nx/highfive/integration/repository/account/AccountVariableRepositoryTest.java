/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.repository.account;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.repository.account.model.AccountVariable;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AccountVariableRepositoryTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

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
        DATA.template()
                .insert(AccountVariable.builder()
                        .id(new AccountVariable.Key(EntityIds.next(), "PRIME_POINTS"))
                        .content("1")
                        .build());
    }

    @Test
    void findAllByAccountId_shouldReadTheVariablesOfTheAccountAlone() {
        assertThat(repository.findAllByAccountId(accountId)).containsExactly(variable("PRIME_POINTS", "15"));
    }
}
