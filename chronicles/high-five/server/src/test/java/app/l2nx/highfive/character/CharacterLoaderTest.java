/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.Session;
import app.l2nx.engine.core.session.SessionState;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.repository.CharacterParts;
import app.l2nx.highfive.character.repository.OfflinePlaySettingWriter;
import app.l2nx.highfive.character.repository.OfflineTradeItemWriter;
import app.l2nx.highfive.character.repository.StoredCharacterRepository;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.MacroList;
import app.l2nx.highfive.managers.DailyResetManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.LoadedCharacters;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterItemReuseRepository;
import app.l2nx.highfive.repository.character.CharacterMacroRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumItemRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterQuestRepository;
import app.l2nx.highfive.repository.character.CharacterRebirthRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeRepository;
import app.l2nx.highfive.repository.character.CharacterRecipeShopRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterShortcutRepository;
import app.l2nx.highfive.repository.character.CharacterSkillRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.CharacterSubclassRepository;
import app.l2nx.highfive.repository.character.CharacterTeleportBookmarkRepository;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import app.l2nx.highfive.repository.character.CharacterVariableRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlayPartyMemberRepository;
import app.l2nx.highfive.repository.offline.CharacterOfflinePlaySettingRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeItemRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.pet.CharacterSummonRepository;
import app.l2nx.highfive.repository.pet.SummonSkillSaveRepository;
import app.l2nx.highfive.repository.social.CharacterContactRepository;
import app.l2nx.highfive.repository.social.CharacterRelationRepository;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionSystemException;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CharacterLoaderTest {
    // A loading or built character stays in the loop's registry after a test, so each test gets its own loop.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final UUID characterId = EntityIds.next();
    private final UUID accountId = EntityIds.next();
    private final StoredCharacterRepository rows = mock(StoredCharacterRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final CharacterParts parts = mock(CharacterParts.class);
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final CharInfoTable characters = mock(CharInfoTable.class);
    private final CharacterLoader loader = new CharacterLoader(
            rows,
            parts,
            registry,
            characters,
            new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
            mock(PlatformTransactionManager.class),
            new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC));
    private final GameClient client = mock(GameClient.class);
    private final Session session = mock(Session.class);
    private final ClientPort port = mock(ClientPort.class);
    private final StoredCharacter stored = StoredCharacter.builder()
            .characterId(characterId)
            .friends(List.of())
            .blocked(List.of())
            .contacts(Map.of())
            .build();
    private final Player player = mock(Player.class);
    private final CharacterAggregate aggregate = CharacterAggregate.builder()
            .id(characterId)
            .player(player)
            .parts(List.of())
            .build();
    private final List<Player> built = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(client.session()).thenReturn(session);
        when(client.port()).thenReturn(port);
        when(client.getConnectionState()).thenReturn(SessionState.AUTHED);
        when(client.getAccountId()).thenReturn(accountId);
        when(rows.find(characterId)).thenReturn(Optional.of(stored));
        when(parts.aggregate(stored, player)).thenReturn(aggregate);
    }

    private void runExecutor() {
        final List<Runnable> tasks = new ArrayList<>(executor);
        executor.clear();
        tasks.forEach(Runnable::run);
    }

    private boolean loading() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.loadedCharacters().isLoading(characterId));
    }

    private boolean accountLoaded() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.loadedGameAccounts().isLoaded(accountId));
    }

    private void load(Consumer<Player> onBuilt) {
        WorldLoopExtension.runInPass(() -> loader.load(characterId, client, onBuilt));
    }

    @Nested
    class Load {
        @Test
        void load_shouldRegisterTheCharacterAggregate_whenBuilt() {
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(stored)).thenReturn(player);
                load(built::add);

                runExecutor();
                WorldLoopExtension.runInPass(() -> {});

                assertThat(WorldLoopExtension.callInPass(
                                () -> WorldPartition.writeBehind().find(characterId)))
                        .containsSame(aggregate);
            }
        }

        @Test
        void load_shouldMarkTheCharacterLoading_untilTheResult() {
            load(built::add);

            assertThat(loading()).isTrue();
            assertThat(accountLoaded())
                    .as("the account stays pinned while its snapshot is read")
                    .isTrue();
            verify(rows, never()).find(characterId);
            verify(session, never()).release();
        }

        @Test
        void load_shouldBuildRegisterAndReleaseTheSession_whenTheReadAnswers() {
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(stored)).thenReturn(player);
                load(built::add);

                runExecutor();
                WorldLoopExtension.runInPass(() -> {});

                assertThat(built).containsExactly(player);
                assertThat(WorldLoopExtension.callInPass(
                                () -> WorldPartition.loadedCharacters().find(characterId)))
                        .containsSame(player);
                assertThat(loading()).isFalse();
                assertThat(accountLoaded()).isFalse();
                verify(rows).updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());
                verify(session).release();
            }
        }

        @Test
        void load_shouldCloseWithServerCloseAndEndTheLoad_whenTheReadFails() {
            when(rows.find(characterId)).thenThrow(new IllegalStateException("database down"));
            load(built::add);

            runExecutor();
            WorldLoopExtension.runInPass(() -> {});

            verify(port).emitAndClose(ServerClosed.INSTANCE);
            verify(session).release();
            assertThat(built).isEmpty();
            assertThat(loading()).isFalse();
            assertThat(accountLoaded()).isFalse();
        }

        @Test
        void load_shouldDiscardAndMarkOfflineBeforeEndingTheLoad_whenTheSessionClosedFirst() {
            load(built::add);
            when(client.getConnectionState()).thenReturn(SessionState.CLOSING);

            runExecutor();
            WorldLoopExtension.runInPass(() -> {});

            assertThat(built).isEmpty();
            verify(session).release();
            assertThat(loading()).as("a next load waits for the offline mark").isTrue();
            runExecutor();
            WorldLoopExtension.runInPass(() -> {});
            verify(rows).updateOnlineStatus(eq(characterId), eq(OnlineStatus.OFFLINE), any());
            assertThat(loading()).isFalse();
            assertThat(accountLoaded()).isFalse();
        }

        @Test
        void load_shouldCloseAndDiscard_whenTheBuildFails() {
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(stored)).thenThrow(new IllegalStateException("bad row"));
                load(built::add);

                runExecutor();
                WorldLoopExtension.runInPass(() -> {});
                runExecutor();
                WorldLoopExtension.runInPass(() -> {});

                verify(port).emitAndClose(ServerClosed.INSTANCE);
                verify(session).release();
                verify(rows).updateOnlineStatus(eq(characterId), eq(OnlineStatus.OFFLINE), any());
                assertThat(loading()).isFalse();
                assertThat(accountLoaded()).isFalse();
            }
        }

        @Test
        void load_shouldLogThePlayerOutAndEndTheLoad_whenTheSelectionFails() {
            final Disconnection disconnection = mock(Disconnection.class);
            try (MockedStatic<Player> players = mockStatic(Player.class);
                    MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                players.when(() -> Player.load(stored)).thenReturn(player);
                disconnections.when(() -> Disconnection.of(client, player)).thenReturn(disconnection);
                load(selected -> {
                    throw new IllegalStateException("broken listener");
                });

                runExecutor();
                WorldLoopExtension.runInPass(() -> {});

                verify(port).emitAndClose(ServerClosed.INSTANCE);
                verify(disconnection).storeAndDelete();
                verify(session).release();
                assertThat(loading()).isFalse();
                assertThat(accountLoaded()).isFalse();
            }
        }

        @Test
        void load_shouldStartTheRead_afterTheSaveWaitingForTheTransactionInFlight() {
            final List<String> order = new ArrayList<>();
            when(rows.find(characterId)).thenAnswer(invocation -> {
                order.add("read");
                return Optional.of(stored);
            });
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(characterId);
                WorldPartition.inFlightAggregates().whenIdle(characterId, () -> order.add("save"));
                loader.load(characterId, client, built::add);
            });
            assertThat(loading()).isTrue();
            assertThat(executor)
                    .as("no read while the transaction is in flight")
                    .isEmpty();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(characterId));
            runExecutor();

            assertThat(order).containsExactly("save", "read");
        }

        @Test
        void load_shouldStartTheRead_afterTheAccountWriteInFlight() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(accountId);
                loader.load(characterId, client, built::add);
            });
            assertThat(executor)
                    .as("no read while a write of the account's rows is in flight")
                    .isEmpty();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(accountId));
            runExecutor();

            verify(rows).find(characterId);
        }

        @Test
        void load_shouldStartTheRead_afterTheDailyResetOfOfflineCharactersInFlight() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightAggregates().tryBegin(DailyResetManager.OFFLINE_RESET_ID);
                loader.load(characterId, client, built::add);
            });
            assertThat(executor)
                    .as("no read while the daily reset of offline characters' rows is in flight")
                    .isEmpty();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(DailyResetManager.OFFLINE_RESET_ID));
            runExecutor();

            verify(rows).find(characterId);
        }

        @Test
        void load_shouldRunAWaitingSelection_afterTheBuiltPlayerReachedItsSession() {
            final List<String> order = new ArrayList<>();
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(stored)).thenReturn(player);
                load(selected -> order.add("selected"));
                WorldLoopExtension.runInPass(
                        () -> WorldPartition.loadedCharacters().whenLoaded(characterId, () -> order.add("next")));

                runExecutor();
                WorldLoopExtension.runInPass(() -> {});

                assertThat(order).containsExactly("selected", "next");
            }
        }
    }

    @Nested
    class Build {
        @Test
        void build_shouldDropTheRelationsToCharactersMissingFromTheCharacterTable() {
            final UUID kept = EntityIds.next();
            final UUID deleted = EntityIds.next();
            when(characters.getNameById(registry.handleOf(kept))).thenReturn("Kept");
            registry.handleOf(deleted);
            final StoredCharacter read = stored.toBuilder()
                    .friends(List.of(deleted, kept))
                    .blocked(List.of(kept, deleted))
                    .contacts(Map.of(deleted, "Deleted", kept, "Kept"))
                    .build();
            final StoredCharacter existing = stored.toBuilder()
                    .friends(List.of(kept))
                    .blocked(List.of(kept))
                    .contacts(Map.of(kept, "Kept"))
                    .build();
            when(parts.aggregate(existing, player)).thenReturn(aggregate);
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(any())).thenReturn(player);

                WorldLoopExtension.runInPass(() -> loader.build(read));

                players.verify(() -> Player.load(existing));
                verify(parts).aggregate(existing, player);
            }
        }
    }

    @Nested
    class Restore {
        @Test
        void restore_shouldCountAsLoadedAndSettled_untilItIsReleased() {
            when(parts.aggregate(stored, player)).thenReturn(aggregate);
            try (MockedStatic<Player> players = mockStatic(Player.class)) {
                players.when(() -> Player.load(any())).thenReturn(player);

                WorldLoopExtension.runInPass(() -> loader.restore(stored));
            }

            WorldLoopExtension.runInPass(() -> {
                final LoadedCharacters loaded = WorldPartition.loadedCharacters();
                assertThat(loaded.find(characterId)).contains(player);
                assertThat(loaded.isBusy(characterId)).isFalse();
                loaded.release(characterId, player);
                assertThat(loaded.find(characterId)).isEmpty();
            });
        }
    }

    @Nested
    class ReadAndMarkOnline {
        @Test
        void readAndMarkOnline_shouldReadAgain_whenTheSnapshotFailsToSerialize() {
            doThrow(new PessimisticLockingFailureException("concurrent update"))
                    .doNothing()
                    .when(rows)
                    .updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());

            final StoredCharacter actual = loader.readAndMarkOnline(characterId);

            assertThat(actual).isSameAs(stored);
            verify(rows, times(2)).find(characterId);
        }

        @Test
        void readAndMarkOnline_shouldReadAgain_whenTheFailureCarriesTheSerializationState() {
            final List<Integer> attempts = new ArrayList<>();
            doAnswer(invocation -> {
                        attempts.add(attempts.size());
                        if (attempts.size() == 1) {
                            throw new TransactionSystemException(
                                    "untranslated", new SQLException("could not serialize", "40001"));
                        }
                        return null;
                    })
                    .when(rows)
                    .updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());

            assertThat(loader.readAndMarkOnline(characterId)).isSameAs(stored);
            assertThat(attempts).hasSize(2);
        }

        @Test
        void readAndMarkOnline_shouldFail_afterTheLastRetry() {
            final PessimisticLockingFailureException failure =
                    new PessimisticLockingFailureException("concurrent update");
            doThrow(failure).when(rows).updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());

            assertThatThrownBy(() -> loader.readAndMarkOnline(characterId)).isSameAs(failure);
            verify(rows, times(CharacterLoader.READ_RETRIES + 1)).find(characterId);
        }

        @Test
        void readAndMarkOnline_shouldFailAtOnce_whenTheFailureIsNoSerializationFailure() {
            doThrow(new DataIntegrityViolationException("broken row"))
                    .when(rows)
                    .updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());

            assertThatThrownBy(() -> loader.readAndMarkOnline(characterId))
                    .isInstanceOf(DataIntegrityViolationException.class);
            verify(rows).find(characterId);
        }

        @Test
        void load_shouldCloseWithServerClose_whenEveryReadFailsToSerialize() {
            doThrow(new PessimisticLockingFailureException("concurrent update"))
                    .when(rows)
                    .updateOnlineStatus(eq(characterId), eq(OnlineStatus.ONLINE), any());
            load(built::add);

            runExecutor();
            WorldLoopExtension.runInPass(() -> {});

            verify(port).emitAndClose(ServerClosed.INSTANCE);
            verify(session).release();
            assertThat(loading()).isFalse();
        }
    }

    @Nested
    class RegisterCreated {
        private final CharacterParts realParts = new CharacterParts(
                mock(JdbcAggregateOperations.class),
                mock(CharacterRepository.class),
                mock(CharacterSubclassRepository.class),
                mock(CharacterSkillRepository.class),
                mock(CharacterSkillSaveRepository.class),
                List.of(),
                mock(CharacterMacroRepository.class),
                mock(CharacterRecipeRepository.class),
                mock(CharacterRecipeShopRepository.class),
                mock(CharacterTeleportBookmarkRepository.class),
                mock(CharacterQuestRepository.class),
                mock(CharacterVariableRepository.class),
                mock(CharacterContactRepository.class),
                mock(CharacterRelationRepository.class),
                mock(CharacterPremiumItemRepository.class),
                mock(CharacterPremiumRepository.class),
                mock(CharacterRebirthRepository.class),
                mock(CharacterTransmogRepository.class),
                mock(CharacterInstanceTimeRepository.class),
                mock(CharacterSummonRepository.class),
                mock(SummonSkillSaveRepository.class),
                mock(CharacterOfflinePlayPartyMemberRepository.class),
                mock(CharacterOfflinePlaySettingRepository.class),
                mock(OfflinePlaySettingWriter.class),
                mock(CharacterShortcutRepository.class),
                mock(CharacterItemReuseRepository.class),
                mock(OfflineTradeRepository.class),
                mock(OfflineTradeItemRepository.class),
                mock(OfflineTradeItemWriter.class),
                mock(ItemRepository.class),
                registry);
        private final CharacterLoader creating = new CharacterLoader(
                rows,
                realParts,
                registry,
                characters,
                new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
                mock(PlatformTransactionManager.class),
                new ManualGameClock(WorldLoopExtension.WALL_START, ZoneOffset.UTC));

        @Test
        void registerCreated_shouldRegisterTheAggregateOfTheNewCharacter_withEveryPartEmpty() {
            when(player.getCharacterId()).thenReturn(characterId);
            when(player.characterRow())
                    .thenReturn(CharacterEntity.builder().id(characterId).build());
            when(player.getMacros()).thenReturn(new MacroList(player));

            WorldLoopExtension.runInPass(() -> creating.registerCreated(player));

            assertThat(WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind()
                            .find(characterId)
                            .orElseThrow()
                            .parts()))
                    .extracting(part -> part.table())
                    .contains("character_offline_play_settings", "character_shortcuts", "character_item_reuse_saves");
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.loadedCharacters().find(characterId)))
                    .contains(player);
        }
    }
}
