/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("io.micrometer.core.instrument.Metrics.globalRegistry")
class DisconnectionTest {
    // A failed save leaves its retries armed on the loop, where they would count into the next test.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static final int HANDLE = 0x10000001;
    private static final Duration FIRST_PAUSE = Duration.ofSeconds(1);

    private final Player player = mock(Player.class);
    private final IdManager ids = mock(IdManager.class);
    private final UUID characterId = EntityIds.next();
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private MockedStatic<IdManager> idManager;

    @BeforeEach
    void bindIds() {
        when(player.getObjectId()).thenReturn(HANDLE);
        when(ids.findId(HANDLE)).thenReturn(Optional.of(characterId));
        idManager = mockStatic(IdManager.class);
        idManager.when(IdManager::getInstance).thenReturn(ids);
        Metrics.addRegistry(meters);
    }

    @AfterEach
    void releaseIds() {
        idManager.close();
        Metrics.removeRegistry(meters);
    }

    private boolean loaded() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.loadedCharacters().find(characterId).isPresent());
    }

    private double saveFailures() {
        return meters.get("l2nx.character.logout.save.failures").counter().count();
    }

    @Nested
    class StoreAndDelete {
        @Test
        void storeAndDelete_shouldWaitForTheValueTransactionInFlight() {
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.inFlightCharacters().tryBegin(characterId);
                Disconnection.of(player).storeAndDelete();
            });
            verify(player, never()).storeMe();

            WorldLoopExtension.runInPass(
                    () -> WorldPartition.inFlightCharacters().end(characterId));

            verify(player).storeMe();
        }

        @Test
        void storeAndDelete_shouldReleaseTheLoadedCharacter_afterTheSave() {
            final boolean released = WorldLoopExtension.callInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                return WorldPartition.loadedCharacters().find(characterId).isEmpty();
            });

            assertThat(released).isTrue();
            verify(player).storeMe();
        }

        @Test
        void storeAndDelete_shouldKeepThePlayerLoadedInTheWorldAndTryAgain_whenTheSaveFails() {
            when(player.isOnline()).thenReturn(true);
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(player)
                    .storeMe();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
            });

            assertThat(loaded()).isTrue();
            assertThat(saveFailures()).isEqualTo(1);
            verify(player, never()).deleteMe();
            verify(player, never()).decayMe();

            WorldLoopExtension.passAfter(FIRST_PAUSE);

            assertThat(loaded()).isFalse();
            verify(player, times(2)).storeMe();
            verify(player).deleteMe();
        }

        @Test
        void storeAndDelete_shouldKeepAPlayerNeverLoadedForASelectionInMemory_whenItsSaveFails() {
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(player)
                    .storeMe();
            WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());

            assertThat(loaded()).isTrue();

            WorldLoopExtension.passAfter(FIRST_PAUSE);

            assertThat(loaded()).isFalse();
            verify(player, times(2)).storeMe();
        }

        @Test
        void storeAndDelete_shouldKeepOneRetryChain_whenThePlayerLogsOutAgainWhileItsSaveIsRetried() {
            doThrow(new IllegalStateException("database down")).when(player).storeMe();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                Disconnection.of(player).storeAndDelete();
            });

            verify(player).storeMe();

            WorldLoopExtension.passAfter(FIRST_PAUSE);

            assertThat(loaded()).isTrue();
            verify(player, times(2)).storeMe();
            assertThat(saveFailures()).isEqualTo(2);
        }

        @Test
        void storeAndDelete_shouldSaveANewlyLoadedPlayer_whenTheSaveOfAnOldPlayerIsStillRetried() {
            final Player reloaded = mock(Player.class);
            when(reloaded.getObjectId()).thenReturn(HANDLE);
            doThrow(new IllegalStateException("database down")).when(player).storeMe();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                WorldPartition.loadedCharacters().loaded(characterId, reloaded);
                Disconnection.of(reloaded).storeAndDelete();
            });

            verify(reloaded).storeMe();
        }

        @Test
        void storeAndDelete_shouldSaveAtOnce_whenTheCharacterWasNeverStored() {
            when(ids.findId(HANDLE)).thenReturn(Optional.empty());

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).storeAndDelete());

            verify(player).storeMe();
        }
    }

    @Nested
    class StoreRetriedOnShutdown {
        @Test
        void storeRetriedOnShutdown_shouldSaveAndReleaseAPlayerWhoseSaveIsRetried_andEndItsRetries() {
            when(player.isOnline()).thenReturn(true);
            doThrow(new IllegalStateException("database down"))
                    .doNothing()
                    .when(player)
                    .storeMe();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                Disconnection.storeRetriedOnShutdown();
            });

            assertThat(loaded()).isFalse();
            verify(player, times(2)).storeMe();
            verify(player).deleteMe();

            WorldLoopExtension.passAfter(FIRST_PAUSE);

            verify(player, times(2)).storeMe();
        }

        @Test
        void storeRetriedOnShutdown_shouldCountTheFailureAndKeepThePlayerLoaded_whenTheSaveFailsAgain() {
            doThrow(new IllegalStateException("database down")).when(player).storeMe();
            WorldLoopExtension.runInPass(() -> {
                WorldPartition.loadedCharacters().loaded(characterId, player);
                Disconnection.of(player).storeAndDelete();
                Disconnection.storeRetriedOnShutdown();
            });

            assertThat(saveFailures()).isEqualTo(2);
            assertThat(loaded()).isTrue();
            verify(player, times(2)).storeMe();
            verify(player, never()).deleteMe();
        }
    }

    @Nested
    class OnDisconnection {
        @Test
        void onDisconnection_shouldSaveThePlayer_onTheWorldLoop() {
            when(player.canLogout()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> Disconnection.of(player).onDisconnection());

            verify(player).storeMe();
        }

        @Test
        void onDisconnection_shouldNotSaveThePlayer_offTheWorldLoop() {
            when(player.canLogout()).thenReturn(true);

            Disconnection.of(player).onDisconnection();

            verify(player, never()).storeMe();
        }
    }
}
