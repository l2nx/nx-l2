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
package app.l2nx.highfive.network.gslink;

import app.l2nx.engine.core.session.command.CommandDispatcher;
import app.l2nx.gslink.GsLinkProperties;
import app.l2nx.gslink.GsLinkStreamWriter;
import app.l2nx.gslink.v1.GsLinkGrpc;
import app.l2nx.gslink.v1.GsLinkProto;
import app.l2nx.gslink.v1.GsLinkProto.GameServerMessage;
import app.l2nx.gslink.v1.GsLinkProto.LoginServerMessage;
import app.l2nx.highfive.config.RegistrationSettings;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginPort;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.login.command.AuthenticationResult;
import app.l2nx.highfive.login.command.CommandApplied;
import app.l2nx.highfive.login.command.KickAccount;
import app.l2nx.highfive.login.command.LinkLost;
import app.l2nx.highfive.login.command.PasswordChangeResult;
import app.l2nx.highfive.login.command.RegistrationResult;
import app.l2nx.highfive.login.command.ReportCharacters;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.config.NetworkProperties;
import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import io.grpc.ManagedChannel;
import io.grpc.Status;
import io.grpc.stub.ClientCallStreamObserver;
import io.grpc.stub.ClientResponseObserver;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedTransferQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.event.Level;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;
import org.springframework.util.backoff.BackOff;
import org.springframework.util.backoff.BackOffExecution;

@Slf4j
@Component
public class LoginServerLink implements LoginPort, DisposableBean {
    public static final String CHRONICLE = "high-five";

    private static final int HEX_ID_SIZE = 16;
    private static final SecureRandom KEY_RANDOM = new SecureRandom();
    // These need an operator (the secret, accept-new, the hex id, the addresses, a free id, the versions); the link
    // still retries them, since most fixes are made on the login server and need no restart here.
    private static final Set<Status.Code> CONFIGURATION_ERRORS = EnumSet.of(
            Status.Code.UNAUTHENTICATED,
            Status.Code.PERMISSION_DENIED,
            Status.Code.INVALID_ARGUMENT,
            Status.Code.FAILED_PRECONDITION,
            Status.Code.RESOURCE_EXHAUSTED,
            Status.Code.UNIMPLEMENTED);

    private final ManagedChannel channel;
    private final GsLinkGrpc.GsLinkStub stub;
    private final BackOff reconnectDelay;
    private final Duration shutdownTimeout;
    private final RegistrationSettings registration;
    private final TaskScheduler scheduler;
    private final ObjectProvider<CommandDispatcher> commands;
    private final ObjectProvider<LoginService> login;
    private final RateLimitedLog rate = RateLimitedLog.everyTenSeconds();

    // Everything about the stream happens on this one thread. The world loop sends too, so handing a message over takes
    // no lock. What comes after the shutdown is dropped, as while the link is down.
    private final ExecutorService sender = new ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.MILLISECONDS,
            new LinkedTransferQueue<>(),
            // The world loop may make it, whose priority it would take over.
            Thread.ofPlatform()
                    .name("l2nx-gs-link")
                    .daemon(true)
                    .priority(Thread.NORM_PRIORITY)
                    .factory(),
            new ThreadPoolExecutor.DiscardPolicy());
    private final AtomicBoolean shutDown = new AtomicBoolean();

    // Set before the stream opens, cleared before the requests of a lost one are failed: a request sent meanwhile is
    // answered or failed.
    private volatile boolean linked;

    private volatile Health health = Health.down().build();

    // On the sender only. Set once Register is written, so every other message follows Register.
    private Stream current;
    private BackOffExecution backOff;
    private boolean stopping;
    private ScheduledFuture<?> pendingOpen;
    private int desiredServerId;
    // Insertion order is issue order, so resends go out oldest first.
    private final Map<UUID, GameServerMessage> pendingCommands = new LinkedHashMap<>();
    // Register has the accounts, not their routes: the last one of each account that entered while no login server
    // listened.
    private final Map<UUID, GameServerMessage> unreportedRoutes = new LinkedHashMap<>();
    // The login server has answered on this stream; one that opens towards a dead login server takes messages too.
    private boolean registered;

    // Set by start() before the first stream opens, read-only afterwards.
    private byte[] hexId;
    private int gamePort;
    private List<String> subnets;
    private List<String> hosts;

    // The handlers answer through this link, so Spring creates the link first and resolves the dispatcher on first use.
    public LoginServerLink(
            ManagedChannel gsLinkChannel,
            GsLinkProperties properties,
            NetworkProperties network,
            RegistrationSettings registration,
            TaskScheduler taskScheduler,
            ObjectProvider<CommandDispatcher> commands,
            ObjectProvider<LoginService> login) {
        channel = gsLinkChannel;
        stub = GsLinkGrpc.newStub(gsLinkChannel);
        reconnectDelay = properties.reconnectDelay().backOff();
        shutdownTimeout = network.shutdownTimeout();
        this.registration = registration;
        scheduler = taskScheduler;
        this.commands = commands;
        this.login = login;
    }

    /** @param gamePort the port the game server bound, which a configured port 0 leaves to the system */
    public void start(int gamePort) {
        this.gamePort = gamePort;
        load();
        CompletableFuture.runAsync(this::open, sender).join();
    }

    /**
     * Sends the down status, ends the stream and shuts the channel down, all within {@code timeout}.
     */
    public void shutdown(Duration timeout) {
        // Shutdown ends the link first; the context close calls this again.
        if (!shutDown.compareAndSet(false, true)) {
            return;
        }
        final Instant deadline = scheduler.getClock().instant().plus(timeout);
        if (isEnded(CompletableFuture.supplyAsync(this::end, sender).thenCompose(Function.identity()), deadline)) {
            channel.shutdown();
            awaitTermination(deadline);
        } else {
            log.warn("The login server did not end the GS-link within {}.", timeout);
            channel.shutdownNow();
        }
        sender.shutdown();
    }

    /** UP while the login server lists this server, DOWN with the status the last stream ended with otherwise. */
    Health health() {
        return health;
    }

    @Override
    public void destroy() {
        shutdown(shutdownTimeout);
    }

    @Override
    public boolean authenticate(UUID requestId, String login, SessionKey key) {
        return request(GameServerMessage.newBuilder()
                .setAuthenticate(GsLinkProto.Authenticate.newBuilder()
                        .setRequestId(requestId.toString())
                        .setLogin(login)
                        .setKey(GsLinkProto.SessionKey.newBuilder()
                                .setLoginOk1(key.loginOk1())
                                .setLoginOk2(key.loginOk2())
                                .setPlayOk1(key.playOk1())
                                .setPlayOk2(key.playOk2())))
                .build());
    }

    @Override
    public void accountsEntered(List<UUID> accountIds) {
        send(GameServerMessage.newBuilder()
                .setAccountsEntered(GsLinkProto.AccountsEntered.newBuilder()
                        .addAllAccountIds(
                                accountIds.stream().map(UUID::toString).toList()))
                .build());
    }

    @Override
    public void accountLeft(UUID accountId) {
        final GameServerMessage message = GameServerMessage.newBuilder()
                .setAccountLeft(GsLinkProto.AccountLeft.newBuilder().setAccountId(accountId.toString()))
                .build();
        onSender(() -> {
            unreportedRoutes.remove(accountId);
            write(message);
        });
    }

    @Override
    public void reportRoute(UUID accountId, List<String> route) {
        final GsLinkProto.ReportRoute.Builder report =
                GsLinkProto.ReportRoute.newBuilder().setAccountId(accountId.toString());
        if (!route.isEmpty()) {
            report.setClientAddress(route.getFirst()).addAllHops(route.subList(1, route.size()));
        }
        final GameServerMessage message =
                GameServerMessage.newBuilder().setReportRoute(report).build();
        onSender(() -> {
            if (registered) {
                write(message);
            } else {
                unreportedRoutes.put(accountId, message);
            }
        });
    }

    @Override
    public void sendCommand(LoginCommand command) {
        final GameServerMessage message = message(command);
        onSender(() -> {
            pendingCommands.put(command.commandId(), message);
            write(message);
        });
    }

    @Override
    public void commandApplied(UUID commandId) {
        onSender(() -> pendingCommands.remove(commandId));
    }

    private static GameServerMessage message(LoginCommand command) {
        return switch (command.kind()) {
            case ACCESS_LEVEL ->
                GameServerMessage.newBuilder()
                        .setChangeAccessLevel(GsLinkProto.ChangeAccessLevel.newBuilder()
                                .setCommandId(command.commandId().toString())
                                .setAccountId(command.accountId().toString())
                                .setLevel(command.level())
                                .setIssuedAt(timestamp(command.issuedAt())))
                        .build();
            case BANNED_UNTIL -> {
                final GsLinkProto.SetBannedUntil.Builder ban = GsLinkProto.SetBannedUntil.newBuilder()
                        .setCommandId(command.commandId().toString())
                        .setAccountId(command.accountId().toString())
                        .setIssuedAt(timestamp(command.issuedAt()));
                if (command.bannedUntil() != null) {
                    ban.setBannedUntil(timestamp(command.bannedUntil()));
                }
                if (command.ip() != null) {
                    ban.setIp(command.ip());
                }
                yield GameServerMessage.newBuilder().setSetBannedUntil(ban).build();
            }
        };
    }

    @Override
    public boolean changePassword(
            UUID requestId, UUID accountId, String characterName, String oldPassword, String newPassword) {
        return request(GameServerMessage.newBuilder()
                .setChangePassword(GsLinkProto.ChangePassword.newBuilder()
                        .setRequestId(requestId.toString())
                        .setAccountId(accountId.toString())
                        .setCharacterName(characterName)
                        .setOldPassword(oldPassword)
                        .setNewPassword(newPassword))
                .build());
    }

    @Override
    public void reportCharacters(UUID accountId, int count, List<Instant> deleteTimes) {
        send(GameServerMessage.newBuilder()
                .setCharacterReport(GsLinkProto.CharacterReport.newBuilder()
                        .setAccountId(accountId.toString())
                        .setCount(count)
                        .addAllDeleteTimes(deleteTimes.stream()
                                .map(LoginServerLink::timestamp)
                                .toList()))
                .build());
    }

    @Override
    public void publishListing(Map<ListingAttribute, Integer> attributes) {
        send(GameServerMessage.newBuilder()
                .setPublishListing(listing(attributes))
                .build());
    }

    private static GsLinkProto.PublishListing listing(Map<ListingAttribute, Integer> attributes) {
        final GsLinkProto.PublishListing.Builder listing = GsLinkProto.PublishListing.newBuilder();
        attributes.forEach((attribute, value) -> {
            switch (attribute) {
                case STATUS -> {
                    final GsLinkProto.ListingStatus status = GsLinkProto.ListingStatus.forNumber(value);
                    if (status == null) {
                        throw new IllegalArgumentException("Unknown listing status code " + value);
                    }
                    listing.setStatus(status);
                }
                case TYPE -> listing.setType(value);
                case SQUARE_BRACKET -> listing.setSquareBracket(value != 0);
                case MAX_PLAYERS -> listing.setMaxPlayers(value);
                case AGE -> listing.setAge(value);
            }
        });
        return listing.build();
    }

    /** Every state change is made before its message is handed over, so Register has it or the message follows Register. */
    private void send(GameServerMessage message) {
        onSender(() -> write(message));
    }

    /** @return {@code false} when the link is down; one that goes down meanwhile fails the request in {@link #lost} */
    private boolean request(GameServerMessage message) {
        if (!linked) {
            return false;
        }
        send(message);
        return true;
    }

    private void onSender(Runnable task) {
        sender.execute(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                log.error("Work of the GS-link failed.", e);
            }
        });
    }

    private void write(GameServerMessage message) {
        if (current != null) {
            current.writer.send(message);
        }
    }

    private void open() {
        if (stopping) {
            return;
        }
        linked = true;
        final Stream stream = new Stream();
        stub.connect(stream);
        stream.writer.send(
                GameServerMessage.newBuilder().setRegister(registration()).build());
        pendingCommands.values().forEach(stream.writer::send);
        current = stream;
    }

    private void reopen(Stream ended) {
        if (stopping || (current != ended)) {
            return;
        }
        linked = false;
        registered = false;
        current = null;
        if (backOff == null) {
            backOff = reconnectDelay.start();
        }
        final long delay = backOff.nextBackOff();
        log.info("Opening a new GS-link to the login server in {} ms.", delay);
        try {
            pendingOpen = scheduler.schedule(
                    () -> onSender(this::open), scheduler.getClock().instant().plusMillis(delay));
        } catch (TaskRejectedException e) {
            // Boot's scheduler stops on the context close, before Shutdown ends the link.
            log.info("The GS-link is not reopened: the application is stopping.");
        }
        lost();
    }

    private void lost() {
        try {
            commands.getObject().submit(new LinkLost());
        } catch (RuntimeException e) {
            log.warn("Failing the requests left on the ended GS-link failed.", e);
        }
    }

    private void registered(GsLinkProto.RegistrationResult result) {
        onSender(() -> {
            backOff = null;
            // With an alternative id accepted, asking for the configured id again would take yet another id.
            desiredServerId = result.getServerId();
            registered = true;
            unreportedRoutes.values().forEach(this::write);
            unreportedRoutes.clear();
        });
        health = Health.up().build();
        commands.getObject()
                .submit(RegistrationResult.builder()
                        .serverId(result.getServerId())
                        .serverName(result.hasServerName() ? result.getServerName() : null)
                        .hexId(HexFormat.of().formatHex(hexId))
                        .build());
    }

    /** @return done once the login server has ended its side too */
    private CompletableFuture<Void> end() {
        stopping = true;
        linked = false;
        if (pendingOpen != null) {
            pendingOpen.cancel(false);
        }
        if (current == null) {
            return CompletableFuture.completedFuture(null);
        }
        final Stream stream = current;
        current = null;
        stream.writer.send(GameServerMessage.newBuilder()
                .setPublishListing(GsLinkProto.PublishListing.newBuilder()
                        .setStatus(GsLinkProto.ListingStatus.LISTING_STATUS_DOWN))
                .build());
        stream.writer.complete();
        return stream.ended;
    }

    private boolean isEnded(CompletableFuture<Void> ended, Instant deadline) {
        try {
            ended.get(remaining(deadline).toMillis(), TimeUnit.MILLISECONDS);
            return true;
        } catch (TimeoutException | ExecutionException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private void awaitTermination(Instant deadline) {
        try {
            if (!channel.awaitTermination(remaining(deadline).toMillis(), TimeUnit.MILLISECONDS)) {
                channel.shutdownNow();
            }
        } catch (InterruptedException e) {
            channel.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private Duration remaining(Instant deadline) {
        final Duration left = Duration.between(scheduler.getClock().instant(), deadline);
        return left.isNegative() ? Duration.ZERO : left;
    }

    private void load() {
        subnets = ServerConfig.GAME_SERVER_SUBNETS;
        hosts = ServerConfig.GAME_SERVER_HOSTS;
        if (ServerConfig.HEX_ID == null) {
            desiredServerId = registration.serverId();
            hexId = generateHexBytes(HEX_ID_SIZE);
        } else {
            desiredServerId = ServerConfig.SERVER_ID;
            hexId = ServerConfig.HEX_ID;
        }
    }

    private GsLinkProto.Register registration() {
        final LoginService service = login.getObject();
        final GsLinkProto.Register.Builder register = GsLinkProto.Register.newBuilder()
                .setServerId(desiredServerId)
                .setAcceptAlternativeId(registration.acceptOtherId())
                .setHexId(ByteString.copyFrom(hexId))
                .setChronicle(CHRONICLE)
                .setPort(gamePort)
                .setListing(listing(service.listing()));
        service.onlineAccountIds().forEach(accountId -> register.addAccountIds(accountId.toString()));
        for (int i = 0; i < Math.min(subnets.size(), hosts.size()); i++) {
            register.addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                    .setSubnet(subnets.get(i))
                    .setAddress(hosts.get(i)));
        }
        return register.build();
    }

    private static Health down(Status status) {
        final Health.Builder down =
                Health.down().withDetail("status", status.getCode().name());
        if (status.getDescription() != null) {
            down.withDetail("description", status.getDescription());
        }
        return down.build();
    }

    private static Timestamp timestamp(Instant time) {
        return Timestamp.newBuilder()
                .setSeconds(time.getEpochSecond())
                .setNanos(time.getNano())
                .build();
    }

    private static byte[] generateHexBytes(int size) {
        final byte[] array = new byte[size];
        KEY_RANDOM.nextBytes(array);
        return array;
    }

    private final class Stream implements ClientResponseObserver<GameServerMessage, LoginServerMessage> {
        private final CompletableFuture<Void> ended = new CompletableFuture<>();
        private volatile GsLinkStreamWriter<GameServerMessage> writer;

        @Override
        public void beforeStart(ClientCallStreamObserver<GameServerMessage> requests) {
            writer = new GsLinkStreamWriter<>(requests);
        }

        @Override
        public void onNext(LoginServerMessage message) {
            try {
                dispatch(message);
            } catch (RuntimeException e) {
                // Escaping onNext, the exception would make gRPC cancel the call and drop every session on the link.
                if (rate.tryAcquire(message.getMessageCase().name())) {
                    log.warn(
                            "Dropped the login server's {} for account {}.",
                            message.getMessageCase(),
                            accountOf(message),
                            e);
                }
            }
        }

        private void dispatch(LoginServerMessage message) {
            switch (message.getMessageCase()) {
                case REGISTRATION_RESULT -> registered(message.getRegistrationResult());
                case AUTHENTICATION_RESULT -> {
                    final GsLinkProto.AuthenticationResult result = message.getAuthenticationResult();
                    commands.getObject()
                            .submit(AuthenticationResult.builder()
                                    .requestId(UUID.fromString(result.getRequestId()))
                                    .accountId(result.hasAccountId() ? UUID.fromString(result.getAccountId()) : null)
                                    .accepted(result.getAccepted())
                                    .build());
                }
                case KICK_ACCOUNT -> {
                    final KickAccount kick = new KickAccount(
                            UUID.fromString(message.getKickAccount().getAccountId()));
                    // A kick without a session saves and removes a detached player, which only the world loop may do.
                    try {
                        WorldPartition.offer(() -> commands.getObject().submit(kick));
                    } catch (RejectedExecutionException e) {
                        log.warn("Dropped the kick of account {}: the world loop has stopped.", kick.accountId());
                    }
                }
                case REPORT_CHARACTERS ->
                    commands.getObject()
                            .submit(new ReportCharacters(UUID.fromString(
                                    message.getReportCharacters().getAccountId())));
                case PASSWORD_CHANGE_RESULT -> {
                    final GsLinkProto.PasswordChangeResult result = message.getPasswordChangeResult();
                    commands.getObject()
                            .submit(PasswordChangeResult.builder()
                                    .requestId(UUID.fromString(result.getRequestId()))
                                    .answer(
                                            switch (result.getOutcome()) {
                                                case PASSWORD_CHANGE_OUTCOME_CHANGED -> ServerText.PASSWORD_CHANGED;
                                                case PASSWORD_CHANGE_OUTCOME_INVALID -> ServerText.PASSWORD_INVALID;
                                                case PASSWORD_CHANGE_OUTCOME_WRONG_CURRENT_PASSWORD ->
                                                    ServerText.WRONG_CURRENT_PASSWORD;
                                                case PASSWORD_CHANGE_OUTCOME_FAILED, UNRECOGNIZED ->
                                                    ServerText.PASSWORD_NOT_CHANGED;
                                            })
                                    .build());
                }
                case COMMAND_APPLIED ->
                    commands.getObject()
                            .submit(new CommandApplied(
                                    UUID.fromString(message.getCommandApplied().getCommandId())));
                case MESSAGE_NOT_SET -> log.warn("Ignored an empty message from the login server.");
            }
        }

        private static String accountOf(LoginServerMessage message) {
            return switch (message.getMessageCase()) {
                case AUTHENTICATION_RESULT ->
                    message.getAuthenticationResult().hasAccountId()
                            ? message.getAuthenticationResult().getAccountId()
                            : null;
                case KICK_ACCOUNT -> message.getKickAccount().getAccountId();
                case REPORT_CHARACTERS -> message.getReportCharacters().getAccountId();
                case REGISTRATION_RESULT, PASSWORD_CHANGE_RESULT, COMMAND_APPLIED, MESSAGE_NOT_SET -> null;
            };
        }

        @Override
        public void onError(Throwable error) {
            writer.abandon();
            ended.complete(null);
            // Status.toString() carries the cause's stack trace: one per reopen attempt while the login server is down.
            final Status status = Status.fromThrowable(error);
            health = down(status);
            final Throwable cause = status.getCause();
            log.atLevel(CONFIGURATION_ERRORS.contains(status.getCode()) ? Level.ERROR : Level.WARN)
                    .log(
                            "GS-link to the login server ended: {} {}{}.",
                            status.getCode(),
                            status.getDescription(),
                            (cause != null) ? " (" + cause.getMessage() + ")" : "");
            onSender(() -> reopen(this));
        }

        @Override
        public void onCompleted() {
            ended.complete(null);
            health = down(Status.UNAVAILABLE.withDescription("The login server ended the stream."));
            onSender(() -> reopen(this));
        }
    }
}
