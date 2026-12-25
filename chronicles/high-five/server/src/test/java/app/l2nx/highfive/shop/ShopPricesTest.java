/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.mechanics.buylist.Product;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.RATES")
class ShopPricesTest {
    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);

    @BeforeEach
    void doubleTheTickets() {
        rateSettings.to("siege-guard-price=2");
    }

    @AfterEach
    void restore() {
        rateSettings.close();
    }

    @ParameterizedTest(name = "{0} for {1}, tax {2} %")
    @CsvSource({
        "NONE, 100, 0, 100",
        "CASTLE_GUARD, 100, 0, 200",
        "CASTLE_GUARD, 100, 30, 260",
        "NONE, 100, 30, 130",
        "NONE, 7, 15, 8"
    })
    void offer_shouldBeRoundedDownOnce_andFollowTheRateOfPostingTickets(
            EtcItemType type, long price, int tax, long expected) {
        final ItemTemplate item = mock(ItemTemplate.class);
        when(item.getItemType()).thenReturn(type);
        final Product product = mock(Product.class);
        when(product.getItem()).thenReturn(item);
        when(product.getPrice()).thenReturn(price);

        assertThat(ShopPrices.offer(product, tax)).isEqualTo(expected);
    }
}
