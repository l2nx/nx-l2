/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.login.account;

import app.l2nx.logging.RateLimitedLog;
import app.l2nx.login.account.AccountAuthentication.Authenticated;
import app.l2nx.login.account.AccountAuthentication.Refused;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.protocol.LoginVariant;
import app.l2nx.login.session.AddressBans;
import app.l2nx.login.session.LoginBackoff;
import app.l2nx.password.PasswordHashRefusedException;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * The GS-link secret authenticates the game server, so it may change any account; only requests acting for the
 * player itself need the account on that server.
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class AccountService implements InitializingBean {
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final AccountRepository repository;
    private final AddressBans addressBans;
    private final LoginBackoff loginBackoff;
    private final PasswordEncoder encoder;
    private final LoginProperties properties;

    /**
     * Matched against on an unknown login or an unreadable stored hash. Encoded once at bean initialisation, so the
     * first such login spends one hash like any other, not two.
     */
    private String unknownAccountHash;

    /** A new password must reach the server through every variant it serves, or a client could not log in with it. */
    private Set<LoginVariant> servedVariants;

    @Override
    public void afterPropertiesSet() {
        unknownAccountHash = encoder.encode("unknown-account");
        servedVariants = EnumSet.noneOf(LoginVariant.class);
        properties.client().ports().forEach(port -> servedVariants.add(port.variant()));
    }

    /**
     * Creates an unknown account when {@code auto-create-accounts} is on. A stored hash weaker than the encoder's
     * current parameters is replaced by a fresh one on a successful login.
     */
    public AccountAuthentication authenticate(String address, String login, String password) {
        try {
            final Optional<AccountInfo> stored = repository.findAccountInfo(login, Instant.now());
            if (loginBackoff.accountHeld(
                    address, login, stored.map(AccountInfo::lastIp).orElse(null))) {
                return Refused.ACCOUNT_HELD;
            }
            if (stored.isEmpty()) {
                return properties.autoCreateAccounts() ? create(address, login, password) : unknown(address, password);
            }
            final AccountInfo info = stored.get();
            if (!matches(password, info)) {
                addressBans.loginFailed(address);
                return Refused.WRONG_PASSWORD;
            }
            if (encoder.upgradeEncoding(info.passwordHash())) {
                upgrade(info, password);
            }
            return new Authenticated(info);
        } catch (PasswordHashRefusedException e) {
            // Many at once: whoever comes while the queue is full.
            if (RATE.tryAcquire("password-hash-refused")) {
                log.warn(
                        "Refused the login of account '{}' and maybe others: too many wait for a password check.",
                        login);
            }
            return Refused.DATABASE_ERROR;
        } catch (DataAccessException e) {
            log.warn("Could not authenticate account '{}'.", login, e);
            return Refused.DATABASE_ERROR;
        }
    }

    /** A stored hash the encoder cannot read is a wrong password that costs the same hash as {@link #unknown}. */
    private boolean matches(String password, AccountInfo info) {
        try {
            return encoder.matches(password, info.passwordHash());
        } catch (IllegalArgumentException e) {
            log.warn("Could not check the password of account '{}': {}", info.login(), e.getMessage());
            encoder.matches(password, unknownAccountHash);
            return false;
        }
    }

    private AccountAuthentication create(String address, String login, String password) {
        final String passwordHash = encoder.encode(password);
        final UUID id = repository.create(login, passwordHash, Instant.now(), address);
        log.info("Auto created account '{}'.", login);
        return new Authenticated(AccountInfo.builder()
                .id(id)
                .login(login)
                .passwordHash(passwordHash)
                .accessLevel(0)
                .lastServer(0)
                .lastIp(address)
                .build());
    }

    /**
     * Spends one hash on an unknown login so the answer time does not tell which logins exist.
     */
    private AccountAuthentication unknown(String address, String password) {
        encoder.matches(password, unknownAccountHash);
        addressBans.loginFailed(address);
        return Refused.WRONG_PASSWORD;
    }

    private void upgrade(AccountInfo info, String password) {
        try {
            // A lost race means the password changed meanwhile; the next login upgrades the new hash.
            if (repository.replacePassword(info.id(), info.passwordHash(), encoder.encode(password))) {
                log.info("Upgraded the password hash of account '{}'.", info.login());
            }
        } catch (DataAccessException | PasswordHashRefusedException e) {
            log.warn("Could not upgrade the password hash of account '{}'.", info.login(), e);
        }
    }

    /**
     * Applies to any account, online or not: a level of -1 is the permanent ban.
     * @return whether the game server may forget the change: stored, or nothing to store for an unknown account or
     *     after a later command
     */
    public boolean changeAccessLevel(UUID accountId, int level, Instant issuedAt, int serverId) {
        try {
            switch (outcome(repository.updateAccessLevel(accountId, level, issuedAt), accountId)) {
                case APPLIED ->
                    log.info("Game server {} set the access level of account {} to {}.", serverId, accountId, level);
                case STALE ->
                    log.info(
                            "Skipped the access level {} of account {} from game server {}: a command issued later"
                                    + " set it.",
                            level,
                            accountId,
                            serverId);
                case UNKNOWN_ACCOUNT ->
                    log.warn("Game server {} set the access level of unknown account {}.", serverId, accountId);
            }
            return true;
        } catch (DataAccessException e) {
            log.warn("Could not set the access level of account {} from game server {}.", accountId, serverId, e);
            return false;
        }
    }

    /**
     * Applies to any account, online or not, as {@link #changeAccessLevel} does.
     * @param bannedUntil {@code null} lifts the ban
     * @param ip the address to ban until the same time, {@code null} for none; not banned when a later command set
     *     the account's ban
     * @param onServer whether the account is on the requesting game server, for the log
     * @return whether the game server may forget the ban, as for {@link #changeAccessLevel}
     */
    public boolean setBannedUntil(
            UUID accountId, Instant bannedUntil, Instant issuedAt, String ip, boolean onServer, int serverId) {
        final Outcome outcome = banAccount(accountId, bannedUntil, issuedAt, onServer, serverId);
        if ((outcome != Outcome.STALE) && (ip != null) && (bannedUntil != null)) {
            final Duration left = Duration.between(Instant.now(), bannedUntil);
            if (left.isPositive()) {
                banAddress(accountId, left, ip, serverId);
            }
        }
        return outcome != Outcome.FAILED;
    }

    private Outcome banAccount(UUID accountId, Instant bannedUntil, Instant issuedAt, boolean onServer, int serverId) {
        try {
            final Outcome outcome = outcome(repository.updateBannedUntil(accountId, bannedUntil, issuedAt), accountId);
            switch (outcome) {
                case APPLIED ->
                    log.info(
                            "Game server {} set the ban of account {} to end at {} (online there: {}).",
                            serverId,
                            accountId,
                            (bannedUntil != null) ? bannedUntil : "none, lifted",
                            onServer ? "yes" : "no");
                case STALE ->
                    log.info(
                            "Skipped the ban of account {} from game server {}: a command issued later set it.",
                            accountId,
                            serverId);
                case UNKNOWN_ACCOUNT ->
                    log.warn(
                            "Skipped the account part of a ban from game server {}: account {} does not exist.",
                            serverId,
                            accountId);
            }
            return outcome;
        } catch (DataAccessException e) {
            log.warn("Could not store the ban of account {} from game server {}.", accountId, serverId, e);
            return Outcome.FAILED;
        }
    }

    private Outcome outcome(boolean updated, UUID accountId) {
        if (updated) {
            return Outcome.APPLIED;
        }
        return repository.exists(accountId) ? Outcome.STALE : Outcome.UNKNOWN_ACCOUNT;
    }

    /** Applies whether or not the account ban did: the game server saw the address itself. */
    private void banAddress(UUID accountId, Duration duration, String ip, int serverId) {
        if (addressBans.add(ip, duration.toMillis())) {
            log.info("Game server {} banned address {} of account {} for {}.", serverId, ip, accountId, duration);
        } else {
            log.warn(
                    "Ignored the address ban of account {} from game server {}: '{}' is not an IP address.",
                    accountId,
                    serverId,
                    ip);
        }
    }

    /**
     * Only for an account on the requesting game server: the client reports its own route.
     * @param clientAddress {@code null} when the client reported none
     * @param hops nearest first, a blank hop as {@code null}; hops past the fourth are not stored
     */
    public void reportRoute(UUID accountId, String clientAddress, List<String> hops, boolean onServer, int serverId) {
        if (!onServer) {
            if (RATE.tryAcquire("route")) {
                log.warn("Ignored the route of account {}: not on game server {}.", accountId, serverId);
            }
            return;
        }
        try {
            repository.updateTracert(accountId, clientAddress, hop(hops, 0), hop(hops, 1), hop(hops, 2), hop(hops, 3));
        } catch (DataAccessException e) {
            log.warn("Could not store the route of account {} from game server {}.", accountId, serverId, e);
        }
    }

    private static String hop(List<String> hops, int index) {
        return (index < hops.size()) ? hops.get(index) : null;
    }

    /** Only for an account on the requesting game server: the player changes its own password there. */
    public PasswordChangeOutcome changePassword(
            UUID accountId,
            String characterName,
            String oldPassword,
            String newPassword,
            boolean onServer,
            int serverId) {
        if (!onServer) {
            log.warn(
                    "Refused a password change of account {} requested by player {}: not on game server {}.",
                    accountId,
                    characterName,
                    serverId);
            return PasswordChangeOutcome.FAILED;
        }
        if (oldPassword.isEmpty() || newPassword.isEmpty()) {
            if (RATE.tryAcquire("empty-password")) {
                log.warn(
                        "Refused a password change of account {} requested by player {} on game server {}: an empty"
                                + " password.",
                        accountId,
                        characterName,
                        serverId);
            }
            return PasswordChangeOutcome.INVALID;
        }
        if (!carriedByEveryVariant(newPassword)) {
            log.warn(
                    "Refused a password change of account {} requested by player {} on game server {}: the client"
                            + " cannot send the new password.",
                    accountId,
                    characterName,
                    serverId);
            return PasswordChangeOutcome.INVALID;
        }
        try {
            final String current = repository.findPassword(accountId).orElse(null);
            if (current == null) {
                log.warn(
                        "Refused a password change of unknown account {} requested by player {} on game server {}.",
                        accountId,
                        characterName,
                        serverId);
                return PasswordChangeOutcome.FAILED;
            }
            if (!encoder.matches(oldPassword, current)) {
                if (RATE.tryAcquire("current-password-mismatch")) {
                    log.warn(
                            "Refused a password change of account {} requested by player {} on game server {}: the"
                                    + " current password does not match.",
                            accountId,
                            characterName,
                            serverId);
                }
                return PasswordChangeOutcome.WRONG_CURRENT_PASSWORD;
            }
            if (!repository.replacePassword(accountId, current, encoder.encode(newPassword))) {
                log.warn(
                        "Password change of account {} requested by player {} on game server {} lost a race with"
                                + " another change.",
                        accountId,
                        characterName,
                        serverId);
                return PasswordChangeOutcome.FAILED;
            }
            log.info(
                    "Changed the password of account {} requested by player {} on game server {}.",
                    accountId,
                    characterName,
                    serverId);
            return PasswordChangeOutcome.CHANGED;
        } catch (DataAccessException | IllegalArgumentException | PasswordHashRefusedException e) {
            log.warn(
                    "Error while changing the password of account {} requested by player {} on game server {}.",
                    accountId,
                    characterName,
                    serverId,
                    e);
            return PasswordChangeOutcome.FAILED;
        }
    }

    private boolean carriedByEveryVariant(String password) {
        return servedVariants.stream().allMatch(variant -> variant.carriesPassword(password));
    }

    private enum Outcome {
        APPLIED,
        STALE,
        UNKNOWN_ACCOUNT,
        FAILED
    }
}
