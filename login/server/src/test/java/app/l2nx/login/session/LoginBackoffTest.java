/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.session;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.config.TestLoginProperties;
import java.io.File;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoginBackoffTest {
    private static final String SOURCE = "203.0.113.7";
    private static final String OTHER_SOURCE = "198.51.100.9";
    private static final String LOGIN = "hero";

    private final LoginProperties properties = TestLoginProperties.create(new File("."));
    private final LoginBackoff backoff = new LoginBackoff(properties);
    private final AtomicLong nanos = new AtomicLong();

    @BeforeEach
    void clock() {
        backoff.ticker = nanos::get;
    }

    @Nested
    class TryAttempt {
        @Test
        void tryAttempt_shouldRefuseTheSourceOnTheAccount_untilTheInitialDelayPasses() {
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();

            assertThat(backoff.tryAttempt(SOURCE, "Hero"))
                    .as("the login normalized")
                    .isFalse();
            advance(properties.loginBackoff().initial().minusNanos(1));
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isFalse();
            advance(Duration.ofNanos(1));
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
        }

        @Test
        void tryAttempt_shouldDoubleTheBackoff_upToTheCap() {
            final Duration max = properties.loginBackoff().max();
            Duration expected = properties.loginBackoff().initial();
            for (int attempt = 1; attempt <= 13; attempt++) {
                assertThat(backoff.tryAttempt(SOURCE, LOGIN))
                        .as("attempt %d", attempt)
                        .isTrue();

                advance(expected.minusNanos(1));
                assertThat(backoff.tryAttempt(SOURCE, LOGIN))
                        .as("attempt %d, before %s", attempt, expected)
                        .isFalse();
                advance(Duration.ofNanos(1));
                expected = expected.multipliedBy(2).compareTo(max) > 0 ? max : expected.multipliedBy(2);
            }
        }

        @Test
        void tryAttempt_shouldStartFromTheInitialDelay_whenTheCapPassedAfterTheBackoff() {
            backoff.tryAttempt(SOURCE, LOGIN);
            advance(properties
                    .loginBackoff()
                    .initial()
                    .plus(properties.loginBackoff().max()));

            backoff.tryAttempt(SOURCE, LOGIN);

            advance(properties.loginBackoff().initial());
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
        }

        @Test
        void tryAttempt_shouldLetAnotherSourceIn_whileOneIsBackedOff() {
            backoff.tryAttempt(SOURCE, LOGIN);

            assertThat(backoff.tryAttempt(OTHER_SOURCE, LOGIN)).isTrue();
            assertThat(backoff.tryAttempt(SOURCE, "another"))
                    .as("another account")
                    .isTrue();
        }
    }

    @Nested
    class Succeeded {
        @Test
        void succeeded_shouldResetTheBackoffOfThatSource() {
            for (int i = 0; i < 3; i++) {
                backoff.tryAttempt(SOURCE, LOGIN);
                advance(properties.loginBackoff().max());
            }

            backoff.succeeded(SOURCE, "Hero");
            backoff.tryAttempt(SOURCE, LOGIN);

            advance(properties.loginBackoff().initial());
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
        }
    }

    @Nested
    class Released {
        @Test
        void released_shouldLetTheSourceTryAgainAtOnce_whenItWasTheFirstAttempt() {
            backoff.tryAttempt(SOURCE, LOGIN);

            backoff.released(SOURCE, "Hero");

            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
            advance(properties.loginBackoff().initial());
            assertThat(backoff.tryAttempt(SOURCE, LOGIN))
                    .as("the backoff not raised")
                    .isTrue();
        }

        @Test
        void released_shouldKeepTheBackoffOfTheEarlierFailures() {
            backoff.tryAttempt(SOURCE, LOGIN);
            advance(properties.loginBackoff().initial());
            backoff.tryAttempt(SOURCE, LOGIN);

            backoff.released(SOURCE, LOGIN);

            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
            final Duration doubled = properties.loginBackoff().initial().multipliedBy(2);
            advance(doubled.minusNanos(1));
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isFalse();
            advance(Duration.ofNanos(1));
            assertThat(backoff.tryAttempt(SOURCE, LOGIN)).isTrue();
        }
    }

    @Nested
    class AccountHeld {
        private static final String KNOWN_IPV6 = "2001:db8:1:2::1";

        @Test
        void accountHeld_shouldHoldEverySourceShortly_whenTheAccountFailsTooOftenInAMinute() {
            final int limit = properties.loginBackoff().accountFailuresPerMinute();
            for (int i = 0; i < limit; i++) {
                backoff.failed(LOGIN);
            }
            assertThat(backoff.accountHeld(OTHER_SOURCE, LOGIN, null))
                    .as("at the limit")
                    .isFalse();

            backoff.failed("Hero");

            assertThat(backoff.accountHeld(SOURCE, LOGIN, null)).isTrue();
            advance(properties.loginBackoff().accountBackoff());
            assertThat(backoff.accountHeld(SOURCE, LOGIN, null)).isFalse();
        }

        @Test
        void accountHeld_shouldCountTheFailuresOfAFreshMinute_fromZero() {
            final int limit = properties.loginBackoff().accountFailuresPerMinute();
            for (int i = 0; i < limit; i++) {
                backoff.failed(LOGIN);
            }
            advance(Duration.ofMinutes(1));

            backoff.failed(LOGIN);

            assertThat(backoff.accountHeld(SOURCE, LOGIN, null)).isFalse();
        }

        @ParameterizedTest(name = "{0} with known {1}: held {2}")
        @CsvSource({
            SOURCE + ", " + SOURCE + ", false",
            "2001:db8:1:2::9, " + KNOWN_IPV6 + ", false",
            OTHER_SOURCE + ", " + SOURCE + ", true",
            "2001:db8:1:3::1, " + KNOWN_IPV6 + ", true"
        })
        void accountHeld_shouldLetOnlyTheSourceOfTheKnownAddressIn(String address, String known, boolean expected) {
            for (int i = 0; i <= properties.loginBackoff().accountFailuresPerMinute(); i++) {
                backoff.failed(LOGIN);
            }

            assertThat(backoff.accountHeld(address, LOGIN, known)).isEqualTo(expected);
        }
    }

    private void advance(Duration duration) {
        nanos.addAndGet(duration.toNanos());
    }
}
