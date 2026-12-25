/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.bypass.npc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.games.LotteryManager;
import app.l2nx.highfive.minigame.LotterySettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.LOTTERY")
class LotoTest {
    private static final int TICKET = 4_442;
    private static final int RUNNING = 7;
    private static final int PRICE = 2_000;

    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final Npc seller = mock(Npc.class, RETURNS_DEEP_STUBS);
    private final LotteryManager lottery = mock(LotteryManager.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ChangedSetting<LotterySettings> price = ChangedSetting.of(GameSettings.LOTTERY);
    private final ChangedSetting<ItemSettings> mostAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void comeToTheSeller() {
        price.to("ticket-price=" + PRICE);
        final MockedStatic<LotteryManager> managers = mockStatic(LotteryManager.class);
        statics.add(managers);
        managers.when(LotteryManager::getInstance).thenReturn(lottery);
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        statics.add(pages);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        when(lottery.getId()).thenReturn(RUNNING);
        when(lottery.isStarted()).thenReturn(true);
        when(lottery.isSellableTickets()).thenReturn(true);
        items.adena();
        items.template(TICKET);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        price.close();
        mostAdena.close();
    }

    private void press(int... values) {
        WorldLoopExtension.runInPass(() -> {
            for (int value : values) {
                Loto.showLotoWindow(player, seller, value);
            }
        });
    }

    private void holdAdena(long count) {
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.adena(), count));
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    @Nested
    class Buying {
        /** Numbers up to 16 are bits of the enchantment, the others bits of the second type. */
        @Test
        void ticket_shouldCarryTheDrawAndTheMarkedNumbers() {
            holdAdena(PRICE);

            press(1, 3, 16, 17, 20, 22);

            assertThat(WorldLoopExtension.<List<Integer>>callInPass(() -> {
                        final Item ticket = player.getInventory().getItemByItemId(TICKET);
                        return List.of(ticket.getCustomType1(), ticket.getEnchantLevel(), ticket.getCustomType2());
                    }))
                    .containsExactly(RUNNING, 0b1000_0000_0000_0101, 0b1001);
            assertThat(count(Inventory.ADENA_ID)).isZero();
            verify(lottery).increasePrize(PRICE);
        }

        @ParameterizedTest(name = "{0} adena, {1} numbers, a draw runs: {2}, tickets are on sale: {3}")
        @CsvSource({"1999, 5, true, true", "2000, 4, true, true", "2000, 5, false, true", "2000, 5, true, false"})
        void ticket_shouldNotBeSold(long adena, int numbers, boolean started, boolean onSale) {
            holdAdena(adena);
            for (int number = 1; number <= numbers; number++) {
                press(number);
            }
            when(lottery.isStarted()).thenReturn(started);
            when(lottery.isSellableTickets()).thenReturn(onSale);

            press(22);

            assertThat(count(TICKET)).isZero();
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(adena);
            verify(lottery, never()).increasePrize(anyLong());
        }
    }

    @Nested
    class Cashing {
        private int ticketOf(int draw) {
            return WorldLoopExtension.<Integer>callInPass(() -> {
                final Item ticket = items.hold(player.getInventory(), items.template(TICKET), 1);
                ticket.setCustomType1(draw);
                return ticket.getObjectId();
            });
        }

        @ParameterizedTest(name = "a prize of {0}")
        @CsvSource({"5000", "0"})
        void ticket_shouldBePaidOnce(long prize) {
            final int ticket = ticketOf(RUNNING - 1);
            when(lottery.checkTicket(any(Item.class))).thenReturn(new long[] {prize > 0 ? 1 : 0, prize});

            press(ticket, ticket);

            assertThat(count(TICKET)).isZero();
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(prize);
        }

        @Test
        void ticket_shouldStay_whenThePrizeDoesNotFit() {
            final int ticket = ticketOf(RUNNING - 1);
            holdAdena(999_999);
            when(lottery.checkTicket(any(Item.class))).thenReturn(new long[] {1, 5_000});

            press(ticket);

            assertThat(count(TICKET)).isEqualTo(1);
            assertThat(count(Inventory.ADENA_ID)).isEqualTo(999_999);
        }

        @Test
        void ticket_shouldWaitForItsDraw() {
            final int ticket = ticketOf(RUNNING);
            when(lottery.checkTicket(any(Item.class))).thenReturn(new long[] {1, 5_000});

            press(ticket);

            assertThat(count(TICKET)).isEqualTo(1);
            assertThat(count(Inventory.ADENA_ID)).isZero();
        }

        @Test
        void ticket_shouldBeNothingButATicket() {
            when(lottery.checkTicket(any(Item.class))).thenReturn(new long[] {1, 5_000});
            final int sword = WorldLoopExtension.<Integer>callInPass(() ->
                    items.hold(player.getInventory(), items.template(1), 1).getObjectId());

            press(sword);

            assertThat(count(1)).isEqualTo(1);
            assertThat(count(Inventory.ADENA_ID)).isZero();
        }
    }
}
