/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.login.account.AccountAuthentication.Authenticated;
import app.l2nx.login.account.AccountAuthentication.Refused;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.config.TestLoginProperties;
import app.l2nx.login.config.TestPasswordEncoders;
import app.l2nx.login.session.AddressBans;
import app.l2nx.login.session.LoginBackoff;
import app.l2nx.password.PasswordHashRefusedException;
import java.io.File;
import java.net.InetAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.security.crypto.password.PasswordEncoder;

class AccountServiceTest {
    private static final UUID ACCOUNT = UUID.fromString("0192f0a0-0000-7000-8000-000000000001");
    private static final int SERVER = 1;
    private static final Duration THIRTY_MINUTES = Duration.ofMinutes(30);
    private static final Instant ISSUED = Instant.parse("2026-12-21T10:00:00Z");
    private static final PasswordEncoder ENCODER = TestPasswordEncoders.argon2();

    private final AccountRepository repository = mock(AccountRepository.class);
    private final AddressBans addressBans = mock(AddressBans.class);
    private final PasswordEncoder encoder = spy(ENCODER);
    private final LoginProperties properties = TestLoginProperties.create(new File("."));
    private final LoginBackoff loginBackoff = new LoginBackoff(properties);
    private final AccountService service = service(true);

    private AccountService service(boolean autoCreateAccounts) {
        final AccountService created = new AccountService(
                repository,
                addressBans,
                loginBackoff,
                encoder,
                properties.toBuilder().autoCreateAccounts(autoCreateAccounts).build());
        created.afterPropertiesSet();
        return created;
    }

    @Nested
    class Authenticate {
        private static final String ADDRESS = "203.0.113.7";
        private static final String LOGIN = "hero";

        @Test
        void authenticate_shouldReturnTheAccount_whenThePasswordIsRight() {
            final AccountInfo stored = account(ENCODER.encode("secret"));
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(stored));

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "secret");

            assertThat(actual).isEqualTo(new Authenticated(stored));
            verify(addressBans, never()).loginFailed(anyString());
            verify(repository, never()).replacePassword(any(), anyString(), anyString());
        }

        @Test
        void authenticate_shouldRefuseAndCountAFailure_whenThePasswordIsWrong() {
            when(repository.findAccountInfo(eq(LOGIN), any()))
                    .thenReturn(Optional.of(account(ENCODER.encode("secret"))));

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "wrong");

            assertThat(actual).isEqualTo(Refused.WRONG_PASSWORD);
            verify(addressBans).loginFailed(ADDRESS);
        }

        @Test
        void authenticate_shouldCreateTheAccountWithAMatchingHash_whenUnknownAndAutoCreateIsOn() {
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.empty());
            when(repository.create(eq(LOGIN), anyString(), any(), eq(ADDRESS))).thenReturn(ACCOUNT);

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "secret");

            final ArgumentCaptor<String> hash = ArgumentCaptor.captor();
            verify(repository).create(eq(LOGIN), hash.capture(), any(), eq(ADDRESS));
            assertThat(ENCODER.matches("secret", hash.getValue())).isTrue();
            assertThat(actual)
                    .isEqualTo(new Authenticated(AccountInfo.builder()
                            .id(ACCOUNT)
                            .login(LOGIN)
                            .passwordHash(hash.getValue())
                            .accessLevel(0)
                            .lastServer(0)
                            .lastIp(ADDRESS)
                            .build()));
            verify(repository, times(1)).findAccountInfo(eq(LOGIN), any());
            verify(addressBans, never()).loginFailed(anyString());
        }

        @Test
        void authenticate_shouldReportADatabaseError_whenCreatingTheAccountFails() {
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.empty());
            when(repository.create(eq(LOGIN), anyString(), any(), eq(ADDRESS)))
                    .thenThrow(new DuplicateKeyException("accounts_login_key"));

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isEqualTo(Refused.DATABASE_ERROR);
        }

        @Test
        void authenticate_shouldStillSpendAHash_whenUnknownAndAutoCreateIsOff() {
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.empty());

            final AccountAuthentication actual = service(false).authenticate(ADDRESS, LOGIN, "secret");

            assertThat(actual).isEqualTo(Refused.WRONG_PASSWORD);
            verify(encoder, times(1)).matches(eq("secret"), anyString());
            verify(addressBans).loginFailed(ADDRESS);
            verify(repository, never()).create(any(), any(), any(), any());
        }

        @Test
        void authenticate_shouldEncodeNoHash_whenTheLoginIsUnknown() {
            clearInvocations(encoder);
            final AccountService initialised = service(false);
            verify(encoder).encode("unknown-account");
            clearInvocations(encoder);
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.empty());

            initialised.authenticate(ADDRESS, LOGIN, "secret");

            verify(encoder, never()).encode(anyString());
            verify(encoder, times(1)).matches(eq("secret"), anyString());
        }

        @Test
        void authenticate_shouldReplaceAWeakerHash_whenThePasswordIsRight() {
            final String weak = TestPasswordEncoders.weakArgon2Hash("secret");
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(account(weak)));

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "secret");

            assertThat(actual).isInstanceOf(Authenticated.class);
            final ArgumentCaptor<String> hash = ArgumentCaptor.captor();
            verify(repository).replacePassword(eq(ACCOUNT), eq(weak), hash.capture());
            assertThat(ENCODER.matches("secret", hash.getValue())).isTrue();
            assertThat(ENCODER.upgradeEncoding(hash.getValue())).isFalse();
        }

        @Test
        void authenticate_shouldLogIn_whenTheUpgradeLosesARace() {
            final String weak = TestPasswordEncoders.weakArgon2Hash("secret");
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(account(weak)));
            when(repository.replacePassword(eq(ACCOUNT), eq(weak), anyString())).thenReturn(false);

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isInstanceOf(Authenticated.class);
        }

        @Test
        void authenticate_shouldLogIn_whenStoringTheUpgradeFails() {
            final String weak = TestPasswordEncoders.weakArgon2Hash("secret");
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(account(weak)));
            when(repository.replacePassword(eq(ACCOUNT), eq(weak), anyString()))
                    .thenThrow(new QueryTimeoutException("statement timeout"));

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isInstanceOf(Authenticated.class);
        }

        @Test
        void authenticate_shouldCountAFailure_andSpendAHash_whenTheStoredHashHasAnUnknownEncoding() {
            final String sha1 = "{sha1}5en6G6MezRroT3XKqkdPOmY/BfQ=";
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(account(sha1)));

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "secret");

            assertThat(actual).isEqualTo(Refused.WRONG_PASSWORD);
            verify(encoder).matches("secret", sha1);
            verify(encoder).matches(eq("secret"), argThat(hash -> hash.startsWith("{argon2}")));
            verify(addressBans).loginFailed(ADDRESS);
        }

        @Test
        void authenticate_shouldKeepTheAddressFailures_whenAnotherAccountLogsInFromIt() throws Exception {
            final AddressBans bans = new AddressBans(properties);
            final AccountService guarded = new AccountService(repository, bans, loginBackoff, encoder, properties);
            guarded.afterPropertiesSet();
            when(repository.findAccountInfo(eq(LOGIN), any()))
                    .thenReturn(Optional.of(account(ENCODER.encode("secret"))));
            when(repository.findAccountInfo(eq("throwaway"), any())).thenReturn(Optional.empty());
            when(repository.create(eq("throwaway"), anyString(), any(), eq(ADDRESS)))
                    .thenReturn(UUID.randomUUID());
            for (int i = 0; i < properties.ban().failedLogins() - 1; i++) {
                guarded.authenticate(ADDRESS, LOGIN, "wrong");
            }

            guarded.authenticate(ADDRESS, "throwaway", "secret");
            guarded.authenticate(ADDRESS, LOGIN, "wrong");

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }

        @Test
        void authenticate_shouldReportADatabaseError_andCountNoFailure_whenTheLookupFails() {
            when(repository.findAccountInfo(eq(LOGIN), any()))
                    .thenThrow(new QueryTimeoutException("statement timeout"));

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isEqualTo(Refused.DATABASE_ERROR);
            verify(addressBans, never()).loginFailed(anyString());
        }

        @Test
        void authenticate_shouldAskToComeLater_andCountNoFailure_whenTooManyWaitForAHash() {
            when(repository.findAccountInfo(eq(LOGIN), any()))
                    .thenReturn(Optional.of(account(ENCODER.encode("secret"))));
            doThrow(mock(PasswordHashRefusedException.class)).when(encoder).matches(any(), anyString());

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isEqualTo(Refused.DATABASE_ERROR);
            verify(addressBans, never()).loginFailed(anyString());
        }

        @Test
        void authenticate_shouldRefuseWithoutHashing_whenTheAccountIsHeldForThisSource() {
            when(repository.findAccountInfo(eq(LOGIN), any()))
                    .thenReturn(Optional.of(account(ENCODER.encode("secret")).toBuilder()
                            .lastIp("198.51.100.9")
                            .build()));
            holdTheAccount();
            clearInvocations(encoder);

            final AccountAuthentication actual = service.authenticate(ADDRESS, LOGIN, "secret");

            assertThat(actual).isEqualTo(Refused.ACCOUNT_HELD);
            verify(encoder, never()).matches(any(), any());
            verify(addressBans, never()).loginFailed(anyString());
        }

        @Test
        void authenticate_shouldLogIn_whenTheAccountIsHeld_fromTheSourceOfItsLastAddress() {
            final AccountInfo stored = account(ENCODER.encode("secret")).toBuilder()
                    .lastIp(ADDRESS)
                    .build();
            when(repository.findAccountInfo(eq(LOGIN), any())).thenReturn(Optional.of(stored));
            holdTheAccount();

            assertThat(service.authenticate(ADDRESS, LOGIN, "secret")).isEqualTo(new Authenticated(stored));
        }

        private void holdTheAccount() {
            for (int i = 0; i <= properties.loginBackoff().accountFailuresPerMinute(); i++) {
                loginBackoff.failed(LOGIN);
            }
        }

        private static AccountInfo account(String passwordHash) {
            return AccountInfo.builder()
                    .id(ACCOUNT)
                    .login(LOGIN)
                    .passwordHash(passwordHash)
                    .accessLevel(0)
                    .lastServer(SERVER)
                    .build();
        }
    }

    @Nested
    class ChangeAccessLevel {
        @Test
        void changeAccessLevel_shouldStoreTheLevel_andReportItCommitted() {
            when(repository.updateAccessLevel(ACCOUNT, -1, ISSUED)).thenReturn(true);

            final boolean actual = service.changeAccessLevel(ACCOUNT, -1, ISSUED, SERVER);

            assertThat(actual).isTrue();
            verify(repository).updateAccessLevel(ACCOUNT, -1, ISSUED);
        }

        @Test
        void changeAccessLevel_shouldReportItCommitted_andChangeNothingElse_whenTheAccountIsUnknown() {
            final boolean actual = service.changeAccessLevel(ACCOUNT, -1, ISSUED, SERVER);

            assertThat(actual).as("nothing to try again").isTrue();
            verify(repository).updateAccessLevel(ACCOUNT, -1, ISSUED);
            verifyNoInteractions(addressBans);
        }

        @Test
        void changeAccessLevel_shouldReportItCommitted_whenACommandIssuedLaterSetTheLevel() {
            when(repository.exists(ACCOUNT)).thenReturn(true);

            final boolean actual = service.changeAccessLevel(ACCOUNT, -1, ISSUED, SERVER);

            assertThat(actual).as("the game server may forget it").isTrue();
        }

        @Test
        void changeAccessLevel_shouldReportItNotCommitted_whenTheStoreFails() {
            when(repository.updateAccessLevel(ACCOUNT, -1, ISSUED))
                    .thenThrow(new QueryTimeoutException("statement timeout"));

            final boolean actual = service.changeAccessLevel(ACCOUNT, -1, ISSUED, SERVER);

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SetBannedUntil {
        @ParameterizedTest(name = "online there: {0}")
        @ValueSource(booleans = {true, false})
        void setBannedUntil_shouldStoreTheGivenTime_whetherTheAccountIsOnTheServerOrNot(boolean onServer) {
            final Instant until = Instant.now().plus(THIRTY_MINUTES);
            when(repository.updateBannedUntil(ACCOUNT, until, ISSUED)).thenReturn(true);

            final boolean actual = service.setBannedUntil(ACCOUNT, until, ISSUED, null, onServer, SERVER);

            assertThat(actual).isTrue();
            verify(repository).updateBannedUntil(ACCOUNT, until, ISSUED);
            verifyNoInteractions(addressBans);
        }

        @Test
        void setBannedUntil_shouldClearTheBan_whenNoTimeIsGiven() {
            when(repository.updateBannedUntil(ACCOUNT, null, ISSUED)).thenReturn(true);

            final boolean actual = service.setBannedUntil(ACCOUNT, null, ISSUED, "10.0.0.7", false, SERVER);

            assertThat(actual).isTrue();
            verify(repository).updateBannedUntil(ACCOUNT, null, ISSUED);
            verifyNoInteractions(addressBans);
        }

        @Test
        void setBannedUntil_shouldBanTheAddressUntilTheSameTime() {
            final Instant until = Instant.now().plus(THIRTY_MINUTES);
            when(repository.updateBannedUntil(ACCOUNT, until, ISSUED)).thenReturn(true);

            service.setBannedUntil(ACCOUNT, until, ISSUED, "10.0.0.7", false, SERVER);

            final ArgumentCaptor<Long> millis = ArgumentCaptor.captor();
            verify(addressBans).add(eq("10.0.0.7"), millis.capture());
            assertThat(millis.getValue())
                    .isLessThanOrEqualTo(THIRTY_MINUTES.toMillis())
                    .isGreaterThan(THIRTY_MINUTES.minusSeconds(5).toMillis());
        }

        @Test
        void setBannedUntil_shouldBanNoAddress_whenTheTimeHasPassed() {
            final Instant until = Instant.now().minus(THIRTY_MINUTES);

            service.setBannedUntil(ACCOUNT, until, ISSUED, "10.0.0.7", false, SERVER);

            verify(repository).updateBannedUntil(ACCOUNT, until, ISSUED);
            verifyNoInteractions(addressBans);
        }

        @Test
        void setBannedUntil_shouldReportItCommitted_andBanNoAddress_whenACommandIssuedLaterSetTheBan() {
            final Instant until = Instant.now().plus(THIRTY_MINUTES);
            when(repository.exists(ACCOUNT)).thenReturn(true);

            final boolean actual = service.setBannedUntil(ACCOUNT, until, ISSUED, "10.0.0.7", false, SERVER);

            assertThat(actual).as("the game server may forget it").isTrue();
            verifyNoInteractions(addressBans);
        }

        @Test
        void setBannedUntil_shouldReportItCommitted_andStillBanTheAddress_whenTheAccountIsUnknown() {
            final Instant until = Instant.now().plus(THIRTY_MINUTES);

            final boolean actual = service.setBannedUntil(ACCOUNT, until, ISSUED, "10.0.0.7", false, SERVER);

            assertThat(actual).isTrue();
            verify(addressBans).add(eq("10.0.0.7"), anyLong());
        }

        @Test
        void setBannedUntil_shouldReportItNotCommitted_andStillBanTheAddress_whenTheStoreFails() {
            final Instant until = Instant.now().plus(THIRTY_MINUTES);
            when(repository.updateBannedUntil(ACCOUNT, until, ISSUED))
                    .thenThrow(new QueryTimeoutException("statement timeout"));

            final boolean actual = service.setBannedUntil(ACCOUNT, until, ISSUED, "10.0.0.7", true, SERVER);

            assertThat(actual).isFalse();
            verify(addressBans).add(eq("10.0.0.7"), anyLong());
        }
    }

    @Nested
    class ReportRoute {
        @Test
        void reportRoute_shouldStoreTheAddressAndTheFirstFourHops_whenTheAccountIsOnTheServer() {
            service.reportRoute(
                    ACCOUNT,
                    "10.0.0.1",
                    Arrays.asList("10.0.0.2", null, "10.0.0.4", "10.0.0.5", "10.0.0.6"),
                    true,
                    SERVER);

            verify(repository).updateTracert(ACCOUNT, "10.0.0.1", "10.0.0.2", null, "10.0.0.4", "10.0.0.5");
        }

        @Test
        void reportRoute_shouldLeaveMissingHopsEmpty() {
            service.reportRoute(ACCOUNT, null, List.of("10.0.0.2"), true, SERVER);

            verify(repository).updateTracert(ACCOUNT, null, "10.0.0.2", null, null, null);
        }

        @Test
        void reportRoute_shouldBeRefused_whenTheAccountIsNotOnTheServer() {
            service.reportRoute(ACCOUNT, "10.0.0.1", List.of("10.0.0.2"), false, SERVER);

            verifyNoInteractions(repository);
        }
    }

    @Nested
    class ChangePassword {
        @Test
        void changePassword_shouldStoreANewHash_whenTheCurrentPasswordMatches() {
            final String current = ENCODER.encode("old-pass");
            when(repository.findPassword(ACCOUNT)).thenReturn(Optional.of(current));
            when(repository.replacePassword(eq(ACCOUNT), eq(current), anyString()))
                    .thenReturn(true);

            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.CHANGED);
            final ArgumentCaptor<String> hash = ArgumentCaptor.captor();
            verify(repository).replacePassword(eq(ACCOUNT), eq(current), hash.capture());
            assertThat(ENCODER.matches("new-pass", hash.getValue())).isTrue();
        }

        @Test
        void changePassword_shouldAnswerMismatch_andChangeNothing_whenTheCurrentPasswordDiffers() {
            when(repository.findPassword(ACCOUNT)).thenReturn(Optional.of(ENCODER.encode("other-pass")));

            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.WRONG_CURRENT_PASSWORD);
            verify(repository, never()).replacePassword(any(), anyString(), anyString());
        }

        @Test
        void changePassword_shouldAnswerFailed_whenAnotherChangeWonTheRace() {
            when(repository.findPassword(ACCOUNT)).thenReturn(Optional.of(ENCODER.encode("old-pass")));

            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.FAILED);
        }

        @Test
        void changePassword_shouldAnswerFailed_whenTheAccountIsUnknown() {
            when(repository.findPassword(ACCOUNT)).thenReturn(Optional.empty());

            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.FAILED);
            verify(repository, never()).replacePassword(any(), anyString(), anyString());
        }

        @ParameterizedTest(name = "old \"{0}\", new \"{1}\"")
        @CsvSource({"'', new-pass", "old-pass, ''"})
        void changePassword_shouldAnswerInvalidData_whenAPasswordIsEmpty(String oldPassword, String newPassword) {
            final PasswordChangeOutcome actual = changePassword(oldPassword, newPassword, true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.INVALID);
            verifyNoInteractions(repository);
        }

        @ParameterizedTest(name = "new \"{0}\"")
        @ValueSource(strings = {"seventeen_bytes_p", "пароль_пароль", " new-pass", "new-pass ", "   "})
        void changePassword_shouldAnswerInvalidData_andChangeNothing_whenTheClientCannotSendTheNewPassword(
                String newPassword) {
            final PasswordChangeOutcome actual = changePassword("old-pass", newPassword, true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.INVALID);
            verifyNoInteractions(repository);
        }

        @Test
        void changePassword_shouldAnswerFailed_whenTheStoreFails() {
            when(repository.findPassword(ACCOUNT)).thenThrow(new QueryTimeoutException("statement timeout"));

            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", true);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.FAILED);
        }

        @Test
        void changePassword_shouldAnswerFailed_andChangeNothing_whenTheAccountIsNotOnTheServer() {
            final PasswordChangeOutcome actual = changePassword("old-pass", "new-pass", false);

            assertThat(actual).isEqualTo(PasswordChangeOutcome.FAILED);
            verifyNoInteractions(repository);
        }

        private PasswordChangeOutcome changePassword(String oldPassword, String newPassword, boolean onServer) {
            return service.changePassword(ACCOUNT, "Hero", oldPassword, newPassword, onServer, SERVER);
        }
    }
}
