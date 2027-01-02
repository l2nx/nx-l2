/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.shop.PrimeShopManager;
import app.l2nx.highfive.shop.view.MallProduct;
import app.l2nx.highfive.shop.view.MallProductShown;
import app.l2nx.highfive.shop.view.RecentMallProductsShown;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class MallHandlersTest {
    private static final int PLAYER = 7;
    private static final int SWORD = 1;
    private static final int SOLD_OUT_OF_THE_DATA = 2;

    private final Player player = mock(Player.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final PrimeShopManager purchases = mock(PrimeShopManager.class);
    private final MockedStatic<PrimeShopData> data = mockStatic(PrimeShopData.class);
    private final MockedStatic<PrimeShopManager> managers = mockStatic(PrimeShopManager.class);

    @BeforeEach
    void aMallWithASword() {
        final PrimeShopProductHolder sword = mock(PrimeShopProductHolder.class);
        when(sword.getProductId()).thenReturn(SWORD);
        when(sword.getCategory()).thenReturn(6);
        when(sword.getPrice()).thenReturn(100);
        final PrimeShopData products = mock(PrimeShopData.class);
        when(products.getProduct(SWORD)).thenReturn(sword);
        data.when(PrimeShopData::getInstance).thenReturn(products);
        managers.when(PrimeShopManager::getInstance).thenReturn(purchases);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(PacketLimit.COSTLY_READ)).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(player.getObjectId()).thenReturn(PLAYER);
        when(player.isOnline()).thenReturn(true);
    }

    @AfterEach
    void closeStatics() {
        managers.close();
        data.close();
    }

    private void bought(List<Integer> productIds) {
        doAnswer(call -> {
                    call.<Consumer<List<Integer>>>getArgument(1).accept(productIds);
                    return null;
                })
                .when(purchases)
                .findPurchasedProductIds(eq(PLAYER), any());
    }

    @Test
    void product_shouldBeAnswered_onlyWhenItExists() {
        new ShowMallProductHandler().handle(player, new ShowMallProduct(SOLD_OUT_OF_THE_DATA));
        verify(player, never()).tell(any(ViewEvent.class));

        new ShowMallProductHandler().handle(player, new ShowMallProduct(SWORD));
        verify(player).tell(any(MallProductShown.class));
    }

    @Test
    void recent_shouldNameEachProductOnce_andNoneThatIsGone() {
        bought(List.of(SWORD, SOLD_OUT_OF_THE_DATA, SWORD));

        new ShowRecentMallProductsHandler().handle(player, ShowRecentMallProducts.INSTANCE);

        verify(player)
                .tell(new RecentMallProductsShown(List.of(
                        MallProduct.builder().id(SWORD).category(6).price(100).build())));
    }

    @ParameterizedTest(name = "bought product {0}, online {1}, in time {2}")
    @CsvSource({"2, true, true", "1, false, true", "1, true, false"})
    void recent_shouldAnswerNothing(int product, boolean online, boolean inTime) {
        bought(List.of(product));
        when(player.isOnline()).thenReturn(online);
        when(limits.admits(PacketLimit.COSTLY_READ)).thenReturn(inTime);

        new ShowRecentMallProductsHandler().handle(player, ShowRecentMallProducts.INSTANCE);

        verify(player, never()).tell(any(ViewEvent.class));
    }
}
