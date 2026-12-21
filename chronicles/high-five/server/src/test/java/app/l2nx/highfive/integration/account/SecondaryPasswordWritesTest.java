/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.AccountVariablesManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.springframework.scheduling.TaskScheduler;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SecondaryPasswordWritesTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String PASSWORD = "135790";
    private static final String NEW_PASSWORD = "246802";

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe(new SimpleMeterRegistry());
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final BackgroundQueries queries = new BackgroundQueries(executor::add, mock(TaskScheduler.class));
    private final UUID accountId = EntityIds.next();
    private final GameClient client = mock(GameClient.class);
    private final Session session = mock(Session.class);
    private final AtomicInteger answers = new AtomicInteger();
    private SecondaryPasswordAuth auth;

    @BeforeEach
    void setUp() {
        new AccountVariablesManager(data.template(), data.repository(AccountVariableRepository.class), queries);
        when(client.getAccountId()).thenReturn(accountId);
        when(client.getAccountName()).thenReturn("account");
        when(client.session()).thenReturn(session);
        auth = new SecondaryPasswordAuth(client);
    }

    @Nested
    class SavePassword {
        @Test
        void savePassword_shouldStoreThePasswordOffTheLoopAndAnswerOnceStored_whileTheSessionIsHeld() {
            WorldLoopExtension.runInPass(() -> auth.savePassword(PASSWORD, answers::incrementAndGet));
            verify(session).hold();
            verify(session, never()).release();
            assertThat(answers).as("answers before the write").hasValue(0);

            WorldLoopExtension.settle(executor);

            verify(session).release();
            assertThat(answers).hasValue(1);
            assertThat(WorldLoopExtension.callInPass(auth::passwordExist)).isTrue();
            assertThat(variable("secauth_pwd")).isEqualTo(hash(PASSWORD));
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void savePassword_shouldNotAnswer_whenThePasswordWasStoredMeanwhile() {
            JDBC.sql("INSERT INTO account_variables (account_id, name, content) VALUES (?, 'secauth_pwd', ?)")
                    .param(accountId)
                    .param(hash(NEW_PASSWORD))
                    .update();

            WorldLoopExtension.runInPass(() -> auth.savePassword(PASSWORD, answers::incrementAndGet));
            WorldLoopExtension.settle(executor);

            verify(session).release();
            assertThat(answers).hasValue(0);
            assertThat(WorldLoopExtension.callInPass(auth::passwordExist)).isFalse();
            assertThat(variable("secauth_pwd")).isEqualTo(hash(NEW_PASSWORD));
        }
    }

    @Nested
    class CheckPassword {
        @Test
        void checkPassword_shouldStoreTheWrongAttemptOffTheLoop_whileTheSessionIsHeld() {
            storedPassword();

            final boolean actual = WorldLoopExtension.callInPass(() -> auth.checkPassword(NEW_PASSWORD, false));
            verify(session, never()).release();
            WorldLoopExtension.settle(executor);

            assertThat(actual).isFalse();
            verify(session).release();
            assertThat(variable("secauth_wte")).isEqualTo("1");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void checkPassword_shouldResetTheWrongAttemptsOffTheLoop_whenThePasswordIsRight() {
            storedPassword();
            WorldLoopExtension.runInPass(() -> auth.checkPassword(NEW_PASSWORD, false));
            WorldLoopExtension.settle(executor);

            final boolean actual = WorldLoopExtension.callInPass(() -> auth.checkPassword(PASSWORD, false));
            WorldLoopExtension.settle(executor);

            assertThat(actual).isTrue();
            assertThat(variable("secauth_wte")).isEqualTo("0");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    @Nested
    class ChangePassword {
        @Test
        void changePassword_shouldStoreTheNewPasswordOffTheLoopAndAnswerOnceBothWritesAreStored() {
            storedPassword();

            WorldLoopExtension.runInPass(() -> auth.changePassword(PASSWORD, NEW_PASSWORD, answers::incrementAndGet));
            executor.poll().run();
            WorldLoopExtension.passAfter(Duration.ZERO);
            verify(session, never()).release();
            WorldLoopExtension.settle(executor);

            final InOrder order = inOrder(session);
            order.verify(session).hold();
            order.verify(session).release();
            assertThat(answers).hasValue(1);
            assertThat(variable("secauth_pwd")).isEqualTo(hash(NEW_PASSWORD));
            assertThat(variable("secauth_wte")).isEqualTo("0");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }
    }

    private void storedPassword() {
        JDBC.sql("INSERT INTO account_variables (account_id, name, content) VALUES (?, 'secauth_pwd', ?)")
                .param(accountId)
                .param(hash(PASSWORD))
                .update();
        auth = new SecondaryPasswordAuth(client);
    }

    private String variable(String name) {
        return JDBC.sql("SELECT content FROM account_variables WHERE account_id = ? AND name = ?")
                .param(accountId)
                .param(name)
                .query(String.class)
                .single();
    }

    private static String hash(String password) {
        try {
            return Base64.getEncoder()
                    .encodeToString(MessageDigest.getInstance("SHA").digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
