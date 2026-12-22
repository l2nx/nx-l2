/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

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
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.communitybbs.Manager.ForumsBBSManager;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHallAggregate;
import app.l2nx.highfive.managers.AirShipManager;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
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
import java.util.stream.Stream;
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
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanTableTest {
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
    private final ClanHallTable halls =
            new ClanHallTable(hallStates, mock(ClanHallFunctionRepository.class), mock(JdbcAggregateOperations.class));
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
            new BackgroundQueries(executor::add, mock(TaskScheduler.class)),
            mock(PlayerPersistenceManager.class));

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
        bind(ForumsBBSManager.class, ForumsBBSManager::getInstance, mock(ForumsBBSManager.class));

        when(clanRepository.findAll()).thenReturn(List.of(storedClan(CLAN_ID), storedClan(OTHER_CLAN_ID)));
        clan = WorldLoopExtension.callInPass(() -> {
            table.load();
            return table.getClan(CLAN_ID);
        });
        clanId = WorldLoopExtension.callInPass(clan::getPersistentId);
    }

    private ClanRow storedClan(int handle) {
        return ClanRow.builder()
                .id(registry.idOf(handle))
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

    @Nested
    class DestroyClan {
        @Test
        void destroyClan_shouldEndWarsOfOtherClans_whenTheyFoughtTheClan() {
            final Clan other = WorldLoopExtension.callInPass(() -> {
                final Clan fought = table.getClan(OTHER_CLAN_ID);
                fought.setEnemyClan(CLAN_ID);
                fought.setAttackerClan(CLAN_ID);
                return fought;
            });

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                table.destroyClan(CLAN_ID);
                return List.of(other.isAtWarWith(CLAN_ID), other.isAtWarAttacker(CLAN_ID), other.isAtWar());
            });

            assertThat(actual).containsExactly(false, false, false);
        }

        @Test
        void destroyClan_shouldReleaseTheAirshipLicenseOfTheClan() {
            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));

            verify(airShips).releaseClan(CLAN_ID);
        }

        @Test
        void destroyClan_shouldRemoveCastleOwnerAndTax_whenClanOwnsCastle() {
            final Castle castle = mock(Castle.class);
            WorldLoopExtension.runInPass(() -> clan.setCastleId(CASTLE));
            when(castles.getCastleByOwner(clan)).thenReturn(castle);

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(castle, clanRepository);
            order.verify(castle).removeOwner(clan);
            order.verify(clanRepository).deleteById(clanId);
            verify(castle).setTaxPercent(0);
        }

        @Test
        void destroyClan_shouldFreeHallForNpcAuction_whenClanOwnsAuctionableHall() {
            final AuctionableHall hall = hallOwnedByClan();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                table.destroyClan(CLAN_ID);
                return List.of(hall.getOwnerId(), hall.isFree());
            });

            assertThat(actual).containsExactly(0, true);
            assertThat(WorldLoopExtension.callInPass(() -> List.of(halls.isFree(HALL), halls.getClanHalls())))
                    .containsExactly(true, List.of());
            verify(auctions).initNPC(HALL);
        }

        @Test
        void destroyClan_shouldReplaceTheSaleBeforeClanRowIsDeleted_whenClanSellsItsHall() {
            hallOwnedByClan();

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(auctions, clanRepository);
            order.verify(auctions).initNPC(HALL);
            order.verify(clanRepository).deleteById(clanId);
        }

        @Test
        void destroyClan_shouldFreeTheHallAndStartTheNpcSale_inOneMove() {
            hallOwnedByClan();
            final UUID saleId = AggregateIds.named(ClanHallAuctionAggregate.TYPE, HALL);
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(saleId);
                        return null;
                    })
                    .when(auctions)
                    .initNPC(HALL);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                table.destroyClan(CLAN_ID);
                return Stream.of(AggregateIds.named(ClanHallAggregate.TYPE, HALL), saleId)
                        .map(WorldPartition.writeBehind()::isLinked)
                        .toList();
            });

            assertThat(actual).as("hall and sale in one move").containsExactly(true, true);
        }

        @Test
        void destroyClan_shouldRemoveFortOwner_whenClanOwnsFort() {
            final Fort fort = mock(Fort.class);
            WorldLoopExtension.runInPass(() -> clan.setFortId(FORT));
            when(forts.getFortByOwner(clan)).thenReturn(fort);

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(fort, clanRepository);
            order.verify(fort).removeOwner();
            order.verify(clanRepository).deleteById(clanId);
        }

        @Test
        void destroyClan_shouldFreeSiegableHall_whenClanOwnsIt() {
            final SiegableHall hall = mock(SiegableHall.class);
            when(hall.getOwnerId()).thenReturn(CLAN_ID);
            when(hall.isSiegableHall()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
            when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(hall, clanRepository);
            order.verify(hall).free();
            order.verify(clanRepository).deleteById(clanId);
        }

        @Test
        void destroyClan_shouldDropOwnerFromCastleSiege_afterCastleIsReleased() {
            final Castle castle = mock(Castle.class);
            final Siege siege = mock(Siege.class);
            WorldLoopExtension.runInPass(() -> clan.setCastleId(CASTLE));
            when(castles.getCastleByOwner(clan)).thenReturn(castle);
            when(castleSieges.getSieges()).thenReturn(List.of(siege));

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(castle, siege);
            order.verify(castle).removeOwner(clan);
            order.verify(siege).removeDissolvedClan(CLAN_ID);
        }

        @Test
        void destroyClan_shouldRemoveFormerOwnerFromFortSieges_afterFortIsReleased() {
            final Fort fort = mock(Fort.class);
            final FortSiege siege = mock(FortSiege.class);
            WorldLoopExtension.runInPass(() -> clan.setFortId(FORT));
            when(forts.getFortByOwner(clan)).thenReturn(fort);
            when(fortSieges.getSieges()).thenReturn(List.of(siege));

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(fort, siege);
            order.verify(fort).removeOwner();
            order.verify(siege).removeAttacker(clan);
        }

        @Test
        void destroyClan_shouldRemoveFormerOwnerFromHallSieges_afterHallIsFreed() {
            final SiegableHall hall = mock(SiegableHall.class);
            when(hall.getOwnerId()).thenReturn(CLAN_ID);
            when(hall.isSiegableHall()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
            when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

            WorldLoopExtension.runInPass(() -> table.destroyClan(CLAN_ID));
            WorldLoopExtension.drain(executor);

            final InOrder order = inOrder(hall);
            order.verify(hall).free();
            order.verify(hall).removeAttacker(clan);
        }
    }

    @Nested
    class CreateClan {
        private static final int CREATOR = 268_435_480;

        private final Player creator = mock(Player.class);
        private final List<Boolean> answers = new ArrayList<>();
        private MockedStatic<World> world;

        @BeforeEach
        void setUpCreator() {
            when(creator.getObjectId()).thenReturn(CREATOR);
            when(creator.getLevel()).thenReturn(10);
            when(creator.getCharacterId()).thenReturn(EntityIds.next());
            when(creator.getName()).thenReturn("Founder");
            when(creator.getPlayerClass()).thenReturn(PlayerClass.KNIGHT);
            when(creator.getRace()).thenReturn(Race.HUMAN);
            when(creator.getAppearance()).thenReturn(mock(PlayerAppearance.class));
            when(template.insert(any(ClanRow.class))).thenAnswer(call -> call.getArgument(0));
            world = mockStatic(World.class);
            world.when(() -> World.getPlayer(CREATOR)).thenReturn(creator);
        }

        @AfterEach
        void closeWorld() {
            world.close();
        }

        @Test
        void createClan_shouldGiveTheClanOnlyOnceItsRowIsStored() {
            final boolean known = WorldLoopExtension.callInPass(() -> {
                table.createClan(creator, "Newcomers", answers::add);
                return table.getClanByName("Newcomers") != null;
            });

            WorldLoopExtension.drain(executor);

            assertThat(known).as("in memory before the row is stored").isFalse();
            assertThat(answers).containsExactly(true);
            final Clan actual = WorldLoopExtension.callInPass(() -> table.getClanByName("Newcomers"));
            verify(creator).setClan(actual);
            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.writeBehind().find(actual.getPersistentId())))
                    .isPresent();
        }

        @Test
        void createClan_shouldRefuseTheName_whileAnotherCreationStoresIt() {
            final Player second = mock(Player.class);
            when(second.getObjectId()).thenReturn(CREATOR + 1);
            when(second.getLevel()).thenReturn(10);

            WorldLoopExtension.runInPass(() -> {
                table.createClan(creator, "Newcomers", answers::add);
                table.createClan(second, "newcomers", answers::add);
            });

            WorldLoopExtension.drain(executor);
            assertThat(answers).containsExactly(false, true);
            verify(template).insert(any(ClanRow.class));
        }

        @Test
        void createClan_shouldDeleteTheRowAgain_whenTheCreatorLeftMeanwhile() {
            WorldLoopExtension.runInPass(() -> table.createClan(creator, "Newcomers", answers::add));
            world.when(() -> World.getPlayer(CREATOR)).thenReturn(null);

            WorldLoopExtension.drain(executor);

            assertThat(answers).containsExactly(false);
            assertThat(WorldLoopExtension.callInPass(() -> table.getClanByName("Newcomers")))
                    .isNull();
            verify(clanRepository).deleteById(any(UUID.class));
        }
    }
}
