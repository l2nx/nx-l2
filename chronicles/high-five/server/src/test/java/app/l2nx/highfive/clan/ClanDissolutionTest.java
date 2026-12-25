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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.LostExp;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.CharSummonTable;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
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
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.vehicle.AirShipManager;
import app.l2nx.highfive.vitality.Nevit;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CLAN")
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
    private final CrestTable crests = mock(CrestTable.class);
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
        bind(CrestTable.class, CrestTable::getInstance, crests);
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

    /** Every row that is updated is there. */
    private void findRowsToUpdate() {
        final DataAccessStrategy updates = mock(DataAccessStrategy.class);
        when(template.getDataAccessStrategy()).thenReturn(updates);
        when(updates.update(any(), any())).thenReturn(true);
    }

    private void destroy() {
        findRowsToUpdate();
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

    @ParameterizedTest(name = "crests {0} and {1}")
    @CsvSource({"11, 12", "11, 0", "0, 12", "0, 0"})
    void dissolve_shouldDeleteTheCrests_afterTheRowOfTheClan(int crest, int largeCrest) {
        WorldLoopExtension.runInPass(() -> {
            clan.setCrestId(crest);
            clan.setCrestLargeId(largeCrest);
        });

        destroy();

        final InOrder order = inOrder(clanRepository, crests);
        order.verify(clanRepository).deleteById(clanId);
        order.verify(crests, times(crest == 0 ? 0 : 1)).removeCrest(crest);
        order.verify(crests, times(largeCrest == 0 ? 0 : 1)).removeCrest(largeCrest);
        verifyNoMoreInteractions(crests);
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
        WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
        when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

        destroy();

        final InOrder order = inOrder(hall, clanRepository);
        order.verify(hall).free();
        order.verify(clanRepository).deleteById(clanId);
    }

    @Test
    void dissolve_shouldFreeBothHalls_whenTheClanHasBoughtOneAndWonAnother() {
        final AuctionableHall bought = hallOwnedByClan();
        final SiegableHall won = mock(SiegableHall.class);
        when(won.getOwnerId()).thenReturn(CLAN_ID);
        when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL + 1, won));

        destroy();

        assertThat(WorldLoopExtension.callInPass(bought::getOwnerId)).isZero();
        verify(auctions).initNPC(HALL);
        verify(won).free();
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
        WorldLoopExtension.runInPass(() -> clan.setHideoutId(HALL));
        when(siegableHalls.getConquerableHalls()).thenReturn(Map.of(HALL, hall));

        destroy();

        final InOrder order = inOrder(hall);
        order.verify(hall).free();
        order.verify(hall).removeAttacker(clan);
    }

    /** What the leader asks for at a village master. */
    @Nested
    class AtTheWishOfTheLeader {
        private static final int DAYS = 7;

        private final ChangedSetting<ClanSettings> days = ChangedSetting.of(GameSettings.CLAN);
        private final Player leader = WorldTestObjects.player(1);
        private MockedStatic<LostExp> lostExp;

        @BeforeEach
        void setUp() {
            days.to("dissolved-after=" + DAYS + "d", "dissolution-again-after=1d");
            when(leader.isClanLeader()).thenReturn(true);
            when(leader.getClan()).thenReturn(clan);
            findRowsToUpdate();
            lostExp = mockStatic(LostExp.class);
            bridges.add(lostExp);
        }

        @AfterEach
        void restore() {
            days.close();
        }

        private void request() {
            WorldLoopExtension.runInPass(() -> dissolution.request(leader));
        }

        private void takeBack() {
            WorldLoopExtension.runInPass(() -> dissolution.takeBack(leader));
        }

        private void pass(Duration time) {
            WorldLoopExtension.passAfter(time);
            for (int pass = 0; pass < 10; pass++) {
                WorldLoopExtension.drain(executor);
                WorldLoopExtension.passAfter(Duration.ZERO);
            }
        }

        private long dueTime() {
            return WorldLoopExtension.callInPass(clan::getDissolvingExpiryTime);
        }

        @Test
        void request_shouldDissolveTheClan_onlyWhenItsTimeIsOver() {
            request();
            pass(Duration.ofDays(DAYS).minusMinutes(1));
            verify(clanRepository, never()).deleteById(any());

            pass(Duration.ofMinutes(2));

            verify(clanRepository).deleteById(clanId);
        }

        @ParameterizedTest(name = "under the blessing of Nevit: {0}")
        @ValueSource(booleans = {true, false})
        void request_shouldCostTheLeaderADeath_unlessBlessed(boolean blessed) {
            final MockedStatic<Nevit> nevit = mockStatic(Nevit.class);
            bridges.add(nevit);
            nevit.when(() -> Nevit.isBlessed(leader)).thenReturn(blessed);

            request();

            lostExp.verify(() -> LostExp.take(leader, null, false), times(blessed ? 0 : 1));
        }

        static Stream<Arguments> refusals() {
            return Stream.of(
                    refusal(
                            "no leader",
                            MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT,
                            test -> when(test.leader.isClanLeader()).thenReturn(false)),
                    refusal(
                            "in an alliance",
                            MessageKey.YOU_CANNOT_DISPERSE_THE_CLANS_IN_YOUR_ALLIANCE,
                            test -> test.clan().setAllyId(OTHER_CLAN_ID)),
                    refusal(
                            "at war",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_ENGAGED_IN_A_WAR,
                            test -> test.clan().setEnemyClan(OTHER_CLAN_ID)),
                    refusal(
                            "with a castle",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_OWNING_A_CLAN_HALL_OR_CASTLE,
                            test -> test.clan().setCastleId(CASTLE)),
                    refusal(
                            "with a fort",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_OWNING_A_CLAN_HALL_OR_CASTLE,
                            test -> test.clan().setFortId(FORT)),
                    refusal(
                            "with a hall",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_WHILE_OWNING_A_CLAN_HALL_OR_CASTLE,
                            test -> test.clan().setHideoutId(HALL)),
                    refusal(
                            "in the zone of a siege",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_DURING_A_SIEGE_OR_WHILE_PROTECTING_A_CASTLE,
                            test -> when(test.leader.isInsideZone(ZoneId.SIEGE)).thenReturn(true)),
                    refusal(
                            "registered for the siege of a castle",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_DURING_A_SIEGE_OR_WHILE_PROTECTING_A_CASTLE,
                            AtTheWishOfTheLeader::registerForACastle),
                    refusal(
                            "registered for the siege of a fort",
                            MessageKey.YOU_CANNOT_DISSOLVE_A_CLAN_DURING_A_SIEGE_OR_WHILE_PROTECTING_A_CASTLE,
                            AtTheWishOfTheLeader::registerForAFort));
        }

        private static Arguments refusal(String name, MessageKey answer, Consumer<AtTheWishOfTheLeader> state) {
            return Arguments.of(name, answer, state);
        }

        private Clan clan() {
            return clan;
        }

        private void registerForACastle() {
            final Castle castle = mock(Castle.class);
            when(castle.getResidenceId()).thenReturn(CASTLE);
            when(castles.getCastles()).thenReturn(List.of(castle));
            when(castleSieges.checkIsRegistered(clan, CASTLE)).thenReturn(true);
        }

        private void registerForAFort() {
            final Fort fort = mock(Fort.class);
            when(fort.getResidenceId()).thenReturn(FORT);
            when(forts.getForts()).thenReturn(List.of(fort));
            when(fortSieges.checkIsRegistered(clan, FORT)).thenReturn(true);
        }

        @ParameterizedTest(name = "{0}: {1}")
        @MethodSource("refusals")
        void request_shouldBeRefused(String name, MessageKey answer, Consumer<AtTheWishOfTheLeader> state) {
            WorldLoopExtension.runInPass(() -> state.accept(this));

            request();

            verify(leader).tell(answer);
            assertThat(dueTime()).isZero();
            lostExp.verifyNoInteractions();
        }

        @Test
        void request_shouldCostNothingMore_whenItWasMadeAlready() {
            request();
            final long due = dueTime();
            pass(Duration.ofDays(1));

            request();

            verify(leader).tell(MessageKey.YOU_HAVE_ALREADY_REQUESTED_THE_DISSOLUTION_OF_YOUR_CLAN);
            assertThat(dueTime()).isEqualTo(due);
            lostExp.verify(() -> LostExp.take(leader, null, false));
        }

        @Test
        void takeBack_shouldKeepTheClan() {
            request();
            takeBack();

            pass(Duration.ofDays(DAYS + 1));

            verify(clanRepository, never()).deleteById(any());
        }

        /** Counted from the request, not from the day it was taken back. */
        @Test
        void request_shouldBeRefused_forAsLongAsTheSettingSaysAfterThePreviousOne() {
            days.to("dissolved-after=7d", "dissolution-again-after=7d");
            request();
            pass(Duration.ofDays(6));
            takeBack();

            request();
            verify(leader)
                    .tell(
                            MessageKey
                                    .YOU_CANNOT_APPLY_FOR_DISSOLUTION_AGAIN_WITHIN_SEVEN_DAYS_AFTER_A_PREVIOUS_APPLICATION_FOR_DISSOLUTION);
            assertThat(dueTime()).isZero();
            lostExp.verify(() -> LostExp.take(leader, null, false));

            pass(Duration.ofDays(1).plusMinutes(1));
            request();
            assertThat(dueTime()).isPositive();
        }

        /** The timer of the first wish is still there. */
        @Test
        void takeBack_shouldStartTheTimeAnew_whenTheLeaderAsksAgain() {
            request();
            pass(Duration.ofDays(3));
            takeBack();
            request();

            pass(Duration.ofDays(DAYS - 1));
            verify(clanRepository, never()).deleteById(any());

            pass(Duration.ofDays(2));
            verify(clanRepository).deleteById(clanId);
        }

        @Test
        void takeBack_shouldBeRefused_toWhoDoesNotLeadTheClan() {
            request();
            final long due = dueTime();
            when(leader.isClanLeader()).thenReturn(false);

            takeBack();

            verify(leader).tell(MessageKey.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            assertThat(dueTime()).isEqualTo(due);
        }

        /** The server was down when the time ran out. */
        @Test
        void schedule_shouldDissolveAtOnce_whenTheTimeIsLongOver() {
            WorldLoopExtension.runInPass(() -> {
                clan.setDissolvingExpiryTime(ClockBridgeExtension.WALL_START
                        .minus(Duration.ofDays(1))
                        .toEpochMilli());
                dissolution.schedule(clan);
            });

            pass(Duration.ZERO);

            verify(clanRepository).deleteById(clanId);
        }
    }
}
