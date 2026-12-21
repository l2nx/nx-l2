/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.protocol.c621.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.login.account.AccountAuthentication.Authenticated;
import app.l2nx.login.account.AccountInfo;
import app.l2nx.login.account.AccountRepository;
import app.l2nx.login.account.AccountService;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.config.TestLoginProperties;
import app.l2nx.login.config.TestPasswordEncoders;
import app.l2nx.login.gameserver.model.GameServerInfo;
import app.l2nx.login.gslink.GameServerLink;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.session.AddressBans;
import app.l2nx.login.session.LoginBackoff;
import app.l2nx.login.session.LoginController;
import app.l2nx.login.session.model.LoginResult;
import app.l2nx.protocol.login.c621.clientpackets.RequestAuthLogin;
import app.l2nx.protocol.login.c621.crypt.Credentials;
import app.l2nx.protocol.login.c621.crypt.Credentials.Layout;
import app.l2nx.protocol.login.c621.serverpackets.reason.LoginFailReason;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.File;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.RSAKeyGenParameterSpec;
import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.security.crypto.password.PasswordEncoder;

class RequestAuthLoginHandlerTest {
    private static final KeyPair KEYS = keyPair();
    private static final String SOURCE = "203.0.113.7";
    private static final AccountInfo ACCOUNT = AccountInfo.builder()
            .id(UUID.randomUUID())
            .login("test1")
            .passwordHash("hash")
            .accessLevel(0)
            .lastServer(1)
            .build();

    private final LoginClient client = client(SOURCE);
    private final LoginController controller = mock(LoginController.class);
    private final AccountService accounts = mock(AccountService.class);
    private final LoginProperties properties = TestLoginProperties.create(new File(".")).toBuilder()
            .showLicence(false)
            .build();
    private final RequestAuthLoginHandler handler =
            new RequestAuthLoginHandler(controller, accounts, new LoginBackoff(properties), properties);

    @Nested
    class Handle {
        @ParameterizedTest(name = "block of {0} bytes")
        @ValueSource(ints = {128, 256})
        void handle_shouldCloseWithAccessFailed_whenTheBlockCannotBeDecrypted(int length) {
            final byte[] larger = new byte[length];
            Arrays.fill(larger, (byte) 0xFF);
            final ByteBuf body = Unpooled.wrappedBuffer(larger);
            final RequestAuthLogin packet;
            try {
                packet = RequestAuthLogin.decode(body);
            } finally {
                body.release();
            }

            handler.handle(client, packet);

            verify(client).close(LoginFailReason.REASON_ACCESS_FAILED);
        }

        @ParameterizedTest(name = "user {0}, password {1}")
        @CsvSource({", secret", "test1, ", ","})
        void handle_shouldCloseWithUserOrPassWrong_whenAFieldIsEmpty(String user, String password) throws Exception {
            final RequestAuthLogin packet = Credentials.builder()
                    .user(user)
                    .password(password)
                    .build()
                    .encrypt(KEYS.getPublic(), Layout.ONE_BLOCK);

            handler.handle(client, packet);

            verify(client).close(LoginFailReason.REASON_PASS_WRONG);
            verify(accounts, never()).authenticate(anyString(), any(), any());
        }

        @Test
        void handle_shouldCloseWithAccountInUse_whenTheRetriedCheckInStillFindsNoGameServer() throws Exception {
            alreadyOnGameServer();
            when(controller.getAccountOnGameServer(ACCOUNT.id())).thenReturn(null);

            handler.handle(client, validLogin());

            verify(controller, times(2)).tryCheckinAccount(client, SOURCE, ACCOUNT);
            verify(client).close(LoginFailReason.REASON_ACCOUNT_IN_USE);
        }

        @Test
        void handle_shouldLogIn_whenTheAccountLeftItsGameServerBeforeTheRetriedCheckIn() throws Exception {
            when(accounts.authenticate(SOURCE, "test1", "secret")).thenReturn(new Authenticated(ACCOUNT));
            when(controller.tryCheckinAccount(client, SOURCE, ACCOUNT))
                    .thenReturn(LoginResult.ALREADY_ON_GS, LoginResult.AUTH_SUCCESS);
            when(controller.getAccountOnGameServer(ACCOUNT.id())).thenReturn(null);

            handler.handle(client, validLogin());

            verify(client).sendServerList();
            verify(client, never()).close(any(LoginFailReason.class));
        }

        @Test
        void handle_shouldCloseAndKickFromTheGameServer_whenTheAccountIsOnIt() throws Exception {
            alreadyOnGameServer();
            final GameServerInfo server = mock(GameServerInfo.class);
            final GameServerLink link = mock(GameServerLink.class);
            when(server.getGameServerLink()).thenReturn(link);
            when(controller.getAccountOnGameServer(ACCOUNT.id())).thenReturn(server);

            handler.handle(client, validLogin());

            verify(client).close(LoginFailReason.REASON_ACCOUNT_IN_USE);
            verify(link).kickPlayer(ACCOUNT.id());
        }

        @Test
        void handle_shouldAnswerSystemErrorLoginLater_whenTheCheckInFailsOnTheDatabase() throws Exception {
            when(accounts.authenticate(SOURCE, "test1", "secret")).thenReturn(new Authenticated(ACCOUNT));
            when(controller.tryCheckinAccount(client, SOURCE, ACCOUNT)).thenReturn(LoginResult.SYSTEM_ERROR);

            handler.handle(client, validLogin());

            verify(client).close(LoginFailReason.REASON_SYSTEM_ERROR_LOGIN_LATER);
        }
    }

    @Nested
    class Backoff {
        private final AccountRepository repository = mock(AccountRepository.class);
        private final PasswordEncoder encoder = spy(TestPasswordEncoders.argon2());
        private final LoginBackoff backoff = spy(new LoginBackoff(properties));
        private final AddressBans addressBans = spy(new AddressBans(properties));
        private final AccountService service =
                new AccountService(repository, addressBans, backoff, encoder, properties);
        private final RequestAuthLoginHandler guarded =
                new RequestAuthLoginHandler(controller, service, backoff, properties);

        @Test
        void handle_shouldRefuseWithoutCheckingThePassword_whenTheSourceIsBackedOffTheAccount() throws Exception {
            service.afterPropertiesSet();
            when(repository.findAccountInfo(eq("test1"), any()))
                    .thenReturn(Optional.of(ACCOUNT.toBuilder()
                            .passwordHash(TestPasswordEncoders.argon2().encode("other"))
                            .build()));
            guarded.handle(client, validLogin());
            verify(client).close(LoginFailReason.REASON_PASS_WRONG);
            clearInvocations(encoder);

            guarded.handle(client, validLogin());

            verify(client).close(LoginFailReason.REASON_ACCESS_FAILED_TRY_AGAIN_LATER);
            verify(encoder, never()).matches(any(), any());
            verify(repository, times(1)).findAccountInfo(eq("test1"), any());
        }

        @Test
        void handle_shouldAnswerSystemErrorLoginLater_andCountNoFailure_whenTheDatabaseFails() throws Exception {
            service.afterPropertiesSet();
            when(repository.findAccountInfo(eq("test1"), any()))
                    .thenThrow(new QueryTimeoutException("statement timeout"));

            guarded.handle(client, validLogin());
            guarded.handle(client, validLogin());

            verify(client, times(2)).close(LoginFailReason.REASON_SYSTEM_ERROR_LOGIN_LATER);
            verify(repository, times(2)).findAccountInfo(eq("test1"), any());
            verify(backoff, never()).failed(anyString());
            verify(addressBans, never()).loginFailed(anyString());
        }

        @Test
        void handle_shouldLetOnlyTheSourceOfTheLastAddressIn_whileTheAccountIsHeld() throws Exception {
            service.afterPropertiesSet();
            final AccountInfo stored = ACCOUNT.toBuilder()
                    .passwordHash(TestPasswordEncoders.argon2().encode("secret"))
                    .lastIp(SOURCE)
                    .build();
            when(repository.findAccountInfo(eq("test1"), any())).thenReturn(Optional.of(stored));
            when(controller.tryCheckinAccount(client, SOURCE, stored)).thenReturn(LoginResult.AUTH_SUCCESS);
            for (int i = 0; i <= properties.loginBackoff().accountFailuresPerMinute(); i++) {
                backoff.failed("test1");
            }
            final LoginClient other = client("198.51.100.9");

            guarded.handle(other, validLogin());
            guarded.handle(client, validLogin());

            verify(other).close(LoginFailReason.REASON_ACCESS_FAILED_TRY_AGAIN_LATER);
            verify(client).sendServerList();
            verify(client, never()).close(any(LoginFailReason.class));
        }
    }

    private void alreadyOnGameServer() {
        when(accounts.authenticate(SOURCE, "test1", "secret")).thenReturn(new Authenticated(ACCOUNT));
        when(controller.tryCheckinAccount(client, SOURCE, ACCOUNT)).thenReturn(LoginResult.ALREADY_ON_GS);
    }

    private static RequestAuthLogin validLogin() throws Exception {
        return Credentials.builder()
                .user("test1")
                .password("secret")
                .build()
                .encrypt(KEYS.getPublic(), Layout.ONE_BLOCK);
    }

    private static LoginClient client(String address) {
        final LoginClient client = mock(LoginClient.class);
        when(client.getRSAPrivateKey()).thenReturn((RSAPrivateKey) KEYS.getPrivate());
        when(client.getIp()).thenReturn(address);
        return client;
    }

    private static KeyPair keyPair() {
        try {
            final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(new RSAKeyGenParameterSpec(1024, RSAKeyGenParameterSpec.F4));
            return generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
