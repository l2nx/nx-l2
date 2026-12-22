/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

/** What the server itself tells players. */
public enum ServerText implements TextKey {
    TRADE_PARTNER_REFUSES_TRADES,
    TRADING_TOO_FAST,
    CANNOT_TRADE_WHILE_CHAOTIC,
    CANNOT_TRADE_WITH_CHAOTIC_TARGET,
    CANNOT_TRADE_DURING_OLYMPIAD,
    CANNOT_TRADE_IN_JAIL,
    TRANSACTIONS_DISABLED,
    DEPOSITING_TOO_FAST,
    WITHDRAWING_TOO_FAST,
    WAREHOUSE_ADENA_LIMIT,
    CANNOT_USE_WAREHOUSE_WHILE_CHAOTIC,
    DESTROYING_TOO_FAST,
    CANNOT_USE_ITEM,
    CANNOT_DROP_IN_JAIL,
    CANNOT_DROP_WHILE_CASTING,
    CANNOT_USE_ITEMS_IN_JAIL,
    OVER_ENCHANTED_ITEMS,
    RESPECT_THE_RULES;

    @Override
    public String bundle() {
        return "server";
    }
}
