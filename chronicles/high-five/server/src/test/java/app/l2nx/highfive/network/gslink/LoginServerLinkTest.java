/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.gslink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.command.CommandDispatcher;
import app.l2nx.gslink.GsLinkProperties;
import app.l2nx.gslink.v1.GsLinkProto;
import app.l2nx.gslink.v1.GsLinkProto.GameServerMessage;
import app.l2nx.gslink.v1.GsLinkProto.LoginServerMessage;
import app.l2nx.gslink.v1.GsLinkProto.LoginServerMessage.MessageCase;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.login.ListingAttribute;
import app.l2nx.highfive.login.ListingStatus;
import app.l2nx.highfive.login.LoginCommand;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.login.command.AuthenticationResult;
import app.l2nx.highfive.login.command.CommandApplied;
import app.l2nx.highfive.login.command.KickAccount;
import app.l2nx.highfive.login.command.LinkLost;
import app.l2nx.highfive.login.command.PasswordChangeResult;
import app.l2nx.highfive.login.command.RegistrationResult;
import app.l2nx.highfive.login.command.ReportCharacters;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.logging.RecordedLogs;
import app.l2nx.network.config.NetworkProperties;
import ch.qos.logback.classic.Level;
import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ManagedChannel;
import io.grpc.MethodDescriptor;
import io.grpc.Server;
import io.grpc.Status;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

// ServerConfig is static and read by other tests of the module.
@Isolated
@ExtendWith(WorldLoopExtension.class)
class LoginServerLinkTest {
    private static final byte[] HEX_ID = {1, 2, 3};
    private static final int GAME_PORT = 7777;
    private static final UUID FIRST = UUID.fromString("0192f0a0-0000-7000-8000-000000000011");
    private static final UUID SECOND = UUID.fromString("0192f0a0-0000-7000-8000-000000000012");
    private static final UUID FAILING = UUID.fromString("0192f0a0-0000-7000-8000-000000000013");
    private static final UUID REQUEST = UUID.fromString("0192f0a0-0000-7000-8000-0000000000aa");
    private static final Instant BANNED_UNTIL = Instant.parse("2026-12-24T18:30:00Z");
    private static final Instant ISSUED_AT = Instant.parse("2026-12-21T10:00:00.000001Z");
    private static final LoginCommand PERMANENT_BAN = LoginCommand.builder()
            .commandId(UUID.fromString("0192f0a0-0000-7000-8000-0000000000c1"))
            .accountId(FIRST)
            .kind(LoginCommand.Kind.ACCESS_LEVEL)
            .level(-1)
            .issuedAt(ISSUED_AT)
            .build();
    private static final LoginCommand TEMPORARY_BAN = LoginCommand.builder()
            .commandId(UUID.fromString("0192f0a0-0000-7000-8000-0000000000c2"))
            .accountId(SECOND)
            .kind(LoginCommand.Kind.BANNED_UNTIL)
            .bannedUntil(BANNED_UNTIL)
            .ip("10.0.0.7")
            .issuedAt(ISSUED_AT)
            .build();
    private static final LoginCommand LIFTED_BAN = LoginCommand.builder()
            .commandId(UUID.fromString("0192f0a0-0000-7000-8000-0000000000c3"))
            .accountId(SECOND)
            .kind(LoginCommand.Kind.BANNED_UNTIL)
            .issuedAt(ISSUED_AT)
            .build();
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(5);
    private static final SessionKey KEY =
            SessionKey.builder().loginOk1(1).loginOk2(2).playOk1(3).playOk2(4).build();

    private final FakeLoginServer loginServer = new FakeLoginServer();
    private final List<Object> commands = new CopyOnWriteArrayList<>();
    private final Map<Object, Optional<Loop>> submittedOn = new ConcurrentHashMap<>();
    private final CommandDispatcher dispatcher = mock(CommandDispatcher.class);
    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
    private final RecordedLogs logs = RecordedLogs.of(LoginServerLink.class);
    private Server server;
    private ManagedChannel channel;
    private LoginServerLink link;
    private final LoginService loginService = mock(LoginService.class);
    // Set by a test to hold the link's thread inside the call's creation, before the stream exists.
    private volatile CountDownLatch connectEntered;
    private volatile CountDownLatch connectReleased;

    private boolean savedAcceptAlternate;
    private List<String> savedSubnets;
    private List<String> savedHosts;
    private int savedMaxPlayers;
    private byte[] savedHexId;
    private int savedServerId;

    @BeforeEach
    void start() throws Exception {
        savedAcceptAlternate = ServerConfig.ACCEPT_ALTERNATE_ID;
        savedSubnets = ServerConfig.GAME_SERVER_SUBNETS;
        savedHosts = ServerConfig.GAME_SERVER_HOSTS;
        savedMaxPlayers = ServerConfig.MAXIMUM_ONLINE_USERS;
        savedHexId = ServerConfig.HEX_ID;
        savedServerId = ServerConfig.SERVER_ID;
        ServerConfig.ACCEPT_ALTERNATE_ID = true;
        ServerConfig.GAME_SERVER_SUBNETS = List.of("0.0.0.0/0");
        ServerConfig.GAME_SERVER_HOSTS = List.of("127.0.0.1");
        ServerConfig.MAXIMUM_ONLINE_USERS = 100;
        ServerConfig.HEX_ID = HEX_ID;
        ServerConfig.SERVER_ID = 1;

        final String name = InProcessServerBuilder.generateName();
        server = InProcessServerBuilder.forName(name)
                .addService(loginServer)
                .build()
                .start();
        channel = InProcessChannelBuilder.forName(name)
                .intercept(new ClientInterceptor() {
                    @Override
                    public <Q, R> ClientCall<Q, R> interceptCall(
                            MethodDescriptor<Q, R> method, CallOptions options, Channel next) {
                        holdConnect();
                        return next.newCall(method, options);
                    }
                })
                .build();
        scheduler.initialize();
        doAnswer(invocation -> {
                    final Command command = invocation.getArgument(0);
                    if ((command instanceof ReportCharacters report)
                            && report.accountId().equals(FAILING)) {
                        throw new IllegalStateException("The report handler failed.");
                    }
                    submittedOn.put(command, Optional.ofNullable(Loop.current()));
                    commands.add(command);
                    return null;
                })
                .when(dispatcher)
                .submit(any());
        link = new LoginServerLink(
                channel,
                GsLinkProperties.builder()
                        .secret("not-checked-by-the-fake-0123456789abcdef")
                        .reconnectDelay(GsLinkProperties.ReconnectDelay.builder()
                                .initial(Duration.ofMillis(50))
                                .max(Duration.ofMillis(200))
                                .build())
                        .build(),
                NetworkProperties.defaults().toBuilder()
                        .shutdownTimeout(SHUTDOWN_TIMEOUT)
                        .build(),
                scheduler,
                new ObjectProvider<>() {
                    @Override
                    public CommandDispatcher getObject() {
                        return dispatcher;
                    }
                },
                new ObjectProvider<>() {
                    @Override
                    public LoginService getObject() {
                        return loginService;
                    }
                });
    }

    @AfterEach
    void stop() throws Exception {
        if (connectReleased != null) {
            connectReleased.countDown();
        }
        link.destroy();
        logs.close();
        scheduler.shutdown();
        server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        ServerConfig.ACCEPT_ALTERNATE_ID = savedAcceptAlternate;
        ServerConfig.GAME_SERVER_SUBNETS = savedSubnets;
        ServerConfig.GAME_SERVER_HOSTS = savedHosts;
        ServerConfig.MAXIMUM_ONLINE_USERS = savedMaxPlayers;
        ServerConfig.HEX_ID = savedHexId;
        ServerConfig.SERVER_ID = savedServerId;
    }

    @Nested
    class Start {
        @Test
        void start_shouldRegisterFirstWithTheServerIniData_theListingAndTheHeldAccounts() throws Exception {
            final UUID heldAccount = UUID.randomUUID();
            when(loginService.listing()).thenReturn(Map.of(ListingAttribute.MAX_PLAYERS, 100));
            when(loginService.onlineAccountIds()).thenReturn(List.of(heldAccount));

            link.start(GAME_PORT);

            final GsLinkProto.GameServerMessage actual =
                    loginServer.nextConnection().received().next();

            assertThat(actual.getRegister())
                    .isEqualTo(GsLinkProto.Register.newBuilder()
                            .setServerId(1)
                            .setAcceptAlternativeId(true)
                            .setHexId(ByteString.copyFrom(HEX_ID))
                            .setChronicle(LoginServerLink.CHRONICLE)
                            .setPort(GAME_PORT)
                            .setListing(GsLinkProto.PublishListing.newBuilder().setMaxPlayers(100))
                            .addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                                    .setSubnet("0.0.0.0/0")
                                    .setAddress("127.0.0.1"))
                            .addAccountIds(heldAccount.toString())
                            .build());
        }
    }

    @Nested
    class OnNext {
        @Test
        void onNext_shouldTurnEveryLoginMessageIntoItsCommand() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setRegistrationResult(GsLinkProto.RegistrationResult.newBuilder()
                                    .setServerId(1)
                                    .setServerName("Bartz"))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setAuthenticationResult(GsLinkProto.AuthenticationResult.newBuilder()
                                    .setLogin("player")
                                    .setAccepted(true)
                                    .setAccountId(FIRST.toString())
                                    .setRequestId(REQUEST.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setAuthenticationResult(GsLinkProto.AuthenticationResult.newBuilder()
                                    .setLogin("intruder")
                                    .setRequestId(REQUEST.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(FIRST.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setReportCharacters(
                                    GsLinkProto.ReportCharacters.newBuilder().setAccountId(SECOND.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setPasswordChangeResult(GsLinkProto.PasswordChangeResult.newBuilder()
                                    .setCharacterName("Hero")
                                    .setOutcome(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_CHANGED)
                                    .setRequestId(SECOND.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setCommandApplied(GsLinkProto.CommandApplied.newBuilder()
                                    .setCommandId(PERMANENT_BAN.commandId().toString()))
                            .build());

            awaitCommands(7);
            assertThat(commands).contains(new KickAccount(FIRST));
            assertThat(commands)
                    .filteredOn(command -> !(command instanceof KickAccount))
                    .containsExactly(
                            RegistrationResult.builder()
                                    .serverId(1)
                                    .serverName("Bartz")
                                    .hexId("010203")
                                    .build(),
                            AuthenticationResult.builder()
                                    .requestId(REQUEST)
                                    .accountId(FIRST)
                                    .accepted(true)
                                    .build(),
                            AuthenticationResult.builder()
                                    .requestId(REQUEST)
                                    .accepted(false)
                                    .build(),
                            new ReportCharacters(SECOND),
                            PasswordChangeResult.builder()
                                    .requestId(SECOND)
                                    .answer(ServerText.PASSWORD_CHANGED)
                                    .build(),
                            new CommandApplied(PERMANENT_BAN.commandId()));
        }

        @Test
        void onNext_shouldSubmitAKickInAWorldPassAndOtherMessagesOnTheLinkThread(Loop world) throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(FIRST.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setReportCharacters(
                                    GsLinkProto.ReportCharacters.newBuilder().setAccountId(SECOND.toString()))
                            .build());

            awaitCommands(2);
            assertThat(submittedOn)
                    .containsEntry(new KickAccount(FIRST), Optional.of(world))
                    .containsEntry(new ReportCharacters(SECOND), Optional.empty());
        }

        @Test
        void onNext_shouldKeepTheStream_whenACommandHandlerFails() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setReportCharacters(
                                    GsLinkProto.ReportCharacters.newBuilder().setAccountId(FAILING.toString()))
                            .build());
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(FIRST.toString()))
                            .build());

            awaitCommands(1);
            assertThat(commands).containsExactly(new KickAccount(FIRST));
            assertThat(connection.received().isEnded()).isFalse();
            assertThat(loginServer.hasNoMoreConnections()).isTrue();
        }

        @ParameterizedTest(name = "{0}, {1} ''{2}''")
        @CsvSource({
            "AUTHENTICATION_RESULT, requestId, ''",
            "AUTHENTICATION_RESULT, requestId, not-a-uuid",
            "AUTHENTICATION_RESULT, accountId, not-a-uuid",
            "PASSWORD_CHANGE_RESULT, requestId, ''",
            "PASSWORD_CHANGE_RESULT, requestId, not-a-uuid",
            "KICK_ACCOUNT, accountId, ''",
            "KICK_ACCOUNT, accountId, not-a-uuid",
            "REPORT_CHARACTERS, accountId, not-a-uuid",
            "COMMAND_APPLIED, commandId, not-a-uuid"
        })
        void onNext_shouldDropTheMessageWithOneWarn_whenAnIdIsNotAUuid(MessageCase type, String field, String value)
                throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();
            final LoginServerMessage message = message(type, field, value);

            connection.responses().send(message);
            connection.responses().send(message);
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(FIRST.toString()))
                            .build());

            awaitCommands(1);
            assertThat(commands).containsExactly(new KickAccount(FIRST));
            assertThat(connection.received().isEnded()).isFalse();
            assertThat(logs.events())
                    .filteredOn(event -> event.getLevel() == Level.WARN)
                    .hasSize(1);
        }

        private static LoginServerMessage message(MessageCase type, String field, String value) {
            final String requestId = "requestId".equals(field) ? value : REQUEST.toString();
            final String accountId = "accountId".equals(field) ? value : FIRST.toString();
            final String commandId = "commandId".equals(field)
                    ? value
                    : PERMANENT_BAN.commandId().toString();
            return switch (type) {
                case AUTHENTICATION_RESULT ->
                    LoginServerMessage.newBuilder()
                            .setAuthenticationResult(GsLinkProto.AuthenticationResult.newBuilder()
                                    .setLogin("player")
                                    .setAccepted(true)
                                    .setAccountId(accountId)
                                    .setRequestId(requestId))
                            .build();
                case PASSWORD_CHANGE_RESULT ->
                    LoginServerMessage.newBuilder()
                            .setPasswordChangeResult(GsLinkProto.PasswordChangeResult.newBuilder()
                                    .setCharacterName("Hero")
                                    .setOutcome(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_CHANGED)
                                    .setRequestId(requestId))
                            .build();
                case KICK_ACCOUNT ->
                    LoginServerMessage.newBuilder()
                            .setKickAccount(GsLinkProto.KickAccount.newBuilder().setAccountId(accountId))
                            .build();
                case REPORT_CHARACTERS ->
                    LoginServerMessage.newBuilder()
                            .setReportCharacters(
                                    GsLinkProto.ReportCharacters.newBuilder().setAccountId(accountId))
                            .build();
                case COMMAND_APPLIED ->
                    LoginServerMessage.newBuilder()
                            .setCommandApplied(
                                    GsLinkProto.CommandApplied.newBuilder().setCommandId(commandId))
                            .build();
                default -> throw new IllegalArgumentException(type.name());
            };
        }
    }

    @Nested
    class Authenticate {
        @Test
        void authenticate_shouldReportTheLinkDown_whenNoStreamIsOpen() {
            assertThat(link.authenticate(REQUEST, "player", KEY)).isFalse();
            assertThat(link.changePassword(REQUEST, FIRST, "Hero", "old", "new"))
                    .isFalse();
        }

        @Test
        void authenticate_shouldFollowRegister_whenSentWhileTheStreamOpens() throws Exception {
            final CountDownLatch entered = new CountDownLatch(1);
            connectEntered = entered;
            connectReleased = new CountDownLatch(1);
            final Thread starting = Thread.ofPlatform().start(() -> link.start(GAME_PORT));
            assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
            final CompletableFuture<Boolean> sent =
                    CompletableFuture.supplyAsync(() -> link.authenticate(REQUEST, "player", KEY));

            connectReleased.countDown();
            starting.join(TimeUnit.SECONDS.toMillis(5));

            assertThat(sent.get(5, TimeUnit.SECONDS)).isTrue();
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            assertThat(connection.received().next().hasRegister()).isTrue();
            final GsLinkProto.Authenticate authenticate =
                    connection.received().next().getAuthenticate();
            assertThat(authenticate.getLogin()).isEqualTo("player");
            assertThat(authenticate.getRequestId()).isEqualTo(REQUEST.toString());
        }
    }

    /** The world loop sends, and it waits for nobody. */
    @Test
    void send_shouldNotWait_whileTheStreamOpens_andLoseNothing() throws Exception {
        final CountDownLatch entered = new CountDownLatch(1);
        connectEntered = entered;
        connectReleased = new CountDownLatch(1);
        final Thread starting = Thread.ofPlatform().start(() -> link.start(GAME_PORT));
        assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();

        // The stream opens only after this: what has ended by then has not waited for it. The limit measures nothing,
        // it ends a hang.
        assertTimeoutPreemptively(Duration.ofMinutes(1), () -> {
            link.accountsEntered(List.of(FIRST));
            link.reportRoute(FIRST, List.of("10.0.0.7"));
            link.accountLeft(FIRST);
            link.reportCharacters(SECOND, 1, List.of());
            link.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, 250));
            link.sendCommand(PERMANENT_BAN);
            link.commandApplied(PERMANENT_BAN.commandId());
            assertThat(link.changePassword(REQUEST, FIRST, "Hero", "old", "new"))
                    .isTrue();
        });
        connectReleased.countDown();
        starting.join(TimeUnit.SECONDS.toMillis(5));

        final FakeLoginServer.Connection connection = loginServer.nextConnection();
        final List<GameServerMessage.MessageCase> received = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            received.add(connection.received().next().getMessageCase());
        }
        assertThat(received)
                .containsExactly(
                        GameServerMessage.MessageCase.REGISTER,
                        GameServerMessage.MessageCase.ACCOUNTS_ENTERED,
                        GameServerMessage.MessageCase.ACCOUNT_LEFT,
                        GameServerMessage.MessageCase.CHARACTER_REPORT,
                        GameServerMessage.MessageCase.PUBLISH_LISTING,
                        GameServerMessage.MessageCase.CHANGE_ACCESS_LEVEL,
                        GameServerMessage.MessageCase.CHANGE_PASSWORD);
    }

    /** Register has the accounts and the listing of its moment, so nothing piles up however long the link is down. */
    @Test
    void send_shouldKeepNothing_whileTheLinkIsDown() throws Exception {
        for (int i = 0; i < 1_000; i++) {
            link.accountsEntered(List.of(FIRST));
            link.accountLeft(FIRST);
        }
        link.start(GAME_PORT);
        link.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, 250));

        final FakeLoginServer.Connection connection = loginServer.nextConnection();
        assertThat(connection.received().next().hasRegister()).isTrue();
        assertThat(connection.received().next().hasPublishListing()).isTrue();
    }

    @Nested
    class ReportRoute {
        /** The first stream opens towards a login server that ends it without an answer. */
        @Test
        void reportRoute_shouldArriveAfterTheRegistration_whenThePlayerEnteredWhileTheLinkWasDown() throws Exception {
            link.reportRoute(FIRST, List.of("10.0.0.1"));
            link.start(GAME_PORT);
            final FakeLoginServer.Connection first = loginServer.nextConnection();
            assertThat(first.received().next().hasRegister()).isTrue();
            link.reportRoute(FIRST, List.of("10.0.0.7", "10.0.0.8"));
            link.reportRoute(SECOND, List.of("10.0.0.9"));
            link.accountLeft(SECOND);
            assertThat(first.received().next().hasAccountLeft()).isTrue();
            first.responses().fail(Status.UNAVAILABLE.withDescription("The login server is shutting down."));

            final FakeLoginServer.Connection second = loginServer.nextConnection();
            assertThat(second.received().next().hasRegister()).isTrue();
            register(second);

            final GsLinkProto.ReportRoute route = second.received().next().getReportRoute();
            assertThat(route.getAccountId()).isEqualTo(FIRST.toString());
            assertThat(route.getClientAddress()).isEqualTo("10.0.0.7");
            assertThat(route.getHopsList()).containsExactly("10.0.0.8");
            link.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, 250));
            assertThat(second.received().next().hasPublishListing())
                    .as("nothing of who has left, and nothing twice")
                    .isTrue();
        }

        private static void register(FakeLoginServer.Connection connection) {
            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setRegistrationResult(
                                    GsLinkProto.RegistrationResult.newBuilder().setServerId(1))
                            .build());
        }
    }

    @Nested
    class Stream {
        @Test
        void stream_shouldReportTheLinkLost_whenItEndsAfterAnAuthenticateWentOut() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();
            assertThat(link.authenticate(REQUEST, "player", KEY)).isTrue();
            connection.received().next();

            connection.responses().fail(Status.UNAVAILABLE.withDescription("The login server is shutting down."));

            awaitCommands(1);
            assertThat(commands).containsExactly(new LinkLost());
        }

        @ParameterizedTest(name = "{0} at {1}")
        @CsvSource({
            "UNAUTHENTICATED, ERROR",
            "PERMISSION_DENIED, ERROR",
            "INVALID_ARGUMENT, ERROR",
            "FAILED_PRECONDITION, ERROR",
            "RESOURCE_EXHAUSTED, ERROR",
            "UNIMPLEMENTED, ERROR",
            "UNAVAILABLE, WARN",
            "DEADLINE_EXCEEDED, WARN",
            "ALREADY_EXISTS, WARN",
            "CANCELLED, WARN",
            "UNKNOWN, WARN"
        })
        void stream_shouldLogItsEnd_atTheLevelOfTheStatus(Status.Code code, String level) throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            connection.responses().fail(Status.fromCode(code).withDescription("Refused by the test."));

            awaitCommands(1);
            assertThat(logs.events())
                    .filteredOn(event -> (event.getArgumentArray() != null)
                            && Arrays.asList(event.getArgumentArray()).contains(code))
                    .extracting(event -> event.getLevel().toString())
                    .containsExactly(level);
        }

        @Test
        void stream_shouldRegisterWithTheGrantedId_whenTheLoginServerEndsIt() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection first = loginServer.nextConnection();
            first.received().next();
            first.responses()
                    .send(LoginServerMessage.newBuilder()
                            .setRegistrationResult(
                                    GsLinkProto.RegistrationResult.newBuilder().setServerId(5))
                            .build());
            awaitCommands(1);

            first.responses().fail(Status.UNAVAILABLE.withDescription("The login server is shutting down."));

            assertThat(loginServer
                            .nextConnection()
                            .received()
                            .next()
                            .getRegister()
                            .getServerId())
                    .isEqualTo(5);
        }

        @Test
        void stream_shouldBeReopenedAndRegisterAgain_whenTheLoginServerEndsIt() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection first = loginServer.nextConnection();
            first.received().next();

            first.responses().fail(Status.UNAVAILABLE.withDescription("The login server is shutting down."));

            assertThat(loginServer.nextConnection().received().next().hasRegister())
                    .isTrue();
        }
    }

    @Nested
    class SendCommand {
        @Test
        void sendCommand_shouldSendTheCommandsIssuedWhileTheLinkIsDown_rightAfterRegister_inOrder() throws Exception {
            link.sendCommand(PERMANENT_BAN);
            link.sendCommand(TEMPORARY_BAN);
            link.sendCommand(LIFTED_BAN);

            link.start(GAME_PORT);

            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            assertThat(connection.received().next().hasRegister()).isTrue();
            assertThat(connection.received().next().getChangeAccessLevel())
                    .isEqualTo(GsLinkProto.ChangeAccessLevel.newBuilder()
                            .setCommandId(PERMANENT_BAN.commandId().toString())
                            .setAccountId(FIRST.toString())
                            .setLevel(-1)
                            .setIssuedAt(Timestamp.newBuilder()
                                    .setSeconds(ISSUED_AT.getEpochSecond())
                                    .setNanos(ISSUED_AT.getNano()))
                            .build());
            assertThat(connection.received().next().getSetBannedUntil())
                    .isEqualTo(GsLinkProto.SetBannedUntil.newBuilder()
                            .setCommandId(TEMPORARY_BAN.commandId().toString())
                            .setAccountId(SECOND.toString())
                            .setBannedUntil(Timestamp.newBuilder().setSeconds(BANNED_UNTIL.getEpochSecond()))
                            .setIp("10.0.0.7")
                            .setIssuedAt(Timestamp.newBuilder()
                                    .setSeconds(ISSUED_AT.getEpochSecond())
                                    .setNanos(ISSUED_AT.getNano()))
                            .build());
            final GsLinkProto.SetBannedUntil lifted =
                    connection.received().next().getSetBannedUntil();
            assertThat(lifted.getCommandId()).isEqualTo(LIFTED_BAN.commandId().toString());
            assertThat(lifted.hasBannedUntil()).isFalse();
            assertThat(lifted.hasIp()).isFalse();
        }

        @Test
        void sendCommand_shouldSendAgainAfterTheNextRegister_onlyTheCommandsNotApplied() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection first = loginServer.nextConnection();
            first.received().next();
            link.sendCommand(PERMANENT_BAN);
            link.sendCommand(TEMPORARY_BAN);
            assertThat(first.received().next().hasChangeAccessLevel()).isTrue();
            assertThat(first.received().next().hasSetBannedUntil()).isTrue();

            link.commandApplied(PERMANENT_BAN.commandId());
            first.responses().fail(Status.UNAVAILABLE.withDescription("The login server is shutting down."));

            final FakeLoginServer.Connection second = loginServer.nextConnection();
            assertThat(second.received().next().hasRegister()).isTrue();
            assertThat(second.received().next().getSetBannedUntil().getCommandId())
                    .isEqualTo(TEMPORARY_BAN.commandId().toString());
            link.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, 250));
            assertThat(second.received().next().hasPublishListing())
                    .as("the applied command is not sent again")
                    .isTrue();
        }
    }

    @Nested
    class Health {
        @Test
        void health_shouldBeUpOnlyWhileTheLinkIsRegistered() throws Exception {
            assertThat(link.health().getStatus().getCode()).isEqualTo("DOWN");
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            connection
                    .responses()
                    .send(LoginServerMessage.newBuilder()
                            .setRegistrationResult(
                                    GsLinkProto.RegistrationResult.newBuilder().setServerId(1))
                            .build());
            awaitCommands(1);
            assertThat(link.health().getStatus().getCode()).isEqualTo("UP");

            connection.responses().fail(Status.PERMISSION_DENIED.withDescription("New game servers are not accepted."));
            awaitCommands(2);
            assertThat(link.health().getStatus().getCode()).isEqualTo("DOWN");
            assertThat(link.health().getDetails())
                    .containsExactlyInAnyOrderEntriesOf(
                            Map.of("status", "PERMISSION_DENIED", "description", "New game servers are not accepted."));
        }
    }

    @Nested
    class Shutdown {
        @Test
        void shutdown_shouldSendTheLogoutsThenDownThenEndTheStreamAndTheChannel() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();
            link.accountLeft(FIRST);
            link.accountLeft(SECOND);

            link.shutdown(SHUTDOWN_TIMEOUT);

            assertThat(connection.received().next().getAccountLeft().getAccountId())
                    .isEqualTo(FIRST.toString());
            assertThat(connection.received().next().getAccountLeft().getAccountId())
                    .isEqualTo(SECOND.toString());
            assertThat(connection.received().next().getPublishListing().getStatus())
                    .isEqualTo(GsLinkProto.ListingStatus.LISTING_STATUS_DOWN);
            assertThat(connection.received().awaitEnd().getCode()).isEqualTo(Status.Code.OK);
            assertThat(channel.isTerminated()).isTrue();
            assertThat(loginServer.hasNoMoreConnections()).isTrue();
            assertThat(commands)
                    .as("the link ends on its own shutdown, nothing is lost")
                    .isEmpty();
        }

        @Test
        void shutdown_shouldStopWaiting_whenTheGivenTimeIsSpent() throws Exception {
            loginServer.setEndsItsSide(false);
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();
            // Shorter than the configured shutdown timeout, so only the given time can be spent.
            final Duration timeout = SHUTDOWN_TIMEOUT.dividedBy(5);
            scheduler.setClock(spentAfterFirstRead(timeout));

            assertTimeoutPreemptively(SHUTDOWN_TIMEOUT.dividedBy(2), () -> link.shutdown(timeout));

            // shutdownNow races the half-close: the login server sees either the DOWN publish and the completion,
            // or a cancellation, and marks the game server down on both.
            final Status.Code end = connection.received().awaitEnd().getCode();
            assertThat(end).isIn(Status.Code.OK, Status.Code.CANCELLED);
            if (end == Status.Code.OK) {
                assertThat(connection.received().remaining())
                        .extracting(message -> message.getPublishListing().getStatus())
                        .containsExactly(GsLinkProto.ListingStatus.LISTING_STATUS_DOWN);
            }
            assertThat(channel.isShutdown()).isTrue();
        }
    }

    @Nested
    class PublishListing {
        @Test
        void publishListing_shouldSendOnlyTheGivenAttributes() throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            link.publishListing(Map.of(ListingAttribute.MAX_PLAYERS, 250, ListingAttribute.SQUARE_BRACKET, 1));

            final GsLinkProto.PublishListing actual =
                    connection.received().next().getPublishListing();
            assertThat(actual.getMaxPlayers()).isEqualTo(250);
            assertThat(actual.getSquareBracket()).isTrue();
            assertThat(actual.hasStatus()).isFalse();
            assertThat(actual.hasAge()).isFalse();
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(ListingStatus.class)
        void publishListing_shouldSendTheProtoStatusForEachListingStatus(ListingStatus status) throws Exception {
            link.start(GAME_PORT);
            final FakeLoginServer.Connection connection = loginServer.nextConnection();
            connection.received().next();

            link.publishListing(Map.of(ListingAttribute.STATUS, status.code()));

            assertThat(connection.received().next().getPublishListing().getStatus())
                    .isEqualTo(GsLinkProto.ListingStatus.valueOf("LISTING_STATUS_" + status.name()));
        }

        @Test
        void publishListing_shouldThrow_whenTheStatusCodeIsUnknown() {
            assertThatThrownBy(() -> link.publishListing(Map.of(ListingAttribute.STATUS, 99)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("99");
        }
    }

    private void holdConnect() {
        final CountDownLatch entered = connectEntered;
        if (entered == null) {
            return;
        }
        connectEntered = null;
        entered.countDown();
        try {
            connectReleased.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** A clock whose first reading starts the timeout and every later reading finds it spent. */
    private static Clock spentAfterFirstRead(Duration timeout) {
        final AtomicInteger reads = new AtomicInteger();
        return new Clock() {
            @Override
            public ZoneId getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return reads.getAndIncrement() == 0 ? Instant.EPOCH : Instant.EPOCH.plus(timeout);
            }
        };
    }

    // On this thread, which owns the loop.
    private void awaitCommands(int count) {
        await().pollInSameThread().until(() -> {
            WorldLoopExtension.passAfter(Duration.ZERO);
            return commands.size() >= count;
        });
    }
}
