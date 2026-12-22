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
            case PLAIN_TEXT -> 1_983;
            case CANNOT_RESTART_IN_COMBAT -> 102;
            case CANNOT_LOGOUT_IN_COMBAT -> 101;
            case OBSERVERS_CANNOT_PARTICIPATE -> 781;
            case REPORTED_AS_ILLEGAL_PROGRAM -> 2_485;
            case TARGET_LOCKED -> 563;
            case OTHER_TARGET_LOCKED -> 564;
            case CHAT_INPUT_SPAM_BAN -> 1_078;
            case CANNOT_SHOUT_WITH_CURSED_WEAPON -> 2_085;
            case CHAT_BLOCKED_ILLEGAL_PROGRAM -> 2_483;
            case CHAT_PROHIBITED -> 147;
            case ACCOUNT_LOGGED_IN_ELSEWHERE -> 421;
            case MESSAGE_REFUSAL_MODE -> 176;
            case PLAYER_NOT_ONLINE -> 145;
            case NOT_IN_PETITION_CHAT -> 745;
            case CLAN_HALL_AUCTION_ENDED -> 2_173;
            case ADENA_EARNED -> 52;
            case ITEM_EARNED -> 54;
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
            case FISHING_LINE_CAST -> 1_461;
            case FISHING_BAIT_LOST -> 1_452;
            case FISHING_LINE_REELED_IN -> 1_460;
            case FISH_BITES -> 1_449;
            case FISH_STOLE_THE_BAIT -> 1_451;
            case FISH_SPAT_OUT_THE_HOOK -> 1_450;
            case FISH_RESISTS -> 1_464;
            // The client has no text of its own for a fished up monster.
            case FISH_CAUGHT, FISHED_UP_A_MONSTER -> 1_469;
            case PUMPING_HURTS_FISH -> 1_465;
            case PUMPING_HEALS_FISH -> 1_466;
            case PUMPING_PENALTY -> 1_672;
            case REELING_HURTS_FISH -> 1_467;
            case REELING_HEALS_FISH -> 1_468;
            case REELING_PENALTY -> 1_671;
            case BOOKMARK_IN_BATTLE -> 2_348;
            case BOOKMARK_IN_SIEGE -> 2_349;
            case BOOKMARK_IN_DUEL -> 2_350;
            case BOOKMARK_WHILE_FLYING -> 2_351;
            case BOOKMARK_IN_THE_OLYMPIAD -> 2_352;
            case BOOKMARK_WHILE_PARALYZED -> 2_353;
            case BOOKMARK_WHILE_DEAD -> 2_354;
            case BOOKMARK_UNDER_WATER -> 2_356;
            case BOOKMARK_NO_TELEPORT_FROM_HERE -> 2_355;
            case BOOKMARK_NO_SAVING_HERE -> 2_410;
            case BOOKMARKS_FULL -> 2_358;
            case BOOKMARK_TELEPORT_ITEM_MISSING -> 2_359;
            case BOOKMARK_FLAG_MISSING -> 6_501;
            case INCORRECT_ITEM_COUNT -> 351;
            case PRIVATE_STORE_NOT_HERE -> 1_296;
            case EXCHANGE_REQUESTED -> 118;
            case EXCHANGE_DENIED -> 119;
            case EXCHANGE_BEGINS -> 120;
            case EXCHANGE_PARTNER_CONFIRMED -> 121;
            case EXCHANGE_CONFIRMED_ALREADY -> 122;
            case EXCHANGE_DONE -> 123;
            case EXCHANGE_CANCELLED -> 124;
            case EXCHANGING_ALREADY -> 142;
            case EXCHANGES_WITH_ANOTHER -> 143;
            case OTHER_REPORTED_AS_ILLEGAL_PROGRAM -> 2_481;
            case PRIVATE_STORE_FORBIDS_EXCHANGE -> 1_065;
            case ON_IGNORE_LIST -> 619;
            case NOT_AUTHORIZED -> 794;
            case INCORRECT_TARGET -> 144;
            case INVALID_TARGET -> 109;
            case TARGET_OUT_OF_RANGE -> 22;
            case NOTHING_HAPPENED -> 61;
            case WEIGHT_LIMIT_EXCEEDED -> 422;
            case INVENTORY_FULL -> 129;
            case ADENA_LIMIT_EXCEEDED -> 403;
        };
    }
}
