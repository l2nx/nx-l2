/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.config.TestLoginProperties;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.io.File;
import java.net.InetAddress;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;

class AddressBansTest {
    private static final String ADDRESS = "203.0.113.7";
    private static final long CENTURY_NANOS = Duration.ofDays(36_500).toNanos();

    private final LoginProperties properties = TestLoginProperties.create(new File("."));
    private final AtomicLong nanos = new AtomicLong();
    private final AddressBans bans = bans(properties);

    @BeforeEach
    void driveTheClock() {
        bans.ticker = nanos::get;
    }

    @Nested
    class IsBanned {
        @Test
        void isBanned_shouldMatchTheWholeSlash64_ofAnIpv6Ban() {
            bans.add("2001:db8:0:0:0:0:0:1", 0);

            assertThat(bans.isBanned(InetAddress.ofLiteral("2001:db8::1"))).isTrue();
            assertThat(bans.isBanned(InetAddress.ofLiteral("2001:db8::ffff:2"))).isTrue();
            assertThat(bans.isBanned(InetAddress.ofLiteral("2001:db8:0:1::1"))).isFalse();
        }

        @ParameterizedTest(name = "ban {0}, client {1}")
        @CsvSource({"2001:db8::1, 2001:db8:0:0:0:0:0:1", "2001:db8:0:0:0:0:0:1, 2001:db8::1", "2001:DB8::1, 2001:db8::1"
        })
        void isBanned_shouldMatch_whateverIpv6FormTheBanUses(String ban, String client) {
            bans.add(ban, 0);

            assertThat(bans.isBanned(InetAddress.ofLiteral(client))).isTrue();
        }

        @Test
        void isBanned_shouldEndATemporaryBan_whenItsDurationPassed() {
            bans.add(ADDRESS, 60_000);

            nanos.addAndGet(Duration.ofSeconds(60).toNanos() - 1);
            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();

            nanos.incrementAndGet();
            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isFalse();
        }

        @ParameterizedTest(name = "listed {0}: {1} banned {2}")
        @CsvSource({
            "10.1.2.0/24, 10.1.2.7, true",
            "10.1.2.0/24, 10.1.3.7, false",
            "10.1.2.7, 10.1.2.7, true",
            "10.1.2.7, 10.1.2.8, false",
            "2001:db8:aa::/48, 2001:db8:aa:ff::1, true",
            "2001:db8:aa::/48, 2001:db8:ab::1, false",
            "2001:db8::1, 2001:db8::ffff, true",
            "2001:db8::1, 2001:db8:0:1::1, false"
        })
        void isBanned_shouldMatchTheListedAddresses(String listed, String client, boolean expected) {
            final AddressBans actual = bans(listing(listed));

            assertThat(actual.isBanned(InetAddress.ofLiteral(client))).isEqualTo(expected);
        }
    }

    @Nested
    class Listed {
        @ParameterizedTest(name = "\"{0}\"")
        @CsvSource({"localhost", "10.1.2.0/33", "10.1.2.0/x"})
        void addressBans_shouldRefuseToStart_whenAListedAddressIsNoIpLiteralOrPrefix(String listed) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> bans(listing(listed)))
                    .withMessageContaining("l2nx.login.ban.addresses");
        }
    }

    @Nested
    class Add {
        @Test
        void add_shouldRefuseAHostName_withoutResolvingIt() {
            assertThat(bans.add("localhost", 0)).isFalse();
            assertThat(bans.isBanned(InetAddress.getLoopbackAddress())).isFalse();
        }

        @ParameterizedTest(name = "{0} ms, then {1} ms")
        @CsvSource({"60000, 3600000", "3600000, 60000"})
        void add_shouldKeepTheLaterEnd_whenTheAddressIsAlreadyBanned(long first, long second) {
            bans.add(ADDRESS, first);
            bans.add(ADDRESS, second);

            nanos.addAndGet(Duration.ofMillis(Math.max(first, second)).toNanos() - 1);
            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();

            nanos.incrementAndGet();
            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isFalse();
        }

        @ParameterizedTest(name = "{0} ms, then {1} ms")
        @CsvSource({"0, 60000", "60000, 0"})
        void add_shouldKeepThePermanentBan_whenTheAddressIsAlsoBannedForATime(long first, long second) {
            bans.add(ADDRESS, first);
            bans.add(ADDRESS, second);

            nanos.addAndGet(CENTURY_NANOS);

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }

        @Test
        void add_shouldBanAgain_whenTheEarlierBanHasEnded() {
            bans.add(ADDRESS, 1_000);
            nanos.addAndGet(Duration.ofSeconds(2).toNanos());

            assertThat(bans.add(ADDRESS, 60_000)).isTrue();

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }

        @Test
        void add_shouldBanPermanently_whenTheEndWouldOverflow() {
            bans.add(ADDRESS, Long.MAX_VALUE - 1);

            nanos.addAndGet(CENTURY_NANOS);

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }
    }

    @Nested
    class LoginFailed {
        @Test
        void loginFailed_shouldBanTheAddress_atTheConfiguredCount() {
            failLogins(properties.ban().failedLogins() - 1);
            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isFalse();

            bans.loginFailed(ADDRESS);

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }

        @Test
        void loginFailed_shouldWarnOncePerThreshold_whenTheAddressCannotBeBanned() {
            final String local = "local:login-failed-test";
            final Logger logger = (Logger) LoggerFactory.getLogger(AddressBans.class);
            final ListAppender<ILoggingEvent> logs = new ListAppender<>();
            logs.start();
            logger.addAppender(logs);
            try {
                for (int i = 0; i < (2 * properties.ban().failedLogins()) - 1; i++) {
                    bans.loginFailed(local);
                }
            } finally {
                logger.detachAppender(logs);
            }

            // Parallel tests log through the same logger: only this source's events count.
            assertThat(logs.list)
                    .filteredOn(event -> (event.getArgumentArray() != null)
                            && Arrays.asList(event.getArgumentArray()).contains(local))
                    .extracting(ILoggingEvent::getLevel)
                    .containsExactly(Level.WARN);
        }

        @Test
        void loginFailed_shouldCountTheFailuresOfAnIpv6Slash64Together() {
            for (int i = 0; i < properties.ban().failedLogins(); i++) {
                bans.loginFailed("2001:db8::" + (i + 1));
            }

            assertThat(bans.isBanned(InetAddress.ofLiteral("2001:db8::ffff"))).isTrue();
        }

        @Test
        void loginFailed_shouldCountAFreshStreak_whenTheWindowPassesWithoutAFailure() {
            failLogins(properties.ban().failedLogins() - 1);

            nanos.addAndGet(properties.ban().failedLoginsWindow().toNanos());
            failLogins(properties.ban().failedLogins() - 1);

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isFalse();
        }

        @Test
        void loginFailed_shouldBanTheAddress_whenEachFailureFallsWithinTheWindowOfThePreviousOne() {
            final long step = properties.ban().failedLoginsWindow().toNanos() - 1;

            for (int i = 0; i < properties.ban().failedLogins(); i++) {
                bans.loginFailed(ADDRESS);
                nanos.addAndGet(step);
            }

            assertThat(bans.isBanned(InetAddress.ofLiteral(ADDRESS))).isTrue();
        }

        private void failLogins(int count) {
            for (int i = 0; i < count; i++) {
                bans.loginFailed(ADDRESS);
            }
        }
    }

    private LoginProperties listing(String listed) {
        return properties.toBuilder()
                .ban(properties.ban().toBuilder().addresses(List.of(listed)).build())
                .build();
    }

    private static AddressBans bans(LoginProperties properties) {
        return new AddressBans(properties);
    }
}
