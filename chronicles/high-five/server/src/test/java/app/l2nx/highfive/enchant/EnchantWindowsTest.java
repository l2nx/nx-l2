/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.partition.WorldLoopExtension;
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
class EnchantWindowsTest {
    private static final int SCROLL = 11;
    private static final int SUPPORT = 12;
    private static final int STONE = 13;
    private static final long PLACED_AT = 5_000;

    private final Player player = WorldTestObjects.player(1);

    private static Item item(int handle) {
        final Item item = mock(Item.class);
        when(item.getObjectId()).thenReturn(handle);
        return item;
    }

    private void fillBoth() {
        EnchantWindows.openWithScroll(player, item(SCROLL));
        EnchantWindows.placeTarget(player, PLACED_AT);
        EnchantWindows.placeSupport(player, item(SUPPORT));
        EnchantWindows.openWithStone(player, item(STONE));
    }

    private List<Boolean> held() {
        return List.of(
                EnchantWindows.holds(player, SCROLL),
                EnchantWindows.holds(player, SUPPORT),
                EnchantWindows.holds(player, STONE));
    }

    @Nested
    class IsEnchanting {
        @Test
        void isEnchanting_shouldBeTrue_onlyWhileTheTargetIsInTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(EnchantWindows.isEnchanting(player)).isFalse();

                EnchantWindows.openWithScroll(player, item(SCROLL));
                assertThat(EnchantWindows.isScrollOpen(player)).isTrue();
                assertThat(EnchantWindows.isEnchanting(player)).isFalse();

                EnchantWindows.placeTarget(player, PLACED_AT);
                assertThat(EnchantWindows.isEnchanting(player)).isTrue();
            });
        }
    }

    @Nested
    class IsTargetPlacedBefore {
        @Test
        void isTargetPlacedBefore_shouldCompareWithTheMomentOfPlacing() {
            WorldLoopExtension.runInPass(() -> {
                EnchantWindows.openWithScroll(player, item(SCROLL));
                assertThat(EnchantWindows.isTargetPlacedBefore(player, PLACED_AT))
                        .isFalse();

                EnchantWindows.placeTarget(player, PLACED_AT);
                assertThat(EnchantWindows.isTargetPlacedBefore(player, PLACED_AT - 1))
                        .isFalse();
                assertThat(EnchantWindows.isTargetPlacedBefore(player, PLACED_AT))
                        .isTrue();
            });
        }
    }

    @Nested
    class Close {
        @Test
        void closeScroll_shouldLeaveTheStoneWindowOpen() {
            WorldLoopExtension.runInPass(() -> {
                fillBoth();

                EnchantWindows.closeScroll(player);

                assertThat(held()).containsExactly(false, false, true);
                assertThat(EnchantWindows.isEnchanting(player)).isFalse();
                assertThat(EnchantWindows.isAnyOpen(player)).isTrue();
            });
        }

        @Test
        void close_shouldLeaveNothingOpen_whenBothWindowsAreClosed() {
            WorldLoopExtension.runInPass(() -> {
                fillBoth();

                EnchantWindows.closeStone(player);
                EnchantWindows.closeScroll(player);

                assertThat(EnchantWindows.isAnyOpen(player)).isFalse();
            });
        }
    }

    @Nested
    class TakeOut {
        @Test
        void takeOut_shouldRemoveTheItemAndCloseAWindowWithoutItsScrollOrStone() {
            WorldLoopExtension.runInPass(() -> {
                fillBoth();

                EnchantWindows.takeOut(player, 99);
                assertThat(held()).containsExactly(true, true, true);
                EnchantWindows.takeOut(player, SUPPORT);
                assertThat(held()).containsExactly(true, false, true);
                EnchantWindows.takeOut(player, SCROLL);
                assertThat(held()).containsExactly(false, false, true);
                EnchantWindows.takeOut(player, STONE);
                assertThat(EnchantWindows.isAnyOpen(player)).isFalse();
            });
        }
    }
}
