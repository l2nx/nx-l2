/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.trade.StoreOpener;
import app.l2nx.highfive.trade.StoreRow;
import app.l2nx.highfive.trade.StoreTestObjects;
import app.l2nx.highfive.trade.view.BuyListEditorShown;
import app.l2nx.highfive.trade.view.SellListEditorShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class OpenStoreTest {
    private static final int ARROW_ID = 20_000_061;
    private static final int THREAD_ID = 20_000_062;
    private static final int QUEST_ITEM_ID = 20_000_063;

    private final HeldItems items = new HeldItems();
    private final EtcItem arrows = items.template(ARROW_ID, "is_stackable", true);
    private final EtcItem threads = items.template(THREAD_ID, "is_stackable", true);
    private final EtcItem adena = items.template(Inventory.ADENA_ID, "is_stackable", true);
    private final Player owner = items.player(80, 20, 1_000);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private boolean fighting;
    private final StoreOpener opener = new StoreOpener(List.of(_ -> fighting));
    private MockedStatic<AttackStanceTaskManager> stances;
    private MockedStatic<Postures> postures;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void setUp() {
        items.template(QUEST_ITEM_ID, "is_tradable", false);
        stances = mockStatic(AttackStanceTaskManager.class);
        postures = mockStatic(Postures.class);
        stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(limits.admits(PacketLimit.INVENTORY)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(owner.getClient()).thenReturn(client);
        final AccessLevel level = mock(AccessLevel.class);
        when(level.allowTransaction()).thenReturn(true);
        when(owner.getAccessLevel()).thenReturn(level);
        when(owner.getPrivateSellStoreLimit()).thenReturn(3);
        when(owner.getPrivateBuyStoreLimit()).thenReturn(3);
        when(owner.getAdena()).thenReturn(1_000L);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(HeldItems::forgetTheItems);
        stances.close();
        postures.close();
        items.close();
        maxAdena.close();
    }

    private void sell(OpenSellStore.Row... rows) {
        new OpenSellStoreHandler(opener).handle(owner, new OpenSellStore(false, List.of(rows)));
    }

    private void buy(OpenBuyStore.Row... rows) {
        new OpenBuyStoreHandler(opener).handle(owner, new OpenBuyStore(List.of(rows)));
    }

    private static OpenSellStore.Row onSale(Item item, long count, long price) {
        return new OpenSellStore.Row(item.getObjectId(), count, price);
    }

    private static OpenBuyStore.Row asked(int template, long count, long price) {
        return new OpenBuyStore.Row(template, count, price);
    }

    private Item held(EtcItem template, long count) {
        return items.hold(owner.getInventory(), template, count);
    }

    /** The window comes with the whole bag and has its limit. */
    @Test
    void store_shouldEndTheActionWithoutTheWindow_whenItIsRefusedTooOften() {
        fighting = true;
        when(limits.admits(PacketLimit.INVENTORY)).thenReturn(false);

        sell(new OpenSellStore.Row(1, 1, 1));
        buy(asked(ARROW_ID, 1, 1));

        verify(owner, never()).tell(isA(SellListEditorShown.class));
        verify(owner, never()).tell(isA(BuyListEditorShown.class));
        verify(owner, times(2)).tell(ActionCancelled.INSTANCE);
    }

    /** The reason, the window to correct the list in, the end of the action. */
    private void assertRefused(MessageKey reason, Class<?> window) {
        final InOrder told = inOrder(owner);
        told.verify(owner).tell(reason);
        told.verify(owner).tell(isA(window.asSubclass(ViewEvent.class)));
        told.verify(owner).tell(ActionCancelled.INSTANCE);
    }

    @Nested
    class Selling {
        @Test
        void store_shouldOpenWithTheWholeList() {
            WorldLoopExtension.runInPass(() -> {
                final Item arrow = held(arrows, 10);
                sell(onSale(arrow, 4, 2));

                assertThat(PrivateStores.kindOf(owner)).isEqualTo(PrivateStoreType.SELL);
                assertThat(StoreLists.sellListOf(owner).getRows())
                        .containsExactly(new StoreRow(arrow.getObjectId(), ARROW_ID, 4, 2));
            });
        }

        static Stream<Arguments> refusals() {
            return Stream.of(
                    Arguments.of("more than is held", 11, 2, MessageKey.WRONG_ITEM_COUNT),
                    Arguments.of(
                            "more adena than fits",
                            10,
                            99_950,
                            MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT),
                    Arguments.of(
                            "a sum that would overflow",
                            10,
                            Long.MAX_VALUE,
                            MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusals")
        void store_shouldStayClosedAndKeepTheOldList(String name, long count, long price, MessageKey reason) {
            WorldLoopExtension.runInPass(() -> {
                final Item arrow = held(arrows, 10);
                final Item thread = held(threads, 5);
                StoreTestObjects.putOnSale(owner, thread, 5, 1);
                sell(onSale(thread, 5, 1), onSale(arrow, count, price));

                assertThat(PrivateStores.isOpen(owner)).isFalse();
                assertThat(StoreLists.sellListOf(owner).getRows())
                        .containsExactly(new StoreRow(thread.getObjectId(), THREAD_ID, 5, 1));
            });

            assertRefused(reason, SellListEditorShown.class);
        }

        @Test
        void store_shouldStayClosed_whenAnItemIsListedTwice() {
            WorldLoopExtension.runInPass(() -> {
                final Item arrow = held(arrows, 10);
                sell(onSale(arrow, 4, 2), onSale(arrow, 4, 2));

                assertThat(PrivateStores.isOpen(owner)).isFalse();
            });

            assertRefused(MessageKey.WRONG_ITEM_COUNT, SellListEditorShown.class);
        }
    }

    @Nested
    class Buying {
        @Test
        void store_shouldOpenWithTheWholeList() {
            WorldLoopExtension.runInPass(() -> {
                buy(asked(ARROW_ID, 100, 3), asked(THREAD_ID, 1, 700));

                assertThat(PrivateStores.kindOf(owner)).isEqualTo(PrivateStoreType.BUY);
                assertThat(StoreLists.buyListOf(owner).getRows())
                        .containsExactly(new StoreRow(0, ARROW_ID, 100, 3), new StoreRow(0, THREAD_ID, 1, 700));
            });
        }

        static Stream<Arguments> refusals() {
            final MessageKey tooDear = MessageKey
                    .THE_PURCHASE_PRICE_IS_HIGHER_THAN_THE_AMOUNT_OF_MONEY_THAT_YOU_HAVE_AND_SO_YOU_CANNOT_OPEN_A_PERSONAL_STORE;
            return Stream.of(
                    Arguments.of("more than the owner can pay", ARROW_ID, 10, 101, tooDear),
                    Arguments.of("a sum that would overflow", ARROW_ID, 10, Long.MAX_VALUE, tooDear),
                    Arguments.of("what nobody may sell", QUEST_ITEM_ID, 1, 1, MessageKey.WRONG_ITEM_COUNT),
                    Arguments.of("the same item twice", THREAD_ID, 1, 1, MessageKey.WRONG_ITEM_COUNT));
        }

        // The old store took such a list for cheating.
        @ParameterizedTest(name = "{0}")
        @MethodSource("refusals")
        void store_shouldStayClosedAndKeepTheOldList(
                String name, int template, long count, long price, MessageKey reason) {
            WorldLoopExtension.runInPass(() -> {
                StoreTestObjects.askFor(owner, ARROW_ID, 7, 7);
                buy(asked(THREAD_ID, 1, 1), asked(template, count, price));

                assertThat(PrivateStores.isOpen(owner)).isFalse();
                assertThat(StoreLists.buyListOf(owner).getRows()).containsExactly(new StoreRow(0, ARROW_ID, 7, 7));
            });

            assertRefused(reason, BuyListEditorShown.class);
        }
    }

    @Nested
    class Place {
        static Stream<Named<Consumer<OpenStoreTest>>> stores() {
            return Stream.of(
                    Named.of("selling", test -> test.sell(onSale(test.held(test.arrows, 1), 1, 1))),
                    Named.of("buying", test -> test.buy(asked(ARROW_ID, 1, 1))));
        }

        @ParameterizedTest
        @MethodSource("stores")
        void store_shouldStayClosed_whileTheOwnerFights(Consumer<OpenStoreTest> opens) {
            fighting = true;
            WorldLoopExtension.runInPass(() -> {
                opens.accept(OpenStoreTest.this);

                assertThat(PrivateStores.isOpen(owner)).isFalse();
            });

            verify(owner)
                    .tell(
                            MessageKey
                                    .WHILE_YOU_ARE_ENGAGED_IN_COMBAT_YOU_CANNOT_OPERATE_A_PRIVATE_STORE_OR_PRIVATE_WORKSHOP);
            verify(owner).tell(ActionCancelled.INSTANCE);
        }

        @ParameterizedTest
        @MethodSource("stores")
        void store_shouldStayClosed_whereNoneIsAllowed(Consumer<OpenStoreTest> opens) {
            when(owner.isInsideZone(ZoneId.NO_STORE)).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                opens.accept(OpenStoreTest.this);

                assertThat(PrivateStores.isOpen(owner)).isFalse();
            });

            verify(owner.getPort()).emit(MessageShown.of(MessageKey.PRIVATE_STORE_NOT_HERE));
        }
    }
}
