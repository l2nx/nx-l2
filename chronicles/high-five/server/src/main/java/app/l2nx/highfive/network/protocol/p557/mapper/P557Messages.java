/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.message.MessageKey;

/** Message keys to the 557 client's own message ids, each compared with the text that client shows. */
final class P557Messages {
    private P557Messages() {}

    static int id(MessageKey key) {
        return switch (key) {
            case CANNOT_MOVE_TOO_ENCUMBERED -> 555;
            case CANNOT_MOVE_WHILE_SPEAKING_TO_NPC -> 3_226;
            case CANNOT_RESTART_IN_COMBAT -> 102;
            case CHAT_INPUT_SPAM_BAN -> 1_078;
            case CANNOT_SHOUT_WITH_CURSED_WEAPON -> 2_085;
            case CHAT_BLOCKED_ILLEGAL_PROGRAM -> 2_483;
            case CHAT_PROHIBITED -> 147;
            case ACCOUNT_LOGGED_IN_ELSEWHERE -> 421;
            case MESSAGE_REFUSAL_MODE -> 176;
            case PLAYER_NOT_ONLINE -> 145;
            case NOT_IN_PETITION_CHAT -> 745;
            case CLAN_HALL_AUCTION_ENDED -> 2_173;
            case ITEMS_EARNED -> 53;
            case HENNA_ERASED -> 878;
            case VITALITY_DECREASED -> 2_316;
            case VITALITY_INCREASED -> 2_315;
            case VITALITY_EXHAUSTED -> 2_317;
            case VITALITY_AT_MAXIMUM -> 2_314;
            case RECOMMENDATIONS_OBTAINED -> 3_207;
            case INVENTORY_NEARLY_FULL -> 1_118;
            case PURCHASE_AGAIN_IN_HOURS_AND_MINUTES -> 2_034;
            case PURCHASE_AGAIN_IN_MINUTES -> 2_035;
            case IN_ANOTHER_INSTANCE_ZONE -> 2_105;
            case INSTANCE_ZONE_RESTRICTED -> 2_720;
            case NEVIT_BLESSING_STARTS_TO_SHOW -> 3_267;
            case NEVIT_BLESSING_GROWS -> 3_268;
            case NEVIT_BLESSING_IS_NEAR -> 3_269;
            case NEVIT_BLESSED -> 3_266;
            case NEVIT_BLESSING_ENDED -> 3_275;
        };
    }
}
