/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.PremiumSystemConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.account.AccountPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterPremiumRepository;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.character.model.CharacterPremium;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PremiumManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final CharacterPremiumRepository characterPremiums = mock(CharacterPremiumRepository.class);
    private final PlayerPersistenceManager persistence = mock(PlayerPersistenceManager.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final PremiumManager manager = new PremiumManager(
            mock(AccountPremiumRepository.class),
            characterPremiums,
            mock(CharacterRepository.class),
            mock(JdbcAggregateOperations.class),
            new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
            persistence);

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(BiConsumer<PremiumManager, Player> call) {
            final Player player = mock(Player.class);

            assertThatThrownBy(() -> call.accept(manager, player))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<BiConsumer<PremiumManager, Player>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("startExpireTask", (manager, player) -> manager.startExpireTask(player, 1_000)),
                    Named.of("hasExpireTask", PremiumManager::hasExpireTask));
        }
    }

    @Nested
    class StartExpireTask {
        @Test
        void startExpireTask_shouldEndThePremiumAndLeaveTheManager_whenItRuns() {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(1_000_000);

            WorldLoopExtension.runInPass(() -> manager.startExpireTask(player, 1_000));
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            final boolean actual = WorldLoopExtension.callInPass(() -> manager.hasExpireTask(player));

            assertThat(actual).isFalse();
            verify(player).setPremiumStatus(false);
        }

        @Test
        void startExpireTask_shouldKeepTheNewTask_whenItReplacesAPendingOne() {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(1_000_000);

            WorldLoopExtension.runInPass(() -> {
                manager.startExpireTask(player, 1_000);
                manager.startExpireTask(player, 5_000);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            final boolean actual = WorldLoopExtension.callInPass(() -> manager.hasExpireTask(player));

            assertThat(actual).isTrue();
            verify(player, never()).setPremiumStatus(false);
        }
    }

    @Nested
    class AbsentCharacter {
        private final boolean accountWide = PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM;
        private final IdentityRegistry registry =
                new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
        private final UUID characterId = EntityIds.next();
        private int objectId;

        @BeforeEach
        void storeCharacter() {
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = false;
            new IdManager(registry);
            objectId = registry.handleOf(characterId);
        }

        @AfterEach
        void restoreConfig() {
            PremiumSystemConfig.ACCOUNT_WIDE_PREMIUM = accountWide;
        }

        private Consumer<UUID> absentWrite() {
            @SuppressWarnings("unchecked")
            final ArgumentCaptor<Consumer<UUID>> write = ArgumentCaptor.forClass(Consumer.class);
            verify(persistence).applyToCharacter(eq(objectId), any(), write.capture());
            return write.getValue();
        }

        @Test
        void addPremiumTime_shouldExtendTheStoredEnd_whenThePremiumRuns() {
            final Instant stored = ClockBridgeExtension.WALL_START.plus(Duration.ofDays(10));
            when(characterPremiums.findById(characterId))
                    .thenReturn(Optional.of(new CharacterPremium(characterId, stored)));

            WorldLoopExtension.runInPass(() -> manager.addPremiumTime(objectId, 1, TimeUnit.DAYS, endsAt -> {}));
            absentWrite().accept(characterId);

            verify(characterPremiums).upsert(eq(characterId), any(UUID.class), eq(stored.plus(Duration.ofDays(1))));
        }

        @Test
        void addPremiumTime_shouldWriteTheSameGrant_whenTheAbsentWriteRunsAgain() {
            when(characterPremiums.findById(characterId)).thenReturn(Optional.empty());

            WorldLoopExtension.runInPass(() -> manager.addPremiumTime(objectId, 1, TimeUnit.DAYS, endsAt -> {}));
            final Consumer<UUID> write = absentWrite();
            write.accept(characterId);
            write.accept(characterId);

            final ArgumentCaptor<UUID> grants = ArgumentCaptor.captor();
            verify(characterPremiums, times(2)).upsert(eq(characterId), grants.capture(), any(Instant.class));
            assertThat(grants.getAllValues()).containsOnly(grants.getValue());
        }

        @Test
        void addPremiumTime_shouldStartNow_whenThePremiumEnded() {
            final Instant stored = ClockBridgeExtension.WALL_START.minus(Duration.ofDays(10));
            when(characterPremiums.findById(characterId))
                    .thenReturn(Optional.of(new CharacterPremium(characterId, stored)));
            final Instant now = WorldLoopExtension.callInPass(() -> Instant.ofEpochMilli(ClockBridge.wallMillis()));

            WorldLoopExtension.runInPass(() -> manager.addPremiumTime(objectId, 1, TimeUnit.DAYS, endsAt -> {}));
            absentWrite().accept(characterId);

            verify(characterPremiums).upsert(eq(characterId), any(UUID.class), eq(now.plus(Duration.ofDays(1))));
        }

        @Test
        void findPremiumExpiration_shouldReadOffTheLoop() {
            final Instant stored = ClockBridgeExtension.WALL_START.plus(Duration.ofDays(10));
            when(characterPremiums.findById(characterId))
                    .thenReturn(Optional.of(new CharacterPremium(characterId, stored)));
            final AtomicLong actual = new AtomicLong();

            WorldLoopExtension.runInPass(() -> manager.findPremiumExpiration(objectId, actual::set));
            verifyNoInteractions(characterPremiums);
            WorldLoopExtension.drain(executor);

            assertThat(actual.get()).isEqualTo(stored.toEpochMilli());
        }
    }
}
