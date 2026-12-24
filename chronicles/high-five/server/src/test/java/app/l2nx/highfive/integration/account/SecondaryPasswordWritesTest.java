/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked;
import app.l2nx.highfive.login.view.SecondaryPasswordAsked.Need;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked;
import app.l2nx.highfive.login.view.SecondaryPasswordChecked.Result;
import app.l2nx.highfive.login.view.SecondaryPasswordSet;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.JdbcOnLoopProbe;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.account.AccountVariableRepository;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.security.SecondaryPasswords;
import app.l2nx.password.PasswordHashRefusedException;
import app.l2nx.password.PasswordHashing;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class SecondaryPasswordWritesTest extends RepositoryTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final String PASSWORD = "135790";
    private static final String WRONG_PASSWORD = "246802";
    private static final PasswordEncoder ARGON2 =
            new DelegatingPasswordEncoder("argon2", Map.of("argon2", new Argon2PasswordEncoder(16, 32, 1, 16, 1)));
    private static final int MAX_ATTEMPTS = 3;
    private static final LoginCommand BAN =
            LoginCommand.builder().kind(LoginCommand.Kind.BANNED_UNTIL).build();

    private final JdbcOnLoopProbe probe = new JdbcOnLoopProbe();
    private final DataSource dataSource = probe.wrap(DATA_SOURCE);
    private final SpringDataJdbc data = SpringDataJdbc.over(dataSource);
    private final AccountVariableRepository variables = data.repository(AccountVariableRepository.class);
    private final Deque<Runnable> executor = new ArrayDeque<>();
    private final PasswordEncoder encoder = spy(ARGON2);
    private final UUID accountId = EntityIds.next();
    private final PasswordHashing hashing = mock(PasswordHashing.class);
    private final LoginService login = mock(LoginService.class);
    private final Client client = new Client();

    private MockedStatic<SecondaryAuthData> settings;

    private final class Client {
        private final GameClient connection = mock(GameClient.class);
        private final Session session = mock(Session.class);
        private final RecordingPort port = spy(new RecordingPort());
        private SecondaryPasswordAuth auth;

        private Client logIn() {
            when(connection.getAccountId()).thenReturn(accountId);
            when(connection.getAccountName()).thenReturn("account");
            when(connection.session()).thenReturn(session);
            when(connection.port()).thenReturn(port);
            auth = new SecondaryPasswordAuth(connection);
            return this;
        }

        private void check(String password) {
            WorldLoopExtension.runInPass(() -> auth.checkPassword(password));
        }

        private boolean isAuthed() {
            return WorldLoopExtension.callInPass(auth::isAuthed);
        }
    }

    @BeforeEach
    void setUp() {
        doAnswer(hash -> executor.add(hash.getArgument(0))).when(hashing).execute(any());
        new SecondaryPasswords(
                variables,
                hashing,
                encoder,
                login,
                new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
                new TransactionTemplate(new DataSourceTransactionManager(dataSource)));
        when(login.bannedUntil(any(), any(), any())).thenReturn(BAN);
        when(login.storeCommand(BAN)).thenReturn(BAN);
        final SecondaryAuthData data = mock(SecondaryAuthData.class);
        when(data.getMaxAttempts()).thenReturn(MAX_ATTEMPTS);
        settings = mockStatic(SecondaryAuthData.class);
        settings.when(SecondaryAuthData::getInstance).thenReturn(data);
        client.logIn();
    }

    @AfterEach
    void tearDown() {
        settings.close();
    }

    @Nested
    class SavePassword {
        @Test
        void savePassword_shouldStoreAnArgon2HashOffTheLoopAndAnswerOnceStored_whileTheSessionIsHeld() {
            WorldLoopExtension.runInPass(() -> client.auth.savePassword(PASSWORD));
            verify(client.session).hold();
            verify(client.session, never()).release();
            verifyNoInteractions(encoder);
            assertThat(client.port.events()).as("answers before the write").isEmpty();

            WorldLoopExtension.settle(executor);

            verify(client.session).release();
            assertThat(client.port.events()).containsExactly(new SecondaryPasswordSet(true));
            assertThat(WorldLoopExtension.callInPass(client.auth::passwordExist))
                    .isTrue();
            assertThat(variable("secauth_pwd")).startsWith("{argon2}");
            assertThat(ARGON2.matches(PASSWORD, variable("secauth_pwd"))).isTrue();
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void savePassword_shouldNotAnswer_whenThePasswordWasStoredMeanwhile() {
            store(WRONG_PASSWORD);

            WorldLoopExtension.runInPass(() -> client.auth.savePassword(PASSWORD));
            WorldLoopExtension.settle(executor);

            verify(client.session).release();
            assertThat(client.port.events()).containsExactly(new SecondaryPasswordAsked(Need.CREATE));
            assertThat(ARGON2.matches(WRONG_PASSWORD, variable("secauth_pwd"))).isTrue();
        }
    }

    @Nested
    class CheckPassword {
        @BeforeEach
        void storePassword() {
            store(PASSWORD);
            client.logIn();
        }

        @Test
        void checkPassword_shouldAcceptOffTheLoopAndForgetTheAttempts_whenThePasswordIsRight() {
            client.check(WRONG_PASSWORD);
            WorldLoopExtension.settle(executor);
            assertThat(client.isAuthed()).isFalse();

            client.check(PASSWORD);
            verify(client.session, times(1)).release();
            WorldLoopExtension.settle(executor);

            verify(client.session, times(2)).release();
            assertThat(client.isAuthed()).isTrue();
            assertThat(variable("secauth_wte")).isEqualTo("0");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void checkPassword_shouldCountTheAttemptBeforeTheCheck_soACutConnectionGivesNoFreeOne() {
            final AtomicReference<String> counted = new AtomicReference<>();
            doAnswer(check -> {
                        counted.set(variable("secauth_wte"));
                        throw new IllegalStateException("The server dies during the check");
                    })
                    .when(encoder)
                    .matches(any(), anyString());

            client.check(WRONG_PASSWORD);
            WorldLoopExtension.settle(executor);

            assertThat(counted).as("stored when the check began").hasValue("1");
            assertThat(variable("secauth_wte")).isEqualTo("1");
            verify(client.session).release();
        }

        @Test
        void checkPassword_shouldCountPerAccount_whenTwoConnectionsTry() {
            final Client second = new Client().logIn();

            client.check(WRONG_PASSWORD);
            second.check(WRONG_PASSWORD);
            client.check(WRONG_PASSWORD);
            WorldLoopExtension.settle(executor);

            verify(login).sendCommand(BAN);
            assertThat(second.port.events()).doesNotContain(new SecondaryPasswordChecked(Result.BANNED, MAX_ATTEMPTS));
            verify(client.port).emitAndClose(new SecondaryPasswordChecked(Result.BANNED, MAX_ATTEMPTS));
            assertThat(variable("secauth_wte")).as("forgotten with the ban").isEqualTo("0");
        }

        @Test
        void checkPassword_shouldTakeNoMoreAttempts_whenTheBannedConnectionIsStillOpen() {
            for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
                client.check(WRONG_PASSWORD);
                WorldLoopExtension.settle(executor);
            }

            client.check(PASSWORD);
            WorldLoopExtension.runInPass(() -> client.auth.changePassword(PASSWORD, WRONG_PASSWORD));
            WorldLoopExtension.settle(executor);

            verify(client.session, times(MAX_ATTEMPTS)).hold();
            verify(client.session, times(MAX_ATTEMPTS)).release();
            verify(login).sendCommand(BAN);
            assertThat(client.isAuthed()).isFalse();
            assertThat(variable("secauth_wte")).isEqualTo("0");
        }

        @Test
        void checkPassword_shouldKeepTheAttempts_whenTheBanCannotBeStored() {
            when(login.storeCommand(BAN)).thenThrow(new IllegalStateException("not stored"));

            for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
                client.check(WRONG_PASSWORD);
                WorldLoopExtension.settle(executor);
            }

            verify(login).storeCommand(BAN);
            assertThat(variable("secauth_wte")).isEqualTo(Integer.toString(MAX_ATTEMPTS));
            verify(login, never()).sendCommand(any());
        }

        @Test
        void checkPassword_shouldRefuseTheRightPassword_whenTheBanOfTheLastAttemptWasNotIssued() {
            JDBC.sql("INSERT INTO account_variables (account_id, name, content) VALUES (?, 'secauth_wte', ?)")
                    .param(accountId)
                    .param(Integer.toString(MAX_ATTEMPTS))
                    .update();

            client.check(PASSWORD);
            WorldLoopExtension.settle(executor);

            verifyNoInteractions(encoder);
            verify(login).sendCommand(BAN);
            assertThat(client.isAuthed()).isFalse();
        }

        @Test
        void checkPassword_shouldCountNothingAndAskAgain_whenTooManyHashesWait() {
            doThrow(mock(PasswordHashRefusedException.class)).when(hashing).execute(any());

            client.check(PASSWORD);
            WorldLoopExtension.settle(executor);

            assertThat(variables.findContent(accountId, "secauth_wte")).isEmpty();
            verify(client.session).release();
            assertThat(client.port.events()).containsExactly(new SecondaryPasswordAsked(Need.ENTER));
        }

        @Test
        void checkPassword_shouldRefuse_whenTheStoredHashIsSha1() {
            JDBC.sql("UPDATE account_variables SET content = ? WHERE account_id = ? AND name = 'secauth_pwd'")
                    .param("2jmj7l5rSw0yVb/vlWAYkK/YBwk=")
                    .param(accountId)
                    .update();

            client.check(PASSWORD);
            WorldLoopExtension.settle(executor);

            assertThat(client.isAuthed()).isFalse();
            assertThat(variable("secauth_wte")).isEqualTo("1");
        }
    }

    @Nested
    class ChangePassword {
        @BeforeEach
        void storePassword() {
            store(PASSWORD);
            client.logIn();
        }

        @Test
        void changePassword_shouldStoreTheNewPasswordOffTheLoopAndAnswerOnceStored() {
            change(PASSWORD);

            final InOrder order = inOrder(client.session);
            order.verify(client.session).hold();
            order.verify(client.session).release();
            assertThat(client.port.events()).containsExactly(new SecondaryPasswordSet(true));
            assertThat(ARGON2.matches(WRONG_PASSWORD, variable("secauth_pwd"))).isTrue();
            assertThat(variable("secauth_wte")).isEqualTo("0");
            WorldLoopExtension.assertNoJdbcOnTheLoop(probe);
        }

        @Test
        void changePassword_shouldCountTheAttemptAndKeepThePassword_whenTheOldOneIsWrong() {
            change("975310");

            assertThat(client.port.events()).containsExactly(new SecondaryPasswordChecked(Result.WRONG, 1));
            assertThat(ARGON2.matches(PASSWORD, variable("secauth_pwd"))).isTrue();
            assertThat(variable("secauth_wte")).isEqualTo("1");
        }

        private void change(String oldPassword) {
            WorldLoopExtension.runInPass(() -> client.auth.changePassword(oldPassword, WRONG_PASSWORD));
            WorldLoopExtension.settle(executor);
        }
    }

    private void store(String password) {
        JDBC.sql("INSERT INTO account_variables (account_id, name, content) VALUES (?, 'secauth_pwd', ?)")
                .param(accountId)
                .param(ARGON2.encode(password))
                .update();
    }

    private String variable(String name) {
        return JDBC.sql("SELECT content FROM account_variables WHERE account_id = ? AND name = ?")
                .param(accountId)
                .param(name)
                .query(String.class)
                .single();
    }
}
