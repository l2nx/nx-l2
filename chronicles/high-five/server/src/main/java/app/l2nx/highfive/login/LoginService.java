/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.login;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.loop.StartupPass;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.login.repository.LoginCommandRepository;
import app.l2nx.highfive.login.system.OnlineAccounts;
import app.l2nx.highfive.login.system.ServerListing;
import app.l2nx.highfive.login.view.AuthenticationFailed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.SessionKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class LoginService {
    public static final String PASSWORD_CHANGE_FAILED = "A problem occurred while changing password!";

    private static volatile LoginService instance;

    private final LoginPort port;
    private final OnlineAccounts accounts;
    private final ServerListing listing;
    private final LoginCommandRepository commands;
    private final BackgroundQueries queries;
    // World loop only: the issue time of the last command built or loaded, null before the first.
    private Instant lastIssuedAt;

    public LoginService(
            LoginPort port,
            OnlineAccounts accounts,
            ServerListing listing,
            LoginCommandRepository commands,
            BackgroundQueries queries) {
        this.port = port;
        this.accounts = accounts;
        this.listing = listing;
        this.commands = commands;
        this.queries = queries;
        instance = this;
    }

    // TODO (#41): callers receive the bean through their constructor (#41).
    public static LoginService getInstance() {
        final LoginService bound = instance;
        if (bound == null) {
            throw new IllegalStateException("LoginService is not bound: the Spring context has not created it");
        }
        return bound;
    }

    /** Holds the login against a second session before the login server names the account. */
    public boolean reserveLogin(String login, GameClient client) {
        return accounts.reserve(login, client);
    }

    public void authenticate(String login, GameClient client, SessionKey key) {
        final UUID requestId = accounts.awaitAuthentication(login, client, key);
        if (!port.authenticate(requestId, login, key)) {
            log.warn("The login server is unreachable, closing the connection of login {}", login);
            accounts.takePending(requestId, client);
            failAuthentication(login, client);
        }
    }

    public void failAuthentication(String login, GameClient client) {
        client.port().emitAndClose(AuthenticationFailed.INSTANCE);
        logout(login, null);
    }

    public void cancelRequests(GameClient client) {
        accounts.cancelRequests(client);
    }

    /** @param accountId {@code null} while the login server has not accepted the session */
    public void logout(String login, UUID accountId) {
        if (login != null) {
            final GameClient released = accounts.release(login);
            if (released != null) {
                released.disconnect();
            }
        }
        if (accountId != null) {
            accounts.leave(accountId);
            port.accountLeft(accountId);
        }
    }

    /** Frees nothing here: a client that entered since the caller found none keeps the account. */
    public void reportAbsent(UUID accountId) {
        port.accountLeft(accountId);
    }

    /**
     * Frees only what this client still holds: a kick or a newer session of the same account may have taken it,
     * so AccountLeft goes out at most once per session.
     */
    public void logout(GameClient client) {
        final String login = client.getAccountName();
        if (login != null) {
            accounts.release(login, client);
        }
        final UUID accountId = client.getAccountId();
        if ((accountId != null) && accounts.leave(accountId, client)) {
            port.accountLeft(accountId);
        }
    }

    public void logoutAll() {
        for (UUID accountId : accounts.leaveAll()) {
            port.accountLeft(accountId);
        }
    }

    public GameClient findClient(UUID accountId) {
        return accountId != null ? accounts.find(accountId) : null;
    }

    /** @return the client waiting for the answer to this request, {@code null} for none */
    public GameClient findRequester(UUID requestId) {
        return accounts.requester(requestId);
    }

    public void reportRoute(UUID accountId, List<String> route) {
        port.reportRoute(accountId, route);
    }

    /** On the startup pass, before the link opens: the commands the login server has not confirmed go out first. */
    @StartupPass
    public void loadCommands() {
        WorldPartition.assertOwner();
        for (LoginCommand command : commands.findAll()) {
            if ((lastIssuedAt == null) || command.issuedAt().isAfter(lastIssuedAt)) {
                lastIssuedAt = command.issuedAt();
            }
            port.sendCommand(command);
        }
    }

    /** A level of -1 is the permanent ban. */
    public LoginCommand accessLevel(UUID accountId, int level) {
        WorldPartition.assertOwner();
        return LoginCommand.builder()
                .accountId(accountId)
                .kind(LoginCommand.Kind.ACCESS_LEVEL)
                .level(level)
                .issuedAt(nextIssuedAt())
                .build();
    }

    /**
     * @param bannedUntil {@code null} lifts the ban
     * @param ip {@code null} bans the account only
     */
    public LoginCommand bannedUntil(UUID accountId, Instant bannedUntil, String ip) {
        WorldPartition.assertOwner();
        return LoginCommand.builder()
                .accountId(accountId)
                .kind(LoginCommand.Kind.BANNED_UNTIL)
                .bannedUntil(bannedUntil)
                .ip(ip)
                .issuedAt(nextIssuedAt())
                .build();
    }

    // A pass has one wall time, and a clock set back must not issue a command before the last one.
    private Instant nextIssuedAt() {
        final Instant now = Instant.ofEpochMilli(ClockBridge.wallMillis());
        if (lastIssuedAt == null) {
            lastIssuedAt = now;
        } else {
            final Instant next = lastIssuedAt.plus(1, ChronoUnit.MICROS);
            lastIssuedAt = now.isAfter(next) ? now : next;
        }
        return lastIssuedAt;
    }

    /**
     * Off the loop, inside the transaction of the game record the command belongs to.
     *
     * @return the stored command under a fresh id per attempt: a retry after a lost commit answer stores a copy the
     *     login server skips, instead of failing on the id
     */
    public LoginCommand storeCommand(LoginCommand command) {
        return commands.save(command.toBuilder().commandId(EntityIds.next()).build());
    }

    /** After the commit of {@link #storeCommand}. */
    public void sendCommand(LoginCommand command) {
        port.sendCommand(command);
    }

    /** For a command that belongs to no game record: stored on its own, tried again until stored, then sent. */
    public void issueCommand(LoginCommand command) {
        queries.runUntilCommitted(
                "Store of the " + command.kind() + " command of account " + command.accountId(),
                () -> storeCommand(command),
                WorldPartition::offer,
                port::sendCommand);
    }

    public boolean changePassword(GameClient client, String characterName, String oldPassword, String newPassword) {
        // Awaited before the request goes out: the answer may arrive before the port call returns.
        final UUID requestId = accounts.awaitPasswordChange(client);
        if (!port.changePassword(requestId, client.getAccountId(), characterName, oldPassword, newPassword)) {
            accounts.takePasswordChange(requestId, client);
            return false;
        }
        return true;
    }

    public Map<ListingAttribute, Integer> listing() {
        return listing.full();
    }

    /** Every session this server holds, offline traders included: login must keep their accounts taken. */
    public List<UUID> onlineAccountIds() {
        return accounts.accountIds();
    }

    public ListingStatus getStatus() {
        return listing.getStatus();
    }

    public void setStatus(ListingStatus status) {
        listing.setStatus(status);
        port.publishListing(Map.of(ListingAttribute.STATUS, status.code()));
    }

    public int getMaxPlayers() {
        return listing.getMaxPlayers();
    }

    public void setMaxPlayers(int maxPlayers) {
        listing.setMaxPlayers(maxPlayers);
        port.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, maxPlayers));
    }

    public void setType(int type) {
        listing.setType(type);
        port.publishListing(Map.of(ListingAttribute.TYPE, type));
    }

    public void setAge(int age) {
        listing.setAge(age);
        port.publishListing(Map.of(ListingAttribute.AGE, ServerListing.ageCode(age)));
    }

    public String getServerName() {
        return listing.getServerName();
    }
}
