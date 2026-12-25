/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.freight.view.FreightReceiversShown;
import app.l2nx.highfive.freight.view.FreightReceiversShown.Receiver;
import app.l2nx.highfive.freight.view.SendableFreightShown;
import app.l2nx.highfive.item.FreightSettings;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.InventorySettings;
import app.l2nx.highfive.item.PlayerFreight;
import app.l2nx.highfive.item.view.ItemView;
import app.l2nx.highfive.karma.KarmaSettings;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.warehouse.ItemAmount;
import java.util.List;
import java.util.function.Consumer;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** What a player may send to another character of the account, what it pays and what is refused. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.INVENTORY")
@ResourceLock("GameSettings.FREIGHT")
@ResourceLock("GameSettings.KARMA")
class FreightsTest {
    private static final int MILK = 14_739;
    private static final int LETTER = 14_740;
    private static final int RECEIVER = 268_440_001;
    private static final int PRICE = 1_000;

    private final HeldItems items = new HeldItems();
    private final Player player = mock(Player.class);
    private final WorldFreight freight = mock(WorldFreight.class);
    private final ChangedSetting<InventorySettings> slots =
            ChangedSetting.of(GameSettings.INVENTORY, "slots.dwarf=10", "slots.others=10", "slots.game-master=10");
    private final ChangedSetting<FreightSettings> price = ChangedSetting.of(GameSettings.FREIGHT, "price=" + PRICE);
    private final ChangedSetting<KarmaSettings> outlaws = ChangedSetting.of(GameSettings.KARMA, "uses-warehouses=true");
    private MockedStatic<WorldFreight> slice;
    private Item milk;

    @BeforeEach
    void setUp() {
        slice = mockStatic(WorldFreight.class);
        slice.when(WorldFreight::getInstance).thenReturn(freight);
        items.giveBag(player, 80, 20, 1_000);
        when(player.getAdena()).thenCallRealMethod();
        WorldLoopExtension.runInPass(() -> FreightReceivers.add(player, RECEIVER, "Alice"));
        milk = hold(MILK, true, 10);
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.adena(), PRICE));
    }

    @AfterEach
    void tearDown() {
        slice.close();
        items.close();
        slots.close();
        price.close();
        outlaws.close();
    }

    private Item hold(int itemId, boolean freightable, long count) {
        return WorldLoopExtension.callInPass(() -> items.hold(
                player.getInventory(),
                items.template(itemId, "is_stackable", true, "is_freightable", freightable),
                count));
    }

    private void send(int receiver, Item item, long count) {
        WorldLoopExtension.runInPass(
                () -> Freights.send(player, receiver, List.of(new ItemAmount(item.getObjectId(), count))));
    }

    private void assertSent(int times) {
        verify(freight, times(times)).send(any(), anyInt(), any(), anyLong(), any());
    }

    @Nested
    class Send {
        @Test
        void send_shouldHandOverTheItems_forAFeePerItem() {
            final int handle = WorldLoopExtension.callInPass(milk::getObjectId);

            send(RECEIVER, milk, 4);

            verify(freight)
                    .send(
                            eq(player),
                            eq(RECEIVER),
                            argThat(sent -> sent.size() == 1
                                    && sent.getFirst().getId() == handle
                                    && sent.getFirst().getCount() == 4),
                            eq((long) PRICE),
                            any());
        }

        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({"BUSY, PLEASE_TRY_AGAIN_LATER", "FREIGHT_FULL, YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED"
        })
        void send_shouldTellWhyNothingWasSent(FreightOutcome outcome, MessageKey message) {
            send(RECEIVER, milk, 4);
            final ArgumentCaptor<Consumer<FreightOutcome>> told = ArgumentCaptor.captor();
            verify(freight).send(any(), anyInt(), any(), anyLong(), told.capture());

            WorldLoopExtension.runInPass(() -> told.getValue().accept(outcome));

            verify(player).tell(message);
        }

        @Test
        void send_shouldGoToTheCharactersOfTheAccountOnly() {
            send(RECEIVER + 1, milk, 4);

            assertSent(0);
            verify(player).tell(MessageKey.THAT_CHARACTER_DOES_NOT_EXIST);
        }

        @Test
        void send_shouldRefuseWhatIsNotForFreight() {
            send(RECEIVER, hold(LETTER, false, 1), 1);

            assertSent(0);
            verify(player).tell(MessageKey.INCORRECT_ITEM_COUNT);
        }

        @Test
        void send_shouldRefuseMoreThanThereIs() {
            send(RECEIVER, milk, 11);

            assertSent(0);
        }

        @Test
        void send_shouldNeedTheFee() {
            WorldLoopExtension.runInPass(() ->
                    player.getInventory().getItemByItemId(Inventory.ADENA_ID).setCount(PRICE - 1));

            send(RECEIVER, milk, 4);

            assertSent(0);
            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @ParameterizedTest(name = "outlaws may: {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldAskWhetherAnOutlawMay(boolean allowed) {
            outlaws.to("uses-warehouses=" + allowed);
            WorldLoopExtension.runInPass(() -> Karma.set(player, 1));

            send(RECEIVER, milk, 4);

            assertSent(allowed ? 1 : 0);
            verify(player, times(allowed ? 0 : 1)).tell(ServerText.CANNOT_USE_WAREHOUSE_WHILE_CHAOTIC);
        }

        @Test
        void send_shouldWaitForTheEndOfAnExchange() {
            try (MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class)) {
                exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);
                send(RECEIVER, milk, 4);
            }

            assertSent(0);
            verify(player).tell(MessageKey.YOU_CANNOT_PICK_UP_OR_USE_ITEMS_WHILE_TRADING);
        }

        @Test
        void send_shouldCloseTheWindowOfAnEnchant_andSendNothing() {
            final Item scroll = hold(LETTER, false, 1);
            WorldLoopExtension.runInPass(() -> EnchantWindows.openWithScroll(player, scroll));

            send(RECEIVER, milk, 4);

            assertSent(0);
            assertThat(WorldLoopExtension.callInPass(() -> EnchantWindows.isScrollOpen(player)))
                    .isFalse();
        }

        @ParameterizedTest(name = "room: {0}")
        @ValueSource(booleans = {true, false})
        void send_shouldAskTheFreightOfAReceiverInTheWorld(boolean room) {
            final Player receiver = mock(Player.class);
            final PlayerFreight there = mock(PlayerFreight.class);
            when(receiver.getFreight()).thenReturn(there);
            when(there.validateCapacity(1)).thenReturn(room);
            try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
                world.when(() -> World.getPlayer(RECEIVER)).thenReturn(receiver);
                send(RECEIVER, milk, 4);
            }

            assertSent(room ? 1 : 0);
        }
    }

    @Nested
    class Windows {
        @Test
        void showReceivers_shouldNameTheCharactersOfTheAccount() {
            assertThat(told(FreightReceiversShown.class, () -> Freights.showReceivers(player)))
                    .isEqualTo(new FreightReceiversShown(List.of(new Receiver(RECEIVER, "Alice"))));
        }

        @Test
        void showSendable_shouldListWhatIsForFreight() {
            hold(LETTER, false, 1);

            final SendableFreightShown shown =
                    told(SendableFreightShown.class, () -> Freights.showSendable(player, RECEIVER));

            assertThat(shown.receiverHandle()).isEqualTo(RECEIVER);
            assertThat(shown.adena()).isEqualTo(PRICE);
            assertThat(shown.items()).extracting(ItemView::itemTemplateId).containsExactly(MILK);
        }

        private <E extends ViewEvent> E told(Class<E> type, Runnable asked) {
            WorldLoopExtension.runInPass(asked);
            final ArgumentCaptor<E> event = ArgumentCaptor.forClass(type);
            verify(player).tell(event.capture());
            return event.getValue();
        }
    }
}
