/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.Session;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.security.ClientHardware;
import app.l2nx.logging.RecordedLogs;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.PipelineNames;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.netty.buffer.ByteBuf;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

// FloodProtectors of a new client read the game clock.
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
class GameClientTest {
    private static final int OBJECT_ID = 7;
    private static final int CLAN_ID = 9;

    private final EmbeddedChannel channel = TestChannels.embedded();
    private final Session session = mock(Session.class);
    private final GameClient client;

    GameClientTest() {
        final NetworkMetrics metrics = Connections.metrics(channel);
        final GameFrameCipher cipher = GameFrameCipher.server();
        final OutboundQueue outbound = new OutboundQueue(cipher, NetworkProperties.defaults(), metrics);
        channel.pipeline().addLast(PipelineNames.OUTBOUND, outbound);
        final GameConnection connection =
                new GameConnection(channel, cipher, outbound, metrics, NetworkProperties.defaults());
        client = new GameClient(connection);
        connection.bind(session, client);
    }

    @AfterEach
    void tearDown() {
        channel.finishAndReleaseAll();
    }

    @Nested
    class GetMacAddress {
        private final ClientHardware hardware = mock(ClientHardware.class);

        @BeforeEach
        void nameTheHardware() {
            when(hardware.macAddress()).thenReturn("00-1A-2B-3C-4D-5E");
        }

        @Test
        void getMacAddress_shouldBeTheReportedOne() {
            assertThat(client.getMacAddress()).isNull();

            client.reportHardware(hardware);

            assertThat(client.getMacAddress()).isEqualTo("00-1A-2B-3C-4D-5E");
        }

        @Test
        void reportHardware_shouldKeepTheFirstReport_butReplaceWhatTheAccountRemembers() {
            final ClientHardware remembered = mock(ClientHardware.class);
            when(remembered.macAddress()).thenReturn("REMEMBERED");
            final ClientHardware second = mock(ClientHardware.class);
            when(second.macAddress()).thenReturn("SECOND");

            client.rememberHardware(remembered);
            assertThat(client.isHardwareReported()).isFalse();
            client.reportHardware(hardware);
            client.reportHardware(second);

            assertThat(client.getMacAddress()).isEqualTo("00-1A-2B-3C-4D-5E");
        }

        @Test
        void getMacAddress_shouldBeNull_whenTheHardwareIsOnlyThatOfTheRoute() {
            client.assumeHardwareInfo(hardware);

            assertThat(client.getHardwareInfo()).isSameAs(hardware);
            assertThat(client.getMacAddress()).isNull();
        }
    }

    @Nested
    class CloseNow {
        @Test
        void closeNow_shouldKeepTheLastFrame_whenACloseOnWriteIsPending() {
            OutboundQueue.of(channel).sendAndClose(TestChannels.frame(0x20));

            client.closeNow();
            channel.runPendingTasks();

            final ByteBuf actual = channel.readOutbound();
            assertThat(actual).as("the close-on-write frame").isNotNull();
            actual.release();
            assertThat(channel.isOpen()).isFalse();
        }

        @Test
        void closeNow_shouldClose_whenNothingIsPending() {
            client.closeNow();
            channel.runPendingTasks();

            assertThat(channel.isOpen()).isFalse();
        }
    }

    private void select(int clanId) {
        client.setCharSelection(List.of(CharacterSummary.builder()
                .objectId(OBJECT_ID)
                .clanId(clanId)
                .paperdoll(List.of())
                .build()));
    }

    private List<Consumer<Boolean>> holdDeleteTimeWrites(PlayerPersistenceManager manager) {
        final List<Consumer<Boolean>> pending = new ArrayList<>();
        doAnswer(invocation -> pending.add(invocation.getArgument(2)))
                .when(manager)
                .updateDeleteTime(eq(OBJECT_ID), any(), any());
        return pending;
    }

    @Nested
    class EmptySlot {
        @Test
        void selection_shouldBeReportedOnceForEachKind_howeverOftenTheClientAsks() {
            try (RecordedLogs logs = RecordedLogs.of(GameClient.class)) {
                for (int i = 0; i < 5; i++) {
                    client.markToDeleteChar(3, _ -> {});
                    client.restore(3, () -> {});
                }

                assertThat(logs.events()).hasSize(2);
            }
        }
    }

    @Nested
    class MarkToDeleteChar {
        private final List<Byte> answers = new ArrayList<>();

        @Test
        void markToDeleteChar_shouldAnswerLoadedAndKeepTheRow_whenTheCharacterIsLoaded() {
            select(0);

            try (MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class);
                    MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class)) {
                rows.when(() -> OfflineRows.isLoaded(OBJECT_ID)).thenReturn(true);

                client.markToDeleteChar(0, answers::add);

                assertThat(answers).containsExactly((byte) 3);
                persistence.verifyNoInteractions();
            }
        }

        @Test
        void markToDeleteChar_shouldAnswerClanLeader_fromTheSelectionWithoutADatabaseRead() {
            select(CLAN_ID);
            final ClanTable clans = mock(ClanTable.class);
            final Clan clan = mock(Clan.class);
            when(clans.getClan(CLAN_ID)).thenReturn(clan);
            when(clan.isMember(OBJECT_ID)).thenReturn(true);
            when(clan.getLeaderId()).thenReturn(OBJECT_ID);

            try (MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class);
                    MockedStatic<ClanTable> clanTable = mockStatic(ClanTable.class);
                    MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class)) {
                clanTable.when(ClanTable::getInstance).thenReturn(clans);

                client.markToDeleteChar(0, answers::add);

                assertThat(answers).containsExactly((byte) 2);
                persistence.verifyNoInteractions();
            }
        }

        @Test
        void markToDeleteChar_shouldAnswerAndTakeInput_onlyAfterTheDeletionTimeIsWritten() {
            select(0);
            final PlayerPersistenceManager manager = mock(PlayerPersistenceManager.class);
            final List<Consumer<Boolean>> pending = holdDeleteTimeWrites(manager);

            // Not loaded: the static mock answers false.
            try (MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class);
                    MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class)) {
                persistence.when(PlayerPersistenceManager::getInstance).thenReturn(manager);

                client.markToDeleteChar(0, answers::add);

                assertThat(answers).isEmpty();
                verify(session).hold();
                verify(session, never()).release();
                pending.getFirst().accept(true);
            }

            assertThat(answers).containsExactly((byte) 0);
            verify(session).release();
        }
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldKeepTheDeletionTime_whenTheCharacterIsLoaded() {
            select(0);
            final List<Boolean> restored = new ArrayList<>();

            try (MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class);
                    MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class)) {
                rows.when(() -> OfflineRows.isLoaded(OBJECT_ID)).thenReturn(true);

                client.restore(0, () -> restored.add(true));

                persistence.verifyNoInteractions();
            }
            assertThat(restored).containsExactly(true);
        }

        @Test
        void restore_shouldGoOnAndTakeInput_onlyAfterTheDeletionTimeIsCleared() {
            select(0);
            final PlayerPersistenceManager manager = mock(PlayerPersistenceManager.class);
            final List<Boolean> restored = new ArrayList<>();
            final List<Consumer<Boolean>> pending = new ArrayList<>();
            doAnswer(invocation -> pending.add(invocation.getArgument(2)))
                    .when(manager)
                    .updateDeleteTime(eq(OBJECT_ID), isNull(), any());

            // Not loaded: the static mock answers false.
            try (MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class);
                    MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class)) {
                persistence.when(PlayerPersistenceManager::getInstance).thenReturn(manager);

                client.restore(0, () -> restored.add(true));

                assertThat(restored).isEmpty();
                verify(session).hold();
                verify(session, never()).release();
                pending.getFirst().accept(true);
            }

            assertThat(restored).containsExactly(true);
            verify(session).release();
        }
    }

    @Nested
    class DeleteCharByObjId {
        private final PlayerPersistenceManager manager = mock(PlayerPersistenceManager.class);
        private final CharInfoTable names = mock(CharInfoTable.class);

        @ParameterizedTest(name = "deleted: {0}")
        @ValueSource(booleans = {true, false})
        void deleteCharByObjId_shouldForgetTheNameAndTellIt_onlyWhenTheCharacterIsDeleted(boolean deleted) {
            final Runnable gone = mock(Runnable.class);
            doAnswer(invocation -> {
                        invocation.<Consumer<Boolean>>getArgument(1).accept(deleted);
                        return null;
                    })
                    .when(manager)
                    .deleteCharacter(eq(OBJECT_ID), any());

            try (MockedStatic<PlayerPersistenceManager> persistence = mockStatic(PlayerPersistenceManager.class);
                    MockedStatic<CharInfoTable> table = mockStatic(CharInfoTable.class)) {
                persistence.when(PlayerPersistenceManager::getInstance).thenReturn(manager);
                table.when(CharInfoTable::getInstance).thenReturn(names);

                GameClient.deleteCharByObjId(OBJECT_ID, gone);
            }

            verify(names, times(deleted ? 1 : 0)).removeName(OBJECT_ID);
            verify(gone, times(deleted ? 1 : 0)).run();
        }
    }
}
