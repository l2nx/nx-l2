/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import java.util.List;
import lombok.Builder;

/**
 * One line of a multisell, as it is shown and as it is dealt.
 *
 * @param stackable whether several can be had in one deal
 * @param tax the part of the price that goes to the castle
 */
@Builder(toBuilder = true)
public record MultisellOffer(
        int entryId, boolean stackable, List<MultisellGood> price, List<MultisellGood> products, long tax) {
    public MultisellOffer {
        price = List.copyOf(price);
        products = List.copyOf(products);
    }
}
