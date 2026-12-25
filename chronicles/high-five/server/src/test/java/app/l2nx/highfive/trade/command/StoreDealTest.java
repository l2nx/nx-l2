/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreRow;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.LongStream;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class StoreDealTest {
    private static final int ARROW_ID = 20_000_061;
    private static final int SWORD_ID = 20_000_060;

    private final HeldItems items = new HeldItems();
    private final EtcItem arrows = items.template(ARROW_ID, "is_stackable", true, "weight", 1);
    private final EtcItem sword = items.template(SWORD_ID, "weight", 10);
    private final EtcItem adena = items.adena();
    private final Player owner = trader("Owner");
    private final Player customer = trader("Customer");
    private final MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    private Player trader(String name) {
        final Player player = items.player(80, 20, 1_000);
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        final AccessLevel level = mock(AccessLevel.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(level.allowTransaction()).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(player.getAccessLevel()).thenReturn(level);
        when(player.getName()).thenReturn(name);
        when(player.isInsideRadius3D(any(), anyInt())).thenReturn(true);
        return player;
    }

    @BeforeEach
    void bothInTheWorld() {
        WorldLoopExtension.runInPass(() -> {
            World.addObject(owner);
            World.addObject(customer);
        });
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> {
            World.removeObject(owner);
            World.removeObject(customer);
        });
        events.close();
        items.close();
        maxAdena.close();
    }

    private Item held(Player player, EtcItem template, long count) {
        return items.hold(player.getInventory(), template, count);
    }

    /** Adena, arrows and swords. */
    private static long[] stock(Player player) {
        return Stream.of(Inventory.ADENA_ID, ARROW_ID, SWORD_ID)
                .mapToLong(template -> player.getInventory().getInventoryItemCount(template, -1))
                .toArray();
    }

    private void sells(Item item, long count, long price) {
        PrivateStores.open(owner, PrivateStoreType.SELL);
        StoreTestObjects.putOnSale(owner, item, count, price);
        StoreLists.shownTo(customer, owner);
    }

    private void asksFor(int template, long count, long price) {
        PrivateStores.open(owner, PrivateStoreType.BUY);
        StoreTestObjects.askFor(owner, template, count, price);
    }

    private void buy(BuyFromStore.Row... rows) {
        new BuyFromStoreHandler().handle(customer, new BuyFromStore(owner.getObjectId(), List.of(rows)));
    }

    private static BuyFromStore.Row purchase(Item item, long count, long price) {
        return new BuyFromStore.Row(item.getObjectId(), count, price);
    }

    private void sell(SellToStore.Row... rows) {
        new SellToStoreHandler().handle(customer, new SellToStore(owner.getObjectId(), List.of(rows)));
    }

    private static SellToStore.Row sale(Item item, long count, long price) {
        return new SellToStore.Row(item.getObjectId(), item.getId(), count, price);
    }

    private void assertRefused() {
        verify(customer.getPort()).emit(ActionCancelled.INSTANCE);
    }

    private void inPass(Runnable body) {
        WorldLoopExtension.runInPass(body);
    }

    @Nested
    class Purchase {
        @Test
        void purchase_shouldMoveTheItemsAndThePrice_andKeepTheRestOnSale() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 100);
                held(customer, adena, 500);
                sells(stack, 100, 3);
                buy(purchase(stack, 60, 3));

                assertThat(stock(customer)).containsExactly(320, 60, 0);
                assertThat(stock(owner)).containsExactly(180, 40, 0);
                assertThat(StoreLists.sellListOf(owner).getRows())
                        .extracting(StoreRow::count)
                        .containsExactly(40L);
            });
        }

        // The audit of game masters goes by who acts.
        @Test
        void purchase_shouldBeAnActOfTheCustomer() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                sells(blade, 1, 0);
                try (MockedStatic<ItemTransfers> transfers = mockStatic(ItemTransfers.class)) {
                    buy(purchase(blade, 1, 0));
                    transfers.verify(() -> ItemTransfers.transfer(any(), any(), same(customer), same(owner)));
                }
            });
        }

        @Test
        void purchase_shouldCloseTheStore_whenNothingIsLeft() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                sells(blade, 1, 0);
                buy(purchase(blade, 1, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 1);
                assertThat(PrivateStores.isOpen(owner)).isFalse();
            });
        }

        @Test
        void purchase_shouldMoveNothing_whenSomebodyWasFaster() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 40);
                held(customer, adena, 500);
                sells(stack, 40, 3);
                buy(purchase(stack, 100, 3));

                assertThat(stock(customer)).containsExactly(500, 0, 0);
            });

            assertRefused();
        }

        @Test
        void purchase_shouldMoveNothing_whenThePriceIsNotTheOneShown() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                held(customer, adena, 500);
                sells(blade, 1, 400);
                buy(purchase(blade, 1, 4));

                assertThat(stock(customer)).containsExactly(500, 0, 0);
            });

            assertRefused();
        }

        @Test
        void purchase_shouldMoveNothing_whenTheSameItemIsNamedTwice() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 10);
                held(customer, adena, 500);
                sells(stack, 10, 3);
                buy(purchase(stack, 10, 3), purchase(stack, 10, 3));

                assertThat(stock(customer)).containsExactly(500, 0, 0);
            });
        }

        @Test
        void purchase_shouldTakeAPackageOnlyAsAWhole() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 10);
                final Item blade = held(owner, sword, 1);
                held(customer, adena, 500);
                sells(stack, 10, 3);
                sells(blade, 1, 100);
                StoreLists.sellListOf(owner).setSoldAsAWhole(true);
                buy(purchase(blade, 1, 100));
                buy(purchase(stack, 9, 3), purchase(blade, 1, 100));
                assertThat(stock(customer)).containsExactly(500, 0, 0);

                buy(purchase(stack, 10, 3), purchase(blade, 1, 100));
                assertThat(stock(customer)).containsExactly(370, 10, 1);
            });
        }

        @Test
        void purchase_shouldTellTheCustomer_whenTheirAdenaIsShort() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                held(customer, adena, 99);
                sells(blade, 1, 100);
                buy(purchase(blade, 1, 100));

                assertThat(stock(customer)).containsExactly(99, 0, 0);
                verify(customer.getPort()).emit(MessageShown.of(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
            });

            assertRefused();
        }

        @Test
        void purchase_shouldTellTheCustomer_whenTheyCannotCarryIt() {
            when(customer.getMaxLoad()).thenReturn(9);
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                sells(blade, 1, 0);
                buy(purchase(blade, 1, 0));

                assertThat(stock(owner)).containsExactly(0, 0, 1);
                verify(customer.getPort()).emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT));
            });
        }

        @Test
        void purchase_shouldNameTheOwner_whenTheyCannotHoldThePrice() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                held(owner, adena, GameSettings.ITEM.get().maxAdena() - 99);
                held(customer, adena, 100);
                sells(blade, 1, 100);
                buy(purchase(blade, 1, 100));

                assertThat(stock(customer)).containsExactly(100, 0, 0);
            });

            verify(customer)
                    .tell(ServerTextShown.builder(ServerText.ADENA_LIMIT_OF_OTHER)
                            .text("Owner")
                            .build());
        }

        @Test
        void purchase_shouldBeIgnored_whileTheOwnerSellsBuffs() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                sells(blade, 1, 0);
                BuffSales.open(owner);
                buy(purchase(blade, 1, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 0);
            });
        }

        @Test
        void purchase_shouldBeIgnored_fromAfar_andAboveTheLimit() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                sells(blade, 1, 0);
                when(customer.isInsideRadius3D(any(), anyInt())).thenReturn(false);
                buy(purchase(blade, 1, 0));
                when(customer.isInsideRadius3D(any(), anyInt())).thenReturn(true);
                when(customer.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION))
                        .thenReturn(false);
                buy(purchase(blade, 1, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 0);
            });
        }
    }

    /** The handle, the count and the price are the same, the item is worth less. */
    @Nested
    class ListFilledAnew {
        @Test
        void purchase_shouldMoveNothing_untilTheCustomerHasSeenTheNewList() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                blade.setEnchantLevel(16);
                held(customer, adena, 500);
                sells(blade, 1, 400);

                blade.setEnchantLevel(0);
                StoreLists.sellListOf(owner).fill(List.of());
                StoreTestObjects.putOnSale(owner, blade, 1, 400);
                buy(purchase(blade, 1, 400));
                assertThat(stock(customer)).containsExactly(500, 0, 0);

                StoreLists.shownTo(customer, owner);
                buy(purchase(blade, 1, 400));
                assertThat(stock(customer)).containsExactly(100, 0, 1);
            });

            assertRefused();
        }

        @Test
        void purchase_shouldMoveNothing_whenTheCustomerHasNeverSeenAList() {
            inPass(() -> {
                final Item blade = held(owner, sword, 1);
                PrivateStores.open(owner, PrivateStoreType.SELL);
                StoreTestObjects.putOnSale(owner, blade, 1, 0);
                buy(purchase(blade, 1, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 0);
            });
        }
    }

    @Nested
    class ItemHeldBackForAWhile {
        @Test
        void purchase_shouldBeRefused_andTheItemStayOnSale() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 10);
                sells(stack, 10, 0);
                EnchantWindows.openWithStone(owner, stack);
                buy(purchase(stack, 10, 0));
                assertThat(stock(customer)).containsExactly(0, 0, 0);
                assertThat(PrivateStores.isOpen(owner)).isTrue();

                EnchantWindows.closeStone(owner);
                buy(purchase(stack, 10, 0));
                assertThat(stock(customer)).containsExactly(0, 10, 0);
            });

            verify(customer)
                    .tell(ServerTextShown.builder(ServerText.STORE_CANNOT_SELL_NOW)
                            .text("Owner")
                            .build());
        }
    }

    /** Nobody who takes an item knows of stores: the list is compared with the inventory. */
    @Nested
    class ItemLostAnotherWay {
        @Test
        void purchase_shouldStillGetTheOtherItem() {
            inPass(() -> {
                final Item lost = held(owner, arrows, 10);
                final Item blade = held(owner, sword, 1);
                sells(lost, 10, 3);
                sells(blade, 1, 0);
                owner.getInventory().destroyItem(ItemProcessType.DESTROY, lost, null, null);
                buy(purchase(blade, 1, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 1);
            });
        }

        @Test
        void purchase_shouldSeeTheSmallerCount_whenAPartIsGone() {
            inPass(() -> {
                final Item stack = held(owner, arrows, 10);
                sells(stack, 10, 0);
                owner.getInventory().destroyItem(ItemProcessType.DESTROY, stack, 4, null, null);
                buy(purchase(stack, 10, 0));

                assertThat(stock(customer)).containsExactly(0, 0, 0);
                assertThat(StoreLists.sellListOf(owner).getRows())
                        .extracting(StoreRow::count)
                        .containsExactly(6L);
            });

            assertRefused();
        }

        @Test
        void store_shouldClose_whenNothingIsLeft() {
            inPass(() -> {
                final Item lost = held(owner, arrows, 10);
                sells(lost, 10, 3);
                owner.getInventory().destroyItem(ItemProcessType.DESTROY, lost, null, null);
                buy(purchase(lost, 10, 3));

                assertThat(PrivateStores.isOpen(owner)).isFalse();
            });

            assertRefused();
        }
    }

    @Nested
    class Sale {
        @Test
        void sale_shouldMoveTheItemsAndThePrice() {
            inPass(() -> {
                held(owner, adena, 500);
                final Item stack = held(customer, arrows, 100);
                asksFor(ARROW_ID, 80, 5);
                sell(sale(stack, 60, 5));

                assertThat(stock(owner)).containsExactly(200, 60, 0);
                assertThat(stock(customer)).containsExactly(300, 40, 0);
                assertThat(StoreLists.buyListOf(owner).getRows())
                        .extracting(StoreRow::count)
                        .containsExactly(20L);
            });
        }

        @Test
        void sale_shouldMoveNothing_whenTheOwnerCannotPayAllOfIt() {
            inPass(() -> {
                held(owner, adena, 299);
                final Item stack = held(customer, arrows, 100);
                asksFor(ARROW_ID, 80, 5);
                sell(sale(stack, 60, 5));

                assertThat(stock(customer)).containsExactly(0, 100, 0);
            });

            verify(customer)
                    .tell(ServerTextShown.builder(ServerText.STORE_OWNER_LACKS_ADENA)
                            .text("Owner")
                            .build());
            assertRefused();
        }

        @Test
        void sale_shouldMoveNothing_whenTheOwnerCannotCarryIt() {
            when(owner.getMaxLoad()).thenReturn(59);
            inPass(() -> {
                final Item stack = held(customer, arrows, 100);
                asksFor(ARROW_ID, 80, 0);
                sell(sale(stack, 60, 0));

                assertThat(stock(customer)).containsExactly(0, 100, 0);
            });

            verify(customer)
                    .tell(ServerTextShown.builder(ServerText.STORE_OWNER_TOO_HEAVY)
                            .text("Owner")
                            .build());
        }

        @Test
        void sale_shouldMoveNothing_whenTheStoreAsksForLess() {
            inPass(() -> {
                final Item stack = held(customer, arrows, 100);
                asksFor(ARROW_ID, 50, 0);
                sell(sale(stack, 60, 0));
                sell(sale(stack, 30, 0), sale(stack, 30, 0));

                assertThat(stock(customer)).containsExactly(0, 100, 0);
            });
        }

        @Test
        void sale_shouldRefuseAForeignItem_andPunishNobody() {
            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                inPass(() -> {
                    held(owner, adena, 500);
                    final Item stack = held(customer, arrows, 100);
                    asksFor(SWORD_ID, 1, 400);
                    sell(new SellToStore.Row(stack.getObjectId(), SWORD_ID, 1, 400));

                    assertThat(stock(customer)).containsExactly(0, 100, 0);
                });
                punishments.verifyNoInteractions();
            }
            assertRefused();
        }
    }

    /** Both directions in any order with rows that fit or do not: nothing is lost or made. */
    @Nested
    class AnyOrder {
        static LongStream seeds() {
            return LongStream.range(0, 200);
        }

        @ParameterizedTest(name = "seed {0}")
        @MethodSource("seeds")
        void deals_shouldKeepEverything(long seed) {
            final Random random = new Random(seed);
            inPass(() -> {
                final List<Item> stock = new ArrayList<>();
                for (Player player : List.of(owner, customer)) {
                    held(player, adena, 200 + random.nextInt(800));
                    stock.add(held(player, arrows, 1 + random.nextInt(50)));
                    stock.add(held(player, sword, 1));
                }
                final long[] all = sum(stock(owner), stock(customer));
                for (int step = 0; step < 10; step++) {
                    final Item item = stock.get(random.nextInt(stock.size()));
                    final long count = 1 + random.nextInt(item.isStackable() ? 30 : 1);
                    final long price = random.nextInt(40);
                    if (random.nextBoolean()) {
                        StoreLists.sellListOf(owner).fill(List.of());
                        PrivateStores.open(owner, PrivateStoreType.SELL);
                        StoreTestObjects.putOnSale(owner, item, count, price);
                        StoreLists.shownTo(customer, owner);
                        buy(purchase(item, 1 + random.nextInt((int) count), price));
                    } else {
                        StoreLists.buyListOf(owner).fill(List.of());
                        PrivateStores.open(owner, PrivateStoreType.BUY);
                        StoreTestObjects.askFor(owner, item.getId(), count, price);
                        sell(sale(item, 1 + random.nextInt((int) count), price));
                    }
                    assertThat(sum(stock(owner), stock(customer))).containsExactly(all);
                }
            });
        }

        private static long[] sum(long[] one, long[] other) {
            return new long[] {one[0] + other[0], one[1] + other[1], one[2] + other[2]};
        }
    }
}
