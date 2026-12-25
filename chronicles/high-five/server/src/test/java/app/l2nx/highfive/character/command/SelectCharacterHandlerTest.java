/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.LobbyQueries;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.character.view.CharacterSelected;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.penalty.GradePenaltySettings;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.teleport.EntryPlace;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.GRADE_PENALTY")
class SelectCharacterHandlerTest {
    private static final int SLOT = 0;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharacterLoader loader = mock(CharacterLoader.class);
    private final AggregateWriter saves = mock(AggregateWriter.class);
    private final LobbyQueries lobby = new LobbyQueries(EntryQueries.on(Runnable::run), saves);
    private int mostFromOneAddress;
    private final SelectCharacterHandler handler = new SelectCharacterHandler(
            registry,
            loader,
            lobby,
            () -> new PlayersPerAddressSettings(mostFromOneAddress, 0, 0, 0, 0, false, List.of()));
    private final GameClient client = mock(GameClient.class);
    private final Session session = mock(Session.class);
    private final UUID characterId = EntityIds.next();
    private final SecondaryAuthData secondaryAuth = mock(SecondaryAuthData.class);
    private final ChangedSetting<GradePenaltySettings> gradePenalty =
            ChangedSetting.of(GameSettings.GRADE_PENALTY, "enabled=false");
    private MockedStatic<SecondaryAuthData> secondaryAuths;

    @BeforeEach
    void setUp() {
        final FloodProtectors flood = mock(FloodProtectors.class);
        when(flood.admits(PacketLimit.CHARACTER_SELECT)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(flood);
        when(client.session()).thenReturn(session);
        final CharacterSummary summary = mock(CharacterSummary.class);
        when(summary.objectId()).thenReturn(registry.handleOf(characterId));
        when(client.getCharSelection(SLOT)).thenReturn(summary);
        when(client.getConnectionState()).thenReturn(SessionState.CLOSING);
        secondaryAuths = mockStatic(SecondaryAuthData.class);
        secondaryAuths.when(SecondaryAuthData::getInstance).thenReturn(secondaryAuth);
    }

    @AfterEach
    void tearDown() {
        secondaryAuths.close();
        gradePenalty.close();
    }

    private static final class FailingOnceWriter implements PartWriter<Integer> {
        private final List<Integer> written = new ArrayList<>();
        private boolean failed;

        @Override
        public List<Integer> insert(List<Integer> rows) {
            return update(rows);
        }

        @Override
        public List<Integer> update(List<Integer> rows) {
            if (!failed) {
                failed = true;
                throw new IllegalStateException("database down");
            }
            written.addAll(rows);
            return rows;
        }

        @Override
        public void delete(Collection<Integer> rows) {}
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldSelectNothing_whileTheSecondaryPasswordIsMissing() {
            final SecondaryPasswordAuth password = mock(SecondaryPasswordAuth.class);
            when(secondaryAuth.isEnabled()).thenReturn(true);
            when(client.getSecondaryAuth()).thenReturn(password);

            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            verify(password).openDialog();
            verify(client, never()).getCharSelection(anyInt());
            verifyNoInteractions(loader);
        }

        /** The ordinary client offers to restore it first. */
        @Test
        void handle_shouldRefuseACharacterMarkedForDeletion_untilItIsRestored() {
            final CharacterSummary restored = client.getCharSelection(SLOT);
            final CharacterSummary marked = mock(CharacterSummary.class);
            when(marked.objectId()).thenReturn(registry.handleOf(characterId));
            when(marked.deleteTimer()).thenReturn(1L);
            when(client.getCharSelection(SLOT)).thenReturn(marked);
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);
            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));

                WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

                verify(client).mayReport(any());
                verifyNoInteractions(loader, session);

                when(client.getCharSelection(SLOT)).thenReturn(restored);
                WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

                verify(loader).load(eq(characterId), eq(client), any());
            }
        }

        @Test
        void handle_shouldSelectAtOnce_whenNothingIsInFlight() {
            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            verify(client).getConnectionState();
        }

        @Test
        void handle_shouldWaitForTheValueTransactionInFlight_beforeLoadingTheCharacter() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                handler.handle(client, new SelectCharacter(SLOT));
            });
            verify(client, never()).getConnectionState();

            verify(session).hold();
            verify(session, never()).release();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(characterId));

            verify(client).getConnectionState();
            verify(client, never()).getPlayer();
            verify(session).release();
        }

        @Test
        void handle_shouldHoldTheSessionAndReleaseIt_whenTheSelectionStartsNoLoad() {
            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

            final InOrder order = inOrder(session);
            order.verify(session).hold();
            order.verify(session).release();
        }

        @Test
        void handle_shouldLoadAfterThePreviousPlayerIsSaved_whenItsLogoutSaveIsTriedAgain() {
            final Player previous = mock(Player.class);
            when(previous.getObjectId()).thenReturn(registry.handleOf(characterId));
            final FailingOnceWriter writer = new FailingOnceWriter();
            final List<Integer> writtenAtLoad = new ArrayList<>();
            doAnswer(invocation -> writtenAtLoad.addAll(writer.written))
                    .when(loader)
                    .load(eq(characterId), eq(client), any());
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);
            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.writeBehind()
                            .register(CharacterAggregate.builder()
                                    .id(characterId)
                                    .player(previous)
                                    .parts(List.of(new AggregatePart<>(
                                            "test_rows",
                                            Map.of("level", 1),
                                            () -> Map.of("level", 2),
                                            writer,
                                            held -> Map.of("level", 1))))
                                    .build());
                    WorldPartition.loadedCharacters().loaded(characterId, previous);
                    handler.handle(client, new SelectCharacter(SLOT));
                });
                WorldLoopExtension.runInPass(() -> {});
                verify(loader, never()).load(any(), any(), any());
                verify(session, never()).release();

                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.runInPass(() -> {});

                assertThat(writtenAtLoad).containsExactly(2);
            }
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.loadedCharacters().find(characterId)))
                    .isEmpty();
        }

        /** Who loses the connection in a fight stays in the world for 15 seconds, and a new connection is no way out. */
        @ParameterizedTest(name = "in a fight: {0}, lost its connection: {1}, stays: {2}")
        @CsvSource({"true, true, true", "false, true, false", "true, false, false"})
        void handle_shouldLeaveTheCharacterInTheWorld_whileItFights(boolean fights, boolean lost, boolean stays) {
            final Player previous = mock(Player.class);
            when(previous.getObjectId()).thenReturn(registry.handleOf(characterId));
            when(previous.isOnline()).thenReturn(true);
            final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
            when(stances.hasAttackStanceTask(previous)).thenReturn(fights);
            final ClientPort port = mock(ClientPort.class);
            when(client.port()).thenReturn(port);
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);

            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class);
                    MockedStatic<AttackStanceTaskManager> fighters = mockStatic(AttackStanceTaskManager.class);
                    MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));
                fighters.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.loadedCharacters().loaded(characterId, previous);
                    // Not of a character restored to play or trade without its owner: no timer takes it away.
                    if (lost) {
                        WorldPartition.loadedCharacters().markStaying(characterId, previous);
                    }
                    handler.handle(client, new SelectCharacter(SLOT));
                });

                verify(previous, times(stays ? 0 : 1)).leaveWorld();
                verify(port, times(stays ? 1 : 0)).emit(any(ViewEvent.class));
                verify(loader, times(stays ? 0 : 1)).load(eq(characterId), eq(client), any());

                WorldLoopExtension.runInPass(
                        () -> WorldPartition.loadedCharacters().release(characterId, previous));

                verify(loader).load(eq(characterId), eq(client), any());
            }
        }

        @Test
        void handle_shouldCloseTheOldConnectionAndWait_whenItsCharacterFights() {
            final Player previous = mock(Player.class);
            when(previous.getObjectId()).thenReturn(registry.handleOf(characterId));
            when(previous.isOnline()).thenReturn(true);
            when(previous.clientView()).thenReturn(mock(ClientView.class));
            final GameClient old = mock(GameClient.class);
            final ClientPort oldPort = mock(ClientPort.class);
            when(old.port()).thenReturn(oldPort);
            when(previous.getClient()).thenReturn(old);
            final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
            when(stances.hasAttackStanceTask(previous)).thenReturn(true);
            when(client.port()).thenReturn(mock(ClientPort.class));
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);

            try (MockedStatic<AttackStanceTaskManager> fighters = mockStatic(AttackStanceTaskManager.class);
                    MockedStatic<HtmCache> pages = mockStatic(HtmCache.class)) {
                fighters.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.loadedCharacters().loaded(characterId, previous);
                    handler.handle(client, new SelectCharacter(SLOT));
                });
            }

            verify(oldPort).emitAndClose(WorldLeft.INSTANCE);
            verify(previous, never()).leaveWorld();
            verify(loader, never()).load(any(), any(), any());
            verify(session, never()).release();
            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().release(characterId, previous));
        }

        /** The client loads the ground around the place it is told here. */
        @Test
        void handle_shouldSettleThePlaceOfTheCharacter_beforeTheClientLearnsIt() {
            final Player selected = mock(Player.class);
            final ClientPort port = mock(ClientPort.class);
            when(client.port()).thenReturn(port);
            when(client.getSessionId()).thenReturn(new SessionKey(1, 2, 3, 4));
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            doAnswer(call -> {
                        call.<Consumer<Player>>getArgument(2).accept(selected);
                        return null;
                    })
                    .when(loader)
                    .load(eq(characterId), eq(client), any());
            final CharacterSelected told = mock(CharacterSelected.class);

            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class);
                    MockedStatic<CharInfoTable> names = mockStatic(CharInfoTable.class);
                    MockedStatic<SevenSigns> signs = mockStatic(SevenSigns.class);
                    MockedStatic<CharacterSelected> answers = mockStatic(CharacterSelected.class);
                    MockedStatic<EntryPlace> places = mockStatic(EntryPlace.class)) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));
                names.when(CharInfoTable::getInstance).thenReturn(mock(CharInfoTable.class));
                signs.when(SevenSigns::getInstance).thenReturn(mock(SevenSigns.class));
                answers.when(() -> CharacterSelected.of(eq(selected), anyInt(), anyInt()))
                        .thenReturn(told);
                WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

                final InOrder order = inOrder(EntryPlace.class, CharacterSelected.class, port);
                order.verify(places, () -> EntryPlace.settle(selected));
                order.verify(answers, () -> CharacterSelected.of(eq(selected), anyInt(), anyInt()));
                order.verify(port).emit(told);
            }
        }

        /** A game master throws out so many that its turn has not come when its owner is back: there must not be two of it. */
        @Test
        void handle_shouldLoadTheCharacterOnce_whenItStillWaitsForItsTurnToLeave() {
            final Player previous = mock(Player.class);
            final boolean[] online = {true};
            when(previous.getObjectId()).thenReturn(registry.handleOf(characterId));
            when(previous.clientView()).thenReturn(mock(ClientView.class));
            when(previous.isOnline()).thenAnswer(_ -> online[0]);
            doAnswer(_ -> online[0] = false).when(previous).leaveWorld();
            when(client.port()).thenReturn(mock(ClientPort.class));
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            new IdManager(registry);

            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class);
                    MockedStatic<AttackStanceTaskManager> fighters = mockStatic(AttackStanceTaskManager.class);
                    BusyMassWork others = new BusyMassWork()) {
                punishments.when(PunishmentManager::getInstance).thenReturn(mock(PunishmentManager.class));
                fighters.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.loadedCharacters().loaded(characterId, previous);
                    Disconnection.throwOut(previous);
                });
                verify(previous, never()).leaveWorld();

                WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));

                verify(previous).leaveWorld();
                verify(loader).load(eq(characterId), eq(client), any());

                others.end();
            }

            verify(previous).leaveWorld();
            verify(loader).load(eq(characterId), eq(client), any());
        }

        @Test
        void handle_shouldWaitForAnotherLoadOfTheCharacter_beforeSelecting() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().startLoading(characterId);
                handler.handle(client, new SelectCharacter(SLOT));
            });
            verify(client, never()).getConnectionState();

            WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(characterId));

            verify(client).getConnectionState();
            verify(session).release();
        }
    }

    @Nested
    class Refuse {
        private final CharacterSummary summary = mock(CharacterSummary.class);
        private final ClientPort port = mock(ClientPort.class);
        private final PunishmentManager punishments = mock(PunishmentManager.class);
        private final AntiFeedManager places = mock(AntiFeedManager.class);
        private final HtmCache pages = mock(HtmCache.class);
        private final List<MockedStatic<?>> statics = new ArrayList<>();

        @BeforeEach
        void comeToTheDoor() {
            final int handle = registry.handleOf(characterId);
            when(summary.objectId()).thenReturn(handle);
            when(client.getCharSelection(SLOT)).thenReturn(summary);
            when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
            when(client.port()).thenReturn(port);
            when(places.tryAddClient(AntiFeedManager.GAME_ID, client, 2)).thenReturn(true);
            mostFromOneAddress = 2;
            final MockedStatic<PunishmentManager> managerOfPunishments = mockStatic(PunishmentManager.class);
            statics.add(managerOfPunishments);
            managerOfPunishments.when(PunishmentManager::getInstance).thenReturn(punishments);
            final MockedStatic<AntiFeedManager> managerOfPlaces = mockStatic(AntiFeedManager.class);
            statics.add(managerOfPlaces);
            managerOfPlaces.when(AntiFeedManager::getInstance).thenReturn(places);
            final MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
            statics.add(cache);
            cache.when(HtmCache::getInstance).thenReturn(pages);
        }

        @AfterEach
        void restoreTheSettings() {
            statics.forEach(MockedStatic::close);
        }

        private void select() {
            WorldLoopExtension.runInPass(() -> handler.handle(client, new SelectCharacter(SLOT)));
        }

        /** Whoever is refused has taken none of the places of the address, or the next one would find it full. */
        @ParameterizedTest(name = "banned: {0}, access level {1}")
        @CsvSource({"true, 0", "true, 100", "false, -1"})
        void handle_shouldCloseTheConnection_whenTheCharacterMayNotPlay(boolean banned, int accessLevel) {
            when(punishments.isBanned(client, registry.handleOf(characterId))).thenReturn(banned);
            when(summary.accessLevel()).thenReturn(accessLevel);

            select();

            verify(port).emitAndClose(ServerClosed.INSTANCE);
            verifyNoInteractions(loader, places);
            verify(session).release();
        }

        @ParameterizedTest(name = "a place is left: {0}, access level {1}: {2}")
        @CsvSource({"true, 0, true", "false, 0, false", "false, 100, true"})
        void handle_shouldCountThePlayersOfAnAddress_butNotAGameMaster(
                boolean placeLeft, int accessLevel, boolean admitted) {
            when(places.tryAddClient(AntiFeedManager.GAME_ID, client, 2)).thenReturn(placeLeft);
            when(summary.accessLevel()).thenReturn(accessLevel);

            select();

            verify(loader, times(admitted ? 1 : 0)).load(eq(characterId), eq(client), any());
            verify(port, times(admitted ? 0 : 1)).emit(any(ViewEvent.class));
            verify(session, times(admitted ? 0 : 1)).release();
        }

        /** The limit is more than the other side has. */
        @ParameterizedTest(name = "good: {0}, {1} good and {2} evil players: {3}")
        @CsvSource({"true, 14, 10, true", "true, 15, 10, false", "false, 10, 14, true", "false, 10, 15, false"})
        void handle_shouldKeepTheFactionsEven(boolean good, int goodPlayers, int evilPlayers, boolean admitted) {
            when(summary.good()).thenReturn(good);
            when(summary.evil()).thenReturn(!good);
            FactionSystemConfig.FACTION_SYSTEM_ENABLED = true;
            FactionSystemConfig.FACTION_BALANCE_ONLINE_PLAYERS = true;
            FactionSystemConfig.FACTION_BALANCE_PLAYER_EXCEED_LIMIT = 5;
            FactionSystemConfig.FACTION_GOOD_TEAM_NAME = "Good";
            FactionSystemConfig.FACTION_EVIL_TEAM_NAME = "Evil";
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(World::getGoodPlayersCount).thenReturn(goodPlayers);
                world.when(World::getEvilPlayersCount).thenReturn(evilPlayers);

                select();
            } finally {
                FactionSystemConfig.FACTION_SYSTEM_ENABLED = false;
                FactionSystemConfig.FACTION_BALANCE_ONLINE_PLAYERS = false;
            }

            verify(loader, times(admitted ? 1 : 0)).load(eq(characterId), eq(client), any());
            verify(places, times(admitted ? 1 : 0)).tryAddClient(anyInt(), any(), anyInt());
        }
    }
}
