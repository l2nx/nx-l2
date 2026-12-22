/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.character.CharacterAggregate;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.offline.OfflinePlayRepository;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** A character still counted as loaded without a player in the world could not be selected until the next restart. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class FailedRestoreTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final CharacterLoader loader = mock(CharacterLoader.class);
    private final PunishmentManager punishments = mock(PunishmentManager.class);
    private Player player;

    @BeforeEach
    void failToSpawn() {
        new IdManager(registry);
        player = WorldTestObjects.player(registry.handleOf(characterId));
        when(player.getAccountId()).thenReturn(EntityIds.next());
        doThrow(new IllegalStateException("no such place")).when(player).spawnMe(anyInt(), anyInt(), anyInt());
        final CharacterEntity character = mock(CharacterEntity.class);
        when(character.accountId()).thenReturn(EntityIds.next());
        final StoredCharacter stored = mock(StoredCharacter.class);
        when(stored.characterId()).thenReturn(characterId);
        when(stored.character()).thenReturn(character);
        when(loader.read(characterId)).thenReturn(Optional.of(stored));
        when(loader.restore(stored)).thenAnswer(call -> {
            WorldPartition.writeBehind()
                    .register(CharacterAggregate.builder()
                            .id(characterId)
                            .player(player)
                            .parts(List.of())
                            .build());
            PlayTimes.startWith(player, 0, null);
            WorldPartition.loadedCharacters().loaded(characterId, player);
            WorldPartition.loadedCharacters().entered(characterId, player);
            return player;
        });
    }

    @Test
    void restoreOfflineTraders_shouldReleaseATraderThatCouldNotBeSpawned() {
        final OfflineTradeRepository trades = mock(OfflineTradeRepository.class);
        when(trades.findAll())
                .thenReturn(List.of(OfflineTrade.builder()
                        .characterId(characterId)
                        .startedAt(Instant.EPOCH)
                        .storeType(PrivateStoreType.SELL)
                        .build()));

        WorldLoopExtension.runInPass(new OfflineTraderTable(trades, loader, punishments)::restoreOfflineTraders);

        assertReleased();
    }

    @Test
    void restoreOfflinePlayers_shouldReleaseAPlayerThatCouldNotBeSpawned() {
        final OfflinePlayRepository plays = mock(OfflinePlayRepository.class);
        when(plays.findCharacterIds()).thenReturn(List.of(registry.handleOf(characterId)));

        WorldLoopExtension.runInPass(new OfflinePlayTable(plays, loader, punishments)::restoreOfflinePlayers);

        assertReleased();
    }

    private void assertReleased() {
        verify(player).spawnMe(anyInt(), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            assertThat(WorldPartition.loadedCharacters().find(characterId)).isEmpty();
            assertThat(WorldPartition.loadedCharacters().isBusy(characterId)).isFalse();
            assertThat(WorldPartition.writeBehind().find(characterId)).isEmpty();
        });
    }
}
