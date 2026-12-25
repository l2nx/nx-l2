/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.InFlightAggregates;
import app.l2nx.engine.core.persistence.query.EntryQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.repository.CharacterSlots;
import app.l2nx.highfive.character.view.CharacterListShown;
import app.l2nx.highfive.character.view.CharacterSummary;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterSlotRow;
import app.l2nx.highfive.session.SessionKey;
import app.l2nx.highfive.teleport.ReturnPlace;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.dao.DataAccessResourceFailureException;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("CharacterService")
@ResourceLock("GameSettings.REFLECTION")
class CharacterServiceTest {
    private final UUID accountId = UUID.randomUUID();
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharacterSlots slots = mock(CharacterSlots.class);
    private final CharacterSummaries summaries = mock(CharacterSummaries.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final CharacterService service = new CharacterService(
            slots, summaries, new LobbyQueries(EntryQueries.on(executor::add), mock(AggregateWriter.class)), registry);
    private final GameClient client = mock(GameClient.class);
    private final Session session = mock(Session.class);
    private final ClientPort clientPort = mock(ClientPort.class);

    CharacterServiceTest() {
        when(client.getAccountId()).thenReturn(accountId);
        when(client.getAccountName()).thenReturn("alice");
        when(client.getSessionId())
                .thenReturn(SessionKey.builder()
                        .loginOk1(1)
                        .loginOk2(2)
                        .playOk1(3)
                        .playOk2(4)
                        .build());
        when(client.port()).thenReturn(clientPort);
        when(client.session()).thenReturn(session);
    }

    private void runRead() {
        // The list looks for writes in flight on the pass after its request.
        WorldLoopExtension.runInPass(() -> {});
        final List<Runnable> tasks = new ArrayList<>(executor);
        executor.clear();
        tasks.forEach(Runnable::run);
        WorldLoopExtension.runInPass(() -> {});
    }

    private static StoredCharacterSlot slot(CharacterSlotRow row) {
        return StoredCharacterSlot.builder().character(row).paperdoll(List.of()).build();
    }

    private static CharacterSummary summary(int objectId, long lastAccess) {
        return CharacterSummary.builder()
                .objectId(objectId)
                .lastAccess(lastAccess)
                .paperdoll(List.of())
                .build();
    }

    @Nested
    class Leaving {
        private final Player player = mock(Player.class);

        @Test
        void endActivities_shouldLeaveTheBossZoneAndTheOlympiad() {
            final OlympiadManager olympiad = mock(OlympiadManager.class);
            when(olympiad.isRegistered(player)).thenReturn(true);

            try (MockedStatic<OlympiadManager> olympiads = mockStatic(OlympiadManager.class)) {
                olympiads.when(OlympiadManager::getInstance).thenReturn(olympiad);
                service.endActivities(player);
            }

            verify(player).removeFromBossZone();
            verify(olympiad).unRegisterNoble(player);
        }

        @Test
        void endActivities_shouldLetTheCharacterComeBackAtTheExitOfItsDungeon_whenTheRunIsNotKept() {
            final Instance dungeon = mock(Instance.class);
            when(dungeon.getExitLoc()).thenReturn(new Location(10, 20, 30));
            final InstanceManager dungeons = mock(InstanceManager.class);
            when(dungeons.getInstance(7)).thenReturn(dungeon);
            when(player.getInstanceId()).thenReturn(7);

            final Location place = WorldLoopExtension.callInPass(() -> {
                try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.REFLECTION, "kept-after-logout=false");
                        MockedStatic<OlympiadManager> olympiads = mockStatic(OlympiadManager.class);
                        MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class)) {
                    olympiads.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                    instances.when(InstanceManager::getInstance).thenReturn(dungeons);
                    service.endActivities(player);
                }
                return ReturnPlace.take(player);
            });

            assertThat(place).isEqualTo(new Location(10, 20, 30));
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void enteredOfflineMode_shouldTellWhetherTheCharacterStays(boolean stays) {
            final OfflineTraderTable traders = mock(OfflineTraderTable.class);
            when(traders.enteredOfflineMode(player)).thenReturn(stays);

            try (MockedStatic<OfflineTraderTable> offlineTraders = mockStatic(OfflineTraderTable.class)) {
                offlineTraders.when(OfflineTraderTable::getInstance).thenReturn(traders);

                assertThat(service.enteredOfflineMode(player)).isEqualTo(stays);
            }
        }
    }

    @Nested
    class ShowCharacterList {
        @Test
        void showCharacterList_shouldKeepAndShowTheListWithTheMostRecentPreselected() {
            final StoredCharacterSlot older =
                    slot(CharacterSlotRow.builder().id(EntityIds.next()).build());
            final StoredCharacterSlot newer =
                    slot(CharacterSlotRow.builder().id(EntityIds.next()).build());
            final CharacterSummary first = summary(1, 5);
            final CharacterSummary second = summary(2, 9);
            when(slots.findByAccount(accountId)).thenReturn(List.of(older, newer));
            when(summaries.summarize(older)).thenReturn(first);
            when(summaries.summarize(newer)).thenReturn(second);

            WorldLoopExtension.runInPass(() -> service.showCharacterList(client));
            runRead();

            verify(client).setCharSelection(List.of(first, second));
            verify(clientPort)
                    .emit(CharacterListShown.builder()
                            .login("alice")
                            .playOk1(3)
                            .characters(List.of(first, second))
                            .activeSlot(1)
                            .build());
        }

        @Test
        void showCharacterList_shouldReadOffTheLoopAndHoldTheSession_untilTheListIsSet() {
            when(slots.findByAccount(accountId)).thenReturn(List.of());

            WorldLoopExtension.runInPass(() -> service.showCharacterList(client, 0));
            verify(slots, never()).findByAccount(accountId);
            verify(session, never()).release();
            runRead();

            final InOrder order = inOrder(session, client);
            order.verify(session).hold();
            order.verify(client).setCharSelection(List.of());
            order.verify(session).release();
        }

        @Test
        void showCharacterList_shouldCloseWithServerCloseAndRelease_whenTheReadFails() {
            when(slots.findByAccount(accountId)).thenThrow(new DataAccessResourceFailureException("database down"));

            WorldLoopExtension.runInPass(() -> service.showCharacterList(client));
            runRead();

            verify(clientPort).emitAndClose(ServerClosed.INSTANCE);
            verify(client, never()).setCharSelection(any());
            verify(session).release();
        }

        @ParameterizedTest(name = "due {0} min before now -> deleted")
        @ValueSource(longs = {1440, 0})
        void showCharacterList_shouldDeleteAnExpiredCharacterAndLeaveItOut(long minutesBeforeNow) {
            final UUID characterId = EntityIds.next();
            final StoredCharacterSlot expired = slot(CharacterSlotRow.builder()
                    .id(characterId)
                    .deleteAt(ClockBridgeExtension.WALL_START.minus(Duration.ofMinutes(minutesBeforeNow)))
                    .build());
            when(slots.findByAccount(accountId)).thenReturn(List.of(expired));

            try (MockedStatic<GameClient> clients = mockStatic(GameClient.class);
                    MockedStatic<ClanTable> clans = mockStatic(ClanTable.class);
                    MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class)) {
                clans.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));

                WorldLoopExtension.runInPass(() -> service.showCharacterList(client, 0));
                runRead();

                clients.verify(() -> GameClient.deleteCharByObjId(eq(registry.handleOf(characterId)), any()));
            }

            verify(summaries, never()).summarize(expired);
            verify(client).setCharSelection(List.of());
        }

        @Test
        void showCharacterList_shouldKeepAnExpiredCharacter_whenItIsLoaded() {
            final UUID characterId = EntityIds.next();
            final StoredCharacterSlot expired = slot(CharacterSlotRow.builder()
                    .id(characterId)
                    .deleteAt(ClockBridgeExtension.WALL_START.minus(Duration.ofMinutes(1)))
                    .build());
            final CharacterSummary summary = summary(registry.handleOf(characterId), 0);
            when(slots.findByAccount(accountId)).thenReturn(List.of(expired));
            when(summaries.summarize(expired)).thenReturn(summary);

            try (MockedStatic<GameClient> clients = mockStatic(GameClient.class);
                    MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class)) {
                rows.when(() -> OfflineRows.isLoaded(registry.handleOf(characterId)))
                        .thenReturn(true);

                WorldLoopExtension.runInPass(() -> service.showCharacterList(client, 0));
                runRead();

                clients.verify(() -> GameClient.deleteCharByObjId(anyInt(), any()), never());
            }

            verify(client).setCharSelection(List.of(summary));
        }
    }

    @Nested
    class DueMemberOfAClan {
        private final UUID clanId = EntityIds.next();
        private final int characterHandle = registry.handleOf(EntityIds.next());
        private final Clan clan = mock(Clan.class);
        private final ClanMember member = mock(ClanMember.class);
        private final List<Runnable> gone = new ArrayList<>();

        private void showTheList() {
            final StoredCharacterSlot due = slot(CharacterSlotRow.builder()
                    .id(registry.findId(characterHandle).orElseThrow())
                    .clanId(clanId)
                    .deleteAt(ClockBridgeExtension.WALL_START.minus(Duration.ofMinutes(1)))
                    .build());
            when(slots.findByAccount(accountId)).thenReturn(List.of(due));
            when(clan.getClanMember(characterHandle)).thenReturn(member);
            final ClanTable table = mock(ClanTable.class);
            when(table.getClan(registry.handleOf(clanId))).thenReturn(clan);

            try (MockedStatic<GameClient> clients = mockStatic(GameClient.class);
                    MockedStatic<ClanTable> clans = mockStatic(ClanTable.class);
                    MockedStatic<OfflineRows> rows = mockStatic(OfflineRows.class)) {
                clans.when(ClanTable::getInstance).thenReturn(table);
                clients.when(() -> GameClient.deleteCharByObjId(eq(characterHandle), any()))
                        .thenAnswer(invocation -> gone.add(invocation.getArgument(1)));

                WorldLoopExtension.runInPass(() -> service.showCharacterList(client, 0));
                runRead();
            }
        }

        @Test
        void showCharacterList_shouldTakeTheCharacterOutOfItsClan_onlyOnceItsRowsAreGone() {
            showTheList();

            verify(clan, never()).forgetMember(any());

            gone.forEach(Runnable::run);

            verify(clan).forgetMember(member);
        }

        /** The clan names its leader in the database, which would refuse the deletion at every login. */
        @Test
        void showCharacterList_shouldKeepWhoLeadsAClan() {
            when(clan.getLeaderId()).thenReturn(characterHandle);
            final CharacterSummary summary = summary(characterHandle, 0);
            when(summaries.summarize(any())).thenReturn(summary);

            showTheList();

            assertThat(gone).as("deletions").isEmpty();
            verify(client).setCharSelection(List.of(summary));
        }
    }

    @Nested
    class RefreshSlots {
        @Test
        void refreshSlots_shouldKeepTheListWithoutShowingIt() {
            when(slots.findByAccount(accountId)).thenReturn(List.of());

            WorldLoopExtension.runInPass(() -> service.refreshSlots(client));
            runRead();

            verify(client).setCharSelection(List.of());
            verify(clientPort, never()).emit(any());
            assertThat(executor).isEmpty();
        }

        @Test
        void refreshSlots_shouldReadAfterTheWritesOfTheCharacter_whenItsLogoutSaveIsInFlight() {
            final UUID characterId = EntityIds.next();
            final Player player = mock(Player.class);
            when(player.getAccountId()).thenReturn(accountId);
            when(slots.findByAccount(accountId)).thenReturn(List.of());
            final InFlightAggregates inFlight = WorldLoopExtension.callInPass(WorldPartition::inFlightAggregates);
            try {
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.writeBehind()
                            .register(CharacterAggregate.builder()
                                    .id(characterId)
                                    .player(player)
                                    .parts(List.of())
                                    .build());
                    service.refreshSlots(client);
                    // The save of the logout waits for the end of a move, so it starts after the request.
                    inFlight.tryBegin(characterId);
                    // A second save of the logout, queued behind the read, begins once the first one ends.
                    inFlight.whenIdle(characterId, () -> inFlight.tryBegin(characterId));
                });
                WorldLoopExtension.runInPass(() -> inFlight.end(characterId));
                WorldLoopExtension.runInPass(() -> {});
                assertThat(executor)
                        .as("reads started while the character is written")
                        .isEmpty();

                WorldLoopExtension.runInPass(() -> inFlight.end(characterId));
                WorldLoopExtension.runInPass(() -> {});
                runRead();

                verify(client).setCharSelection(List.of());
            } finally {
                WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().unregister(characterId));
            }
        }
    }
}
