/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterRowHolder;
import app.l2nx.highfive.character.CreateFailure;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterInstanceTimeRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.CharacterSkillSaveRepository;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.character.model.OnlineStatus;
import app.l2nx.highfive.repository.item.ItemRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerPersistenceManagerTest {
    private static final int OBJECT_ID = 268_435_457;
    private static final UUID CHARACTER_ID = EntityIds.next();

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final CharacterSkillSaveRepository skillSaves = mock(CharacterSkillSaveRepository.class);
    private final CharacterInstanceTimeRepository instanceTimes = mock(CharacterInstanceTimeRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final WorldMail mail = mock(WorldMail.class);
    private final IdManager ids = mock(IdManager.class);
    private final TransactionTemplate transactions = mock(TransactionTemplate.class);
    private final BackgroundQueries queries = mock(BackgroundQueries.class);
    private final IdentityRegistry registry = mock(IdentityRegistry.class);
    private final CharacterRowHolder rowHolder = mock(CharacterRowHolder.class);
    // Replaces the static instance; WorldLoopExtension.LOCK keeps CharacterLoopJdbcTest, which reads it, apart.
    private final CharInfoTable names = new CharInfoTable(characters);

    private final List<Boolean> answers = new ArrayList<>();

    private PlayerPersistenceManager manager;

    @BeforeEach
    void createManager() {
        doAnswer(invocation -> {
                    invocation.<Consumer<TransactionStatus>>getArgument(0).accept(null);
                    return null;
                })
                .when(transactions)
                .executeWithoutResult(any());
        doAnswer(invocation -> invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null))
                .when(transactions)
                .execute(any());
        when(ids.findId(OBJECT_ID)).thenReturn(Optional.of(CHARACTER_ID));
        answerQueriesAtOnce();
        manager = new PlayerPersistenceManager(
                characters,
                skillSaves,
                instanceTimes,
                items,
                mail,
                ids,
                registry,
                transactions,
                queries,
                names,
                List.of(rowHolder));
    }

    private void answerQueriesAtOnce() {
        doAnswer(invocation -> {
                    final Object result;
                    try {
                        result = invocation.<Supplier<?>>getArgument(0).get();
                    } catch (RuntimeException e) {
                        invocation.<Consumer<RuntimeException>>getArgument(3).accept(e);
                        return null;
                    }
                    invocation.<Consumer<Object>>getArgument(2).accept(result);
                    return null;
                })
                .when(queries)
                .run(any(), any(Executor.class), any(), any());
    }

    @Nested
    class DeleteCharacter {
        @Test
        void deleteCharacter_shouldSettleMailThenDeleteRowsThenReleaseHandles() {
            final int itemHandle = OBJECT_ID + 1;
            when(items.deleteByOwner(OBJECT_ID)).thenReturn(List.of(itemHandle));
            settleMail(true);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            final InOrder order = inOrder(mail, items, characters, ids);
            order.verify(mail).onCharacterDeleted(eq(CHARACTER_ID), any());
            order.verify(items).deleteByOwner(OBJECT_ID);
            order.verify(characters).delete(OBJECT_ID);
            order.verify(ids).releaseId(itemHandle);
            order.verify(ids).releaseId(OBJECT_ID);
            assertThat(answers).containsExactly(true);
        }

        @Test
        void deleteCharacter_shouldMakeTheLoadedCharactersForgetTheDeletedOne() {
            final UUID friendId = EntityIds.next();
            final Player friend = mock(Player.class);
            settleMail(true);
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind()
                        .register(CharacterAggregate.builder()
                                .id(friendId)
                                .player(friend)
                                .parts(List.of())
                                .build());
                try {
                    manager.deleteCharacter(OBJECT_ID, answers::add);
                } finally {
                    WorldPartition.writeBehind().unregister(friendId);
                }
            });

            verify(friend).forgetCharacter(OBJECT_ID, CHARACTER_ID);
        }

        @Test
        void deleteCharacter_shouldMakeEveryWorldRowHolderForgetTheDeletedOne() {
            settleMail(true);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(rowHolder).forgetCharacter(OBJECT_ID, CHARACTER_ID);
        }

        @Test
        void deleteCharacter_shouldDeleteTheRowsAsABackgroundQuery_andRefuseASecondDeletionMeanwhile() {
            final List<Runnable> pending = new ArrayList<>();
            doAnswer(invocation -> {
                        final Supplier<?> query = invocation.getArgument(0);
                        final Consumer<Object> onResult = invocation.getArgument(2);
                        pending.add(() -> onResult.accept(query.get()));
                        return null;
                    })
                    .when(queries)
                    .run(any(), any(Executor.class), any(), any());
            settleMail(true);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));
            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(characters, never()).delete(anyInt());
            verify(mail, times(1)).onCharacterDeleted(eq(CHARACTER_ID), any());
            assertThat(answers).isEmpty();

            WorldLoopExtension.runInPass(() -> pending.forEach(Runnable::run));

            verify(characters).delete(OBJECT_ID);
            verify(ids).releaseId(OBJECT_ID);
            assertThat(answers).containsExactly(true);
        }

        @Test
        void deleteCharacter_shouldKeepCharacter_whenMailIsNotSettled() {
            settleMail(false);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(characters, never()).delete(anyInt());
            verify(ids, never()).releaseId(anyInt());
            assertThat(answers).containsExactly(false);
        }

        @Test
        void deleteCharacter_shouldKeepHandles_whenRowDeletionFails() {
            settleMail(true);
            doThrow(new DataIntegrityViolationException("character"))
                    .when(characters)
                    .delete(OBJECT_ID);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(ids, never()).releaseId(anyInt());
            assertThat(answers).containsExactly(false);
        }

        @Test
        void deleteCharacter_shouldSettleMailOnce_whenDeletionIsUnderWay() {
            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));
            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(mail, times(1)).onCharacterDeleted(eq(CHARACTER_ID), any());
            assertThat(answers).isEmpty();
        }

        @Test
        void deleteCharacter_shouldRetry_whenPreviousAttemptWasRefused() {
            settleMail(false);
            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));
            settleMail(true);

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(characters).delete(OBJECT_ID);
            assertThat(answers).containsExactly(false, true);
        }

        @Test
        void deleteCharacter_shouldAnswerFalse_whenCharacterWasNeverStored() {
            when(ids.findId(OBJECT_ID)).thenReturn(Optional.empty());

            WorldLoopExtension.runInPass(() -> manager.deleteCharacter(OBJECT_ID, answers::add));

            verify(mail, never()).onCharacterDeleted(any(), any());
            assertThat(answers).containsExactly(false);
        }

        private void settleMail(boolean settled) {
            doAnswer(invocation -> {
                        invocation.<Consumer<Boolean>>getArgument(1).accept(settled);
                        return null;
                    })
                    .when(mail)
                    .onCharacterDeleted(eq(CHARACTER_ID), any());
        }
    }

    @Nested
    class MarkOnlineStatus {
        private static final Instant LOGOUT = Instant.parse("2026-10-20T10:00:00Z");
        private static final Instant LOGIN = LOGOUT.plusSeconds(1);

        private final List<Runnable> pending = new ArrayList<>();

        @BeforeEach
        void holdQueries() {
            doAnswer(invocation -> {
                        final Supplier<?> query = invocation.getArgument(0);
                        final Consumer<Object> onResult = invocation.getArgument(2);
                        pending.add(() -> onResult.accept(query.get()));
                        return null;
                    })
                    .when(queries)
                    .run(any(), any(Executor.class), any(), any());
        }

        @Test
        void markOnlineStatus_shouldWriteOffTheLoop_afterTheWriteInFlight() {
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().tryBegin(CHARACTER_ID));

            WorldLoopExtension.runInPass(() -> manager.markOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT));
            assertThat(pending).isEmpty();
            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightAggregates().end(CHARACTER_ID));
            WorldLoopExtension.runInPass(() -> pending.remove(0).run());

            verify(characters).updateOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT);
        }

        @Test
        void markOnlineStatus_shouldHoldTheCharacter_untilTheMarkCommitted() {
            WorldLoopExtension.runInPass(() -> {
                manager.markOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT);
                manager.markOnlineStatus(CHARACTER_ID, OnlineStatus.ONLINE, LOGIN);
            });

            assertThat(pending).hasSize(1);
            assertThat(inFlight()).isTrue();

            WorldLoopExtension.runInPass(() -> pending.remove(0).run());
            WorldLoopExtension.runInPass(() -> pending.remove(0).run());

            final InOrder order = inOrder(characters);
            order.verify(characters).updateOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT);
            order.verify(characters).updateOnlineStatus(CHARACTER_ID, OnlineStatus.ONLINE, LOGIN);
            assertThat(inFlight()).isFalse();
        }

        @Test
        void markOnlineStatus_shouldReleaseTheCharacter_whenTheWriteFails() {
            answerQueriesAtOnce();
            doThrow(new DataIntegrityViolationException("characters"))
                    .when(characters)
                    .updateOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT);

            WorldLoopExtension.runInPass(() -> manager.markOnlineStatus(CHARACTER_ID, OnlineStatus.OFFLINE, LOGOUT));

            assertThat(inFlight()).isFalse();
        }

        private boolean inFlight() {
            return WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(CHARACTER_ID));
        }
    }

    @Nested
    class ApplyToCharacter {
        private final TaskScheduler scheduler = mock(TaskScheduler.class);
        // Retries of a failed write, as the scheduler would run them after their pause.
        private final List<Runnable> retries = new ArrayList<>();
        private final List<UUID> written = new ArrayList<>();
        private PlayerPersistenceManager retrying;
        private MockedStatic<IdManager> idBridge;

        @BeforeEach
        void createRetryingManager() {
            idBridge = mockStatic(IdManager.class);
            idBridge.when(IdManager::getInstance).thenReturn(ids);
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                retries.add(call.getArgument(0));
                return null;
            });
            retrying = new PlayerPersistenceManager(
                    characters,
                    skillSaves,
                    instanceTimes,
                    items,
                    mail,
                    ids,
                    registry,
                    transactions,
                    new BackgroundQueries(Runnable::run, scheduler),
                    names,
                    List.of(rowHolder));
        }

        @AfterEach
        void releaseTheCharacter() {
            WorldLoopExtension.runInPass(() -> {
                if (WorldPartition.inFlightAggregates().isInFlight(CHARACTER_ID)) {
                    WorldPartition.inFlightAggregates().end(CHARACTER_ID);
                }
            });
            idBridge.close();
        }

        private void applyFailingOnce(RuntimeException failure) {
            WorldLoopExtension.runInPass(() -> retrying.applyToCharacter(OBJECT_ID, _ -> {}, characterId -> {
                written.add(characterId);
                if (written.size() == 1) {
                    throw failure;
                }
            }));
            WorldLoopExtension.passAfter(Duration.ZERO);
        }

        @Test
        void applyToCharacter_shouldWriteAgainHoldingTheCharacter_untilTheWriteCommits() {
            applyFailingOnce(new DataAccessResourceFailureException("database down"));
            final boolean heldMeanwhile = inFlight();

            retries.removeFirst().run();
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(heldMeanwhile).isTrue();
            assertThat(written).containsExactly(CHARACTER_ID, CHARACTER_ID);
            assertThat(inFlight()).isFalse();
        }

        @Test
        void applyToCharacter_shouldReleaseTheCharacter_whenTheDatabaseRefusesTheWrite() {
            applyFailingOnce(new DataIntegrityViolationException("refused"));

            assertThat(written).containsExactly(CHARACTER_ID);
            assertThat(retries).isEmpty();
            assertThat(inFlight()).isFalse();
        }

        private boolean inFlight() {
            return WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(CHARACTER_ID));
        }
    }

    @Nested
    class InsertCharacter {
        private static final UUID ACCOUNT_ID = EntityIds.next();
        private static final int MAX_PER_ACCOUNT = 7;
        private static final CharacterEntity ROW = CharacterEntity.builder()
                .id(CHARACTER_ID)
                .accountId(ACCOUNT_ID)
                .name("Newbie")
                .build();

        private final List<Optional<CreateFailure>> refusals = new ArrayList<>();

        @Test
        void insertCharacter_shouldInsertAsABackgroundQuery() {
            final List<Runnable> pending = new ArrayList<>();
            doAnswer(invocation -> {
                        final Supplier<?> query = invocation.getArgument(0);
                        final Consumer<Object> onResult = invocation.getArgument(2);
                        pending.add(() -> onResult.accept(query.get()));
                        return null;
                    })
                    .when(queries)
                    .run(any(), any(Executor.class), any(), any());

            WorldLoopExtension.runInPass(() -> manager.insertCharacter(ROW, MAX_PER_ACCOUNT, refusals::add));

            verify(characters, never()).insert(any());
            assertThat(refusals).isEmpty();
            WorldLoopExtension.runInPass(() -> pending.forEach(Runnable::run));
            verify(characters).insert(ROW);
            assertThat(refusals).containsExactly(Optional.empty());
        }

        @Test
        void insertCharacter_shouldRegisterTheName_onceTheInsertCommitted() {
            when(registry.handleOf(CHARACTER_ID)).thenReturn(OBJECT_ID);

            WorldLoopExtension.runInPass(() -> manager.insertCharacter(ROW, MAX_PER_ACCOUNT, refusals::add));

            assertThat(WorldLoopExtension.callInPass(() -> names.getIdByName("Newbie")))
                    .isEqualTo(OBJECT_ID);
        }

        @Test
        void insertCharacter_shouldRegisterNoName_whenTheNameIsTaken() {
            doThrow(new DuplicateKeyException("characters_name_key"))
                    .when(characters)
                    .insert(ROW);

            WorldLoopExtension.runInPass(() -> manager.insertCharacter(ROW, MAX_PER_ACCOUNT, refusals::add));

            assertThat(WorldLoopExtension.callInPass(() -> names.doesCharNameExist("Newbie")))
                    .isFalse();
        }

        @Test
        void insertCharacter_shouldRefuse_whenTheAccountHasTheMostCharacters() {
            when(characters.countByAccount(ACCOUNT_ID)).thenReturn(MAX_PER_ACCOUNT);

            WorldLoopExtension.runInPass(() -> manager.insertCharacter(ROW, MAX_PER_ACCOUNT, refusals::add));

            verify(characters, never()).insert(any());
            assertThat(refusals).containsExactly(Optional.of(CreateFailure.TOO_MANY_CHARACTERS));
        }

        @Test
        void insertCharacter_shouldRefuseTheName_whenItsUniqueKeyIsTaken() {
            doThrow(new DuplicateKeyException("characters_name_key"))
                    .when(characters)
                    .insert(ROW);

            WorldLoopExtension.runInPass(() -> manager.insertCharacter(ROW, MAX_PER_ACCOUNT, refusals::add));

            assertThat(refusals).containsExactly(Optional.of(CreateFailure.NAME_ALREADY_EXISTS));
        }
    }

    @Nested
    class CleanUpAtStart {
        @Test
        void cleanUpAtStart_shouldResetOnlineStatusAndDropExpiredTimes() {
            final Instant now = Instant.parse("2026-10-20T10:00:00Z");

            WorldLoopExtension.runInPass(() -> manager.cleanUpAtStart(now));

            verify(characters).resetOnlineStatus();
            verify(skillSaves).deleteExpiredReuse(now);
            verify(instanceTimes).deleteExpired(now);
        }

        @Test
        void cleanUpAtStart_shouldDeleteTheRowsOfDroppedItems() {
            WorldLoopExtension.runInPass(() -> manager.cleanUpAtStart(Instant.EPOCH));

            verify(items).deleteVoid();
        }
    }
}
