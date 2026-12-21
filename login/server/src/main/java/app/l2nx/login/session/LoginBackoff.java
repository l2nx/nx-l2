/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.session;

import app.l2nx.gslink.Logins;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.network.channel.guard.SourceAddress;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Slows password guessing per account and {@link SourceAddress source}; a per-account bound catches guesses spread
 * over many sources, except from the account's last-login source. Settings: {@link LoginProperties.Backoff}.
 */
@Component
@RequiredArgsConstructor
public class LoginBackoff {
    private static final Duration MINUTE = Duration.ofMinutes(1);
    private static final long MAX_ENTRIES = 100_000;

    private final LoginProperties properties;

    Ticker ticker = Ticker.systemTicker();

    /**
     * Retained {@code max} past its backoff so a returning source keeps doubling instead of restarting at
     * {@code initial}.
     */
    private final Cache<Attempts, Streak> streaks = Caffeine.newBuilder()
            .maximumSize(MAX_ENTRIES)
            .expireAfter(Expiry.writing(this::streakRetention))
            .ticker(() -> ticker.read())
            .build();

    private final Cache<String, AccountFailures> accounts = Caffeine.newBuilder()
            .maximumSize(MAX_ENTRIES)
            .expireAfter(Expiry.writing(this::accountRetention))
            .ticker(() -> ticker.read())
            .build();

    /**
     * Takes the attempt before the password check, counted as failed, so parallel connections of one source cannot
     * run side by side; {@link #succeeded} resets it, {@link #released} gives it back.
     *
     * @return {@code false} while backed off: refuse without checking the password
     */
    public boolean tryAttempt(String address, String login) {
        final long now = ticker.read();
        final boolean[] taken = {false};
        streaks.asMap().compute(attempts(address, Logins.normalize(login)), (key, streak) -> {
            if ((streak != null) && pending(streak.untilNanos(), now)) {
                return streak;
            }
            taken[0] = true;
            final Duration backoff =
                    (streak == null) ? properties.loginBackoff().initial() : doubled(streak);
            return Streak.builder()
                    .backoff(backoff)
                    .untilNanos(now + backoff.toNanos())
                    .previous(
                            (streak == null)
                                    ? null
                                    : streak.toBuilder().previous(null).build())
                    .build();
        });
        return taken[0];
    }

    public void succeeded(String address, String login) {
        streaks.invalidate(attempts(address, Logins.normalize(login)));
    }

    public void released(String address, String login) {
        streaks.asMap()
                .computeIfPresent(attempts(address, Logins.normalize(login)), (key, streak) -> streak.previous());
    }

    /**
     * Checked after the account is read, before its password: a guess spread over many sources must not lock the
     * owner out of the address they last logged in from.
     *
     * @param knownAddress the account's last successful login address, {@code null} for none
     */
    public boolean accountHeld(String address, String login, String knownAddress) {
        final AccountFailures failures = accounts.getIfPresent(Logins.normalize(login));
        if ((failures == null) || !pending(failures.untilNanos(), ticker.read())) {
            return false;
        }
        return (knownAddress == null) || !SourceAddress.key(knownAddress).equals(SourceAddress.key(address));
    }

    public void failed(String login) {
        final LoginProperties.Backoff settings = properties.loginBackoff();
        final long now = ticker.read();
        accounts.asMap().compute(Logins.normalize(login), (key, old) -> {
            final boolean fresh = (old == null) || ((now - old.windowStartNanos()) >= MINUTE.toNanos());
            final int failures = fresh ? 1 : old.failures() + 1;
            final long until = (failures > settings.accountFailuresPerMinute())
                    ? now + settings.accountBackoff().toNanos()
                    : (old == null) ? now : old.untilNanos();
            return AccountFailures.builder()
                    .windowStartNanos(fresh ? now : old.windowStartNanos())
                    .failures(failures)
                    .untilNanos(until)
                    .build();
        });
    }

    /** Ticker readings may be negative and only their difference counts. */
    private static boolean pending(long untilNanos, long now) {
        return (untilNanos - now) > 0;
    }

    private Duration doubled(Streak streak) {
        final Duration doubled = streak.backoff().multipliedBy(2);
        final Duration max = properties.loginBackoff().max();
        return (doubled.compareTo(max) < 0) ? doubled : max;
    }

    private static Attempts attempts(String address, String account) {
        return Attempts.builder()
                .account(account)
                .source(SourceAddress.key(address))
                .build();
    }

    /** Read per write: field initializers run before {@code properties} is set. */
    private Duration streakRetention(Attempts key, Streak streak) {
        return streak.backoff().plus(properties.loginBackoff().max());
    }

    /** Outlives both the minute window and a backoff set at its end. */
    private Duration accountRetention(String account, AccountFailures failures) {
        return MINUTE.plus(properties.loginBackoff().accountBackoff());
    }

    @Builder(toBuilder = true)
    private record Attempts(String account, String source) {}

    /** @param previous the streak before this attempt, {@code null} for none; its own {@code previous} is dropped */
    @Builder(toBuilder = true)
    private record Streak(Duration backoff, long untilNanos, Streak previous) {}

    @Builder(toBuilder = true)
    private record AccountFailures(long windowStartNanos, int failures, long untilNanos) {}
}
