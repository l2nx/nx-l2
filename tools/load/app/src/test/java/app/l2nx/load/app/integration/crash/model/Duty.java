/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash.model;

/** Something the client is told of, which has to happen in a round before the kill. */
public enum Duty {
    EXCHANGE,
    DROP,
    PICK_UP,
    GIVE_TO_PET,
    TAKE_FROM_PET,
    LET_PET_PICK_UP,
    FEED_PET,
    CALL_PET_BACK,
    DEPOSIT,
    WITHDRAW,
    DEPOSIT_FOR_CLAN,
    WITHDRAW_FROM_CLAN,
    SEND_FREIGHT,
    SEND_MAIL,
    RECEIVE_MAIL,
    RETURN_MAIL,
    CANCEL_MAIL,
    BUY_FROM_STORE,
    BUY_PACKAGE,
    SELL_TO_STORE,
    ORDER_IN_WORKSHOP,
    CRAFT_FOR_ONESELF,
    EXCHANGE_WITH_NPC
}
