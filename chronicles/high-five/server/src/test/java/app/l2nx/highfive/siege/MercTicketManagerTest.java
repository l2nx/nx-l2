/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.siege.repository.CastleMercenary;
import app.l2nx.highfive.siege.repository.CastleMercenaryRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MercTicketManagerTest {
    private static final int GLUDIO = 1;
    private static final int FIRST_TICKET_OF_GLUDIO = 3_960;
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

        @Test
        void saveMercenary_shouldCommitWithTheMoveThatTakesTheTicket() {
            assertThat(linkedWithAPlayer(manager -> manager.saveMercenary(mercenary(35_010, X))))
                    .isTrue();
        }

        @Test
        void deleteMercenary_shouldCommitWithTheMoveThatGivesTheTicketBack() {
            assertThat(linkedWithAPlayer(manager -> manager.deleteMercenary(35_011, X, Y, Z)))
                    .isTrue();
            assertThat(linkedWithAPlayer(manager -> manager.deleteMercenary(35_011, X + 1, Y, Z)))
                    .as("nobody is hired there")
                    .isFalse();
        }

        /** Whether the hired of the castle are saved together with the player whose move changes them. */
        private static boolean linkedWithAPlayer(Consumer<MercTicketManager> change) {
            return WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = new MercTicketManager(
                        mock(CastleMercenaryRepository.class), mock(JdbcAggregateOperations.class));
                manager.saveMercenary(mercenary(35_011, X));
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().join(EntityIds.next());
                    change.accept(manager);
                });
                return WorldPartition.writeBehind()
                        .isLinked(AggregateIds.named(CastleMercenariesAggregate.TYPE, GLUDIO));
            });
        }
    }

    @Nested
    class Load {
        @Test
        void load_shouldDropNoMoreTicketsThanTheCastleLimit() {
            when(repository.findAllInHiringOrder())
                    .thenReturn(List.of(mercenary(35_010, X), mercenary(35_011, X + 500)));
            final Castle castle = mock(Castle.class);
            when(castle.getResidenceId()).thenReturn(GLUDIO);
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastle(anyInt(), anyInt(), anyInt())).thenReturn(castle);

            final CastleData data = mock(CastleData.class);
            when(data.getCastle(GLUDIO))
                    .thenReturn(CastleTemplate.builder().maxMercenaries(1).build());

            try (MockedStatic<CastleManager> castleBridge = mockStatic(CastleManager.class);
                    MockedStatic<CastleData> dataBridge = mockStatic(CastleData.class);
                    MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
                    MockedStatic<World> _ = mockStatic(World.class);
                    MockedConstruction<Item> tickets = mockConstruction(Item.class);
                    MockedStatic<GroundItem> _ = mockStatic(GroundItem.class)) {
                castleBridge.when(CastleManager::getInstance).thenReturn(castles);
                dataBridge.when(CastleData::getInstance).thenReturn(data);
                idBridge.when(IdManager::getInstance).thenReturn(mock(IdManager.class));

                final int actual = WorldLoopExtension.callInPass(() -> {
                    final MercTicketManager manager = manager();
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
        /** Its mercenary fights already: who picks it up now would have both. */
        @Test
        void deleteTickets_shouldSpendTheTicketsAtOnce_whenTheirTurnToGoComesLater() {
            final GroundItem ticket = mock(GroundItem.class);
            when(ticket.getId()).thenReturn(FIRST_TICKET_OF_GLUDIO);

            try (BusyMassWork work = new BusyMassWork()) {
                final List<Boolean> spent = WorldLoopExtension.callInPass(() -> {
                    final MercTicketManager manager = manager();
                    ((Set<GroundItem>) ReflectionTestUtils.getField(manager, "droppedTickets")).add(ticket);
                    final boolean before = manager.isSpent(ticket);
                    manager.deleteTickets(GLUDIO);
                    return List.of(before, manager.isSpent(ticket));
                });
                assertThat(spent).containsExactly(false, true);
                verify(ticket, never()).decayMe();

                work.end();
            }

            verify(ticket).decayMe();
        }

        @Test
        void isSpent_shouldBeFalse_forATicketThatAPlayerHasDropped() {
            final GroundItem ticket = mock(GroundItem.class);
            when(ticket.getId()).thenReturn(FIRST_TICKET_OF_GLUDIO);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                manager.deleteTickets(GLUDIO);
                return manager.isSpent(ticket);
            });

            assertThat(actual).isFalse();
        }

        private final List<GroundItem> lying = new ArrayList<>();

        private GroundItem lying(Item ticket, int x) {
            final int itemId = ticket.getId();
            final GroundItem ground = mock(GroundItem.class);
            when(ground.getId()).thenReturn(itemId);
            when(ground.getX()).thenReturn(x);
            when(ground.getY()).thenReturn(Y);
            when(ground.getZ()).thenReturn(Z);
            lying.add(ground);
            return ground;
        }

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
                    MockedConstruction<Item> _ = mockConstruction(
                            Item.class,
                            (ticket, context) -> when(ticket.getId())
                                    .thenReturn((Integer) context.arguments().getFirst()));
                    MockedStatic<GroundItem> ground = mockStatic(GroundItem.class)) {
                ground.when(() -> GroundItem.lay(any(), any(), anyInt(), anyInt(), anyInt()))
                        .thenAnswer(call -> lying(call.getArgument(0), call.getArgument(2)));
                castleBridge.when(CastleManager::getInstance).thenReturn(castles);
                idBridge.when(IdManager::getInstance).thenReturn(ids);

                final boolean actual = WorldLoopExtension.callInPass(() -> {
                    final MercTicketManager manager = manager();
                    manager.load();
                    manager.deleteTickets(GLUDIO);
                    return manager.isTooCloseToAnotherTicket(X, Y, Z);
                });

                assertThat(actual).isFalse();
                assertThat(lying).hasSize(2);
                lying.forEach(ticket -> verify(ticket).decayMe());
            }
        }
    }
}
