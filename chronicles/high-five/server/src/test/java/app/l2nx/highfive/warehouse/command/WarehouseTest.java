/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.warehouse.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clan.ClanSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.EnchantItemOptionsData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.RecipeData;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.enchant.view.ScrollEnchantCancelled;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.ClanWarehouse;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerFreight;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerWarehouse;
import app.l2nx.highfive.item.WarehouseSettings;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.util.StatSet;
import app.l2nx.highfive.warehouse.ItemAmount;
import app.l2nx.highfive.warehouse.SortedWarehouses;
import app.l2nx.highfive.warehouse.WarehouseKind;
import app.l2nx.highfive.warehouse.Warehouses;
import app.l2nx.highfive.warehouse.view.DepositShown;
import app.l2nx.highfive.warehouse.view.WithdrawalShown;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.CLAN")
@ResourceLock("GameSettings.ITEM")
@ResourceLock("GameSettings.KARMA")
class WarehouseTest {
    private static final int PLAYER = 268_435_501;
    private static final int ARROW_ID = 20_000_051;
    private static final int SWORD_ID = 20_000_052;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem arrows = template(ARROW_ID, "Arrow", true, 1);
    private final EtcItem sword = template(SWORD_ID, "Sword", false, 10);
    private final EtcItem adena = template(Inventory.ADENA_ID, "Adena", true, 0);
    private final Player player = mock(Player.class);
    private final Clan clan = mock(Clan.class);
    private final Npc keeper = mock(Npc.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final PlayerWarehouse own = new PlayerWarehouse(player);
    private final ClanWarehouse clans = new ClanWarehouse(clan);
    private final PlayerFreight freight = new PlayerFreight(player);
    private final List<ViewEvent> shown = new ArrayList<>();
    private final List<Item> items = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");
    private final ChangedSetting<ClanSettings> clanSettings =
            ChangedSetting.of(GameSettings.CLAN, "members-take-from-warehouse=false");
    private final ChangedSetting<KarmaSettings> karma = ChangedSetting.of(GameSettings.KARMA, "uses-warehouses=true");

    private static EtcItem template(int id, String name, boolean stackable, int weight) {
        return new EtcItem(
                new StatSet(Map.of("item_id", id, "name", name, "is_stackable", stackable, "weight", weight)));
    }

    @BeforeEach
    void aLeaderAtTheKeeper() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        final ItemData data = mock(ItemData.class);
        for (EtcItem template : List.of(arrows, sword, adena)) {
            when(data.getTemplate(template.getId())).thenReturn(template);
        }
        bind(ItemData.class, ItemData::getInstance, data);
        bind(EnchantItemOptionsData.class, EnchantItemOptionsData::getInstance, mock(EnchantItemOptionsData.class));
        final MockedStatic<Talks> talks = mockStatic(Talks.class);
        statics.add(talks);
        talks.when(() -> Talks.npcOf(player)).thenReturn(keeper);

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(player, inventory);
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        final ClientPort port = mock(ClientPort.class);
        final AccessLevel level = mock(AccessLevel.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        doAnswer(call -> shown.add(call.getArgument(0))).when(port).emit(any());
        when(level.allowTransaction()).thenReturn(true);
        when(keeper.isWarehouse()).thenReturn(true);
        when(keeper.canInteract(player)).thenReturn(true);
        when(clan.getLevel()).thenReturn(1);
        when(clan.getWarehouse()).thenReturn(clans);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.getClient()).thenReturn(client);
        when(player.getPort()).thenReturn(port);
        when(player.getAccessLevel()).thenReturn(level);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getWarehouse()).thenReturn(own);
        when(player.getFreight()).thenReturn(freight);
        when(player.getWareHouseLimit()).thenReturn(100);
        when(player.getInventoryLimit()).thenReturn(80);
        when(player.getMaxLoad()).thenReturn(1_000);
        when(player.getClan()).thenReturn(clan);
        when(player.isClanLeader()).thenReturn(true);
        when(player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)).thenReturn(true);
        when(player.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
        when(player.getAdena()).thenAnswer(_ -> inventory.getAdena());
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification accessor, T instance) {
        final MockedStatic<T> mocked = mockStatic(type);
        statics.add(mocked);
        mocked.when(accessor).thenReturn(instance);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(() -> items.forEach(LiveItems::remove));
        statics.forEach(MockedStatic::close);
        maxAdena.close();
        clanSettings.close();
        karma.close();
    }

    private Item held(ItemContainer container, EtcItem template, long count) {
        final Item item = new Item(registry.allocateTransient(), template);
        item.setCount(count);
        LiveItems.add(item);
        items.add(item);
        container.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static List<ItemAmount> amounts(long count, Item... stacks) {
        return Stream.of(stacks)
                .map(item -> new ItemAmount(item.getObjectId(), count))
                .toList();
    }

    private void deposit(long count, Item... stacks) {
        new DepositItemsHandler().handle(player, new DepositItems(amounts(count, stacks)));
    }

    private void withdraw(long count, Item... stacks) {
        new WithdrawItemsHandler().handle(player, new WithdrawItems(amounts(count, stacks)));
    }

    /** Adena, arrows and swords. */
    private static long[] stock(ItemContainer container) {
        return new long[] {
            container.getInventoryItemCount(Inventory.ADENA_ID, -1),
            container.getInventoryItemCount(ARROW_ID, -1),
            container.getInventoryItemCount(SWORD_ID, -1)
        };
    }

    private void inPass(Runnable body) {
        WorldLoopExtension.runInPass(body);
    }

    private void assertTold(MessageKey message) {
        assertThat(shown.getLast()).isEqualTo(MessageShown.of(message));
    }

    @ParameterizedTest(name = "{0} more: {1}")
    @CsvSource({"2, true", "3, false"})
    @ResourceLock("GameSettings.WAREHOUSE")
    void validateCapacity_shouldEndAtTheSlotsOfAClan(int more, boolean expected) {
        try (ChangedSetting<WarehouseSettings> _ = ChangedSetting.of(GameSettings.WAREHOUSE, "slots.clan=2")) {
            assertThat(WorldLoopExtension.<Boolean>callInPass(() -> new ClanWarehouse(clan).validateCapacity(more)))
                    .isEqualTo(expected);
        }
    }

    @Nested
    class Show {
        @Test
        void showDeposit_shouldShowWhatThePlayerMayDeposit() {
            inPass(() -> {
                held(inventory, adena, 100);
                held(inventory, arrows, 10);
                Warehouses.showDeposit(player, WarehouseKind.CLAN);
            });

            assertThat(shown).first().isEqualTo(ActionCancelled.INSTANCE);
            assertThat(shown.getLast()).isInstanceOfSatisfying(DepositShown.class, window -> {
                assertThat(window.kind()).isEqualTo(WarehouseKind.CLAN);
                assertThat(window.adena()).isEqualTo(100);
                assertThat(window.items()).hasSize(2);
            });
        }

        @Test
        void showWithdrawal_shouldShowWhatTheWarehouseHolds() {
            inPass(() -> {
                held(freight, sword, 1);
                Warehouses.showWithdrawal(player, WarehouseKind.FREIGHT);
            });

            assertThat(shown.getLast())
                    .isInstanceOfSatisfying(
                            WithdrawalShown.class,
                            window -> assertThat(window.items()).hasSize(1));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "WithdrawSortedP, 57 20000051 20000052",
            "WithdrawSortedP ALL Z2A, 20000052 20000051 57",
            "WithdrawSortedP ALL LEVEL, 57 20000051 20000052",
            "WithdrawSortedP NONSENSE NONSENSE, 57 20000051 20000052",
            "WithdrawSortedP ARMOR GRADE, 57"
        })
        void sorted_shouldShowTheKindAskedFor_moneyFirst(String link, String templates) {
            final MockedStatic<RecipeData> recipes = mockStatic(RecipeData.class);
            statics.add(recipes);
            recipes.when(RecipeData::getInstance).thenReturn(mock(RecipeData.class));
            inPass(() -> {
                held(own, sword, 1);
                held(own, arrows, 10);
                held(own, adena, 5);
                SortedWarehouses.show(player, WarehouseKind.OWN, link);
            });

            assertThat(shown.getLast())
                    .isInstanceOfSatisfying(
                            WithdrawalShown.class,
                            window -> assertThat(window.items())
                                    .extracting(item -> String.valueOf(item.itemTemplateId()))
                                    .containsExactly(templates.split(" ")));
        }

        @Test
        void showWithdrawal_shouldOnlyTell_whenTheWarehouseIsEmpty() {
            inPass(() -> Warehouses.showWithdrawal(player, WarehouseKind.OWN));

            assertTold(MessageKey.YOU_HAVE_NOT_DEPOSITED_ANY_ITEMS_IN_YOUR_WAREHOUSE);
        }

        @Test
        void show_shouldEndAnOpenExchange() {
            try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class)) {
                inPass(() -> Warehouses.showDeposit(player, WarehouseKind.OWN));

                exchanges.verify(() -> Exchanges.cancel(player));
            }
        }

        @Test
        void show_shouldRefuseTheWarehouseOfAClan_toWhoHasNone() {
            when(player.getClan()).thenReturn(null);

            inPass(() -> Warehouses.showDeposit(player, WarehouseKind.CLAN));

            assertTold(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE);
        }

        @Test
        void show_shouldRefuseTheWarehouseOfAClan_beforeItsFirstLevel() {
            when(clan.getLevel()).thenReturn(0);

            inPass(() -> Warehouses.showDeposit(player, WarehouseKind.CLAN));

            assertTold(MessageKey.ONLY_CLANS_OF_CLAN_LEVEL_1_OR_HIGHER_CAN_USE_A_CLAN_WAREHOUSE);
        }
    }

    @Nested
    class Deposit {
        @Test
        void deposit_shouldMoveTheItemsAndTakeTheFee() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                final Item blade = held(inventory, sword, 1);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                new DepositItemsHandler()
                        .handle(
                                player,
                                new DepositItems(List.of(
                                        new ItemAmount(stack.getObjectId(), 4),
                                        new ItemAmount(blade.getObjectId(), 1))));

                assertThat(stock(inventory)).containsExactly(40, 6, 0);
                assertThat(stock(own)).containsExactly(0, 4, 1);
            });
        }

        @Test
        void deposit_shouldMoveNothing_whenTheFeeIsNotLeft() {
            inPass(() -> {
                final Item coins = held(inventory, adena, 100);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                deposit(71, coins);

                assertThat(stock(inventory)).containsExactly(100, 0, 0);
            });

            assertTold(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @Test
        void deposit_shouldTakeTheFeeFromTheLastAdenaItLeaves() {
            inPass(() -> {
                final Item coins = held(inventory, adena, 100);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                deposit(70, coins);

                assertThat(stock(inventory)).containsExactly(0, 0, 0);
                assertThat(stock(own)).containsExactly(70, 0, 0);
            });
        }

        @Test
        void deposit_shouldMoveNothing_whenTheWarehouseIsFull() {
            when(player.getWareHouseLimit()).thenReturn(1);
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                final Item blade = held(inventory, sword, 1);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                deposit(1, stack, blade);

                assertThat(stock(inventory)).containsExactly(100, 10, 1);
            });

            assertTold(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
        }

        @Test
        void deposit_shouldMoveNothing_whenAnItemIsNamedTwice() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                deposit(6, stack, stack);

                assertThat(stock(inventory)).containsExactly(100, 10, 0);
            });

            assertTold(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void deposit_shouldTakeNoFee_whenAMailInFlightReservedTheItem() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                final IntList handle = IntList.of(stack.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    deposit(4, stack);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }

                assertThat(stock(inventory)).containsExactly(100, 10, 0);
            });
        }

        @Test
        void deposit_shouldMoveTheRest_whenOneItemIsAStoneInAnOpenWindow() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stone = held(inventory, arrows, 10);
                final Item free = held(inventory, sword, 1);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                EnchantWindows.openWithStone(player, stone);
                deposit(1, stone, free);
                EnchantWindows.closeStone(player);

                assertThat(stock(own)).containsExactly(0, 0, 1);
                assertThat(stock(inventory)).containsExactly(70, 10, 0);
            });
        }

        @Test
        void deposit_shouldMoveNothing_whileAnExchangeIsOpen() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class)) {
                    exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);
                    deposit(1, stack);
                }

                assertThat(stock(inventory)).containsExactly(100, 10, 0);
            });

            assertTold(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
        }

        @Test
        void deposit_shouldMoveNothing_whenTheWarehouseWouldHoldTooMuchAdena() {
            inPass(() -> {
                held(own, adena, GameSettings.ITEM.get().maxAdena() - 10);
                final Item coins = held(inventory, adena, 100);
                Warehouses.showDeposit(player, WarehouseKind.OWN);
                deposit(11, coins);

                assertThat(stock(inventory)).containsExactly(100, 0, 0);
            });
        }

        @Test
        void deposit_shouldMoveNothingIntoFreight() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                held(freight, sword, 1);
                Warehouses.showWithdrawal(player, WarehouseKind.FREIGHT);
                deposit(1, stack);

                assertThat(stock(freight)).containsExactly(0, 0, 1);
            });
        }
    }

    @Nested
    class Withdraw {
        @Test
        void withdraw_shouldMoveTheAmount() {
            inPass(() -> {
                final Item stack = held(clans, arrows, 10);
                Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
                withdraw(4, stack);

                assertThat(stock(clans)).containsExactly(0, 6, 0);
                assertThat(stock(inventory)).containsExactly(0, 4, 0);
            });
        }

        // The fee of a clan hall is taken while the leader looks at the window.
        @Test
        void withdraw_shouldTellAndMoveNothing_whenTheWarehouseHoldsLessThanTheWindowShows() {
            inPass(() -> {
                final Item coins = held(clans, adena, 1_000);
                Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
                clans.destroyItemByItemId(ItemProcessType.FEE, Inventory.ADENA_ID, 400, null, null);
                withdraw(1_000, coins);

                assertThat(stock(clans)).containsExactly(600, 0, 0);
                assertThat(stock(inventory)).containsExactly(0, 0, 0);
            });

            assertTold(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void withdraw_shouldMoveNothing_whenAnItemIsNamedTwice() {
            inPass(() -> {
                final Item stack = held(own, arrows, 10);
                Warehouses.showWithdrawal(player, WarehouseKind.OWN);
                withdraw(10, stack, stack);

                assertThat(stock(own)).containsExactly(0, 10, 0);
            });

            assertTold(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void withdraw_shouldMoveNothing_whenAllOfItIsTooHeavy() {
            when(player.getMaxLoad()).thenReturn(15);
            inPass(() -> {
                final Item one = held(own, sword, 1);
                final Item other = held(own, sword, 1);
                Warehouses.showWithdrawal(player, WarehouseKind.OWN);
                withdraw(1, one, other);

                assertThat(stock(own)).containsExactly(0, 0, 2);
            });

            assertTold(MessageKey.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
        }

        @Test
        void withdraw_shouldMoveNothing_whenThereAreNotEnoughSlots() {
            when(player.getInventoryLimit()).thenReturn(1);
            inPass(() -> {
                final Item one = held(own, sword, 1);
                final Item other = held(own, sword, 1);
                Warehouses.showWithdrawal(player, WarehouseKind.OWN);
                withdraw(1, one, other);

                assertThat(stock(own)).containsExactly(0, 0, 2);
            });

            assertTold(MessageKey.YOUR_INVENTORY_IS_FULL);
        }

        @Test
        void withdraw_shouldMoveNothing_whenThePlayerWouldHoldTooMuchAdena() {
            inPass(() -> {
                held(inventory, adena, GameSettings.ITEM.get().maxAdena() - 10);
                final Item coins = held(own, adena, 11);
                Warehouses.showWithdrawal(player, WarehouseKind.OWN);
                withdraw(11, coins);

                assertThat(stock(own)).containsExactly(11, 0, 0);
            });

            assertTold(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }
    }

    /** The right is asked at each deposit and withdrawal: the window of the client stays open as long as it likes. */
    @Nested
    class RightLostWithAnOpenWindow {
        private void assertNothingLeavesTheClan(Runnable loss) {
            inPass(() -> {
                final Item stack = held(clans, arrows, 10);
                Warehouses.showWithdrawal(player, WarehouseKind.CLAN);
                loss.run();
                withdraw(4, stack);

                assertThat(stock(clans)).containsExactly(0, 10, 0);
            });
        }

        @Test
        void withdraw_shouldBeRefused_afterTheDismissal() {
            assertNothingLeavesTheClan(() -> when(player.getClan()).thenReturn(null));

            assertTold(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE);
        }

        @Test
        void withdraw_shouldBeRefused_whenTheRightIsTakenAway() {
            clanSettings.to("members-take-from-warehouse=true");

            assertNothingLeavesTheClan(
                    () -> when(player.hasAccess(ClanAccess.ACCESS_WAREHOUSE)).thenReturn(false));

            assertTold(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE);
        }

        @Test
        void withdraw_shouldBeRefused_toAMemberWhoIsNotTheLeader() {
            assertNothingLeavesTheClan(() -> when(player.isClanLeader()).thenReturn(false));

            assertTold(
                    MessageKey
                            .ITEMS_LEFT_AT_THE_CLAN_HALL_WAREHOUSE_CAN_ONLY_BE_RETRIEVED_BY_THE_CLAN_LEADER_DO_YOU_WANT_TO_CONTINUE);
        }

        @Test
        void withdraw_shouldBeRefused_farFromTheKeeper() {
            assertNothingLeavesTheClan(() -> when(keeper.canInteract(player)).thenReturn(false));

            assertTold(MessageKey.YOU_FAILED_AT_SENDING_THE_PACKAGE_BECAUSE_YOU_ARE_TOO_FAR_FROM_THE_WAREHOUSE);
        }

        @Test
        void withdraw_shouldBeRefused_withKarma_whenTheSettingForbidsIt() {
            karma.to("uses-warehouses=false");

            assertNothingLeavesTheClan(() -> WorldLoopExtension.runInPass(() -> Karma.set(player, 1)));
        }

        @Test
        void withdraw_shouldCancelAnOpenScroll() {
            assertNothingLeavesTheClan(() -> EnchantWindows.openWithScroll(player, mock(Item.class)));

            assertThat(shown.getLast()).isEqualTo(new ScrollEnchantCancelled());
        }

        @Test
        void withdraw_shouldBeRefused_toAnAccessLevelWithoutTransactions() {
            assertNothingLeavesTheClan(
                    () -> when(player.getAccessLevel().allowTransaction()).thenReturn(false));
        }

        @Test
        void withdraw_shouldBeIgnored_whenThePlayerAsksTooOften() {
            assertNothingLeavesTheClan(
                    () -> when(player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION))
                            .thenReturn(false));
        }

        @Test
        void deposit_shouldBeRefused_afterTheDismissal() {
            inPass(() -> {
                held(inventory, adena, 100);
                final Item stack = held(inventory, arrows, 10);
                Warehouses.showDeposit(player, WarehouseKind.CLAN);
                when(player.getClan()).thenReturn(null);
                deposit(1, stack);

                assertThat(stock(inventory)).containsExactly(100, 10, 0);
            });

            assertTold(MessageKey.YOU_DO_NOT_HAVE_THE_RIGHT_TO_USE_THE_CLAN_WAREHOUSE);
        }

        @Test
        void deposit_shouldMoveNothing_beforeAnyWindowWasOpened() {
            inPass(() -> {
                held(inventory, adena, 100);
                deposit(1, held(inventory, arrows, 10));

                assertThat(stock(inventory)).containsExactly(100, 10, 0);
            });
        }
    }
}
