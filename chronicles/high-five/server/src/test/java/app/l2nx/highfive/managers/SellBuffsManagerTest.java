/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.BuffSales;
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
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SellBuffsManagerTest {
    private static final int SELLER_ID = 2;
    private static final int SKILL_ID = 1204;

    private final SellBuffsManager manager = new SellBuffsManager();
    private final Player seller = WorldTestObjects.player(SELLER_ID);
    private final List<String> shown = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void showPagesThatHoldOnlyTheList() {
        when(seller.getSellList()).thenReturn(mock(TradeList.class));
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), any())).thenReturn("%list%");
        final MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
        statics.add(cache);
        cache.when(HtmCache::getInstance).thenReturn(pages);
        final MockedStatic<CommunityBoardHandler> board = mockStatic(CommunityBoardHandler.class);
        statics.add(board);
        board.when(() -> CommunityBoardHandler.separateAndSend(any(), any()))
                .thenAnswer(call -> shown.add(call.getArgument(0)));
        final MockedStatic<ItemData> items = mockStatic(ItemData.class);
        statics.add(items);
        items.when(ItemData::getInstance).thenReturn(mock(ItemData.class));
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Nested
    class StartSellBuffs {
        @Test
        void startSellBuffs_shouldLeaveTheSaleOpen() {
            doCallRealMethod().when(seller).setPrivateStoreType(any());

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                manager.startSellBuffs(seller, "Buffs");
                return BuffSales.isOpen(seller);
            });

            assertThat(actual).isTrue();
        }
    }

    @Nested
    class SendBuffMenu {
        @Test
        void sendBuffMenu_shouldPutThePriceIntoTheLinksOfAPurchase() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(SKILL_ID);
            when(seller.getKnownSkill(SKILL_ID)).thenReturn(skill);

            WorldLoopExtension.runInPass(() -> {
                BuffSales.setOffer(seller, SKILL_ID, 5_000);
                BuffSales.open(seller);
                manager.sendBuffMenu(mock(Player.class), seller, 0);
            });

            assertThat(shown)
                    .singleElement()
                    .asString()
                    .contains("sellbuffbuyskill 2 1204 5000 0\"", "sellbuffbuyskillPet 2 1204 5000 0\"");
        }
    }
}
