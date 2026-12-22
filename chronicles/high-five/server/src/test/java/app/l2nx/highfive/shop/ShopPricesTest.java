/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.mechanics.buylist.Product;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("RatesConfig")
class ShopPricesTest {
    private final float ticketRate = RatesConfig.RATE_SIEGE_GUARDS_PRICE;

    @BeforeEach
    void doubleTheTickets() {
        RatesConfig.RATE_SIEGE_GUARDS_PRICE = 2;
    }

    @AfterEach
    void restore() {
        RatesConfig.RATE_SIEGE_GUARDS_PRICE = ticketRate;
    }

    /** The posting tickets of mercenaries are the items 3960 to 4026. */
    @ParameterizedTest(name = "item {0} for {1}, tax {2} %")
    @CsvSource({"3959, 100, 0, 100", "3960, 100, 0, 200", "4026, 100, 30, 260", "4027, 100, 30, 130", "57, 7, 15, 8"})
    void offer_shouldBeRoundedDownOnce(int item, long price, int tax, long expected) {
        final Product product = mock(Product.class);
        when(product.getItemId()).thenReturn(item);
        when(product.getPrice()).thenReturn(price);

        assertThat(ShopPrices.offer(product, tax)).isEqualTo(expected);
    }
}
