/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PrivateStoresTest {
    private final Player player = WorldTestObjects.player(1);

    private boolean sellsBuffsAfter(Runnable change) {
        return WorldLoopExtension.callInPass(() -> {
            PrivateStores.open(player, PrivateStoreType.PACKAGE_SELL);
            BuffSales.open(player);
            change.run();
            return BuffSales.isOpen(player);
        });
    }

    @Nested
    class Open {
        @Test
        void open_shouldEndTheSaleOfBuffs() {
            assertThat(sellsBuffsAfter(() -> PrivateStores.open(player, PrivateStoreType.SELL)))
                    .isFalse();
        }
    }

    @Nested
    class Close {
        @Test
        void close_shouldEndTheSaleOfBuffs() {
            assertThat(sellsBuffsAfter(() -> PrivateStores.close(player))).isFalse();
        }

        // An offline player who crafts has no store and leaves the world by this event too.
        @Test
        void close_shouldTellTheListeners_alsoWithoutAStore() {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class)) {
                    PrivateStores.close(player);

                    events.verify(() -> DomainEvents.publish(new PrivateStoreClosed(player)));
                }
            });
        }

        @Test
        void close_shouldLeaveNoStore() {
            final PrivateStoreType actual = WorldLoopExtension.callInPass(() -> {
                PrivateStores.open(player, PrivateStoreType.BUY);
                PrivateStores.close(player);
                return PrivateStores.kindOf(player);
            });

            assertThat(actual).isEqualTo(PrivateStoreType.NONE);
        }
    }
}
