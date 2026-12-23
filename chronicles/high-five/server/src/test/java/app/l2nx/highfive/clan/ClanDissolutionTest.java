/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.SiegeManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRepository;
import app.l2nx.highfive.repository.clan.ClanNoticeRepository;
import app.l2nx.highfive.repository.clan.ClanRankPrivilegeRepository;
import app.l2nx.highfive.repository.clan.ClanRepository;
import app.l2nx.highfive.repository.clan.ClanSkillRepository;
import app.l2nx.highfive.repository.clan.ClanSubPledgeRepository;
import app.l2nx.highfive.repository.clan.ClanWarRepository;
import app.l2nx.highfive.repository.clan.model.ClanRow;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.repository.residence.model.ClanHallState;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanDissolutionTest {
    private static final int CLAN_ID = 268_435_456;
    private static final int OTHER_CLAN_ID = 268_435_460;
    private static final int CASTLE = 3;
    private static final int FORT = 101;
    private static final int HALL = 22;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final ClanRepository clanRepository = mock(ClanRepository.class);
    private final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final CastleManager castles = mock(CastleManager.class);
    private final FortManager forts = mock(FortManager.class);
    private final CHSiegeManager siegableHalls = mock(CHSiegeManager.class);
    private final AirShipManager airShips = mock(AirShipManager.class);
    private final ClanHallAuctionManager auctions = mock(ClanHallAuctionManager.class);
    private final SiegeManager castleSieges = mock(SiegeManager.class);
    private final FortSiegeManager fortSieges = mock(FortSiegeManager.class);
    private final ClanHallStateRepository hallStates = mock(ClanHallStateRepository.class);
    private final ClanHallTable halls = new ClanHallTable(hallStates, mock(ClanHallFunctionRepository.class), template);
    private final ClanTable table = new ClanTable(
            clanRepository,
            mock(ClanNoticeRepository.class),
            mock(ClanRankPrivilegeRepository.class),
            mock(ClanSkillRepository.class),
            mock(ClanSubPledgeRepository.class),
            mock(ClanWarRepository.class),
            mock(CastleStateRepository.class),
            mock(CharacterRepository.class),
            template,
            registry,
            mock(PlayerPersistenceManager.class));

    private final ClanDissolution dissolution =
            new ClanDissolution(clanRepository, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));

    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private Clan clan;
    // Taken before a test destroys the clan: the delete releases its handle and the handle's UUID with it.
    private UUID clanId;

    @BeforeEach
    void bindBridges() {
        bind(ClanTable.class, ClanTable::getInstance, table);
        bind(ClanHallTable.class, ClanHallTable::getInstance, halls);
        bind(CastleManager.class, CastleManager::getInstance, castles);
        bind(FortManager.class, FortManager::getInstance, forts);
        bind(CHSiegeManager.class, CHSiegeManager::getInstance, siegableHalls);
        bind(AirShipManager.class, AirShipManager::getInstance, airShips);
        bind(ClanHallAuctionManager.class, ClanHallAuctionManager::getInstance, auctions);
        bind(SiegeManager.class, SiegeManager::getInstance, castleSieges);
        bind(FortSiegeManager.class, FortSiegeManager::getInstance, fortSieges);
        bind(IdManager.class, IdManager::getInstance, new IdManager(registry));
        bind(ItemManager.class, ItemManager::getInstance, mock(ItemManager.class));
        bind(CharSummonTable.class, CharSummonTable::getInstance, mock(CharSummonTable.class));

        when(clanRepository.findAll()).thenReturn(List.of(storedClan(CLAN_ID), storedClan(OTHER_CLAN_ID)));
        clan = WorldLoopExtension.callInPass(() -> {
            table.load();
            return table.getClan(CLAN_ID);
        });
        clanId = WorldLoopExtension.callInPass(clan::getPersistentId);
    }

    private ClanRow storedClan(int handle) {
        return ClanRow.builder()
                .id(registry.assignId(handle))
                .name("Clan" + handle)
                .leaderCharacterId(EntityIds.next())
                .build();
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private AuctionableHall hallOwnedByClan() {
        final ClanHallData hallData = mock(ClanHallData.class);
        when(hallData.getClanHalls())
                .thenReturn(List.of(ClanHallTemplate.builder()
                        .id(HALL)
                        .name("Moonstone Hall")
                        .description("Auctionable hall")
                        .location("Gludio")
                        .lease(100_000)
                        .grade(1)
                        .build()));
        bind(ClanHallData.class, ClanHallData::getInstance, hallData);
        when(hallStates.findAll())
                .thenReturn(List.of(ClanHallState.builder()
                        .clanHallId(HALL)
                        .ownerClanId(clanId)
                        .paidUntil(ClockBridgeExtension.WALL_START.plus(Duration.ofDays(1)))
                        .paid(true)
                        .build()));
        return WorldLoopExtension.callInPass(() -> {
            halls.load();
            return halls.getAuctionableHallById(HALL);
        });
    }

    private void destroy() {
        final DataAccessStrategy updates = mock(DataAccessStrategy.class);
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
        WorldLoopExtension.runInPass(() -> dissolution.dissolve(clan));
        // The saves and the pieces of the mass work each take a pass.
        for (int pass = 0; pass < 10; pass++) {
            WorldLoopExtension.drain(executor);
            WorldLoopExtension.passAfter(Duration.ZERO);
        }
    }

    @Test
    void dissolve_shouldEndWarsOfOtherClans_whenTheyFoughtTheClan() {
        final Clan other = WorldLoopExtension.callInPass(() -> {
            final Clan fought = table.getClan(OTHER_CLAN_ID);
            fought.setEnemyClan(CLAN_ID);
            fought.setAttackerClan(CLAN_ID);
            return fought;
        });

        try (MockedStatic<ClanWindows> windows = mockStatic(ClanWindows.class)) {
            destroy();
            windows.verify(() -> ClanWindows.tellChanged(other));
        }
        final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
            return List.of(other.isAtWarWith(CLAN_ID), other.isAtWarAttacker(CLAN_ID), other.isAtWar());
        });

        assertThat(actual).containsExactly(false, false, false);
    }

    @Test
    void dissolve_shouldReleaseTheAirshipLicenseOfTheClan() {
        destroy();

        verify(airShips).releaseClan(CLAN_ID);
    }

    @Test
    void dissolve_shouldRemoveCastleOwnerAndTax_whenClanOwnsCastle() {
        final Castle castle = mock(Castle.class);
        WorldLoopExtension.runInPass(() -> clan.setCastleId(CASTLE));
        when(castles.getCastleByOwner(clan)).thenReturn(castle);

        destroy();

        final InOrder order = inOrder(castle, clanRepository);
        order.verify(castle).removeOwner(clan);
        order.verify(clanRepository).deleteById(clanId);
        verify(castle).setTaxPercent(0);
    }

    @Test
    void dissolve_shouldFreeHallForNpcAuction_whenClanOwnsAuctionableHall() {
        final AuctionableHall hall = hallOwnedByClan();

        destroy();
        final List<Object> actual = WorldLoopExtension.callInPass(() -> {
            return List.of(hall.getOwnerId(), hall.isFree());
        });

        assertThat(actual).containsExactly(0, true);
        assertThat(WorldLoopExtension.callInPass(() -> List.of(halls.isFree(HALL), halls.getClanHalls())))
                .containsExactly(true, List.of());
        verify(auctions).initNPC(HALL);
    }

    @Test
    void dissolve_shouldReplaceTheSaleBeforeClanRowIsDeleted_whenClanSellsItsHall() {
        hallOwnedByClan();

        destroy();

        final InOrder order = inOrder(auctions, clanRepository);
        order.verify(auctions).initNPC(HALL);
        order.verify(clanRepository).deleteById(clanId);
    }

    @Test
    void dissolve_shouldFreeTheHallAndStartTheNpcSale_inOneMove() {
        hallOwnedByClan();
        final List<Boolean> moving = new ArrayList<>();
        doAnswer(_ -> moving.add(WorldPartition.writeBehind().isMoving()))
                .when(auctions)
                .initNPC(HALL);

        destroy();

        assertThat(moving).as("the sale begins inside the move").containsExactly(true);
    }

    @Test
    void dissolve_shouldRemoveFortOwner_whenClanOwnsFort() {
        final Fort fort = mock(Fort.class);
        WorldLoopExtension.runInPass(() -> clan.setFortId(FORT));
        when(forts.getFortByOwner(clan)).thenReturn(fort);

        destroy();

        final InOrder order = inOrder(fort, clanRepository);
        order.verify(fort).removeOwner();
        order.verify(clanRepository).deleteById(clanId);
    }

    @Test
    void dissolve_shouldFreeSiegableHall_whenClanOwnsIt() {
        final SiegableHall hall = mock(SiegableHall.class);
        when(hall.getOwnerId()).thenReturn(CLAN_ID);
        when(hall.isSiegableHall()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
        when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

        destroy();

        final InOrder order = inOrder(hall, clanRepository);
        order.verify(hall).free();
        order.verify(clanRepository).deleteById(clanId);
    }

    @Test
    void dissolve_shouldDropOwnerFromCastleSiege_afterCastleIsReleased() {
        final Castle castle = mock(Castle.class);
        final Siege siege = mock(Siege.class);
        WorldLoopExtension.runInPass(() -> clan.setCastleId(CASTLE));
        when(castles.getCastleByOwner(clan)).thenReturn(castle);
        when(castleSieges.getSieges()).thenReturn(List.of(siege));

        destroy();

        final InOrder order = inOrder(castle, siege);
        order.verify(castle).removeOwner(clan);
        order.verify(siege).removeDissolvedClan(CLAN_ID);
    }

    @Test
    void dissolve_shouldRemoveFormerOwnerFromFortSieges_afterFortIsReleased() {
        final Fort fort = mock(Fort.class);
        final FortSiege siege = mock(FortSiege.class);
        WorldLoopExtension.runInPass(() -> clan.setFortId(FORT));
        when(forts.getFortByOwner(clan)).thenReturn(fort);
        when(fortSieges.getSieges()).thenReturn(List.of(siege));

        destroy();

        final InOrder order = inOrder(fort, siege);
        order.verify(fort).removeOwner();
        order.verify(siege).removeAttacker(clan);
    }

    @Test
    void dissolve_shouldRemoveFormerOwnerFromHallSieges_afterHallIsFreed() {
        final SiegableHall hall = mock(SiegableHall.class);
        when(hall.getOwnerId()).thenReturn(CLAN_ID);
        when(hall.isSiegableHall()).thenReturn(true);
        WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
        when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

        destroy();

        final InOrder order = inOrder(hall);
        order.verify(hall).free();
        order.verify(hall).removeAttacker(clan);
    }
}
