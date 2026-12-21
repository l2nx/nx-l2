/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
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
}
