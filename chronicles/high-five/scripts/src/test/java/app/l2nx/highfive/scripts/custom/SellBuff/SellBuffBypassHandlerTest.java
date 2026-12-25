/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.custom.SellBuff;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.SellBuffsConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.SellBuffsManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ScriptText;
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
@ResourceLock("GameSettings.ITEM")
class SellBuffBypassHandlerTest {
    private static final int SKILL_ID = 1040;
    private static final int SELLER_ID = 77;
    private static final int PAYMENT_ID = 57;
    private static final int STONE_ID = 20_000_090;
    private static final long PRICE = 500;

    private final SellBuffBypassHandler handler = mock(SellBuffBypassHandler.class, CALLS_REAL_METHODS);
    private HeldItems items;
    private Player seller;
    private Player buyer;
    private EtcItem payment;
    private final Skill skill = mock(Skill.class);
    private final SellBuffsManager manager = mock(SellBuffsManager.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private boolean enabled;
    private long minPrice;
    private long maxPrice;
    private int maxBuffs;
    private int paymentId;
    private final ChangedSetting<ItemSettings> maxAdena = ChangedSetting.of(GameSettings.ITEM, "max-adena=1000000");

    @BeforeEach
    void sellerOffersABuff() {
        items = new HeldItems();
        payment = items.template(PAYMENT_ID, "is_stackable", true);
        seller = items.player(80, 80, 1000);
        buyer = items.player(80, 80, 1000);
        when(skill.getId()).thenReturn(SKILL_ID);
        when(seller.getKnownSkill(SKILL_ID)).thenReturn(skill);
        when(buyer.getSummon()).thenReturn(mock(Summon.class));

        final MockedStatic<World> world = track(mockStatic(World.class, CALLS_REAL_METHODS));
        world.when(() -> World.getPlayer(SELLER_ID)).thenReturn(seller);
        final MockedStatic<LocationUtil> locations = track(mockStatic(LocationUtil.class));
        locations
                .when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        final MockedStatic<SellBuffsManager> instance = track(mockStatic(SellBuffsManager.class));
        instance.when(SellBuffsManager::getInstance).thenReturn(manager);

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
        items.close();
        maxAdena.close();
        SellBuffsConfig.SELLBUFF_ENABLED = enabled;
        SellBuffsConfig.SELLBUFF_MIN_PRICE = minPrice;
        SellBuffsConfig.SELLBUFF_MAX_PRICE = maxPrice;
        SellBuffsConfig.SELLBUFF_MAX_BUFFS = maxBuffs;
        SellBuffsConfig.SELLBUFF_PAYMENT_ID = paymentId;
    }

    @Nested
    class Price {
        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "-1, BUFF_PRICE_TOO_LOW",
            "99, BUFF_PRICE_TOO_LOW",
            "1001, BUFF_PRICE_TOO_HIGH",
            "99999999999, BUFF_PRICE_TOO_HIGH"
        })
        void changePrice_shouldKeepThePrice_whenTheNewOneIsOutsideTheLimits(String price, ScriptText answer) {
            WorldLoopExtension.runInPass(() -> BuffSales.setOffer(seller, SKILL_ID, PRICE));

            say(seller, "sellbuffchangeprice " + SKILL_ID + " " + price);

            assertThat(offers()).containsExactly(new BuffOffer(SKILL_ID, PRICE));
            verify(seller).tell(argThat((ServerTextShown text) -> text.key() == answer));
        }

        @ParameterizedTest(name = "{0}")
        @CsvSource({
            "-1, BUFF_PRICE_TOO_LOW",
            "99, BUFF_PRICE_TOO_LOW",
            "1001, BUFF_PRICE_TOO_HIGH",
            "99999999999, BUFF_PRICE_TOO_HIGH"
        })
        void addSkill_shouldOfferNothing_whenThePriceIsOutsideTheLimits(String price, ScriptText answer) {
            say(seller, "sellbuffaddskill " + SKILL_ID + " " + price);

            assertThat(offers()).isEmpty();
            verify(seller).tell(argThat((ServerTextShown text) -> text.key() == answer));
        }
    }

    @Nested
    class Remove {
        @ParameterizedTest(name = "known {0}")
        @ValueSource(booleans = {true, false})
        void remove_shouldWithdrawTheOffer_alsoWhenItsSkillIsGone(boolean known) {
            final SkillData skills = mock(SkillData.class);
            when(skills.getSkill(SKILL_ID, 1)).thenReturn(skill);
            track(mockStatic(SkillData.class)).when(SkillData::getInstance).thenReturn(skills);
            when(seller.getKnownSkill(SKILL_ID)).thenReturn(known ? skill : null);
            WorldLoopExtension.runInPass(() -> BuffSales.setOffer(seller, SKILL_ID, PRICE));

            say(seller, "sellbuffremove " + SKILL_ID);

            assertThat(offers()).isEmpty();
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
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldTakeNothing_whenTheSellerCannotHoldThePrice(String command) {
            hold(buyer, PRICE);
            hold(seller, GameSettings.ITEM.get().maxAdena() - PRICE + 1);

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            assertSold(false, PRICE, GameSettings.ITEM.get().maxAdena() - PRICE + 1);
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldPayTheSellerNothing_whenTheBuyerHasTooLittle(String command) {
            hold(buyer, PRICE - 1);

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            assertSold(false, PRICE - 1, 0);
        }

        @Test
        void buySkill_shouldTakeNothing_whenThePriceIsNotTheOneTheBuyerHasSeen() {
            hold(buyer, PRICE);

            say(buyer, "sellbuffbuyskill " + SELLER_ID + " " + SKILL_ID + " " + (PRICE - 1));

            assertSold(false, PRICE, 0);
        }

        @ParameterizedTest
        @ValueSource(strings = {"sellbuffbuyskill", "sellbuffbuyskillPet"})
        void buySkill_shouldTakeThePaymentAndPayTheSeller(String command) {
            hold(buyer, 3 * PRICE);

            say(buyer, command + " " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            assertSold(true, 2 * PRICE, PRICE);
        }

        @Test
        void buySkill_shouldUseUpWhatTheSkillNeeds() {
            final EtcItem stone = items.template(STONE_ID, "is_stackable", true);
            when(skill.getItemConsumeId()).thenReturn(STONE_ID);
            when(skill.getItemConsumeCount()).thenReturn(2);
            hold(buyer, PRICE);
            WorldLoopExtension.runInPass(() -> items.hold(seller.getInventory(), stone, 5));

            say(buyer, "sellbuffbuyskill " + SELLER_ID + " " + SKILL_ID + " " + PRICE);

            assertSold(true, 0, PRICE);
            assertThat(held(seller, STONE_ID)).isEqualTo(3);
        }

        private void hold(Player player, long count) {
            WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), payment, count));
        }

        private void assertSold(boolean sold, long left, long earned) {
            assertThat(held(buyer, PAYMENT_ID)).isEqualTo(left);
            assertThat(held(seller, PAYMENT_ID)).isEqualTo(earned);
            verify(skill, times(sold ? 1 : 0)).activateSkill(any(Creature.class), any());
        }

        private long held(Player player, int itemId) {
            return WorldLoopExtension.<Long>callInPass(
                    () -> player.getInventory().getInventoryItemCount(itemId, -1));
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
