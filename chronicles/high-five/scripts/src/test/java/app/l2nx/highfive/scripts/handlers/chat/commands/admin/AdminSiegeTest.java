/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class AdminSiegeTest {
    private static final int HALL = 22;
    private static final int BIDDER = 7;
    private static final long BID = 500;

    private final ClanHallTable halls = mock(ClanHallTable.class);
    private final ClanTable clans = mock(ClanTable.class);
    private final ClanHallAuctionRepository repository = mock(ClanHallAuctionRepository.class);
    private final Player admin = mock(Player.class);
    private final Clan newOwner = mock(Clan.class);
    private final Clan bidder = mock(Clan.class);
    private final ItemContainer bidderWarehouse = mock(ItemContainer.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void adminTargetsAMemberOfTheNewOwner() {
        bind(ClanHallTable.class, ClanHallTable::getInstance, halls);
        bind(ClanTable.class, ClanTable::getInstance, clans);
        bind(ClanHallData.class, ClanHallData::getInstance, mock(ClanHallData.class));
        final AuctionableHall hall = mock(AuctionableHall.class);
        when(hall.getId()).thenReturn(HALL);
        when(halls.getClanHallById(HALL)).thenReturn(hall);
        when(halls.getAuctionableHallById(HALL)).thenReturn(hall);
        when(halls.loaded()).thenReturn(true);
        when(bidder.getWarehouse()).thenReturn(bidderWarehouse);
        when(bidderWarehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
        when(bidder.getLeader()).thenReturn(mock(ClanMember.class));
        when(clans.getClan(BIDDER)).thenReturn(bidder);
        final Player target = mock(Player.class);
        when(target.isPlayer()).thenReturn(true);
        when(target.asPlayer()).thenReturn(target);
        when(target.getClan()).thenReturn(newOwner);
        when(admin.getTarget()).thenReturn(target);
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        maxAdena.close();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Nested
    class ClanHallDel {
        @Test
        void clanhalldel_shouldFreeTheHallAndStartTheNpcSale_inOneMove() {
            when(ClanHallData.getInstance().getClanHall(HALL))
                    .thenReturn(ClanHallTemplate.builder()
                            .id(HALL)
                            .auctionStartingBid(1_000L)
                            .build());
            final UUID hallState = UUID.randomUUID();
            doAnswer(_ -> {
                        WorldPartition.writeBehind().join(hallState);
                        return null;
                    })
                    .when(halls)
                    .setFree(HALL);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                new ClanHallAuctionManager(repository);
                new AdminSiege().onCommand("admin_clanhalldel " + HALL, admin);
                return List.of(
                        WorldPartition.writeBehind().isLinked(hallState),
                        WorldPartition.writeBehind().isLinked(AggregateIds.named(ClanHallAuctionAggregate.TYPE, HALL)));
            });

            assertThat(actual).as("hall and sale in one move").containsExactly(true, true);
        }
    }

    @Nested
    class ClanHallSet {
        @Test
        void clanhallset_shouldRefuse_whenTheClanOwnsAHallThatIsNotItsHideout() {
            when(halls.getAbstractHallByOwner(newOwner)).thenReturn(mock(AuctionableHall.class));

            WorldLoopExtension.runInPass(() -> new AdminSiege().onCommand("admin_clanhallset " + HALL, admin));

            verify(halls, never()).setOwner(anyInt(), any());
            verify(admin).sendSysMessage("You have already a Clan Hall!");
        }

        @Test
        void clanhallset_shouldRefundEveryBidInFullAndKeepTheNewOwner_whenTheHallWasOnSale() {
            when(repository.findAllIds()).thenReturn(List.of(HALL));
            when(repository.find(HALL))
                    .thenReturn(Optional.of(ClanHallAuctionRow.builder()
                            .clanHallId(HALL)
                            .startingBid(100)
                            .endDate(ClockBridgeExtension.WALL_START.plus(Duration.ofDays(1)))
                            .build()));
            when(repository.findBids(HALL))
                    .thenReturn(List.of(ClanHallBid.builder()
                            .clanId(BIDDER)
                            .bid(BID)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build()));
            final List<Clan> owners = new ArrayList<>();
            doAnswer(call -> owners.add(call.getArgument(1))).when(halls).setOwner(anyInt(), any());

            final ClanHallAuctionManager auctions = WorldLoopExtension.callInPass(() -> {
                final ClanHallAuctionManager manager = new ClanHallAuctionManager(repository);
                manager.load();
                new AdminSiege().onCommand("admin_clanhallset " + HALL, admin);
                return manager;
            });
            WorldLoopExtension.passAfter(Duration.ofDays(1));

            assertThat(owners).containsExactly(newOwner);
            assertThat(WorldLoopExtension.callInPass(auctions::getAuctions)).isEmpty();
            verify(bidderWarehouse).addItem(ItemProcessType.REFUND, Inventory.ADENA_ID, BID, null, null);
        }
    }

    @Nested
    class SetSiegeTime {
        private final Castle castle = mock(Castle.class);

        @BeforeEach
        void bindTheCastle() {
            final CastleManager castles = mock(CastleManager.class);
            when(castles.getCastle("Giran")).thenReturn(castle);
            bind(CastleManager.class, CastleManager::getInstance, castles);
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(any(), anyString())).thenReturn("%time%");
            bind(HtmCache.class, HtmCache::getInstance, pages);
            bind(SevenSigns.class, SevenSigns::getInstance, mock(SevenSigns.class));
            when(castle.getName()).thenReturn("Giran");
            when(castle.getSiege()).thenReturn(mock(Siege.class));
            setSiege(Instant.parse("2026-12-10T20:00:00Z"));
        }

        private void setSiege(Instant date) {
            final Calendar calendar = ClockBridge.calendar();
            calendar.setTimeInMillis(date.toEpochMilli());
            when(castle.getSiegeDate()).thenReturn(calendar);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"month", "day", "hour", "min", "month next", "day next", "hour next", "min next"})
        void setsiegetime_shouldKeepTheDateAndNameItsUsage_whenTheNumberIsMissingOrAWord(String step) {
            new AdminSiege().onCommand("admin_setsiegetime Giran " + step, admin);

            verify(castle, never()).setSiegeDate(anyLong());
            verify(admin).sendSysMessage("Usage: //setsiegetime <castle> [month|day|hour|min <number>]");
        }

        @ParameterizedTest(name = "{0}, month {1}: {2}")
        @CsvSource({"2026-12-10T20:00:00Z, 1, 2027-01-10T20:00:00Z", "2027-01-10T20:00:00Z, -1, 2026-12-10T20:00:00Z"})
        void setsiegetime_shouldMoveTheDateByTheMonths_acrossANewYear(Instant siege, int months, Instant expected) {
            setSiege(siege);

            new AdminSiege().onCommand("admin_setsiegetime Giran month " + months, admin);

            verify(castle).setSiegeDate(expected.toEpochMilli());
        }

        @ParameterizedTest(name = "month {0}")
        @ValueSource(ints = {-12, 12})
        void setsiegetime_shouldKeepTheDateAndNameTheLimits_whenTheMonthsAreAYearOrMore(int months) {
            new AdminSiege().onCommand("admin_setsiegetime Giran month " + months, admin);

            verify(castle, never()).setSiegeDate(anyLong());
            verify(admin)
                    .sendSysMessage("Unable to change Siege Date - Incorrect month value only -11 to 11 is accepted!");
        }

        @Test
        void page_shouldHaveAButtonForEachDayOfAMonthAndNoOther() throws IOException {
            final String page = Files.readString(Path.of("../datapack/data/html/admin/castlesiegetime.htm"));

            final List<Integer> actual = Pattern.compile("admin_setsiegetime %castleName% day (\\d+)\"")
                    .matcher(page)
                    .results()
                    .map(button -> Integer.valueOf(button.group(1)))
                    .toList();

            assertThat(actual)
                    .containsExactlyElementsOf(
                            IntStream.rangeClosed(1, 31).boxed().toList());
        }
    }
}
