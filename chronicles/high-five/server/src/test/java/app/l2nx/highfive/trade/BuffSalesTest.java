/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BuffSalesTest {
    private final Player player = WorldTestObjects.player(1);

    private List<BuffOffer> offersAfter(Runnable changes) {
        return WorldLoopExtension.callInPass(() -> {
            BuffSales.setOffer(player, 1204, 5_000);
            BuffSales.setOffer(player, 1040, 100);
            changes.run();
            return BuffSales.offersOf(player);
        });
    }

    @Nested
    class SetOffer {
        @Test
        void setOffer_shouldChangeThePriceInItsPlace_whenTheBuffIsOfferedAlready() {
            final List<BuffOffer> actual = offersAfter(() -> BuffSales.setOffer(player, 1204, 7_000));

            assertThat(actual).containsExactly(new BuffOffer(1204, 7_000), new BuffOffer(1040, 100));
        }
    }

    @Nested
    class Withdraw {
        @Test
        void withdraw_shouldTakeTheBuffOffTheList() {
            final List<BuffOffer> actual = offersAfter(() -> BuffSales.withdraw(player, 1204));

            assertThat(actual).containsExactly(new BuffOffer(1040, 100));
        }
    }

    @Nested
    class Close {
        @Test
        void close_shouldKeepTheOffersForTheNextTime() {
            final List<BuffOffer> actual = offersAfter(() -> {
                BuffSales.open(player);
                BuffSales.close(player);
            });

            assertThat(actual).containsExactly(new BuffOffer(1204, 5_000), new BuffOffer(1040, 100));
            assertThat(WorldLoopExtension.callInPass(() -> BuffSales.isOpen(player)))
                    .isFalse();
        }
    }
}
