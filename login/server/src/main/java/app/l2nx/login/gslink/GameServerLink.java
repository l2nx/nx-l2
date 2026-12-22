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
package app.l2nx.login.gslink;

import app.l2nx.gslink.GsLinkStreamWriter;
import app.l2nx.gslink.v1.GsLinkProto;
import app.l2nx.gslink.v1.GsLinkProto.GameServerMessage;
import app.l2nx.gslink.v1.GsLinkProto.LoginServerMessage;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.login.account.AccountService;
import app.l2nx.login.account.PasswordChangeOutcome;
import app.l2nx.login.gameserver.GameServerRegistry;
import app.l2nx.login.gameserver.GameServerTable;
import app.l2nx.login.gameserver.model.GameServerInfo;
import app.l2nx.login.gameserver.model.GameServerInfo.GameServerAddress;
import app.l2nx.login.gameserver.model.ListingStatus;
import app.l2nx.login.gameserver.model.Registration;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.session.LoginController;
import app.l2nx.login.session.model.SessionKey;
import app.l2nx.network.exec.SerialExecutor;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import java.net.UnknownHostException;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.scheduling.TaskScheduler;

/**
 * The stream lane runs only in-memory work; database and password-hash work runs in order on the link's database lane,
 * so an {@code Authenticate} never waits behind it. The database lane, the deadline and other threads send through
 * the writer.
 */
@Slf4j
public class GameServerLink implements StreamObserver<GameServerMessage> {
    private static final int MAX_HEX_ID_BYTES = 64;
    private static final int MAX_ADDRESSES = 32;
    // Route reports arrive one per entering player, so a burst of entries after a game server start queues them.
    static final int DATABASE_LANE_LIMIT = 1024;
    private static final String STOPPING = "the login server is stopping";
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private enum State {
        AWAITING_REGISTRATION,
        REGISTERED,
        ENDED
    }

    private final Set<UUID> accountsOnGameServer = ConcurrentHashMap.newKeySet();
    private final AtomicReference<State> state = new AtomicReference<>(State.AWAITING_REGISTRATION);
    private final GsLinkStreamWriter<LoginServerMessage> writer;
    private final GameServerRegistry registry;
    private final GameServerTable gameServerTable;
    private final LoginController loginController;
    private final AccountService accountService;
    private final boolean checkLoginPair;
    private final Consumer<GameServerLink> ended;
    private final DatabaseLanes databaseLanes;
    private final SerialExecutor databaseLane;

    @Getter
    private volatile GameServerInfo gameServerInfo;

    private volatile ScheduledFuture<?> registrationDeadline;

    GameServerLink(
            StreamObserver<LoginServerMessage> responses,
            GameServerRegistry registry,
            GameServerTable gameServerTable,
            LoginController loginController,
            AccountService accountService,
            boolean checkLoginPair,
            DatabaseLanes databaseLanes,
            Consumer<GameServerLink> ended) {
        writer = new GsLinkStreamWriter<>(responses, this::end);
        this.databaseLanes = databaseLanes;
        databaseLane = databaseLanes.newLane(DATABASE_LANE_LIMIT, task -> laneRefused("a message", STOPPING));
        this.registry = registry;
        this.gameServerTable = gameServerTable;
        this.loginController = loginController;
        this.accountService = accountService;
        this.checkLoginPair = checkLoginPair;
        this.ended = ended;
    }

    void awaitRegistration(TaskScheduler scheduler, Duration timeout) {
        registrationDeadline = scheduler.schedule(
                () -> registrationTimedOut(timeout), Instant.now().plus(timeout));
    }

    @Override
    public void onNext(GameServerMessage message) {
        switch (state.get()) {
            case AWAITING_REGISTRATION -> onFirstMessage(message);
            case REGISTERED -> {
                try {
                    onMessage(message);
                } catch (UnreadableMessage e) {
                    // Ending the link would free every account of the server for one bad message.
                    if (RATE.tryAcquire(message.getMessageCase().name())) {
                        log.warn("Dropped the {} of {}: {}", message.getMessageCase(), describe(), e.getMessage());
                    }
                }
            }
            case ENDED -> {}
        }
    }

    @Override
    public void onError(Throwable error) {
        writer.abandon();
        if (end()) {
            // Status.toString() would add the cause's stack trace.
            final Status status = Status.fromThrowable(error);
            log.info("GS-link of {} lost: {} {}.", describe(), status.getCode(), status.getDescription());
        }
    }

    @Override
    public void onCompleted() {
        if (end()) {
            writer.complete();
        }
    }

    void close(Status status) {
        if (end()) {
            writer.fail(status);
        }
    }

    public boolean hasAccountOnGameServer(UUID accountId) {
        return accountsOnGameServer.contains(accountId);
    }

    public int getPlayerCount() {
        return accountsOnGameServer.size();
    }

    public void kickPlayer(UUID accountId) {
        writer.send(LoginServerMessage.newBuilder()
                .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(accountId.toString()))
                .build());
    }

    public void requestCharacters(UUID accountId) {
        writer.send(LoginServerMessage.newBuilder()
                .setReportCharacters(GsLinkProto.ReportCharacters.newBuilder().setAccountId(accountId.toString()))
                .build());
    }

    public boolean isAuthed() {
        final GameServerInfo info = gameServerInfo;
        return (info != null) && info.isAuthed();
    }

    public int getServerId() {
        final GameServerInfo info = gameServerInfo;
        return (info != null) ? info.getId() : -1;
    }

    private void onFirstMessage(GameServerMessage message) {
        if (message.getMessageCase() != GameServerMessage.MessageCase.REGISTER) {
            close(Status.FAILED_PRECONDITION.withDescription(
                    "The first GS-link message must be Register, not " + message.getMessageCase() + "."));
            return;
        }
        register(message.getRegister());
    }

    private void onMessage(GameServerMessage message) {
        switch (message.getMessageCase()) {
            case AUTHENTICATE -> authenticate(message.getAuthenticate());
            case ACCOUNTS_ENTERED ->
                accountsEntered(accountIds(message.getAccountsEntered().getAccountIdsList()));
            case ACCOUNT_LEFT ->
                removeAccountOnGameServer(uuid(message.getAccountLeft().getAccountId()));
            case CHANGE_ACCESS_LEVEL -> changeAccessLevel(message.getChangeAccessLevel());
            case REPORT_ROUTE -> reportRoute(message.getReportRoute());
            case SET_BANNED_UNTIL -> setBannedUntil(message.getSetBannedUntil());
            case CHANGE_PASSWORD -> changePassword(message.getChangePassword());
            case CHARACTER_REPORT -> characterReport(message.getCharacterReport());
            case PUBLISH_LISTING -> publishListing(message.getPublishListing());
            case REGISTER, MESSAGE_NOT_SET ->
                close(Status.FAILED_PRECONDITION.withDescription(
                        "Unexpected " + message.getMessageCase() + " on a registered GS-link."));
        }
    }

    private void register(GsLinkProto.Register registration) {
        final String chronicle = StringUtils.trimToNull(registration.getChronicle());
        if (chronicle == null) {
            refuse(Status.INVALID_ARGUMENT, "Register carries no chronicle");
            return;
        }
        if (registration.getHexId().isEmpty() || (registration.getHexId().size() > MAX_HEX_ID_BYTES)) {
            refuse(Status.INVALID_ARGUMENT, "the hex id must have 1 to " + MAX_HEX_ID_BYTES + " bytes");
            return;
        }
        if ((registration.getAddressesCount() == 0) || (registration.getAddressesCount() > MAX_ADDRESSES)) {
            refuse(Status.INVALID_ARGUMENT, "it needs 1 to " + MAX_ADDRESSES + " game server addresses");
            return;
        }
        final List<GameServerAddress> addresses = new ArrayList<>(registration.getAddressesCount());
        for (GsLinkProto.GameServerAddress address : registration.getAddressesList()) {
            try {
                addresses.add(GameServerAddress.resolve(address.getSubnet(), address.getAddress()));
            } catch (UnknownHostException | IllegalArgumentException e) {
                refuse(
                        Status.INVALID_ARGUMENT,
                        "the address \"" + address.getAddress() + "\" of subnet \"" + address.getSubnet()
                                + "\" is unusable (" + e.getMessage() + ")");
                return;
            }
        }
        final GsLinkProto.PublishListing listing = registration.getListing();
        final ListingStatus status = listing.hasStatus() ? listingStatus(listing.getStatus()) : null;
        if (listing.hasStatus() && (status == null)) {
            refuse(Status.INVALID_ARGUMENT, "unknown listing status " + listing.getStatusValue());
            return;
        }
        final List<UUID> accountIds;
        try {
            accountIds = accountIds(registration.getAccountIdsList());
        } catch (UnreadableMessage e) {
            refuse(Status.INVALID_ARGUMENT, e.getMessage());
            return;
        }
        switch (registry.register(
                registration.getServerId(),
                registration.getHexId().toByteArray(),
                registration.getAcceptAlternativeId())) {
            case Registration.Accepted(GameServerInfo info) ->
                attach(info, registration.getPort(), chronicle, addresses, listing, status, accountIds);
            case Registration.Refused(Registration.Reason reason, String detail) -> refuse(refusal(reason), detail);
        }
    }

    private void attach(
            GameServerInfo info,
            int port,
            String chronicle,
            List<GameServerAddress> addresses,
            GsLinkProto.PublishListing listing,
            ListingStatus status,
            List<UUID> accountIds) {
        final String previousChronicle;
        synchronized (info) {
            if (info.getGameServerLink() != null) {
                refuseDuplicate(info);
                return;
            }
            if (!state.compareAndSet(State.AWAITING_REGISTRATION, State.REGISTERED)) {
                return;
            }
            previousChronicle = info.getChronicle();
            gameServerInfo = info;
            applyListing(info, listing, status);
            accountsOnGameServer.addAll(accountIds);
            info.setGameServerLink(this);
            info.setPort(port);
            info.setChronicle(chronicle);
            info.setServerAddresses(addresses);
            info.setAuthed(true);
        }
        cancelRegistrationDeadline();
        // A login made while the link was down must not take a second server for an account in game on this one.
        accountIds.forEach(loginController::removeAuthedLoginClient);
        if (!chronicle.equals(previousChronicle)) {
            runOnDatabaseLane("the chronicle", () -> registry.storeChronicle(info.getId(), chronicle));
        }
        final GsLinkProto.RegistrationResult.Builder result =
                GsLinkProto.RegistrationResult.newBuilder().setServerId(info.getId());
        final String name = gameServerTable.getServerNameById(info.getId());
        if (name != null) {
            result.setServerName(name);
        }
        writer.send(
                LoginServerMessage.newBuilder().setRegistrationResult(result).build());
        endSessionsOfBanned(accountIds);
        log.info(
                "Game server [{}] {} registered, chronicle {}, addresses {}.",
                info.getId(),
                name,
                chronicle,
                String.join(", ", info.getServerAddresses()));
    }

    /**
     * Refusing, not evicting: two processes with one hex id would otherwise evict each other forever. A dead holder
     * is ended by keepalive, so the next attempt registers.
     */
    private void refuseDuplicate(GameServerInfo info) {
        log.warn(
                "Refused the registration of server [{}] {}: a live GS-link holds its hex id. Is a second game server"
                        + " running with a copy of its hexid?",
                info.getId(),
                gameServerTable.getServerNameById(info.getId()));
        close(Status.ALREADY_EXISTS.withDescription("Registration refused: server id " + info.getId()
                + " is held by a live GS-link with the same hex id."));
    }

    private void refuse(Status status, String reason) {
        log.info("Refused a game server registration: {}.", reason);
        close(status.withDescription("Registration refused: " + reason + "."));
    }

    private static Status refusal(Registration.Reason reason) {
        return switch (reason) {
            case NOT_ACCEPTED, HEX_ID_MISMATCH -> Status.PERMISSION_DENIED;
            case ID_TAKEN -> Status.ALREADY_EXISTS;
            case NO_FREE_ID -> Status.RESOURCE_EXHAUSTED;
        };
    }

    private void registrationTimedOut(Duration timeout) {
        if (state.compareAndSet(State.AWAITING_REGISTRATION, State.ENDED)) {
            log.info("Closed a GS-link that sent no Register within {}.", timeout);
            writer.fail(Status.DEADLINE_EXCEEDED.withDescription("No Register within " + timeout + "."));
            ended.accept(this);
        }
    }

    private boolean end() {
        if (state.getAndSet(State.ENDED) == State.ENDED) {
            return false;
        }
        cancelRegistrationDeadline();
        final GameServerInfo info = gameServerInfo;
        if (info != null) {
            synchronized (info) {
                info.setDown();
            }
            log.info(
                    "Server [{}] {} is now marked as disconnected.",
                    info.getId(),
                    gameServerTable.getServerNameById(info.getId()));
        }
        ended.accept(this);
        return true;
    }

    private void cancelRegistrationDeadline() {
        final ScheduledFuture<?> deadline = registrationDeadline;
        if (deadline != null) {
            deadline.cancel(false);
        }
    }

    /** Idempotent: the accepted {@code Authenticate} already took the account and redeemed its login session. */
    private void accountsEntered(List<UUID> accountIds) {
        accountsOnGameServer.addAll(accountIds);
        endSessionsOfBanned(accountIds);
    }

    /** A ban stored before the game server had the account in game, or while this link was down, kicked no one there. */
    private void endSessionsOfBanned(List<UUID> accountIds) {
        if (!accountIds.isEmpty()) {
            runOnDatabaseLane("a ban check", () -> loginController.endSessionsOfBanned(accountIds));
        }
    }

    private void removeAccountOnGameServer(UUID accountId) {
        accountsOnGameServer.remove(accountId);
        loginController.removeAuthedLoginClient(accountId);
    }

    private void authenticate(GsLinkProto.Authenticate request) {
        final LoginClient client = loginController.getAuthedClientByLogin(request.getLogin());
        final GsLinkProto.AuthenticationResult.Builder result = GsLinkProto.AuthenticationResult.newBuilder()
                .setLogin(request.getLogin())
                .setRequestId(request.getRequestId());
        if (isRedeemable(client, request) && redeem(client)) {
            result.setAccepted(true).setAccountId(client.getAccountId().toString());
        }
        writer.send(
                LoginServerMessage.newBuilder().setAuthenticationResult(result).build());
    }

    private boolean isRedeemable(LoginClient client, GsLinkProto.Authenticate request) {
        if (client == null) {
            return false;
        }
        final Integer selected = client.getJoinedServerId();
        if (selected == null) {
            return false;
        }
        if (selected != getServerId()) {
            if (RATE.tryAcquire("authenticate-server")) {
                log.warn(
                        "Refused the login of {} on {}: its PlayOk was for server {}.",
                        request.getLogin(),
                        describe(),
                        selected);
            }
            return false;
        }
        return client.getSessionKey().matches(sessionKey(request.getKey()), checkLoginPair);
    }

    /**
     * Removal from the authed clients is the redemption, so a replay or another server finds nothing. The account
     * joins this server first: a check-in that finds the login session gone then finds the account in game.
     */
    private boolean redeem(LoginClient client) {
        final UUID accountId = client.getAccountId();
        final boolean added = accountsOnGameServer.add(accountId);
        if (loginController.removeAuthedLoginClientIfCurrent(client)) {
            return true;
        }
        if (added) {
            accountsOnGameServer.remove(accountId);
        }
        return false;
    }

    private static SessionKey sessionKey(GsLinkProto.SessionKey key) {
        return SessionKey.builder()
                .loginOk1(key.getLoginOk1())
                .loginOk2(key.getLoginOk2())
                .playOk1(key.getPlayOk1())
                .playOk2(key.getPlayOk2())
                .build();
    }

    private void changeAccessLevel(GsLinkProto.ChangeAccessLevel change) {
        final UUID commandId = uuid("command id", change.getCommandId());
        final UUID accountId = uuid(change.getAccountId());
        final int level = change.getLevel();
        final Instant issuedAt = issuedAt(change.hasIssuedAt(), change.getIssuedAt());
        final int serverId = getServerId();
        runOnDatabaseLane("an access level change", () -> {
            if (accountService.changeAccessLevel(accountId, level, issuedAt, serverId)) {
                loginController.endSessionsOfBanned(List.of(accountId));
                commandApplied(commandId);
            }
        });
    }

    private void reportRoute(GsLinkProto.ReportRoute route) {
        final UUID accountId = uuid(route.getAccountId());
        final String clientAddress = route.hasClientAddress() ? StringUtils.trimToNull(route.getClientAddress()) : null;
        final List<String> hops =
                route.getHopsList().stream().map(StringUtils::trimToNull).toList();
        final boolean onServer = hasAccountOnGameServer(accountId);
        final int serverId = getServerId();
        runOnDatabaseLane(
                "a route report", () -> accountService.reportRoute(accountId, clientAddress, hops, onServer, serverId));
    }

    private void setBannedUntil(GsLinkProto.SetBannedUntil ban) {
        final UUID commandId = uuid("command id", ban.getCommandId());
        final UUID accountId = uuid(ban.getAccountId());
        final Instant bannedUntil = ban.hasBannedUntil() ? instant(ban.getBannedUntil()) : null;
        final String ip = ban.hasIp() ? StringUtils.trimToNull(ban.getIp()) : null;
        final Instant issuedAt = issuedAt(ban.hasIssuedAt(), ban.getIssuedAt());
        final boolean onServer = hasAccountOnGameServer(accountId);
        final int serverId = getServerId();
        runOnDatabaseLane("a ban", () -> {
            if (accountService.setBannedUntil(accountId, bannedUntil, issuedAt, ip, onServer, serverId)) {
                loginController.endSessionsOfBanned(List.of(accountId));
                commandApplied(commandId);
            }
        });
    }

    /** Without it the game server sends the command again after its next Register; on an ended link it is dropped. */
    private void commandApplied(UUID commandId) {
        writer.send(LoginServerMessage.newBuilder()
                .setCommandApplied(GsLinkProto.CommandApplied.newBuilder().setCommandId(commandId.toString()))
                .build());
    }

    private void changePassword(GsLinkProto.ChangePassword request) {
        final UUID accountId;
        try {
            accountId = uuid(request.getAccountId());
        } catch (UnreadableMessage e) {
            // The player waits for this answer.
            passwordChangeResult(request.getRequestId(), request.getCharacterName(), PasswordChangeOutcome.FAILED);
            throw e;
        }
        final boolean onServer = hasAccountOnGameServer(accountId);
        final int serverId = getServerId();
        final boolean accepted = runOnDatabaseLane("a password change", () -> {
            // Its answer can no longer reach the player, who would not learn that the password changed.
            if (state.get() == State.ENDED) {
                return;
            }
            final PasswordChangeOutcome outcome = accountService.changePassword(
                    accountId,
                    request.getCharacterName(),
                    request.getOldPassword(),
                    request.getNewPassword(),
                    onServer,
                    serverId);
            passwordChangeResult(request.getRequestId(), request.getCharacterName(), outcome);
        });
        if (!accepted) {
            passwordChangeResult(request.getRequestId(), request.getCharacterName(), PasswordChangeOutcome.FAILED);
        }
    }

    private boolean runOnDatabaseLane(String what, Runnable work) {
        if (databaseLanes.execute(databaseLane, work)) {
            return true;
        }
        laneRefused(what, databaseLane.isClosed() ? STOPPING : "its database lane is full");
        return false;
    }

    private void laneRefused(String what, String reason) {
        if (RATE.tryAcquire("database-lane")) {
            log.warn("Dropped {} of {}: {}.", what, describe(), reason);
        }
    }

    private void passwordChangeResult(String requestId, String characterName, PasswordChangeOutcome outcome) {
        writer.send(LoginServerMessage.newBuilder()
                .setPasswordChangeResult(GsLinkProto.PasswordChangeResult.newBuilder()
                        .setRequestId(requestId)
                        .setCharacterName(characterName)
                        .setOutcome(
                                switch (outcome) {
                                    case CHANGED -> GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_CHANGED;
                                    case INVALID -> GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_INVALID;
                                    case WRONG_CURRENT_PASSWORD ->
                                        GsLinkProto.PasswordChangeOutcome
                                                .PASSWORD_CHANGE_OUTCOME_WRONG_CURRENT_PASSWORD;
                                    case FAILED -> GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_FAILED;
                                }))
                .build());
    }

    private void characterReport(GsLinkProto.CharacterReport report) {
        final long[] deleteTimes = report.getDeleteTimesList().stream()
                .mapToLong(GameServerLink::epochMillis)
                .toArray();
        loginController.setCharactersOnServer(
                uuid(report.getAccountId()), report.getCount(), deleteTimes, getServerId());
    }

    private static List<UUID> accountIds(List<String> ids) {
        return ids.stream().map(GameServerLink::uuid).toList();
    }

    private static UUID uuid(String id) {
        return uuid("account id", id);
    }

    private static UUID uuid(String name, String id) {
        try {
            return UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            throw new UnreadableMessage("the " + name + " \"" + id + "\" is not a UUID");
        }
    }

    private static Instant instant(Timestamp time) {
        try {
            return Instant.ofEpochSecond(time.getSeconds(), time.getNanos());
        } catch (DateTimeException | ArithmeticException e) {
            throw outOfRange(time);
        }
    }

    private static Instant issuedAt(boolean set, Timestamp time) {
        if (!set) {
            throw new UnreadableMessage("the command has no issue time");
        }
        return instant(time);
    }

    private static long epochMillis(Timestamp time) {
        try {
            return instant(time).toEpochMilli();
        } catch (ArithmeticException e) {
            throw outOfRange(time);
        }
    }

    private static UnreadableMessage outOfRange(Timestamp time) {
        return new UnreadableMessage("the time " + time.getSeconds() + " s is out of range");
    }

    /** Content of a message that cannot be read, as opposed to a bug of this server. */
    private static final class UnreadableMessage extends RuntimeException {
        UnreadableMessage(String message) {
            super(message, null, false, false);
        }
    }

    /** One listing is one update: an unknown status refuses all of it, and the stream stays open. */
    private void publishListing(GsLinkProto.PublishListing listing) {
        final ListingStatus status = listing.hasStatus() ? listingStatus(listing.getStatus()) : null;
        if (listing.hasStatus() && (status == null)) {
            if (RATE.tryAcquire("listing-status")) {
                log.warn("Refused a listing of {}: unknown status {}.", describe(), listing.getStatusValue());
            }
            return;
        }
        applyListing(gameServerInfo, listing, status);
    }

    /** @param status the mapped status of {@code listing}, {@code null} when it carries none */
    private static void applyListing(GameServerInfo info, GsLinkProto.PublishListing listing, ListingStatus status) {
        if (status != null) {
            info.setStatus(status);
        }
        if (listing.hasType()) {
            info.setServerType(listing.getType());
        }
        if (listing.hasSquareBracket()) {
            info.setShowingBrackets(listing.getSquareBracket());
        }
        if (listing.hasMaxPlayers()) {
            info.setMaxPlayers(listing.getMaxPlayers());
        }
        if (listing.hasAge()) {
            info.setAgeLimit(listing.getAge());
        }
    }

    /** @return {@code null} for a value this release does not know */
    private static ListingStatus listingStatus(GsLinkProto.ListingStatus status) {
        return switch (status) {
            case LISTING_STATUS_AUTO -> ListingStatus.AUTO;
            case LISTING_STATUS_GOOD -> ListingStatus.GOOD;
            case LISTING_STATUS_NORMAL -> ListingStatus.NORMAL;
            case LISTING_STATUS_FULL -> ListingStatus.FULL;
            case LISTING_STATUS_DOWN -> ListingStatus.DOWN;
            case LISTING_STATUS_GM_ONLY -> ListingStatus.GM_ONLY;
            case UNRECOGNIZED -> null;
        };
    }

    private String describe() {
        final GameServerInfo info = gameServerInfo;
        return (info != null)
                ? "server [" + info.getId() + "] " + gameServerTable.getServerNameById(info.getId())
                : "an unregistered game server";
    }
}
