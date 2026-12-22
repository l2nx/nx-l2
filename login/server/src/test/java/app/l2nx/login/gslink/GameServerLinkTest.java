/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.login.gslink;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.gslink.test.RecordingStreamObserver;
import app.l2nx.gslink.v1.GsLinkProto;
import app.l2nx.gslink.v1.GsLinkProto.GameServerMessage;
import app.l2nx.gslink.v1.GsLinkProto.LoginServerMessage;
import app.l2nx.login.account.AccountInfo;
import app.l2nx.login.account.AccountRepository;
import app.l2nx.login.account.AccountService;
import app.l2nx.login.account.PasswordChangeOutcome;
import app.l2nx.login.config.LoginProperties;
import app.l2nx.login.config.TestLoginProperties;
import app.l2nx.login.gameserver.GameServerRegistry;
import app.l2nx.login.gameserver.GameServerRepository;
import app.l2nx.login.gameserver.GameServerTable;
import app.l2nx.login.gameserver.model.GameServerInfo;
import app.l2nx.login.gameserver.model.ListingStatus;
import app.l2nx.login.gameserver.model.Registration;
import app.l2nx.login.network.LoginClient;
import app.l2nx.login.network.LoginKeys;
import app.l2nx.login.protocol.LoginVariant;
import app.l2nx.login.session.LoginController;
import app.l2nx.login.session.model.LoginResult;
import app.l2nx.login.session.model.SessionKey;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.exec.BlockingTaskExecutor;
import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import io.grpc.Status;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.springframework.scheduling.TaskScheduler;

class GameServerLinkTest {
    static final byte[] HEX_ID = {0x11, 0x22, 0x33, 0x44};
    static final String SERVER_NAMES = """
        <servers_list>
        \t<server id="1" name="Bartz" />
        \t<server id="2" name="Sieghardt" />
        </servers_list>
        """;
    private static final UUID ACCOUNT = UUID.fromString("0192f0a0-0000-7000-8000-000000000001");
    private static final UUID REQUEST = UUID.fromString("0192f0a0-0000-7000-8000-0000000000aa");
    private static final UUID COMMAND = UUID.fromString("0192f0a0-0000-7000-8000-0000000000c1");
    private static final long VERIFY_MILLIS = 5_000;

    @TempDir
    Path datapackRoot;

    private final LoginController loginController = mock(LoginController.class);
    private final AccountService accounts = mock(AccountService.class);
    private final GameServerRepository repository = mock(GameServerRepository.class);
    private final RecordingStreamObserver<LoginServerMessage> responses = new RecordingStreamObserver<>();
    private final BlockingTaskExecutor blockingTasks =
            new BlockingTaskExecutor("gslink-test", 4, Duration.ofSeconds(1), new SimpleMeterRegistry());
    private final DatabaseLanes databaseLanes = new DatabaseLanes(blockingTasks);
    private GameServerTable table;

    @BeforeEach
    void loadTable() throws Exception {
        Files.createDirectories(datapackRoot.resolve("data"));
        Files.writeString(datapackRoot.resolve("data/servername.xml"), SERVER_NAMES);
        table = new GameServerTable(repository, TestLoginProperties.create(datapackRoot.toFile()));
        table.load();
    }

    @AfterEach
    void closeTasks() {
        blockingTasks.close();
    }

    @Nested
    class Register {
        @Test
        void register_shouldTakeAFreeId_andAnswerWithItsName() throws Exception {
            final GameServerLink link = link(true);

            link.onNext(register(1, HEX_ID, false, "high-five"));

            final GsLinkProto.RegistrationResult actual = responses.next().getRegistrationResult();
            assertThat(actual.getServerId()).isEqualTo(1);
            assertThat(actual.getServerName()).isEqualTo("Bartz");
            final GameServerInfo info = table.getRegisteredGameServerById(1);
            assertThat(info.isAuthed()).isTrue();
            assertThat(info.getChronicle()).isEqualTo("high-five");
            assertThat(info.getPort()).isEqualTo(7777);
            assertThat(info.getMaxPlayers()).isEqualTo(100);
            assertThat(info.getGameServerLink()).isSameAs(link);
            verify(repository).create(1, HEX_ID);
            // The chronicle is written on the database lane.
            databaseLanes.awaitIdle();
            verify(repository).updateChronicle(1, "high-five");
        }

        @Test
        void register_shouldBeRefused_whileALiveLinkHoldsTheHexId() throws Exception {
            final GameServerLink live = registered();
            final RecordingStreamObserver<LoginServerMessage> duplicateResponses = new RecordingStreamObserver<>();

            link(duplicateResponses, true).onNext(register(1, HEX_ID, false, "high-five"));

            final Status actual = duplicateResponses.awaitEnd();
            assertThat(actual.getCode()).isEqualTo(Status.Code.ALREADY_EXISTS);
            assertThat(actual.getDescription()).contains("live GS-link");
            final GameServerInfo info = table.getRegisteredGameServerById(1);
            assertThat(info.getGameServerLink()).isSameAs(live);
            assertThat(info.isAuthed()).isTrue();
        }

        @Test
        void register_shouldSucceed_afterTheLinkHoldingTheHexIdEnded() throws Exception {
            registered().onError(Status.UNAVAILABLE.asRuntimeException());
            final RecordingStreamObserver<LoginServerMessage> nextResponses = new RecordingStreamObserver<>();
            final GameServerLink next = link(nextResponses, true);

            next.onNext(register(1, HEX_ID, false, "high-five"));

            assertThat(nextResponses.next().getRegistrationResult().getServerId())
                    .isEqualTo(1);
            assertThat(table.getRegisteredGameServerById(1).getGameServerLink()).isSameAs(next);
        }

        @Test
        void register_shouldNotStoreTheChronicleAgain_whenItIsUnchanged() throws Exception {
            registered().onCompleted();

            link(new RecordingStreamObserver<>(), true).onNext(register(1, HEX_ID, false, "high-five"));

            databaseLanes.awaitIdle();
            verify(repository, times(1)).updateChronicle(1, "high-five");
        }

        @Test
        void register_shouldStoreTheNewChronicle_whenTheServerChangedIt() throws Exception {
            registered().onCompleted();
            final RecordingStreamObserver<LoginServerMessage> nextResponses = new RecordingStreamObserver<>();

            link(nextResponses, true).onNext(register(1, HEX_ID, false, "essence"));

            nextResponses.next();
            databaseLanes.awaitIdle();
            verify(repository).updateChronicle(1, "essence");
            assertThat(table.getRegisteredGameServerById(1).getChronicle()).isEqualTo("essence");
        }

        @ParameterizedTest(name = "{0} bytes")
        @ValueSource(ints = {0, 65})
        void register_shouldBeRefused_whenTheHexIdSizeIsOutOfRange(int size) throws Exception {
            link(true).onNext(register(1, new byte[size], false, "high-five"));

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldBeRefused_whenItCarriesMoreThan32Addresses() throws Exception {
            link(true).onNext(withAddresses(register(1, HEX_ID, false, "high-five"), 33));

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldBeRefused_whenAHostHasNoIpv4Address() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");

            link(true)
                    .onNext(GameServerMessage.newBuilder()
                            .setRegister(message.getRegister().toBuilder()
                                    .addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                                            .setSubnet("10.0.0.0/8")
                                            .setAddress("::1")))
                            .build());

            final Status actual = responses.awaitEnd();
            assertThat(actual.getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(actual.getDescription()).contains("::1");
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @ParameterizedTest(name = "subnet \"{0}\", host \"{1}\"")
        @CsvSource({"'', 127.0.0.1", "10.0.0.0/8, ''", "10.0.0.0/8, ' '"})
        void register_shouldBeRefused_whenAHostOrASubnetIsBlank(String subnet, String host) throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");

            link(true)
                    .onNext(GameServerMessage.newBuilder()
                            .setRegister(message.getRegister().toBuilder()
                                    .clearAddresses()
                                    .addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                                            .setSubnet(subnet)
                                            .setAddress(host)))
                            .build());

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldEndTheLoginSessionOfAHeldAccount() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");
            final GameServerLink link = link(true);

            link.onNext(GameServerMessage.newBuilder()
                    .setRegister(message.getRegister().toBuilder().addAccountIds(ACCOUNT.toString()))
                    .build());

            responses.next();
            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isTrue();
            verify(loginController).removeAuthedLoginClient(ACCOUNT);
        }

        @Test
        void register_shouldBeRefused_whenItCarriesNoAddress() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");

            link(true)
                    .onNext(GameServerMessage.newBuilder()
                            .setRegister(message.getRegister().toBuilder().clearAddresses())
                            .build());

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldBeRefused_andHoldNoAccount_whenAnAccountIdIsMalformed() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");
            final GameServerLink link = link(true);

            link.onNext(GameServerMessage.newBuilder()
                    .setRegister(message.getRegister().toBuilder()
                            .addAccountIds(ACCOUNT.toString())
                            .addAccountIds("not-a-uuid"))
                    .build());

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isFalse();
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldBeRefused_whenTheListingStatusIsUnknown() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");

            link(true)
                    .onNext(GameServerMessage.newBuilder()
                            .setRegister(message.getRegister().toBuilder()
                                    .setListing(message.getRegister().getListing().toBuilder()
                                            .setStatusValue(42)))
                            .build());

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
            assertThat(table.getRegisteredGameServerById(1)).isNull();
        }

        @Test
        void register_shouldBeAccepted_atTheLimits() throws Exception {
            final byte[] hexId = new byte[64];
            hexId[0] = 0x11;

            link(true).onNext(withAddresses(register(1, hexId, false, "high-five"), 32));

            assertThat(responses.next().getRegistrationResult().getServerId()).isEqualTo(1);
            assertThat(table.getRegisteredGameServerById(1).getServerAddresses())
                    .hasSize(32);
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({
            "NOT_ACCEPTED, PERMISSION_DENIED",
            "HEX_ID_MISMATCH, PERMISSION_DENIED",
            "ID_TAKEN, ALREADY_EXISTS",
            "NO_FREE_ID, RESOURCE_EXHAUSTED",
        })
        void register_shouldEndTheStreamWithTheStatusOfTheRefusal(Registration.Reason reason, Status.Code expected)
                throws Exception {
            final GameServerRegistry registry = mock(GameServerRegistry.class);
            when(registry.register(eq(1), any(), anyBoolean()))
                    .thenReturn(Registration.Refused.builder()
                            .reason(reason)
                            .detail("refused for the test")
                            .build());

            link(responses, registry).onNext(register(1, HEX_ID, false, "high-five"));

            final Status actual = responses.awaitEnd();
            assertThat(actual.getCode()).isEqualTo(expected);
            assertThat(actual.getDescription()).contains("refused for the test");
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"", "  "})
        void register_shouldBeRefused_whenTheChronicleIsBlank(String chronicle) throws Exception {
            link(true).onNext(register(1, HEX_ID, false, chronicle));

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.INVALID_ARGUMENT);
        }

        @Test
        void onNext_shouldEndTheStream_whenTheFirstMessageIsNotRegister() throws Exception {
            link(true).onNext(accountLeft(ACCOUNT));

            assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.FAILED_PRECONDITION);
        }
    }

    @Nested
    class Accounts {
        @Test
        void accountsEntered_shouldEndTheSessionsOfBannedAccounts_onceTheyAreOnTheServer() throws Exception {
            final GameServerLink link = registered();
            final CompletableFuture<Boolean> onServer = new CompletableFuture<>();
            doAnswer(check -> onServer.complete(link.hasAccountOnGameServer(ACCOUNT)))
                    .when(loginController)
                    .endSessionsOfBanned(List.of(ACCOUNT));

            link.onNext(accountsEntered(ACCOUNT));

            assertThat(onServer.get(VERIFY_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
        }

        @Test
        void register_shouldEndTheSessionsOfAccountsBannedWhileTheLinkWasDown() throws Exception {
            final GameServerMessage message = register(1, HEX_ID, false, "high-five");

            link(true)
                    .onNext(message.toBuilder()
                            .setRegister(message.getRegister().toBuilder().addAccountIds(ACCOUNT.toString()))
                            .build());

            verify(loginController, timeout(VERIFY_MILLIS)).endSessionsOfBanned(List.of(ACCOUNT));
        }

        @Test
        void accountsEntered_shouldHoldTheAccount_once() throws Exception {
            final GameServerLink link = registered();

            link.onNext(accountsEntered(ACCOUNT));
            link.onNext(accountsEntered(ACCOUNT));

            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isTrue();
            assertThat(link.getPlayerCount()).isEqualTo(1);
        }

        @Test
        void accountLeft_shouldReleaseTheAccount() throws Exception {
            final GameServerLink link = registered();
            link.onNext(accountsEntered(ACCOUNT));

            link.onNext(accountLeft(ACCOUNT));

            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isFalse();
        }

        @Test
        void onNext_shouldDropTheMessage_andKeepTheStream_whenAnAccountIdIsMalformed() throws Exception {
            final GameServerLink link = registered();
            link.onNext(accountsEntered(ACCOUNT));

            link.onNext(GameServerMessage.newBuilder()
                    .setAccountLeft(GsLinkProto.AccountLeft.newBuilder().setAccountId("not-a-uuid"))
                    .build());

            assertThat(responses.isEnded()).isFalse();
            assertThat(table.getRegisteredGameServerById(1).isAuthed()).isTrue();
            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isTrue();
            link.onNext(accountLeft(ACCOUNT));
            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isFalse();
        }

        @Test
        void kickPlayer_shouldSendKickAccount() throws Exception {
            final GameServerLink link = registered();

            link.kickPlayer(ACCOUNT);

            assertThat(responses.next().getKickAccount().getAccountId()).isEqualTo(ACCOUNT.toString());
        }

        @Test
        void requestCharacters_shouldSendReportCharacters() throws Exception {
            final GameServerLink link = registered();

            link.requestCharacters(ACCOUNT);

            assertThat(responses.next().getReportCharacters().getAccountId()).isEqualTo(ACCOUNT.toString());
        }

        @Test
        void characterReport_shouldPassTheDeleteTimesInEpochMillis() throws Exception {
            final GameServerLink link = registered();
            final Instant deleteTime = Instant.parse("2026-10-20T12:00:00.250Z");

            link.onNext(GameServerMessage.newBuilder()
                    .setCharacterReport(GsLinkProto.CharacterReport.newBuilder()
                            .setAccountId(ACCOUNT.toString())
                            .setCount(3)
                            .addDeleteTimes(Timestamp.newBuilder()
                                    .setSeconds(deleteTime.getEpochSecond())
                                    .setNanos(deleteTime.getNano())))
                    .build());

            verify(loginController).setCharactersOnServer(ACCOUNT, 3, new long[] {deleteTime.toEpochMilli()}, 1);
        }

        // Past Instant.MAX, and within Instant but past the epoch milliseconds a long holds.
        @ParameterizedTest(name = "seconds {0}")
        @ValueSource(longs = {Long.MAX_VALUE, 31_556_889_864_403_199L})
        void characterReport_shouldBeDropped_andKeepTheStream_whenADeleteTimeIsOutOfRange(long seconds)
                throws Exception {
            final GameServerLink link = registered();

            link.onNext(GameServerMessage.newBuilder()
                    .setCharacterReport(GsLinkProto.CharacterReport.newBuilder()
                            .setAccountId(ACCOUNT.toString())
                            .setCount(1)
                            .addDeleteTimes(Timestamp.newBuilder().setSeconds(seconds)))
                    .build());

            assertThat(responses.isEnded()).isFalse();
            assertThat(table.getRegisteredGameServerById(1).isAuthed()).isTrue();
            verify(loginController, never()).setCharactersOnServer(any(), anyInt(), any(), anyInt());
        }
    }

    @Nested
    class AccountRequests {
        private static final UUID SECOND_COMMAND = UUID.fromString("0192f0a0-0000-7000-8000-0000000000c2");
        private static final Instant BANNED_UNTIL = Instant.parse("2026-12-24T18:30:00Z");
        private static final Instant ISSUED_AT = Instant.parse("2026-12-21T10:00:00.000001Z");

        @Test
        void changeAccessLevel_shouldAckTheCommand_onceTheLevelIsStored() throws Exception {
            final GameServerLink link = registered();
            when(accounts.changeAccessLevel(ACCOUNT, -1, ISSUED_AT, 1)).thenReturn(true);

            link.onNext(changeAccessLevel(COMMAND, -1));

            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(COMMAND.toString());
            verify(loginController).endSessionsOfBanned(List.of(ACCOUNT));
        }

        @Test
        void setBannedUntil_shouldEndTheSessions_onceTheBanIsStored() throws Exception {
            final GameServerLink link = registered();
            when(accounts.setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, null, false, 1))
                    .thenReturn(true);

            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, null));

            responses.next();
            final InOrder order = inOrder(accounts, loginController);
            order.verify(accounts).setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, null, false, 1);
            order.verify(loginController).endSessionsOfBanned(List.of(ACCOUNT));
        }

        @Test
        void setBannedUntil_shouldApplyARepeatAgain_andAckItAgain_whenTheFirstAckWasLost() throws Exception {
            final GameServerLink link = registered();
            when(accounts.setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, "10.0.0.7", false, 1))
                    .thenReturn(true);

            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, "10.0.0.7"));
            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, "10.0.0.7"));

            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(COMMAND.toString());
            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(COMMAND.toString());
            verify(accounts, times(2)).setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, "10.0.0.7", false, 1);
        }

        @Test
        void setBannedUntil_shouldSendNoAck_whenTheBanIsNotStored() throws Exception {
            final GameServerLink link = registered();
            when(accounts.setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, null, false, 1))
                    .thenReturn(false);
            when(accounts.changeAccessLevel(ACCOUNT, 0, ISSUED_AT, 1)).thenReturn(true);

            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, null));
            link.onNext(changeAccessLevel(SECOND_COMMAND, 0));

            // One lane runs both in order, so an ack of the ban would come first.
            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(SECOND_COMMAND.toString());
        }

        @Test
        void setBannedUntil_shouldPassNoTime_whenItIsUnset() throws Exception {
            final GameServerLink link = registered();

            link.onNext(setBannedUntil(COMMAND, null, null));

            verify(accounts, timeout(VERIFY_MILLIS)).setBannedUntil(ACCOUNT, null, ISSUED_AT, null, false, 1);
        }

        @Test
        void setBannedUntil_shouldReachTheDatabaseBeforeTheLoginServerStops_whenItWaitsBehindARunningTask()
                throws Exception {
            final GameServerLink link = registered();
            final CountDownLatch running = new CountDownLatch(1);
            final CountDownLatch database = new CountDownLatch(1);
            doAnswer(invocation -> {
                        running.countDown();
                        database.await();
                        return true;
                    })
                    .when(accounts)
                    .changeAccessLevel(ACCOUNT, -1, ISSUED_AT, 1);
            link.onNext(changeAccessLevel(SECOND_COMMAND, -1));
            assertThat(running.await(VERIFY_MILLIS, TimeUnit.MILLISECONDS)).isTrue();
            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, "10.0.0.7"));
            link.onError(Status.UNAVAILABLE.asRuntimeException());

            // The login server's stop order; the running task is released only once the stop waits.
            final Thread stopping = Thread.ofPlatform().start(() -> {
                databaseLanes.awaitIdle();
                blockingTasks.close();
            });
            while ((stopping.getState() != Thread.State.WAITING)
                    && (stopping.getState() != Thread.State.TIMED_WAITING)) {
                Thread.onSpinWait();
            }
            database.countDown();
            stopping.join(VERIFY_MILLIS);

            assertThat(stopping.isAlive()).isFalse();
            verify(accounts).setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, "10.0.0.7", false, 1);
        }

        @ParameterizedTest(name = "on the server: {0}")
        @ValueSource(booleans = {true, false})
        void setBannedUntil_shouldPassTheBan_andWhetherTheAccountIsOnTheServer(boolean onServer) throws Exception {
            final GameServerLink link = registered();
            if (onServer) {
                link.onNext(accountsEntered(ACCOUNT));
            }

            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, " 10.0.0.7 "));

            verify(accounts, timeout(VERIFY_MILLIS))
                    .setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, "10.0.0.7", onServer, 1);
        }

        @ParameterizedTest(name = "\"{0}\"")
        @ValueSource(strings = {"", "  "})
        void setBannedUntil_shouldPassNoAddress_whenItIsBlank(String ip) throws Exception {
            final GameServerLink link = registered();

            link.onNext(setBannedUntil(COMMAND, BANNED_UNTIL, ip));

            verify(accounts, timeout(VERIFY_MILLIS)).setBannedUntil(ACCOUNT, BANNED_UNTIL, ISSUED_AT, null, false, 1);
        }

        @Test
        void onNext_shouldDropTheCommand_andKeepTheStream_whenTheCommandIdIsNotAUuid() throws Exception {
            final GameServerLink link = registered();
            when(accounts.changeAccessLevel(ACCOUNT, 0, ISSUED_AT, 1)).thenReturn(true);

            link.onNext(GameServerMessage.newBuilder()
                    .setChangeAccessLevel(GsLinkProto.ChangeAccessLevel.newBuilder()
                            .setCommandId("not-a-uuid")
                            .setAccountId(ACCOUNT.toString())
                            .setLevel(-1))
                    .build());
            link.onNext(changeAccessLevel(SECOND_COMMAND, 0));

            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(SECOND_COMMAND.toString());
            assertThat(responses.isEnded()).isFalse();
            verify(accounts, never()).changeAccessLevel(ACCOUNT, -1, ISSUED_AT, 1);
        }

        @Test
        void onNext_shouldDropTheCommand_andKeepTheStream_whenItHasNoIssueTime() throws Exception {
            final GameServerLink link = registered();
            when(accounts.changeAccessLevel(ACCOUNT, 0, ISSUED_AT, 1)).thenReturn(true);
            final GameServerMessage ban = setBannedUntil(COMMAND, BANNED_UNTIL, null);

            link.onNext(ban.toBuilder()
                    .setSetBannedUntil(ban.getSetBannedUntil().toBuilder().clearIssuedAt())
                    .build());
            link.onNext(changeAccessLevel(SECOND_COMMAND, 0));

            assertThat(responses.next().getCommandApplied().getCommandId()).isEqualTo(SECOND_COMMAND.toString());
            assertThat(responses.isEnded()).isFalse();
            verify(accounts, never()).setBannedUntil(any(), any(), any(), any(), anyBoolean(), anyInt());
        }

        @Test
        void reportRoute_shouldPassTrimmedHops_blankOnesAsNull() throws Exception {
            final GameServerLink link = registered();
            link.onNext(accountsEntered(ACCOUNT));

            link.onNext(GameServerMessage.newBuilder()
                    .setReportRoute(GsLinkProto.ReportRoute.newBuilder()
                            .setAccountId(ACCOUNT.toString())
                            .setClientAddress(" 10.0.0.1 ")
                            .addAllHops(List.of(" 10.0.0.2", " ", "10.0.0.4 ")))
                    .build());

            verify(accounts, timeout(VERIFY_MILLIS))
                    .reportRoute(ACCOUNT, "10.0.0.1", Arrays.asList("10.0.0.2", null, "10.0.0.4"), true, 1);
        }

        @Test
        void changePassword_shouldAnswerWithTheTextOfTheAccountService() throws Exception {
            final GameServerLink link = registered();
            link.onNext(accountsEntered(ACCOUNT));
            when(accounts.changePassword(ACCOUNT, "Hero", "old-pass", "new-pass", true, 1))
                    .thenReturn(PasswordChangeOutcome.CHANGED);

            link.onNext(changePassword());

            final GsLinkProto.PasswordChangeResult actual = responses.next().getPasswordChangeResult();
            assertThat(actual.getCharacterName()).isEqualTo("Hero");
            assertThat(actual.getOutcome())
                    .isEqualTo(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_CHANGED);
            assertThat(actual.getRequestId()).isEqualTo(REQUEST.toString());
        }

        @Test
        void changePassword_shouldAnswerTheFailure_andKeepTheStream_whenTheAccountIdIsMalformed() throws Exception {
            final GameServerLink link = registered();
            final GameServerMessage message = changePassword();

            link.onNext(message.toBuilder()
                    .setChangePassword(message.getChangePassword().toBuilder().setAccountId("not-a-uuid"))
                    .build());

            assertThat(responses.next().getPasswordChangeResult().getOutcome())
                    .isEqualTo(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_FAILED);
            assertThat(responses.isEnded()).isFalse();
        }

        @Test
        void changePassword_shouldPassThatTheAccountIsNotOnTheServer() throws Exception {
            final GameServerLink link = registered();
            when(accounts.changePassword(ACCOUNT, "Hero", "old-pass", "new-pass", false, 1))
                    .thenReturn(PasswordChangeOutcome.FAILED);

            link.onNext(changePassword());

            assertThat(responses.next().getPasswordChangeResult().getOutcome())
                    .isEqualTo(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_FAILED);
        }

        @Test
        void changePassword_shouldAnswerTheFailure_whenTheDatabaseLaneIsFull() throws Exception {
            final GameServerLink link = registered();
            final CountDownLatch database = new CountDownLatch(1);
            when(accounts.changePassword(any(), anyString(), anyString(), anyString(), anyBoolean(), anyInt()))
                    .thenAnswer(invocation -> {
                        database.await();
                        return PasswordChangeOutcome.CHANGED;
                    });
            try {
                // One change holds the lane, the limit waits behind it, the next one finds the lane full.
                deliver(() -> {
                    for (int i = 0; i < GameServerLink.DATABASE_LANE_LIMIT + 2; i++) {
                        link.onNext(changePassword());
                    }
                });

                assertThat(responses.next().getPasswordChangeResult().getOutcome())
                        .isEqualTo(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_FAILED);
            } finally {
                database.countDown();
            }
        }

        private static GameServerMessage changeAccessLevel(UUID commandId, int level) {
            return GameServerMessage.newBuilder()
                    .setChangeAccessLevel(GsLinkProto.ChangeAccessLevel.newBuilder()
                            .setCommandId(commandId.toString())
                            .setAccountId(ACCOUNT.toString())
                            .setLevel(level)
                            .setIssuedAt(timestamp(ISSUED_AT)))
                    .build();
        }

        /** @param bannedUntil {@code null} for an unset time, @param ip {@code null} for an unset address */
        private static GameServerMessage setBannedUntil(UUID commandId, Instant bannedUntil, String ip) {
            final GsLinkProto.SetBannedUntil.Builder ban = GsLinkProto.SetBannedUntil.newBuilder()
                    .setCommandId(commandId.toString())
                    .setAccountId(ACCOUNT.toString())
                    .setIssuedAt(timestamp(ISSUED_AT));
            if (bannedUntil != null) {
                ban.setBannedUntil(timestamp(bannedUntil));
            }
            if (ip != null) {
                ban.setIp(ip);
            }
            return GameServerMessage.newBuilder().setSetBannedUntil(ban).build();
        }

        private static Timestamp timestamp(Instant time) {
            return Timestamp.newBuilder()
                    .setSeconds(time.getEpochSecond())
                    .setNanos(time.getNano())
                    .build();
        }
    }

    static GameServerMessage changePassword() {
        return GameServerMessage.newBuilder()
                .setChangePassword(GsLinkProto.ChangePassword.newBuilder()
                        .setRequestId(REQUEST.toString())
                        .setAccountId(ACCOUNT.toString())
                        .setCharacterName("Hero")
                        .setOldPassword("old-pass")
                        .setNewPassword("new-pass"))
                .build();
    }

    /** Delivers on another thread, as gRPC does, so a handler that blocks fails the test instead of hanging it. */
    private static void deliver(Runnable messages) {
        Thread.ofVirtual().start(messages);
    }

    @Nested
    class Authentication {
        private static final SessionKey ISSUED = SessionKey.builder()
                .loginOk1(11)
                .loginOk2(12)
                .playOk1(21)
                .playOk2(22)
                .build();
        private static final byte[] SECOND_HEX_ID = {0x55, 0x66, 0x77, 0x08};

        private LoginController sessions;
        private GameServerRegistry registry;

        @BeforeEach
        void createSessions() {
            final LoginProperties properties = TestLoginProperties.create(datapackRoot.toFile());
            sessions = new LoginController(
                    mock(AccountRepository.class), table, mock(TaskScheduler.class), NetworkProperties.defaults());
            registry = new GameServerRegistry(table, repository, properties);
        }

        @ParameterizedTest(name = "showLicence {0}, loginOk correct {1}, playOk correct {2} -> accepted {3}")
        @CsvSource({
            "true, true, true, true",
            "true, false, true, false",
            "false, false, true, true",
            "false, true, true, true",
            "true, true, false, false",
            "false, true, false, false",
        })
        void authenticate_shouldCheckThePlayOkPair_andTheLoginPairOnlyWithTheLicence(
                boolean showLicence, boolean loginOkCorrect, boolean playOkCorrect, boolean expected) throws Exception {
            final GameServerLink link = registered(1, HEX_ID, showLicence);
            final LoginClient client = playOk(1);

            link.onNext(authenticate(ISSUED.toBuilder()
                    .loginOk1(loginOkCorrect ? 11 : 0)
                    .playOk1(playOkCorrect ? 21 : 0)
                    .build()));

            final GsLinkProto.AuthenticationResult actual = responses.next().getAuthenticationResult();
            assertThat(actual.getAccepted()).isEqualTo(expected);
            assertThat(actual.getLogin()).isEqualTo("hero");
            assertThat(actual.getRequestId()).isEqualTo(REQUEST.toString());
            if (expected) {
                assertThat(actual.getAccountId()).isEqualTo(ACCOUNT.toString());
                assertThat(sessions.getAuthedClient(ACCOUNT))
                        .as("the key is redeemed")
                        .isNull();
            } else {
                assertThat(actual.hasAccountId()).isFalse();
                assertThat(sessions.getAuthedClient(ACCOUNT)).isSameAs(client);
            }
        }

        @Test
        void tryCheckinAccount_shouldRefuseASecondLogin_betweenTheAuthenticateAndAccountsEntered() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);
            playOk(1);
            link.onNext(authenticate(ISSUED));
            assertThat(responses.next().getAuthenticationResult().getAccepted()).isTrue();

            final LoginResult actual = sessions.tryCheckinAccount(newClient(), "203.0.113.7", account());

            assertThat(actual).isEqualTo(LoginResult.ALREADY_ON_GS);
            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isTrue();
        }

        @Test
        void accountsEntered_shouldKeepTheLoginSessionOfTheAccount() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);
            final LoginClient client = loggedIn();

            link.onNext(accountsEntered(ACCOUNT));

            assertThat(link.hasAccountOnGameServer(ACCOUNT)).isTrue();
            assertThat(sessions.getAuthedClient(ACCOUNT)).isSameAs(client);
        }

        @Test
        void authenticate_shouldAnswer_whileAPasswordChangeWaitsForTheDatabase() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);
            playOk(1);
            final CountDownLatch database = new CountDownLatch(1);
            when(accounts.changePassword(any(), anyString(), anyString(), anyString(), anyBoolean(), anyInt()))
                    .thenAnswer(invocation -> {
                        database.await();
                        return PasswordChangeOutcome.CHANGED;
                    });
            try {
                deliver(() -> {
                    link.onNext(changePassword());
                    link.onNext(authenticate(ISSUED));
                });

                final LoginServerMessage actual = responses.next();

                assertThat(actual.hasAuthenticationResult()).isTrue();
                assertThat(actual.getAuthenticationResult().getAccepted()).isTrue();
            } finally {
                database.countDown();
            }
            assertThat(responses.next().getPasswordChangeResult().getOutcome())
                    .isEqualTo(GsLinkProto.PasswordChangeOutcome.PASSWORD_CHANGE_OUTCOME_CHANGED);
        }

        @Test
        void authenticate_shouldRefuseTheSecondUse_ofOneKey() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);
            playOk(1);
            link.onNext(authenticate(ISSUED));
            assertThat(responses.next().getAuthenticationResult().getAccepted()).isTrue();

            link.onNext(authenticate(ISSUED));

            final GsLinkProto.AuthenticationResult actual = responses.next().getAuthenticationResult();
            assertThat(actual.getAccepted()).isFalse();
            assertThat(actual.hasAccountId()).isFalse();
        }

        @Test
        void authenticate_shouldRefuse_whenTheClientNeverGotPlayOk() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);
            final LoginClient client = loggedIn();

            link.onNext(authenticate(ISSUED));

            assertThat(responses.next().getAuthenticationResult().getAccepted()).isFalse();
            assertThat(sessions.getAuthedClient(ACCOUNT)).isSameAs(client);
        }

        @Test
        void authenticate_shouldRefuse_whenPlayOkWasForAnotherServer_andLeaveTheKeyToTheSelectedOne() throws Exception {
            final GameServerLink serverOne = registered(1, HEX_ID, true);
            final GameServerLink serverTwo = registered(2, SECOND_HEX_ID, true);
            playOk(1);

            serverTwo.onNext(authenticate(ISSUED));
            final GsLinkProto.AuthenticationResult refused = responses.next().getAuthenticationResult();
            serverOne.onNext(authenticate(ISSUED));
            final GsLinkProto.AuthenticationResult accepted = responses.next().getAuthenticationResult();

            assertThat(refused.getAccepted()).isFalse();
            assertThat(accepted.getAccepted()).isTrue();
            assertThat(accepted.getAccountId()).isEqualTo(ACCOUNT.toString());
        }

        @Test
        void authenticate_shouldEchoTheRequestId_whenNoClientHasTheLogin() throws Exception {
            final GameServerLink link = registered(1, HEX_ID, true);

            link.onNext(GameServerMessage.newBuilder()
                    .setAuthenticate(GsLinkProto.Authenticate.newBuilder()
                            .setLogin("nobody")
                            .setKey(GsLinkProto.SessionKey.getDefaultInstance())
                            .setRequestId(REQUEST.toString()))
                    .build());

            final GsLinkProto.AuthenticationResult actual = responses.next().getAuthenticationResult();
            assertThat(actual.getAccepted()).isFalse();
            assertThat(actual.getRequestId()).isEqualTo(REQUEST.toString());
        }

        private GameServerLink registered(int serverId, byte[] hexId, boolean checkLoginPair) throws Exception {
            final GameServerLink link = new GameServerLink(
                    responses, registry, table, sessions, accounts, checkLoginPair, databaseLanes, ended -> {});
            link.onNext(register(serverId, hexId, false, "high-five"));
            assertThat(responses.next().getRegistrationResult().getServerId()).isEqualTo(serverId);
            return link;
        }

        private LoginClient loggedIn() {
            final LoginClient client = newClient();
            assertThat(sessions.tryCheckinAccount(client, "203.0.113.7", account()))
                    .isEqualTo(LoginResult.AUTH_SUCCESS);
            client.setSessionKey(ISSUED);
            return client;
        }

        private static LoginClient newClient() {
            return new LoginClient(
                    new EmbeddedChannel(),
                    LoginVariant.C621,
                    LoginKeys.builder().blowfishKey(new byte[16]).build(),
                    1,
                    null,
                    null);
        }

        private static AccountInfo account() {
            return AccountInfo.builder()
                    .id(ACCOUNT)
                    .login("hero")
                    .passwordHash("hash")
                    .accessLevel(0)
                    .lastServer(1)
                    .build();
        }

        private LoginClient playOk(int serverId) {
            final LoginClient client = loggedIn();
            client.setJoinedServerId(serverId);
            return client;
        }

        private GameServerMessage authenticate(SessionKey key) {
            return GameServerMessage.newBuilder()
                    .setAuthenticate(GsLinkProto.Authenticate.newBuilder()
                            .setLogin("hero")
                            .setKey(GsLinkProto.SessionKey.newBuilder()
                                    .setLoginOk1(key.loginOk1())
                                    .setLoginOk2(key.loginOk2())
                                    .setPlayOk1(key.playOk1())
                                    .setPlayOk2(key.playOk2()))
                            .setRequestId(REQUEST.toString()))
                    .build();
        }
    }

    @Nested
    class PublishListing {
        @Test
        void publishListing_shouldUpdateOnlyTheAttributesSet() throws Exception {
            final GameServerLink link = registered();

            link.onNext(listing(GsLinkProto.PublishListing.newBuilder()
                    .setType(0x01)
                    .setSquareBracket(true)
                    .setMaxPlayers(250)
                    .setAge(18)));

            final GameServerInfo actual = table.getRegisteredGameServerById(1);
            assertThat(actual.getServerType()).isEqualTo(0x01);
            assertThat(actual.isShowingBrackets()).isTrue();
            assertThat(actual.getMaxPlayers()).isEqualTo(250);
            assertThat(actual.getAgeLimit()).isEqualTo(18);
            assertThat(actual.getStatus()).isEqualTo(ListingStatus.DOWN);
        }

        @ParameterizedTest(name = "{0}")
        @EnumSource(value = GsLinkProto.ListingStatus.class, names = "UNRECOGNIZED", mode = EnumSource.Mode.EXCLUDE)
        void publishListing_shouldMapEveryKnownStatus(GsLinkProto.ListingStatus status) throws Exception {
            registered().onNext(listing(GsLinkProto.PublishListing.newBuilder().setStatus(status)));

            assertThat(table.getRegisteredGameServerById(1).getStatus().name())
                    .isEqualTo(status.name().substring("LISTING_STATUS_".length()));
        }

        @Test
        void publishListing_shouldApplyNothing_whenTheStatusIsUnknown() throws Exception {
            final GameServerLink link = registered();

            link.onNext(listing(
                    GsLinkProto.PublishListing.newBuilder().setStatusValue(42).setMaxPlayers(250)));

            final GameServerInfo actual = table.getRegisteredGameServerById(1);
            assertThat(actual.getStatus()).isEqualTo(ListingStatus.DOWN);
            assertThat(actual.getMaxPlayers()).isEqualTo(100);
            assertThat(link.isAuthed()).as("the stream stays open").isTrue();
        }

        private static GameServerMessage listing(GsLinkProto.PublishListing.Builder listing) {
            return GameServerMessage.newBuilder().setPublishListing(listing).build();
        }
    }

    @Test
    void onCompleted_shouldMarkTheServerDown_andEndTheStream() throws Exception {
        final GameServerLink link = registered();

        link.onCompleted();

        assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.OK);
        final GameServerInfo actual = table.getRegisteredGameServerById(1);
        assertThat(actual.isAuthed()).isFalse();
        assertThat(actual.getGameServerLink()).isNull();
        verifyNoMoreInteractions(loginController, accounts);
    }

    @Test
    void kickPlayer_shouldMarkTheServerDown_whenTheGameServerStopsReading() throws Exception {
        final GameServerLink link = registered();
        responses.setReady(false);

        // Well past the writer's backlog bound.
        for (int i = 0; (i < 100_000) && !responses.isEnded(); i++) {
            link.kickPlayer(ACCOUNT);
        }

        assertThat(responses.awaitEnd().getCode()).isEqualTo(Status.Code.UNAVAILABLE);
        final GameServerInfo actual = table.getRegisteredGameServerById(1);
        assertThat(actual.isAuthed()).isFalse();
        assertThat(actual.getGameServerLink()).isNull();
    }

    private GameServerLink link(boolean acceptNew) {
        return link(responses, acceptNew);
    }

    private GameServerLink link(RecordingStreamObserver<LoginServerMessage> observer, boolean acceptNew) {
        final LoginProperties properties = TestLoginProperties.create(datapackRoot.toFile()).toBuilder()
                .gameServer(LoginProperties.GameServer.builder()
                        .acceptNew(acceptNew)
                        .build())
                .build();
        return link(observer, new GameServerRegistry(table, repository, properties));
    }

    private GameServerLink link(RecordingStreamObserver<LoginServerMessage> observer, GameServerRegistry registry) {
        return new GameServerLink(
                observer, registry, table, loginController, accounts, false, databaseLanes, ended -> {});
    }

    private GameServerLink registered() throws Exception {
        final GameServerLink link = link(true);
        link.onNext(register(1, HEX_ID, false, "high-five"));
        responses.next();
        return link;
    }

    static GameServerMessage register(int serverId, byte[] hexId, boolean acceptAlternativeId, String chronicle) {
        return GameServerMessage.newBuilder()
                .setRegister(GsLinkProto.Register.newBuilder()
                        .setServerId(serverId)
                        .setAcceptAlternativeId(acceptAlternativeId)
                        .setHexId(ByteString.copyFrom(hexId))
                        .setChronicle(chronicle)
                        .setPort(7777)
                        .setListing(GsLinkProto.PublishListing.newBuilder().setMaxPlayers(100))
                        .addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                                .setSubnet("0.0.0.0/0")
                                .setAddress("127.0.0.1")))
                .build();
    }

    private static GameServerMessage withAddresses(GameServerMessage message, int count) {
        final GsLinkProto.Register.Builder register =
                message.getRegister().toBuilder().clearAddresses();
        for (int i = 0; i < count; i++) {
            register.addAddresses(GsLinkProto.GameServerAddress.newBuilder()
                    .setSubnet("10.0." + i + ".0/24")
                    .setAddress("10.0." + i + ".1"));
        }
        return GameServerMessage.newBuilder().setRegister(register).build();
    }

    static GameServerMessage accountsEntered(UUID accountId) {
        return GameServerMessage.newBuilder()
                .setAccountsEntered(GsLinkProto.AccountsEntered.newBuilder().addAccountIds(accountId.toString()))
                .build();
    }

    static GameServerMessage accountLeft(UUID accountId) {
        return GameServerMessage.newBuilder()
                .setAccountLeft(GsLinkProto.AccountLeft.newBuilder().setAccountId(accountId.toString()))
                .build();
    }
}
