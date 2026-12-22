/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.SystemMessageId;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** Domain message keys to High Five system message ids; a key without an id fails the class initialization. */
public final class P267Messages {
    private static final Map<MessageKey, SystemMessageId> IDS = build();

    private P267Messages() {}

    public static SystemMessageId id(MessageKey key) {
        return IDS.get(key);
    }

    private static Map<MessageKey, SystemMessageId> build() {
        final Map<MessageKey, SystemMessageId> table = new EnumMap<>(MessageKey.class);
        table.put(MessageKey.CANNOT_MOVE_TOO_ENCUMBERED, SystemMessageId.YOU_CANNOT_MOVE_YOU_ARE_TOO_ENCUMBERED);
        table.put(
                MessageKey.CANNOT_MOVE_WHILE_SPEAKING_TO_NPC,
                SystemMessageId.YOU_CANNOT_MOVE_WHILE_SPEAKING_TO_AN_NPC_ONE_MOMENT_PLEASE);
        table.put(MessageKey.PLAIN_TEXT, SystemMessageId.S1_2);
        table.put(MessageKey.CANNOT_RESTART_IN_COMBAT, SystemMessageId.YOU_CANNOT_RESTART_WHILE_IN_COMBAT);
        table.put(MessageKey.CANNOT_LOGOUT_IN_COMBAT, SystemMessageId.YOU_CANNOT_EXIT_THE_GAME_WHILE_IN_COMBAT);
        table.put(MessageKey.OBSERVERS_CANNOT_PARTICIPATE, SystemMessageId.OBSERVERS_CANNOT_PARTICIPATE);
        table.put(
                MessageKey.REPORTED_AS_ILLEGAL_PROGRAM,
                SystemMessageId.YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_ACTIONS_HAVE_BEEN_RESTRICTED);
        table.put(MessageKey.TARGET_LOCKED, SystemMessageId.FAILED_TO_DISABLE_ATTACK_TARGET);
        table.put(MessageKey.OTHER_TARGET_LOCKED, SystemMessageId.FAILED_TO_CHANGE_ATTACK_TARGET);
        table.put(
                MessageKey.CHAT_INPUT_SPAM_BAN,
                SystemMessageId
                        .WHEN_A_USER_S_KEYBOARD_INPUT_EXCEEDS_A_CERTAIN_CUMULATIVE_SCORE_A_CHAT_BAN_WILL_BE_APPLIED_THIS_IS_DONE_TO_DISCOURAGE_SPAMMING_PLEASE_AVOID_POSTING_THE_SAME_MESSAGE_MULTIPLE_TIMES_DURING_A_SHORT_PERIOD);
        table.put(
                MessageKey.CANNOT_SHOUT_WITH_CURSED_WEAPON,
                SystemMessageId.SHOUT_AND_TRADE_CHATTING_CANNOT_BE_USED_WHILE_POSSESSING_A_CURSED_WEAPON);
        table.put(
                MessageKey.CHAT_BLOCKED_ILLEGAL_PROGRAM,
                SystemMessageId.YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_CHATTING_IS_NOT_ALLOWED);
        table.put(MessageKey.CHAT_PROHIBITED, SystemMessageId.CHATTING_IS_CURRENTLY_PROHIBITED);
        table.put(
                MessageKey.ACCOUNT_LOGGED_IN_ELSEWHERE,
                SystemMessageId.ANOTHER_PERSON_HAS_LOGGED_IN_WITH_THE_SAME_ACCOUNT);
        table.put(MessageKey.MESSAGE_REFUSAL_MODE, SystemMessageId.THAT_PERSON_IS_IN_MESSAGE_REFUSAL_MODE);
        table.put(MessageKey.PLAYER_NOT_ONLINE, SystemMessageId.THAT_PLAYER_IS_NOT_ONLINE);
        table.put(MessageKey.NOT_IN_PETITION_CHAT, SystemMessageId.YOU_ARE_CURRENTLY_NOT_IN_A_PETITION_CHAT);
        table.put(MessageKey.CLAN_HALL_AUCTION_ENDED, SystemMessageId.S1_S_AUCTION_HAS_ENDED);
        table.put(MessageKey.ADENA_EARNED, SystemMessageId.YOU_HAVE_EARNED_S1_ADENA);
        table.put(MessageKey.ITEM_EARNED, SystemMessageId.YOU_HAVE_EARNED_S1);
        table.put(MessageKey.ITEMS_EARNED, SystemMessageId.YOU_HAVE_EARNED_S2_S1_S);
        table.put(MessageKey.HENNA_ERASED, SystemMessageId.THE_SYMBOL_HAS_BEEN_DELETED);
        table.put(MessageKey.VITALITY_DECREASED, SystemMessageId.YOUR_VITALITY_HAS_DECREASED);
        table.put(MessageKey.VITALITY_INCREASED, SystemMessageId.YOUR_VITALITY_HAS_INCREASED);
        table.put(MessageKey.VITALITY_EXHAUSTED, SystemMessageId.YOUR_VITALITY_IS_FULLY_EXHAUSTED);
        table.put(MessageKey.VITALITY_AT_MAXIMUM, SystemMessageId.YOUR_VITALITY_IS_AT_MAXIMUM);
        table.put(MessageKey.RECOMMENDATIONS_OBTAINED, SystemMessageId.YOU_OBTAINED_S1_RECOMMENDATION_S);
        table.put(
                MessageKey.INVENTORY_NEARLY_FULL,
                SystemMessageId
                        .UNABLE_TO_PROCESS_THIS_REQUEST_UNTIL_YOUR_INVENTORY_S_WEIGHT_AND_SLOT_COUNT_ARE_LESS_THAN_80_PERCENT_OF_CAPACITY);
        table.put(
                MessageKey.PURCHASE_AGAIN_IN_HOURS_AND_MINUTES,
                SystemMessageId.THERE_ARE_S1_HOURS_S_AND_S2_MINUTE_S_REMAINING_UNTIL_THE_ITEM_CAN_BE_PURCHASED_AGAIN);
        table.put(
                MessageKey.PURCHASE_AGAIN_IN_MINUTES,
                SystemMessageId.THERE_ARE_S1_MINUTE_S_REMAINING_UNTIL_THE_ITEM_CAN_BE_PURCHASED_AGAIN);
        table.put(
                MessageKey.IN_ANOTHER_INSTANCE_ZONE,
                SystemMessageId
                        .YOU_HAVE_ENTERED_ANOTHER_INSTANCE_ZONE_THEREFORE_YOU_CANNOT_ENTER_CORRESPONDING_DUNGEON);
        table.put(
                MessageKey.INSTANCE_ZONE_RESTRICTED,
                SystemMessageId
                        .INSTANT_ZONE_S1_S_ENTRY_HAS_BEEN_RESTRICTED_YOU_CAN_CHECK_THE_NEXT_POSSIBLE_ENTRY_TIME_BY_USING_THE_COMMAND_INSTANCEZONE);
        table.put(
                MessageKey.NEVIT_BLESSING_STARTS_TO_SHOW,
                SystemMessageId.YOU_ARE_STARTING_TO_FEEL_THE_EFFECTS_OF_NEVIT_S_ADVENT_BLESSING);
        table.put(
                MessageKey.NEVIT_BLESSING_GROWS,
                SystemMessageId
                        .YOU_ARE_FURTHER_INFUSED_WITH_THE_BLESSINGS_OF_NEVIT_CONTINUE_TO_BATTLE_EVIL_WHEREVER_IT_MAY_LURK);
        table.put(
                MessageKey.NEVIT_BLESSING_IS_NEAR,
                SystemMessageId.NEVIT_S_ADVENT_BLESSING_SHINES_STRONGLY_FROM_ABOVE_YOU_CAN_ALMOST_SEE_HIS_DIVINE_AURA);
        table.put(
                MessageKey.NEVIT_BLESSED,
                SystemMessageId
                        .THE_ANGEL_NEVIT_HAS_BLESSED_YOU_FROM_ABOVE_YOU_ARE_IMBUED_WITH_FULL_VITALITY_AS_WELL_AS_A_VITALITY_REPLENISHING_EFFECT_AND_SHOULD_YOU_DIE_YOU_WILL_NOT_LOSE_EXP);
        table.put(
                MessageKey.NEVIT_BLESSING_ENDED,
                SystemMessageId
                        .NEVIT_S_ADVENT_BLESSING_HAS_ENDED_CONTINUE_YOUR_JOURNEY_AND_YOU_WILL_SURELY_MEET_HIS_FAVOR_AGAIN_SOMETIME_SOON);
        table.put(MessageKey.FISHING_LINE_CAST, SystemMessageId.YOU_CAST_YOUR_LINE_AND_START_TO_FISH);
        table.put(MessageKey.FISHING_BAIT_LOST, SystemMessageId.THE_BAIT_HAS_BEEN_LOST_BECAUSE_THE_FISH_GOT_AWAY);
        table.put(MessageKey.FISHING_LINE_REELED_IN, SystemMessageId.YOU_REEL_YOUR_LINE_IN_AND_STOP_FISHING);
        table.put(MessageKey.FISH_BITES, SystemMessageId.YOU_VE_GOT_A_BITE);
        table.put(MessageKey.FISH_STOLE_THE_BAIT, SystemMessageId.YOUR_BAIT_WAS_STOLEN_BY_THAT_FISH);
        table.put(
                MessageKey.FISH_SPAT_OUT_THE_HOOK,
                SystemMessageId.THAT_FISH_IS_MORE_DETERMINED_THAN_YOU_ARE_IT_SPIT_THE_HOOK);
        table.put(MessageKey.FISH_RESISTS, SystemMessageId.THE_FISH_HAS_RESISTED_YOUR_ATTEMPT_TO_BRING_IT_IN);
        table.put(MessageKey.FISH_CAUGHT, SystemMessageId.YOU_CAUGHT_SOMETHING);
        table.put(
                MessageKey.FISHED_UP_A_MONSTER,
                SystemMessageId.YOU_CAUGHT_SOMETHING_SMELLY_AND_SCARY_MAYBE_YOU_SHOULD_THROW_IT_BACK);
        table.put(MessageKey.PUMPING_HURTS_FISH, SystemMessageId.YOUR_PUMPING_IS_SUCCESSFUL_CAUSING_S1_DAMAGE);
        table.put(
                MessageKey.PUMPING_HEALS_FISH,
                SystemMessageId.YOU_FAILED_TO_DO_ANYTHING_WITH_THE_FISH_AND_IT_REGAINS_S1_HP);
        table.put(MessageKey.PUMPING_PENALTY, SystemMessageId.YOUR_PUMPING_WAS_SUCCESSFUL_MASTERY_PENALTY_S1);
        table.put(MessageKey.REELING_HURTS_FISH, SystemMessageId.YOU_REEL_THAT_FISH_IN_CLOSER_AND_CAUSE_S1_DAMAGE);
        table.put(
                MessageKey.REELING_HEALS_FISH,
                SystemMessageId.YOU_FAILED_TO_REEL_THAT_FISH_IN_FURTHER_AND_IT_REGAINS_S1_HP);
        table.put(MessageKey.REELING_PENALTY, SystemMessageId.YOUR_REELING_WAS_SUCCESSFUL_MASTERY_PENALTY_S1);
        table.put(MessageKey.BOOKMARK_IN_BATTLE, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_DURING_A_BATTLE);
        table.put(
                MessageKey.BOOKMARK_IN_SIEGE,
                SystemMessageId
                        .YOU_CANNOT_USE_MY_TELEPORTS_WHILE_PARTICIPATING_A_LARGE_SCALE_BATTLE_SUCH_AS_A_CASTLE_SIEGE_FORTRESS_SIEGE_OR_HIDEOUT_SIEGE);
        table.put(MessageKey.BOOKMARK_IN_DUEL, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_DURING_A_DUEL);
        table.put(MessageKey.BOOKMARK_WHILE_FLYING, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_WHILE_FLYING);
        table.put(
                MessageKey.BOOKMARK_IN_THE_OLYMPIAD,
                SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_WHILE_PARTICIPATING_IN_AN_OLYMPIAD_MATCH);
        table.put(
                MessageKey.BOOKMARK_WHILE_PARALYZED,
                SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_WHILE_YOU_ARE_IN_A_PETRIFIED_OR_PARALYZED_STATE);
        table.put(MessageKey.BOOKMARK_WHILE_DEAD, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_WHILE_YOU_ARE_DEAD);
        table.put(MessageKey.BOOKMARK_UNDER_WATER, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_UNDERWATER);
        table.put(MessageKey.BOOKMARK_NO_TELEPORT_FROM_HERE, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_IN_THIS_AREA);
        table.put(MessageKey.BOOKMARK_NO_SAVING_HERE, SystemMessageId.YOU_CANNOT_USE_MY_TELEPORTS_TO_REACH_THIS_AREA);
        table.put(MessageKey.BOOKMARKS_FULL, SystemMessageId.YOU_HAVE_NO_SPACE_TO_SAVE_THE_TELEPORT_LOCATION);
        table.put(
                MessageKey.BOOKMARK_TELEPORT_ITEM_MISSING,
                SystemMessageId.YOU_CANNOT_TELEPORT_BECAUSE_YOU_DO_NOT_HAVE_A_TELEPORT_ITEM);
        table.put(
                MessageKey.BOOKMARK_FLAG_MISSING,
                SystemMessageId.YOU_CANNOT_BOOKMARK_THIS_LOCATION_BECAUSE_YOU_DO_NOT_HAVE_A_MY_TELEPORT_FLAG);
        table.put(MessageKey.INCORRECT_ITEM_COUNT, SystemMessageId.INCORRECT_ITEM_COUNT_2);
        table.put(MessageKey.PRIVATE_STORE_NOT_HERE, SystemMessageId.YOU_CANNOT_OPEN_A_PRIVATE_STORE_HERE);
        table.put(MessageKey.EXCHANGE_REQUESTED, SystemMessageId.YOU_HAVE_REQUESTED_A_TRADE_WITH_C1);
        table.put(MessageKey.EXCHANGE_DENIED, SystemMessageId.C1_HAS_DENIED_YOUR_REQUEST_TO_TRADE);
        table.put(MessageKey.EXCHANGE_BEGINS, SystemMessageId.YOU_BEGIN_TRADING_WITH_C1);
        table.put(MessageKey.EXCHANGE_PARTNER_CONFIRMED, SystemMessageId.C1_HAS_CONFIRMED_THE_TRADE);
        table.put(
                MessageKey.EXCHANGE_CONFIRMED_ALREADY,
                SystemMessageId.YOU_MAY_NO_LONGER_ADJUST_ITEMS_IN_THE_TRADE_BECAUSE_THE_TRADE_HAS_BEEN_CONFIRMED);
        table.put(MessageKey.EXCHANGE_DONE, SystemMessageId.YOUR_TRADE_WAS_SUCCESSFUL);
        table.put(MessageKey.EXCHANGE_CANCELLED, SystemMessageId.C1_HAS_CANCELLED_THE_TRADE);
        table.put(MessageKey.EXCHANGING_ALREADY, SystemMessageId.YOU_ARE_ALREADY_TRADING_WITH_SOMEONE);
        table.put(
                MessageKey.EXCHANGES_WITH_ANOTHER,
                SystemMessageId.C1_IS_ALREADY_TRADING_WITH_ANOTHER_PERSON_PLEASE_TRY_AGAIN_LATER);
        table.put(
                MessageKey.OTHER_REPORTED_AS_ILLEGAL_PROGRAM,
                SystemMessageId.C1_HAS_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_AND_IS_CURRENTLY_BEING_INVESTIGATED);
        table.put(
                MessageKey.PRIVATE_STORE_FORBIDS_EXCHANGE,
                SystemMessageId
                        .WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
        table.put(MessageKey.ON_IGNORE_LIST, SystemMessageId.S1_HAS_PLACED_YOU_ON_HIS_HER_IGNORE_LIST);
        table.put(MessageKey.NOT_AUTHORIZED, SystemMessageId.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
        table.put(MessageKey.INCORRECT_TARGET, SystemMessageId.THAT_IS_AN_INCORRECT_TARGET);
        table.put(MessageKey.INVALID_TARGET, SystemMessageId.INVALID_TARGET);
        table.put(MessageKey.TARGET_OUT_OF_RANGE, SystemMessageId.YOUR_TARGET_IS_OUT_OF_RANGE);
        table.put(MessageKey.NOTHING_HAPPENED, SystemMessageId.NOTHING_HAPPENED);
        table.put(MessageKey.WEIGHT_LIMIT_EXCEEDED, SystemMessageId.YOU_HAVE_EXCEEDED_THE_WEIGHT_LIMIT);
        table.put(MessageKey.INVENTORY_FULL, SystemMessageId.YOUR_INVENTORY_IS_FULL);
        table.put(MessageKey.ADENA_LIMIT_EXCEEDED, SystemMessageId.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT);
        for (MessageKey key : MessageKey.values()) {
            if (table.get(key) == null) {
                throw new IllegalStateException("No High Five message for " + key);
            }
        }
        return Collections.unmodifiableMap(table);
    }
}
