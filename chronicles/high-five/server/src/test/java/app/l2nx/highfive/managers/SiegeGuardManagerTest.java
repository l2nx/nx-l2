/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.model.CastleMercenary;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeGuardManagerTest {
    @Nested
    class GetSiegeGuardSpawn {
        @Test
        void getSiegeGuardSpawn_shouldBeReadOnly() {
            final SiegeGuardManager manager = new SiegeGuardManager(mock(Castle.class));
            final Spawn spawn = mock(Spawn.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(
                            () -> manager.getSiegeGuardSpawn().add(spawn)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class SpawnSiegeGuard {
        @Test
        void spawnSiegeGuard_shouldReplaceTheGuards_whenTheyStandAlready() {
            final Castle castle = mock(Castle.class);
            when(castle.getOwnerId()).thenReturn(1);
            final MercTicketManager mercenaries = mock(MercTicketManager.class);
            when(mercenaries.getMaxAllowedMerc(anyInt())).thenReturn(10);
            when(mercenaries.findMercenaries(anyInt()))
                    .thenReturn(List.of(CastleMercenary.builder()
                            .id(EntityIds.next())
                            .castleId(1)
                            .npcId(35_010)
                            .build()));
            final SiegeGuardManager manager = new SiegeGuardManager(castle);
            final Npc guard = mock(Npc.class);

            try (MockedStatic<MercTicketManager> tickets = mockStatic(MercTicketManager.class);
                    MockedConstruction<Spawn> spawns = mockConstruction(
                            Spawn.class,
                            (spawn, _) -> when(spawn.getLastSpawn()).thenReturn(guard))) {
                tickets.when(MercTicketManager::getInstance).thenReturn(mercenaries);
                WorldLoopExtension.runInPass(manager::spawnSiegeGuard);
                WorldLoopExtension.runInPass(manager::spawnSiegeGuard);

                assertThat(spawns.constructed()).hasSize(2);
                assertThat(WorldLoopExtension.callInPass(manager::getSiegeGuardSpawn))
                        .containsExactly(spawns.constructed().getLast());
                verify(guard).deleteMe();
            }
        }
    }

    @Nested
    class UnspawnSiegeGuard {
        @Test
        void unspawnSiegeGuard_shouldKeepAKilledGuardAway() {
            final SiegeGuardManager manager = new SiegeGuardManager(mock(Castle.class));
            final Spawn killed = mock(Spawn.class);
            final Spawn standing = mock(Spawn.class);
            final Npc guard = mock(Npc.class);
            when(standing.getLastSpawn()).thenReturn(guard);
            ReflectionTestUtils.setField(manager, "siegeGuardSpawn", List.of(killed, standing));

            WorldLoopExtension.runInPass(manager::unspawnSiegeGuard);

            verify(killed).stopRespawn();
            verify(standing).stopRespawn();
            verify(guard).deleteMe();
        }
    }
}
