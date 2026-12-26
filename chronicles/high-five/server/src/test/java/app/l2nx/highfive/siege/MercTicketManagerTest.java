/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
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
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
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

        /** The move joins a random aggregate, which stands for the player. */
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

    @Nested
    class TicketsOfACastle {
        private static final List<Integer> NPC_IDS = range(35_010, 35_061);
        private static final int NEPHILIM = 2;

        private final Castle castle = mock(Castle.class);
        private final CastleManager castles = mock(CastleManager.class);
        private final SiegeGuardManager guards = mock(SiegeGuardManager.class);
        private final Siege siege = mock(Siege.class);
        private final List<Integer> laidItemIds = new ArrayList<>();
        private final List<AutoCloseable> bridges = new ArrayList<>();

        static Stream<Arguments> castles() {
            return Stream.of(
                    castle(1, 10, 3960, 3969, 6115, 6124, 6038, 6047, 6175, 6184, 6235, 6244, 6295, 6296),
                    castle(2, 15, 3973, 3982, 6125, 6134, 6051, 6060, 6185, 6194, 6245, 6254, 6297, 6298),
                    castle(3, 10, 3986, 3995, 6135, 6144, 6064, 6073, 6195, 6204, 6255, 6264, 6299, 6300),
                    castle(4, 10, 3999, 4008, 6145, 6154, 6077, 6086, 6205, 6214, 6265, 6274, 6301, 6302),
                    castle(5, 20, 4012, 4021, 6155, 6164, 6090, 6099, 6215, 6224, 6275, 6284, 6303, 6304),
                    castle(6, 20, 5205, 5214, 6165, 6174, 6105, 6114, 6225, 6234, 6285, 6294, 6305, 6306),
                    castle(7, 20, 6779, 6788, 6802, 6811, 6792, 6801, 6812, 6821, 6822, 6831, 6832, 6833),
                    castle(8, 20, 7973, 7982, 7998, 8007, 7988, 7997, 8008, 8017, 8018, 8027, 8028, 8029),
                    castle(9, 20, 7918, 7927, 7941, 7950, 7931, 7940, 7951, 7960, 7961, 7970, 7971, 7972));
        }

        private static Arguments castle(int castleId, int typeLimit, int... firstAndLastItemIds) {
            final List<Integer> itemIds = new ArrayList<>();
            for (int i = 0; i < firstAndLastItemIds.length; i += 2) {
                itemIds.addAll(range(firstAndLastItemIds[i], firstAndLastItemIds[i + 1]));
            }
            return Arguments.of(castleId, typeLimit, itemIds);
        }

        private static List<Integer> range(int first, int last) {
            return IntStream.rangeClosed(first, last).boxed().toList();
        }

        private static int knownTickets(int castleId, List<Integer> itemIds) {
            return castleId == GLUDIO ? itemIds.size() : itemIds.size() - NEPHILIM;
        }

        @BeforeEach
        void bindManagers() {
            when(castle.getSiege()).thenReturn(siege);
            when(siege.getSiegeGuardManager()).thenReturn(guards);
            when(castles.getCastle(any(Player.class))).thenReturn(castle);
            when(castles.getCastle(anyInt(), anyInt(), anyInt())).thenReturn(castle);

            final MockedStatic<CastleManager> castleBridge = mockStatic(CastleManager.class);
            castleBridge.when(CastleManager::getInstance).thenReturn(castles);
            bridges.add(castleBridge);
            final NpcData npcs = mock(NpcData.class);
            final MockedStatic<NpcData> npcBridge = mockStatic(NpcData.class);
            npcBridge.when(NpcData::getInstance).thenReturn(npcs);
            bridges.add(npcBridge);
            final IdManager ids = mock(IdManager.class);
            final MockedStatic<IdManager> idBridge = mockStatic(IdManager.class);
            idBridge.when(IdManager::getInstance).thenReturn(ids);
            bridges.add(idBridge);
            bridges.add(mockStatic(GroundItem.class));
            bridges.add(mockConstruction(
                    Item.class,
                    (_, context) ->
                            laidItemIds.add((Integer) context.arguments().getFirst())));
        }

        @AfterEach
        void releaseManagers() throws Exception {
            for (AutoCloseable bridge : bridges) {
                bridge.close();
            }
        }

        private static GroundItem ticket(int itemId) {
            final GroundItem ticket = mock(GroundItem.class, withSettings().stubOnly());
            when(ticket.getId()).thenReturn(itemId);
            when(ticket.getX()).thenReturn(X);
            when(ticket.getY()).thenReturn(Y);
            when(ticket.getZ()).thenReturn(Z);
            return ticket;
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void getTicketCastleId_shouldBeTheCastleOfTheTicket(int castleId, int typeLimit, List<Integer> itemIds) {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                return itemIds.stream().map(manager::getTicketCastleId).toList();
            });

            final int known = knownTickets(castleId, itemIds);
            assertThat(actual.subList(0, known)).containsOnly(castleId);
            assertThat(actual.subList(known, itemIds.size())).allMatch(id -> id == -1);
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void addTicket_shouldHireTheNpcOfTheTicket(int castleId, int typeLimit, List<Integer> itemIds) {
            final Player lord = mock(Player.class);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                return itemIds.stream()
                        .map(itemId -> manager.addTicket(itemId, lord))
                        .toList();
            });

            assertThat(actual).isEqualTo(NPC_IDS);
            final ArgumentCaptor<Integer> hired = ArgumentCaptor.forClass(Integer.class);
            verify(guards, times(NPC_IDS.size())).hireMerc(eq(0), eq(0), eq(0), eq(0), hired.capture());
            assertThat(hired.getAllValues()).isEqualTo(NPC_IDS);
            assertThat(laidItemIds).isEqualTo(itemIds);
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void isAtTypeLimit_shouldBeTrueOnlyFromTheLimitOfTheCastleOn(
                int castleId, int typeLimit, List<Integer> itemIds) {
            final List<Integer> actual = WorldLoopExtension.callInPass(() -> itemIds.stream()
                    .filter(itemId -> !isAtTypeLimit(itemId, typeLimit - 1) && isAtTypeLimit(itemId, typeLimit))
                    .toList());

            assertThat(actual).isEqualTo(itemIds);
        }

        private boolean isAtTypeLimit(int itemId, int lying) {
            final MercTicketManager manager = manager();
            final Set<GroundItem> dropped = (Set<GroundItem>) ReflectionTestUtils.getField(manager, "droppedTickets");
            IntStream.range(0, lying).forEach(_ -> dropped.add(ticket(itemId)));
            return manager.isAtTypeLimit(itemId);
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void removeTicket_shouldDismissTheNpcOfTheTicket(int castleId, int typeLimit, List<Integer> itemIds) {
            when(castles.getCastleById(castleId)).thenReturn(castle);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                NPC_IDS.forEach(npcId -> manager.saveMercenary(mercenary(npcId, X)));
                return itemIds.stream()
                        .flatMap(itemId -> {
                            final List<Integer> dismissed = new ArrayList<>(hiredNpcs(manager));
                            manager.removeTicket(ticket(itemId));
                            dismissed.removeAll(hiredNpcs(manager));
                            return dismissed.stream();
                        })
                        .toList();
            });

            assertThat(actual).isEqualTo(NPC_IDS.subList(0, knownTickets(castleId, itemIds)));
        }

        private static List<Integer> hiredNpcs(MercTicketManager manager) {
            return manager.findMercenaries(GLUDIO).stream()
                    .map(CastleMercenary::npcId)
                    .toList();
        }

        @ParameterizedTest(name = "castle {0}")
        @MethodSource("castles")
        void load_shouldLayTheTicketOfTheCastleForEachNpc(int castleId, int typeLimit, List<Integer> itemIds) {
            final List<CastleMercenary> hired =
                    NPC_IDS.stream().map(npcId -> mercenary(npcId, X)).toList();
            when(repository.findAllInHiringOrder()).thenReturn(hired);
            when(castle.getResidenceId()).thenReturn(castleId);
            final CastleData data = mock(CastleData.class);
            when(data.getCastle(castleId))
                    .thenReturn(CastleTemplate.builder()
                            .maxMercenaries(NPC_IDS.size())
                            .build());

            try (MockedStatic<CastleData> dataBridge = mockStatic(CastleData.class)) {
                dataBridge.when(CastleData::getInstance).thenReturn(data);
                WorldLoopExtension.callInPass(() -> {
                    manager().load();
                    return null;
                });
            }

            assertThat(laidItemIds).isEqualTo(itemIds);
        }

        @Test
        void addTicket_shouldHireNobody_whenTheItemIsNoTicket() {
            final int noTicket = 57;
            final Player lord = mock(Player.class);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final MercTicketManager manager = manager();
                return List.of(
                        manager.getTicketCastleId(noTicket),
                        manager.isAtTypeLimit(noTicket),
                        manager.addTicket(noTicket, lord));
            });

            assertThat(actual).containsExactly(-1, true, -1);
            assertThat(laidItemIds).isEmpty();
        }
    }
}
