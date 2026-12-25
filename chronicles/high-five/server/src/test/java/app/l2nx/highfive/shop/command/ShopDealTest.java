/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.data.MerchantPriceConfigTable.MerchantPriceConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.shop.BuyListData;
import app.l2nx.highfive.shop.BuyListHolder;
import app.l2nx.highfive.shop.Product;
import app.l2nx.highfive.shop.Refunds;
import app.l2nx.highfive.shop.ShopTerms;
import app.l2nx.highfive.shop.ShopTestObjects;
import app.l2nx.highfive.shop.Shops;
import app.l2nx.highfive.shop.model.ShopWindow;
import app.l2nx.highfive.shop.view.ShopOffersShown;
import app.l2nx.highfive.shop.view.ShopSellListShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.assertj.core.api.InstanceOfAssertFactories;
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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class ShopDealTest {
    private static final int LIST_ID = 1;
    private static final int ANOTHER_LIST_ID = 2;
    private static final int FOREIGN_LIST_ID = 3;
    /** Of the first level of a clan hall. */
    private static final int HALL_LIST_ID = 135_445;

    private static final int ARROW_ID = 20_000_050;
    private static final int RING_ID = 20_000_051;
    private static final int MERCHANT = 268_439_081;
    private static final int MERCHANT_NPC_ID = 30_055;
    private static final int CLAN_ID = 268_439_090;

    private final HeldItems items = new HeldItems();
    private final EtcItem adena = items.adena();
    private final EtcItem arrows = items.template(ARROW_ID, "is_stackable", true, "price", 100);
    private final EtcItem ring = items.template(RING_ID, "price", 1000);
    private final Product limited = spy(new Product(LIST_ID, ring, 100, 60, 5));
    private final Player player = items.player(80, 80, 1000);
    private final PlayerInventory inventory = player.getInventory();
    private final Merchant merchant = mock(Merchant.class);
    private final MerchantPriceConfig taxes = mock(MerchantPriceConfig.class);
    /** The castle of the town the merchant stands in. */
    private final Castle castle = mock(Castle.class);

    private final Castle taxingCastle = mock(Castle.class);
    private final BuyListData lists = mock(BuyListData.class);
    private final Shops shops = ShopTestObjects.shops(lists);
    private final SevenSigns sevenSigns = mock(SevenSigns.class);
    private final Siege siege = mock(Siege.class);

    private final boolean karmaCanShop = PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP;
    private final boolean allowRefund = GeneralConfig.ALLOW_REFUND;
    private final boolean onlyGmItemsFree = GeneralConfig.ONLY_GM_ITEMS_FREE;
    private final boolean board = CommunityBoardConfig.CUSTOM_CB_ENABLED;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");
    private final boolean zeroPrice = MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE;
    private MockedStatic<SevenSigns> seals;
    private MockedStatic<World> world;

    @BeforeEach
    void playerFacesATaxedMerchant() {
        PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP = true;
        GeneralConfig.ALLOW_REFUND = true;
        GeneralConfig.ONLY_GM_ITEMS_FREE = true;

        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(player.getClient()).thenReturn(client);

        when(taxes.getTotalTax()).thenReturn(30);
        when(taxes.getBaseTax()).thenReturn(20);
        when(taxes.getCastle()).thenReturn(taxingCastle);
        when(taxingCastle.getTaxPercent()).thenReturn(10);
        when(merchant.getMpc()).thenReturn(taxes);
        when(merchant.getCastle()).thenReturn(castle);
        when(castle.getSiege()).thenReturn(siege);
        when(castle.getOwnerId()).thenReturn(CLAN_ID);
        when(player.getClan()).thenReturn(mock(Clan.class));
        when(player.getClanId()).thenReturn(CLAN_ID);
        when(player.hasAccess(any())).thenReturn(true);
        when(sevenSigns.isSealValidationPeriod()).thenReturn(true);
        when(merchant.getObjectId()).thenReturn(MERCHANT);
        when(merchant.getId()).thenReturn(MERCHANT_NPC_ID);
        when(merchant.canInteract(player)).thenReturn(true);
        when(merchant.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE)).thenReturn(true);

        doReturn(5L).when(limited).getCount();
        doNothing().when(limited).decreaseCount(anyLong());
        seals = mockStatic(SevenSigns.class);
        seals.when(SevenSigns::getInstance).thenReturn(sevenSigns);
        world = mockStatic(World.class, CALLS_REAL_METHODS);
        world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
        WorldLoopExtension.runInPass(() -> {
            offers(LIST_ID, 100);
            offers(ANOTHER_LIST_ID, 100);
            final BuyListHolder foreign = new BuyListHolder(FOREIGN_LIST_ID);
            foreign.addAllowedNpc(MERCHANT_NPC_ID + 1);
            foreign.addProduct(new Product(FOREIGN_LIST_ID, arrows, 100, 0, -1));
            when(lists.getBuyList(FOREIGN_LIST_ID)).thenReturn(foreign);
        });
    }

    @AfterEach
    void tearDown() {
        world.close();
        seals.close();
        items.close();
        PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP = karmaCanShop;
        maxAdena.close();
        MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE = zeroPrice;
        GeneralConfig.ALLOW_REFUND = allowRefund;
        GeneralConfig.ONLY_GM_ITEMS_FREE = onlyGmItemsFree;
        CommunityBoardConfig.CUSTOM_CB_ENABLED = board;
    }

    @Nested
    class Right {
        @Test
        void everyDeal_shouldCloseTheWindow_whenThePlayerIsTooFast() {
            when(player.getClient().getFloodProtectors().admits(PacketLimit.TRANSACTION))
                    .thenReturn(false);
            WorldLoopExtension.runInPass(() -> {
                buy(arrows(1));
                sell(new SellToShop.Line(1, 1));
                takeBack(0);
            });

            verify(player).tell(ServerText.BUYING_TOO_FAST);
            verify(player).tell(ServerText.SELLING_TOO_FAST);
            verify(player).tell(ServerText.REFUNDING_TOO_FAST);
        }

        /** A list of the same merchant that was not shown, one of another merchant, and the one that was shown. */
        @ParameterizedTest(name = "opened list {0}, buys from list {1}")
        @CsvSource({"1, 1, 1", "2, 1, 0", "3, 3, 0", "1, 3, 0"})
        void buy_shouldSell_onlyFromTheListThatWasShown(int opened, int named, int bought) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, opened, ShopTerms.MERCHANT);

                buyFrom(named, arrows(1));

                assertThat(count(ARROW_ID)).isEqualTo(bought);
            });
        }

        @Test
        void everyDeal_shouldBeRefused_withoutAWindow() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                final Item sold = items.hold(inventory, ring, 1);

                buyFrom(LIST_ID, arrows(1));
                sell(sold, 1);
                takeBack(0);

                assertThat(count(ARROW_ID)).isZero();
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(inventory.getAdena()).isEqualTo(1000);
            });
        }

        @ParameterizedTest
        @ValueSource(strings = {"out of reach", "gone", "teleported"})
        void window_shouldBeGone_onceThePlayerHasLeftTheMerchant(String reason) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).as("the merchant serves").isEqualTo(1);

                switch (reason) {
                    case "gone" -> world.when(() -> World.findObject(MERCHANT)).thenReturn(null);
                    case "teleported" -> NpcServices.closeAll(player);
                    default ->
                        when(merchant.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE))
                                .thenReturn(false);
                }
                buyFrom(LIST_ID, arrows(1));
                world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
                when(merchant.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE))
                        .thenReturn(true);
                buyFrom(LIST_ID, arrows(1));

                assertThat(count(ARROW_ID)).isEqualTo(1);
            });
        }

        /** A cast, a seat, an exchange: the player is still there. */
        @Test
        void window_shouldStay_whileTheMerchantOnlyWaits() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);

                when(merchant.canInteract(player)).thenReturn(false);
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).isZero();
                verify(player).tell(ServerText.TALK_TO_THE_NPC_AGAIN);

                when(merchant.canInteract(player)).thenReturn(true);
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).isEqualTo(1);
            });
        }

        @ParameterizedTest(name = "a player with karma may shop: {0}")
        @ValueSource(booleans = {true, false})
        void karma_shouldStandAgainstEveryDeal_whenTheServerSaysSo(boolean allowed) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                final Item sold = items.hold(inventory, arrows, 10);
                openAndSell(items.hold(inventory, ring, 1), 1);
                PlayerConfig.ALT_GAME_KARMA_PLAYER_CAN_SHOP = allowed;
                Karma.set(player, 1);

                sell(sold, 10);
                assertThat(inventory.getItemByItemId(ARROW_ID) == null).isEqualTo(allowed);
                takeBack(0);
                assertThat(count(RING_ID)).isEqualTo(allowed ? 1 : 0);
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).isEqualTo(allowed ? 1 : 10);

                verify(player, allowed ? never() : times(3)).tell(ServerText.SHOP_NOT_WITH_KARMA);
            });
        }

        /** What a lord has open when the castle is taken, the rank is lost, the siege begins or the seal period ends. */
        @ParameterizedTest(name = "{0}: {1}")
        @CsvSource({
            "CASTLE, castle",
            "CASTLE, rank",
            "CASTLE, clan",
            "MERCENARIES, castle",
            "MERCENARIES, rank",
            "MERCENARIES, siege",
            "MERCENARIES, period"
        })
        void theRightToACastlesShop_shouldBeAskedAtEachDeal(ShopTerms terms, String lost) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                assertThat(shops.open(merchant, player, LIST_ID, terms)).isTrue();
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).as("with the right").isEqualTo(1);

                switch (lost) {
                    case "castle" -> when(castle.getOwnerId()).thenReturn(CLAN_ID + 1);
                    case "rank" -> when(player.hasAccess(any())).thenReturn(false);
                    case "clan" -> {
                        when(player.getClan()).thenReturn(null);
                        when(player.getClanId()).thenReturn(0);
                    }
                    case "siege" -> when(siege.isInProgress()).thenReturn(true);
                    default -> when(sevenSigns.isSealValidationPeriod()).thenReturn(false);
                }
                buyFrom(LIST_ID, arrows(1));

                assertThat(count(ARROW_ID)).isEqualTo(1);
                verify(player).tell(ServerText.TALK_TO_THE_NPC_AGAIN);
                assertThat(shops.open(merchant, player, LIST_ID, terms)).isFalse();
                buyFrom(LIST_ID, arrows(1));
                assertThat(count(ARROW_ID)).isEqualTo(1);
            });
        }

        /** The NPCs of a castle leave the world when it changes hands. */
        @ParameterizedTest
        @EnumSource(
                value = ShopTerms.class,
                names = {"CASTLE", "MERCENARIES", "CLAN_HALL"})
        void aDeal_shouldBeRefused_whenTheNpcOfACastleOrAHallIsGone(ShopTerms terms) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.CASTLE);
                ShopWindow.KEY.attach(
                        player,
                        ShopWindow.KEY.get(player).toBuilder().terms(terms).build());
                world.when(() -> World.findObject(MERCHANT)).thenReturn(null);

                buyFrom(LIST_ID, arrows(1));

                assertHeld(1000, 0);
                verify(player).tell(ServerText.TALK_TO_THE_NPC_AGAIN);
            });
        }

        /** Nobody owns the castle, and a player without a clan has the clan id 0 too. */
        @Test
        void aCastleWithoutAnOwner_shouldSellToNobody() {
            when(castle.getOwnerId()).thenReturn(0);
            when(player.getClan()).thenReturn(null);
            when(player.getClanId()).thenReturn(0);

            WorldLoopExtension.runInPass(() -> {
                assertThat(shops.open(merchant, player, LIST_ID, ShopTerms.CASTLE))
                        .isFalse();
                assertThat(shops.open(merchant, player, LIST_ID, ShopTerms.MERCENARIES))
                        .isFalse();
            });
        }

        @ParameterizedTest(name = "owner {0}, level of the function {1}")
        @CsvSource({"true, 1, 2", "true, 2, 1", "true, 0, 1", "false, 1, 1"})
        void aClanHall_shouldSellToItsOwner_asLongAsItsFunctionRuns(boolean owner, int level, int bought) {
            final ClanHallManager manager = mock(ClanHallManager.class);
            when(manager.getObjectId()).thenReturn(MERCHANT);
            when(manager.getId()).thenReturn(MERCHANT_NPC_ID);
            when(manager.getMpc()).thenReturn(taxes);
            when(manager.getCastle()).thenReturn(castle);
            when(manager.canInteract(player)).thenReturn(true);
            when(manager.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE)).thenReturn(true);
            when(manager.isOwner(player)).thenReturn(true);
            when(manager.levelOfItemCreation()).thenReturn(1);
            world.when(() -> World.findObject(MERCHANT)).thenReturn(manager);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                offers(HALL_LIST_ID, 100);
                shops.open(manager, player, HALL_LIST_ID, ShopTerms.CLAN_HALL);
                buyFrom(HALL_LIST_ID, arrows(1));

                when(manager.isOwner(player)).thenReturn(owner);
                when(manager.levelOfItemCreation()).thenReturn(level);
                buyFrom(HALL_LIST_ID, arrows(1));

                assertThat(count(ARROW_ID)).isEqualTo(bought);
            });
        }

        @Test
        void aGameMastersShop_shouldNeedAGameMaster() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                when(player.isGM()).thenReturn(true);
                shops.openForGameMaster(player, FOREIGN_LIST_ID);
                buyFrom(FOREIGN_LIST_ID, arrows(1));
                assertHeld(900, 1);

                when(player.isGM()).thenReturn(false);
                buyFrom(FOREIGN_LIST_ID, arrows(1));
                assertHeld(900, 1);
            });
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"new tax", "lists reloaded"})
        void window_shouldComeAnew_whenItsPricesAreOld(String change) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                if (change.equals("new tax")) {
                    when(taxes.getTotalTax()).thenReturn(50);
                } else {
                    offers(LIST_ID, 200);
                }
                clearInvocations(player);

                buyFrom(LIST_ID, arrows(1));

                assertThat(inventory.getAdena()).isEqualTo(1000);
                verify(player).tell(ServerText.STORE_HAS_CHANGED);
                final long price = shownPrice(ARROW_ID);
                assertThat(price).isEqualTo(change.equals("new tax") ? 150 : 260);
                buyFrom(LIST_ID, arrows(1));
                assertThat(inventory.getAdena()).isEqualTo(1000 - price);
            });
        }

        @Test
        void window_shouldStayWithoutTax_whenItComesAnew() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCENARIES);
                offers(LIST_ID, 200);

                buyFrom(LIST_ID, arrows(1));

                assertThat(shownPrice(ARROW_ID)).isEqualTo(200);
                buyFrom(LIST_ID, arrows(1));
                assertHeld(800, 1);
            });
        }

        @ParameterizedTest(name = "a board shop: {0}")
        @CsvSource({"true, 1", "false, 0"})
        void boardShop_shouldNeedTheBoard(boolean enabled, int bought) {
            CommunityBoardConfig.CUSTOM_CB_ENABLED = enabled;
            final boolean sells = CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS;
            CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = true;
            try {
                WorldLoopExtension.runInPass(() -> {
                    items.hold(inventory, adena, 1000);
                    offers(BoardAccess.SHOP_LIST, 100);
                    shops.openOfBoard(player);

                    buyFrom(BoardAccess.SHOP_LIST, arrows(1));

                    assertThat(count(ARROW_ID)).isEqualTo(bought);
                });
            } finally {
                CommunityBoardConfig.COMMUNITYBOARD_ENABLE_MULTISELLS = sells;
            }
        }
    }

    @Nested
    class Buy {
        @Test
        void buy_shouldChargeThePriceAndPayTheCastleTax_inOneMove() {
            doAnswer(_ -> {
                        assertThat(WorldPartition.writeBehind().isMoving()).isTrue();
                        return null;
                    })
                    .when(taxingCastle)
                    .depositTax(20);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(arrows(2));
                assertHeld(740, 2);
            });

            verify(taxingCastle).depositTax(20);
            verify(castle, never()).depositTax(anyLong());
        }

        @ParameterizedTest(name = "price {0}, tax of the area {1} %, of the castle {2} %")
        @CsvSource({"100, 20, 15, 45", "7, 0, 15, 3", "1, 20, 15, 0", "33, 20, 15, 14", "60000, 50, 0, 0"})
        void buy_shouldGiveTheCastleItsShareOfTheTax_neverMoreThanThePlayerPaid(
                long price, int base, int ofCastle, long share) {
            when(taxes.getBaseTax()).thenReturn(base);
            when(taxes.getTotalTax()).thenReturn(base + ofCastle);
            when(taxingCastle.getTaxPercent()).thenReturn(ofCastle);
            final AtomicLong deposited = new AtomicLong();
            doAnswer(call -> deposited.addAndGet(call.<Long>getArgument(0)))
                    .when(taxingCastle)
                    .depositTax(anyLong());

            final long paid = WorldLoopExtension.callInPass(() -> {
                offers(LIST_ID, price);
                items.hold(inventory, adena, 500_000);
                buy(arrows(3));
                return 500_000 - inventory.getAdena();
            });

            assertThat(deposited.get()).isEqualTo(share).isLessThanOrEqualTo(paid - 3 * price);
        }

        @ParameterizedTest(name = "price {0}, tax {1} %")
        @CsvSource({"100, 15", "7, 30", "33, 35", "60000, 0"})
        void buy_shouldTakeThePriceTheWindowShows(long price, int tax) {
            WorldLoopExtension.runInPass(() -> {
                when(taxes.getTotalTax()).thenReturn(tax);
                offers(LIST_ID, price);
                items.hold(inventory, adena, 500_000);

                buy(arrows(3));

                assertThat(500_000 - inventory.getAdena()).isEqualTo(3 * shownPrice(ARROW_ID));
            });
        }

        @Test
        void buy_shouldTakeNoTax_fromAMerchantWhosePricesIncludeIt() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCENARIES);

                buyFrom(LIST_ID, arrows(1));

                assertThat(shownPrice(ARROW_ID)).isEqualTo(100);
                assertHeld(900, 1);
            });

            verify(castle, never()).depositTax(anyLong());
        }

        @Test
        void buy_shouldTakeNothing_whenThePlayerIsTooPoor() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 100);
                buy(arrows(1));
                assertHeld(100, 0);
            });

            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @ParameterizedTest
        @ValueSource(longs = {10_000, Long.MAX_VALUE, Long.MAX_VALUE / 130})
        void buy_shouldTakeNothing_whenNobodyCouldPayTheSum(long count) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(arrows(1), arrows(count));
                assertHeld(1000, 0);
            });

            verify(player).tell(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA);
        }

        @Test
        void buy_shouldTakeNothing_whenTheBagIsFull() {
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(rings(1));
                assertThat(inventory.getAdena()).isEqualTo(1000);
            });

            verify(player).tell(MessageKey.YOUR_INVENTORY_IS_FULL);
            verify(limited, never()).decreaseCount(1);
        }

        @Test
        void buy_shouldGiveTheSlotOfTheAdenaToWhatItPaysFor() {
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 130);
                buy(arrows(1));
                assertHeld(0, 1);
            });
        }

        @Test
        void buy_shouldRefuseSeveralOfWhatDoesNotStack() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(rings(2));
                assertThat(inventory.getAdena()).isEqualTo(1000);
            });

            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
        }

        @ParameterizedTest(name = "price {0}")
        @CsvSource({"0, 0", "1, 1"})
        void buy_shouldGiveNothingForFree(long price, int bought) {
            WorldLoopExtension.runInPass(() -> {
                offers(LIST_ID, price);
                items.hold(inventory, adena, 1000);
                buy(arrows(1));
                assertThat(count(ARROW_ID)).isEqualTo(bought);
            });
        }

        @Test
        void buy_shouldShowTheWindowAnew_forAnItemThatIsNotInTheList() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                clearInvocations(player);

                buyFrom(LIST_ID, arrows(1), new BuyFromShop.Line(ARROW_ID + 10, 1));

                assertHeld(1000, 0);
                assertThat(shownPrice(ARROW_ID)).isEqualTo(130);
            });

            verify(player).tell(ActionCancelled.INSTANCE);
        }
    }

    @Nested
    class Stock {
        @ParameterizedTest(name = "{0} left, two lines of one")
        @CsvSource({"1, 0", "2, 2"})
        void buy_shouldCountAllLines(long left, int bought) {
            when(limited.getCount()).thenReturn(left);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(rings(1), rings(1));
                assertThat(count(RING_ID)).isEqualTo(bought);
            });

            verify(limited, bought > 0 ? times(1) : never()).decreaseCount(2);
        }

        @Test
        void buy_shouldSayThatItIsTooMany_whenLessIsLeft() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(rings(1), rings(1), rings(1), rings(1), rings(1), rings(1));
                assertThat(count(RING_ID)).isZero();
            });

            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_THE_QUANTITY_THAT_CAN_BE_INPUTTED);
            verify(player, never()).tell(ServerText.STORE_HAS_CHANGED);
        }

        @Test
        void theLastPiece_shouldGoToTheFirst_andTheSecondShouldReadWhy() {
            WorldLoopExtension.runInPass(() -> {
                final Product last = new Product(LIST_ID, ring, 100, 60, 1);
                final BuyListHolder list = offers(LIST_ID, 100);
                list.addProduct(last);
                items.hold(inventory, adena, 1000);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);

                // Another buyer was faster.
                last.setCount(0);
                clearInvocations(player);
                buyFrom(LIST_ID, rings(1));

                assertThat(count(RING_ID)).isZero();
                assertThat(inventory.getAdena()).isEqualTo(1000);
                verify(player).tell(ServerText.STORE_HAS_CHANGED);
                assertThat(offersShown().offers())
                        .extracting(ShopOffersShown.Offer::itemTemplateId)
                        .containsExactly(ARROW_ID);
                assertThat(offersShown().listed()).isEqualTo(2);
            });
        }
    }

    @Nested
    class Sell {
        @ParameterizedTest(name = "refund {0}")
        @ValueSource(booleans = {true, false})
        void sell_shouldPayThePriceAndTakeTheItem(boolean refund) {
            GeneralConfig.ALLOW_REFUND = refund;

            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(inventory, arrows, 10);
                openAndSell(stack, 4);

                assertThat(stack.getCount()).isEqualTo(6);
                assertThat(inventory.getAdena()).isEqualTo(200);
                assertThat(Refunds.of(player).getSize()).isEqualTo(refund ? 1 : 0);
            });
        }

        @Test
        void sell_shouldWork_whenTheBagIsFullAndHoldsNoAdena() {
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                openAndSell(items.hold(inventory, arrows, 10), 4);
                assertThat(inventory.getAdena()).isEqualTo(200);
            });
        }

        @Test
        void sell_shouldSellNothing_whenThePriceOfAllWouldPassTheAdenaLimit() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 999_400);
                final Item stack = items.hold(inventory, arrows, 10);
                final Item sold = items.hold(inventory, ring, 1);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                sell(line(stack, 4), line(sold, 1));

                assertThat(stack.getCount()).isEqualTo(10);
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(inventory.getAdena()).isEqualTo(999_400);
            });

            verify(player).tell(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        }

        @Test
        void sell_shouldSellNothing_whenAMailInFlightReservedOneOfTheItems() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(inventory, arrows, 10);
                final Item sold = items.hold(inventory, ring, 1);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                final IntList handle = IntList.of(stack.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    sell(line(sold, 1), line(stack, 4));
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }

                assertThat(stack.getCount()).isEqualTo(10);
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(inventory.getAdena()).isZero();
            });
        }

        @Test
        void sell_shouldPayOnce_forAnItemNamedTwice() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(inventory, arrows, 10);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                sell(line(stack, 6), line(stack, 6));

                assertThat(stack.getCount()).isEqualTo(10);
                assertThat(inventory.getAdena()).isZero();
            });
        }
    }

    @Nested
    class Refund {
        /** The refund keeps the twelve sold last, in the order of the sale. */
        @Test
        void refund_shouldForgetWhatWasSoldFirst() {
            WorldLoopExtension.runInPass(() -> {
                final Item last = items.hold(inventory, ring, 1);
                shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
                for (int id = RING_ID + 1; id <= RING_ID + 11; id++) {
                    sell(items.hold(inventory, items.template(id, "is_stackable", true), 1), 1);
                }
                sell(line(items.hold(inventory, arrows, 1), 1), line(last, 1));

                assertThat(Refunds.of(player).getItems()).hasSize(12).endsWith(last);
                assertThat(Refunds.of(player).getItemByItemId(RING_ID + 1)).isNull();
            });
        }

        @Test
        void refund_shouldGiveBackTheItemThatWasSold_forItsPrice() {
            WorldLoopExtension.runInPass(() -> {
                final Item sold = items.hold(inventory, ring, 1);
                sold.setEnchantLevel(5);
                sold.setElementAttr(Elementals.FIRE, 100);
                items.hold(inventory, adena, 100);
                openAndSell(sold, 1);
                assertThat(inventory.getItemByItemId(RING_ID)).isNull();

                takeBack(0);

                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(sold.getEnchantLevel()).isEqualTo(5);
                assertThat(sold.getElementals()).hasSize(1);
                assertThat(inventory.getAdena()).isEqualTo(100);
                assertThat(Refunds.of(player).getSize()).isZero();
            });
        }

        @Test
        void aServerWithoutResale_shouldTakeItemsForNothing_andGiveThemBackSo() {
            MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE = true;

            WorldLoopExtension.runInPass(() -> {
                final Item sold = items.hold(inventory, ring, 1);
                openAndSell(sold, 1);
                assertThat(inventory.getAdena()).isZero();

                takeBack(0);
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
            });
        }

        @Test
        void refund_shouldTakeNoAdena_whenTheBagIsFull() {
            WorldLoopExtension.runInPass(() -> {
                openAndSell(items.hold(inventory, ring, 1), 1);
                items.hold(inventory, adena, 100);
                when(player.getInventoryLimit()).thenReturn(1);

                takeBack(0);

                assertThat(inventory.getAdena()).isEqualTo(600);
                assertThat(Refunds.of(player).getSize()).isEqualTo(1);
            });

            verify(player).tell(MessageKey.YOUR_INVENTORY_IS_FULL);
        }

        @ParameterizedTest(name = "positions {0} and {1} of one")
        @CsvSource({"0, 0", "0, 1", "-1, 0"})
        void refund_shouldGiveNothing_forAPositionThatIsNotThere(int first, int second) {
            WorldLoopExtension.runInPass(() -> {
                openAndSell(items.hold(inventory, ring, 1), 1);

                takeBack(first, second);

                assertThat(inventory.getAdena()).isEqualTo(500);
                assertThat(Refunds.of(player).getSize()).isEqualTo(1);
            });
        }
    }

    /** An unlimited product of the price and five rings; a second call for the same list is a reload. */
    private BuyListHolder offers(int listId, long price) {
        final BuyListHolder list = new BuyListHolder(listId);
        list.addAllowedNpc(MERCHANT_NPC_ID);
        list.addProduct(new Product(listId, arrows, price, 0, -1));
        list.addProduct(limited);
        when(lists.getBuyList(listId)).thenReturn(list);
        return list;
    }

    private long count(int template) {
        return inventory.getInventoryItemCount(template, -1);
    }

    private void assertHeld(long money, long bought) {
        assertThat(inventory.getAdena()).isEqualTo(money);
        assertThat(count(ARROW_ID)).isEqualTo(bought);
    }

    private ShopOffersShown offersShown() {
        return told(ShopOffersShown.class);
    }

    private long shownPrice(int template) {
        return offersShown().offers().stream()
                .filter(offer -> offer.itemTemplateId() == template)
                .findFirst()
                .orElseThrow()
                .price();
    }

    /** The last one. */
    private <E extends ViewEvent> E told(Class<E> type) {
        return told().stream().filter(type::isInstance).map(type::cast).toList().getLast();
    }

    private List<Object> told() {
        return mockingDetails(player).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("tell"))
                .map(call -> call.<Object>getArgument(0))
                .toList();
    }

    private static BuyFromShop.Line arrows(long count) {
        return new BuyFromShop.Line(ARROW_ID, count);
    }

    private static BuyFromShop.Line rings(long count) {
        return new BuyFromShop.Line(RING_ID, count);
    }

    private void buy(BuyFromShop.Line... lines) {
        shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
        buyFrom(LIST_ID, lines);
    }

    private void buyFrom(int listId, BuyFromShop.Line... lines) {
        assertClosesTheWindow(
                () -> new BuyFromShopHandler(shops).handle(player, new BuyFromShop(listId, List.of(lines))));
    }

    private void openAndSell(Item item, long count) {
        shops.open(merchant, player, LIST_ID, ShopTerms.MERCHANT);
        sell(item, count);
        assertThat(told(ShopSellListShown.class).afterDeal()).isTrue();
    }

    private void sell(Item item, long count) {
        sell(line(item, count));
    }

    private void sell(SellToShop.Line... lines) {
        assertClosesTheWindow(
                () -> new SellToShopHandler(shops).handle(player, new SellToShop(LIST_ID, List.of(lines))));
    }

    private static SellToShop.Line line(Item item, long count) {
        return new SellToShop.Line(item.getObjectId(), count);
    }

    private void takeBack(Integer... positions) {
        assertClosesTheWindow(
                () -> new TakeRefundHandler(shops).handle(player, new TakeRefund(LIST_ID, List.of(positions))));
    }

    /**
     * Whatever comes of the deal: the client has locked its buttons until then, also those of a window shown over it. And
     * before a word of the server, since the client says "Transaction completed." as it closes the window.
     */
    private void assertClosesTheWindow(Runnable deal) {
        final int before = told().size();
        deal.run();
        assertThat(told().stream()
                        .skip(before)
                        .filter(event -> (event instanceof ShopSellListShown)
                                || (event instanceof ShopOffersShown)
                                || (event instanceof ServerText)
                                || (event instanceof MessageKey))
                        .findFirst())
                .get(InstanceOfAssertFactories.type(ShopSellListShown.class))
                .returns(true, ShopSellListShown::afterDeal);
    }
}
