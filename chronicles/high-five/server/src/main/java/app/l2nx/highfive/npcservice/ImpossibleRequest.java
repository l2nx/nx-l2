/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npcservice;

/** What no honest client sends. The server refuses it before anything changes and writes it to {@link RefusalLog}. */
public enum ImpossibleRequest {
    ABANDON_QUEST,
    CHAT_CHANNEL,
    CHAT_WITHOUT_TEXT,
    COMMAND_OF_A_WALKER,
    CRYSTALLIZE_COUNT,
    DESTROY_COUNT,
    DROP_COUNT,
    EVOLUTION_OF_A_DEAD_PET,
    PREMIUM_ITEM,
    PRICE_OF_SEEDS,
    RIFT,
    TRY_ON
}
