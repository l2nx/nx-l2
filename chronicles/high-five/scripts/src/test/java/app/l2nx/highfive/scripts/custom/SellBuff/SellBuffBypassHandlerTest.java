/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.SellBuff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.custom.SellBuffsConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.util.LocationUtil;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("SellBuffsConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class SellBuffBypassHandlerTest {
    private static final int SKILL_ID = 1040;
    private static final int SELLER_ID = 77;
    private static final int PAYMENT_ID = 57;
    private static final long PRICE = 500;

    private final SellBuffBypassHandler handler = mock(SellBuffBypassHandler.class, CALLS_REAL_METHODS);
    private final Player seller = mock(Player.class);
    private final Player buyer = mock(Player.class);
    private final PlayerInventory sellerInventory = mock(PlayerInventory.class);
    private final PlayerInventory buyerInventory = mock(PlayerInventory.class);
    private final Skill skill = mock(Skill.class);
    private final SellBuffsManager manager = mock(SellBuffsManager.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private boolean enabled;
    private long minPrice;
    private long maxPrice;
    private int maxBuffs;
    private int paymentId;

    @BeforeEach
    void sellerOffersABuff() {
        when(skill.getId()).thenReturn(SKILL_ID);
        when(seller.getKnownSkill(SKILL_ID)).thenReturn(skill);
        when(seller.getInventory()).thenReturn(sellerInventory);
        when(buyer.getInventory()).thenReturn(buyerInventory);
        when(buyer.getSummon()).thenReturn(mock(Summon.class));
        when(buyerInventory.getInventoryItemCount(PAYMENT_ID, -1)).thenReturn(PRICE);

        final MockedStatic<World> world = track(mockStatic(World.class));
        world.when(() -> World.getPlayer(SELLER_ID)).thenReturn(seller);
        final MockedStatic<LocationUtil> locations = track(mockStatic(LocationUtil.class));
        locations
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        final MockedStatic<SellBuffsManager> instance = track(mockStatic(SellBuffsManager.class));
        instance.when(SellBuffsManager::getInstance).thenReturn(manager);
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(PAYMENT_ID)).thenReturn(mock(ItemTemplate.class));
        final MockedStatic<ItemData> items = track(mockStatic(ItemData.class));
        items.when(ItemData::getInstance).thenReturn(data);

        enabled = SellBuffsConfig.SELLBUFF_ENABLED;
        minPrice = SellBuffsConfig.SELLBUFF_MIN_PRICE;
        maxPrice = SellBuffsConfig.SELLBUFF_MAX_PRICE;
        maxBuffs = SellBuffsConfig.SELLBUFF_MAX_BUFFS;
        paymentId = SellBuffsConfig.SELLBUFF_PAYMENT_ID;
        SellBuffsConfig.SELLBUFF_ENABLED = true;
        SellBuffsConfig.SELLBUFF_MIN_PRICE = 100;
        SellBuffsConfig.SELLBUFF_MAX_PRICE = 1_000;
        SellBuffsConfig.SELLBUFF_MAX_BUFFS = 15;
        SellBuffsConfig.SELLBUFF_PAYMENT_ID = PAYMENT_ID;
    }

    @AfterEach
    void tearDown() {
        statics.forEach(MockedStatic::close);
        SellBuffsConfig.SELLBUFF_ENABLED = enabled;
        SellBuffsConfig.SELLBUFF_MIN_PRICE = minPrice;
        SellBuffsConfig.SELLBUFF_MAX_PRICE = maxPrice;
        SellBuffsConfig.SELLBUFF_MAX_BUFFS = maxBuffs;
        SellBuffsConfig.SELLBUFF_PAYMENT_ID = paymentId;
    }

    @Nested
    class Price {
        @ParameterizedTest(name = "{0}")
        @CsvSource({"-1, Too small price", "99, Too small price", "1001, Too big price", "99999999999, Too big price"})
        void changePrice_shouldKeepThePrice_whenTheNewOneIsOutsideTheLimits(String price, String answer) {
            WorldLoopExtension.runInPass(() -> BuffSales.setOffer(seller, SKILL_ID, PRICE));

            say(seller, "sellbuffchangeprice " + SKILL_ID + " " + price);

            assertThat(offers()).containsExactly(new BuffOffer(SKILL_ID, PRICE));
            verify(seller).sendMessage(startsWith(answer));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({"-1, Too small price", "99, Too small price", "1001, Too big price", "99999999999, Too big price"})
        void addSkill_shouldOfferNothing_whenThePriceIsOutsideTheLimits(String price, String answer) {
            say(seller, "sellbuffaddskill " + SKILL_ID + " " + price);

            assertThat(offers()).isEmpty();
            verify(seller).sendMessage(startsWith(answer));
        }
    }

    @Nested
    class Start {
        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void start_shouldOpenTheSale_onlyWhereTheSellerMayHaveAStore(boolean allowed) {
            WorldLoopExtension.runInPass(() -> BuffSales.setOffer(seller, SKILL_ID, PRICE));
            when(manager.canStartSellBuffs(seller)).thenReturn(allowed);

            say(seller, "sellbuffstart Cheap");

            verify(manager, times(allowed ? 1 : 0)).startSellBuffs(eq(seller), any());
        }
    }

    @Nested
    class Buy {
        @BeforeEach
        void openTheShop() {
            WorldLoopExtension.runInPass(() -> {
                BuffSales.setOffer(seller, SKILL_ID, PRICE);
                BuffSales.open(seller);
            });
            when(sellerInventory.hasRoomForAdena(PRICE)).thenReturn(true);
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldTakeNothing_whenTheSellerCannotHoldThePrice(String command) {
            when(sellerInventory.hasRoomForAdena(PRICE)).thenReturn(false);

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            verify(buyerInventory, never()).planTake(anyInt(), anyLong(), anyBoolean(), any());
            verify(skill, never()).activateSkill(any(Creature.class), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldPayTheSellerNothing_whenThePaymentWasNotTaken(String command) {
            when(buyerInventory.planTake(eq(PAYMENT_ID), eq(PRICE), eq(true), any()))
                    .thenReturn(1L);

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            verify(sellerInventory, never()).addItem(any(), anyInt(), anyLong(), any(), any());
            verify(skill, never()).activateSkill(any(Creature.class), any());
        }

        @Test
        void buySkill_shouldTakeNothing_whenThePriceIsNotTheOneTheBuyerHasSeen() {
            say(buyer, "sellbuffbuyskill " + SELLER_ID + " " + SKILL_ID + " " + (PRICE - 1));

            verify(buyerInventory, never()).planTake(anyInt(), anyLong(), anyBoolean(), any());
            verify(skill, never()).activateSkill(any(Creature.class), any());
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldTakeThePaymentAndPayTheSeller_inOneMove(String command) {
            final List<String> actual = new ArrayList<>();
            when(buyerInventory.planTake(eq(PAYMENT_ID), eq(PRICE), eq(true), any()))
                    .thenAnswer(_ -> {
                        actual.add("payment taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return 0L;
                    });
            when(sellerInventory.addItem(eq(ItemProcessType.QUEST), eq(PAYMENT_ID), eq(PRICE), any(), any()))
                    .thenAnswer(_ -> {
                        actual.add("seller paid, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return null;
                    });

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            assertThat(actual).containsExactly("payment taken, moving true", "seller paid, moving true");
            verify(skill).activateSkill(any(Creature.class), any());
        }
    }

    private <T> MockedStatic<T> track(MockedStatic<T> mocked) {
        statics.add(mocked);
        return mocked;
    }

    private List<BuffOffer> offers() {
        return WorldLoopExtension.callInPass(() -> BuffSales.offersOf(seller));
    }

    private void say(Player player, String command) {
        WorldLoopExtension.runInPass(() -> handler.onCommand(command, player, null));
    }
}
