/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.residence.CastleMercenaryRepository;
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
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MercTicketManagerTest {
    private static final int GLUDIO = 1;
    private static final int X = 1_000;
    private static final int Y = 2_000;
    private static final int Z = -100;

    private final CastleMercenaryRepository repository = mock(CastleMercenaryRepository.class);

    private static CastleMercenary mercenary(int npcId, int x) {
        return CastleMercenary.builder()
                .id(EntityIds.next())
                .castleId(GLUDIO)
                .npcId(npcId)
                .x(x)
                .y(Y)
                .z(Z)
                .build();
    }

    private MercTicketManager manager() {
        return new MercTicketManager(repository, mock(JdbcAggregateOperations.class));
    }

    @Nested
    class Mercenaries {
        @Test
        void findMercenaries_shouldAnswerFromMemory_whenAMercenaryWasHired() {
            final CastleMercenary hired = mercenary(35_010, X);

            final List<CastleMercenary> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                manager.saveMercenary(hired);
                return manager.findMercenaries(GLUDIO);
            });

            assertThat(actual).containsExactly(hired);
            verifyNoInteractions(repository);
        }

        @Test
        void deleteMercenary_shouldRemoveTheMercenaryAtThatSpotOnly() {
            final CastleMercenary kept = mercenary(35_010, X + 500);

            final List<CastleMercenary> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                manager.saveMercenary(mercenary(35_010, X));
                manager.saveMercenary(kept);
                manager.deleteMercenary(35_010, X, Y, Z);
                return manager.findMercenaries(GLUDIO);
            });

            assertThat(actual).containsExactly(kept);
        }
    }

    @Nested
    class Load {
        @Test
        void load_shouldDropNoMoreTicketsThanTheCastleLimit_whenTheLimitWasSetBefore() {
            when(repository.findAllInHiringOrder())
                    .thenReturn(List.of(mercenary(35_010, X), mercenary(35_011, X + 500)));
            final Castle castle = mock(Castle.class);
            when(castle.getResidenceId()).thenReturn(GLUDIO);
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastle(anyInt(), anyInt(), anyInt())).thenReturn(castle);

            try (MockedStatic<CastleManager> castleBridge = mockStatic(CastleManager.class);
                    MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
                    MockedStatic<World> _ = mockStatic(World.class);
                    MockedConstruction<Item> tickets = mockConstruction(Item.class)) {
                castleBridge.when(CastleManager::getInstance).thenReturn(castles);
                idBridge.when(IdManager::getInstance).thenReturn(mock(IdManager.class));

                final int actual = WorldLoopExtension.callInPass(() -> {
                    final MercTicketManager manager = manager();
                    manager.setMaxAllowedMerc(GLUDIO, 1);
                    manager.load();
                    return manager.getMaxAllowedMerc(GLUDIO);
                });

                assertThat(actual).isEqualTo(1);
                assertThat(tickets.constructed()).hasSize(1);
            }
        }
    }

    @Nested
    class DeleteTickets {
        @Test
        void deleteTickets_shouldDecayEveryTicketOfTheCastle_whenSeveralAreDropped() {
            when(repository.findAllInHiringOrder())
                    .thenReturn(List.of(mercenary(35_010, X), mercenary(35_011, X + 500)));
            final Castle castle = mock(Castle.class);
            when(castle.getResidenceId()).thenReturn(GLUDIO);
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastle(anyInt(), anyInt(), anyInt())).thenReturn(castle);
            final IdManager ids = mock(IdManager.class);

            try (MockedStatic<CastleManager> castleBridge = mockStatic(CastleManager.class);
                    MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
                    MockedStatic<World> _ = mockStatic(World.class);
                    MockedConstruction<Item> tickets = mockConstruction(Item.class, (ticket, context) -> {
                        when(ticket.getId())
                                .thenReturn((Integer) context.arguments().get(1));
                        when(ticket.getX()).thenReturn(X + (500 * context.getCount() - 500));
                        when(ticket.getY()).thenReturn(Y);
                        when(ticket.getZ()).thenReturn(Z);
                    })) {
                castleBridge.when(CastleManager::getInstance).thenReturn(castles);
                idBridge.when(IdManager::getInstance).thenReturn(ids);

                final boolean actual = WorldLoopExtension.callInPass(() -> {
                    final MercTicketManager manager = manager();
                    manager.load();
                    manager.deleteTickets(GLUDIO);
                    return manager.isTooCloseToAnotherTicket(X, Y, Z);
                });

                assertThat(actual).isFalse();
                assertThat(tickets.constructed()).hasSize(2);
                tickets.constructed().forEach(ticket -> verify(ticket).decayMe());
            }
        }
    }
}
