/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.items;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.ExtractableProduct;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.RATES")
class ExtractableItemsTest {
    private static final int BOX = 20_000_100;
    private static final int COIN = 20_000_101;
    private static final int SWORD = 20_000_102;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

    @BeforeEach
    void holdNothingYet() {
        clock.when(ClockBridge::random).thenReturn(random);
        when(player.isPlayer()).thenReturn(true);
        when(player.asPlayer()).thenReturn(player);
        when(player.isInventoryUnder80(false)).thenReturn(true);
        items.template(COIN, "is_stackable", true);
        items.template(SWORD);
    }

    @AfterEach
    void close() {
        clock.close();
        items.close();
        rateSettings.close();
    }

    /** @return whether the box was opened */
    private boolean open(int most, ExtractableProduct... products) {
        final EtcItem template = items.template(BOX, "is_stackable", true, "extractableCountMax", most);
        List.of(products).forEach(template::addCapsuledItem);
        return WorldLoopExtension.callInPass(() -> {
            final Item boxes = items.hold(player.getInventory(), template, 2);
            return new ExtractableItems().onItemUse(player, boxes, false);
        });
    }

    private static ExtractableProduct product(int itemId, long min, long max, double chance) {
        return new ExtractableProduct(itemId, min, max, chance, 0, 0);
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    @Test
    void box_shouldBeTaken_andGiveEveryThingInside() {
        assertThat(open(0, product(COIN, 30, 30, 100), product(SWORD, 2, 2, 100)))
                .isTrue();

        assertThat(List.of(count(BOX), count(COIN), count(SWORD))).containsExactly(1L, 30L, 2L);
    }

    /** A chance of 25 percent is 25,000 of 100,000. */
    @ParameterizedTest(name = "a roll of {0}: {1}")
    @CsvSource({"24999, 1", "25001, 0"})
    void thing_shouldComeOut_byItsChance(int roll, long given) {
        when(random.nextInt(100_000)).thenReturn(roll);

        assertThat(open(0, product(COIN, 1, 1, 25))).isTrue();

        assertThat(count(COIN)).isEqualTo(given);
        assertThat(count(BOX)).isEqualTo(1);
    }

    @Test
    void box_shouldGiveNoMoreThingsThanItsLimit() {
        assertThat(open(1, product(COIN, 5, 5, 100), product(SWORD, 1, 1, 100))).isTrue();

        assertThat(count(COIN)).isEqualTo(5);
        assertThat(count(SWORD)).isZero();
    }

    @Test
    void count_shouldBeRolledBetweenBothLimits_timesTheRate() {
        rateSettings.to("extractable=2");
        when(random.nextLong(anyLong(), anyLong())).thenAnswer(call -> call.<Long>getArgument(1) - 1);

        assertThat(open(0, product(COIN, 10, 20, 100))).isTrue();

        assertThat(count(COIN)).isEqualTo(40);
    }

    @Test
    void everyThing_shouldComeOutEnchanted_whenTheBoxSaysSo() {
        when(random.nextInt(anyInt(), anyInt())).thenAnswer(call -> call.<Integer>getArgument(1) - 1);

        assertThat(open(0, new ExtractableProduct(SWORD, 2, 2, 100, 3, 5))).isTrue();

        assertThat(WorldLoopExtension.<List<Integer>>callInPass(() -> player.getInventory().getItems().stream()
                        .filter(item -> item.getId() == SWORD)
                        .map(Item::getEnchantLevel)
                        .toList()))
                .containsExactly(5, 5);
    }

    @Test
    void box_shouldStay_whenTheBagIsNearlyFull() {
        when(player.isInventoryUnder80(false)).thenReturn(false);

        assertThat(open(0, product(COIN, 1, 1, 100))).isFalse();

        assertThat(count(BOX)).isEqualTo(2);
        assertThat(count(COIN)).isZero();
    }
}
