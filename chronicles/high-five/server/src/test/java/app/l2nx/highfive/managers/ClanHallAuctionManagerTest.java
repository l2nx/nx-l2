/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallAuctionManagerTest {
    private static final int HALL = 22;

    private final ClanHallAuctionRepository repository = mock(ClanHallAuctionRepository.class);

    @Nested
    class GetAuctions {
        @Test
        void getAuctions_shouldReturnACopy_whenAuctionsAreLoadedAfterwards() {
            when(repository.findAllIds()).thenReturn(List.of(HALL));
            when(repository.find(HALL))
                    .thenReturn(Optional.of(
                            ClanHallAuctionRow.builder().clanHallId(HALL).build()));

            try (MockedConstruction<ClanHallAuction> _ = mockConstruction(ClanHallAuction.class)) {
                final List<ClanHallAuction> actual = WorldLoopExtension.callInPass(() -> {
                    final ClanHallAuctionManager manager = new ClanHallAuctionManager(repository);
                    manager.load();
                    final List<ClanHallAuction> auctions = manager.getAuctions();
                    manager.load();
                    return auctions;
                });

                assertThat(actual).hasSize(1);
            }
        }

        @Test
        void getAuctions_shouldBeReadOnly() {
            final ClanHallAuction auction = mock(ClanHallAuction.class);

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() ->
                            new ClanHallAuctionManager(repository).getAuctions().add(auction)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class Load {
        private static final int BIDDER = 7;
        private static final Instant PASSED = ClockBridgeExtension.WALL_START.minusSeconds(60);

        private final ClanHallTable halls = mock(ClanHallTable.class);
        private final ClanTable clans = mock(ClanTable.class);
        private MockedStatic<ClanHallTable> hallTable;
        private MockedStatic<ClanTable> clanTable;
        private MockedStatic<ClanHallData> hallData;

        @BeforeEach
        void storeASaleWhoseEndHasPassed() {
            hallTable = mockStatic(ClanHallTable.class);
            hallTable.when(ClanHallTable::getInstance).thenReturn(halls);
            clanTable = mockStatic(ClanTable.class);
            clanTable.when(ClanTable::getInstance).thenReturn(clans);
            hallData = mockStatic(ClanHallData.class);
            hallData.when(ClanHallData::getInstance).thenReturn(mock(ClanHallData.class));
            when(halls.loaded()).thenReturn(true);
            when(repository.findAllIds()).thenReturn(List.of(HALL));
            when(repository.find(HALL))
                    .thenReturn(Optional.of(ClanHallAuctionRow.builder()
                            .clanHallId(HALL)
                            .startingBid(100)
                            .endDate(PASSED)
                            .build()));
        }

        @AfterEach
        void releaseBridges() {
            hallTable.close();
            clanTable.close();
            hallData.close();
        }

        private ClanHallAuctionManager loaded() {
            return WorldLoopExtension.callInPass(() -> {
                final ClanHallAuctionManager manager = new ClanHallAuctionManager(repository);
                manager.load();
                return manager;
            });
        }

        @Test
        void load_shouldEndTheSaleAtTheStart_whenItsEndHasPassed() {
            final Clan winner = mock(Clan.class);
            when(winner.getLeader()).thenReturn(mock(ClanMember.class));
            when(clans.getClan(BIDDER)).thenReturn(winner);
            when(repository.findBids(HALL))
                    .thenReturn(List.of(ClanHallBid.builder()
                            .clanId(BIDDER)
                            .bid(500)
                            .timeBid(PASSED)
                            .build()));

            final ClanHallAuctionManager actual = loaded();

            verify(halls).setOwner(HALL, winner);
            assertThat(WorldLoopExtension.callInPass(actual::getAuctions)).isEmpty();
        }

        @Test
        void load_shouldExtendTheNpcSale_whenItsEndHasPassedWithoutBids() {
            final ClanHallAuctionManager manager = loaded();

            final long actual =
                    WorldLoopExtension.callInPass(() -> manager.getAuction(HALL).getEndDate());

            assertThat(actual)
                    .isEqualTo(ClockBridgeExtension.WALL_START.toEpochMilli() + ClanHallAuction.AUCTION_LENGTH_MS);
        }
    }
}
