/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.chat;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * The strings of the High Five client that NPCs of this server say, by their number in its {@code NpcString} table, with
 * the English text. That table has nine times as many: one more is added here with its number when somebody says it.
 */
@Getter
@RequiredArgsConstructor
public enum NpcStringId {
    HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE(1, "Hello! I am $s1. You are $s2, right? Hehehe"),
    STAGE(8, "Stage"),
    WHAT_DID_YOU_JUST_DO_TO_ME(2_004, "What did you just do to me?"),
    ARE_YOU_TRYING_TO_TAME_ME_DON_T_DO_THAT(2_005, "Are you trying to tame me? Don't do that!"),
    DON_T_GIVE_SUCH_A_THING_YOU_CAN_ENDANGER_YOURSELF(2_006, "Don't give such a thing. You can endanger yourself!"),
    YUCK_WHAT_IS_THIS_IT_TASTES_TERRIBLE(2_007, "Yuck! What is this? It tastes terrible!"),
    I_M_HUNGRY_GIVE_ME_A_LITTLE_MORE_PLEASE(2_008, "I'm hungry. Give me a little more, please."),
    WHAT_IS_THIS_IS_THIS_EDIBLE(2_009, "What is this? Is this edible?"),
    DON_T_WORRY_ABOUT_ME(2_010, "Don't worry about me."),
    THANK_YOU_THAT_WAS_DELICIOUS(2_011, "Thank you. That was delicious! "),
    I_THINK_I_AM_STARTING_TO_LIKE_YOU(2_012, "I think I am starting to like you!"),
    EEEEEK_EEEEEK(2_013, "Eeeeek! Eeeeek!"),
    DON_T_KEEP_TRYING_TO_TAME_ME_I_DON_T_WANT_TO_BE_TAMED(
            2_014, "Don't keep trying to tame me. I don't want to be tamed."),
    IT_IS_JUST_FOOD_TO_ME_ALTHOUGH_IT_MAY_ALSO_BE_YOUR_HAND(
            2_015, "It is just food to me. Although it may also be your hand."),
    IF_I_KEEP_EATING_LIKE_THIS_WON_T_I_BECOME_FAT_CHOMP_CHOMP(
            2_016, "If I keep eating like this, won't I become fat? *chomp chomp*"),
    WHY_DO_YOU_KEEP_FEEDING_ME(2_017, "Why do you keep feeding me?"),
    DON_T_TRUST_ME_I_M_AFRAID_I_MAY_BETRAY_YOU_LATER(2_018, "Don't trust me. I'm afraid I may betray you later."),
    GRRRRR(2_019, "Grrrrr...."),
    YOU_BROUGHT_THIS_UPON_YOURSELF(2_020, "You brought this upon yourself...!"),
    I_FEEL_STRANGE_I_KEEP_HAVING_THESE_EVIL_THOUGHTS(2_021, "I feel strange...! I keep having these evil thoughts...!"),
    ALAS_SO_THIS_IS_HOW_IT_ALL_ENDS(2_022, "Alas... so this is how it all ends..."),
    I_DON_T_FEEL_SO_GOOD_OH_MY_MIND_IS_VERY_TROUBLED(2_023, "I don't feel so good... Oh, my mind is very troubled...!"),
    S1_SO_WHAT_DO_YOU_THINK_IT_IS_LIKE_TO_BE_TAMED(2_024, "$s1, so what do you think it is like to be tamed? "),
    S1_WHENEVER_I_SEE_SPICE_I_THINK_I_WILL_MISS_YOUR_HAND_THAT_USED_TO_FEED_IT_TO_ME(
            2_025, "$s1, whenever I see spice, I think I will miss your hand that used to feed it to me."),
    S1_DON_T_GO_TO_THE_VILLAGE_I_DON_T_HAVE_THE_STRENGTH_TO_FOLLOW_YOU(
            2_026, "$s1, don't go to the village. I don't have the strength to follow you."),
    THANK_YOU_FOR_TRUSTING_ME_S1_I_HOPE_I_WILL_BE_HELPFUL_TO_YOU(
            2_027, "Thank you for trusting me, $s1. I hope I will be helpful to you."),
    S1_WILL_I_BE_ABLE_TO_HELP_YOU(2_028, "$s1, will I be able to help you?"),
    I_GUESS_IT_S_JUST_MY_ANIMAL_MAGNETISM(2_029, "I guess it's just my animal magnetism."),
    TOO_MUCH_SPICY_FOOD_MAKES_ME_SWEAT_LIKE_A_BEAST(2_030, "Too much spicy food makes me sweat like a beast."),
    ANIMALS_NEED_LOVE_TOO(2_031, "Animals need love too."),
    WHO_AWOKE_ME(2_150, "Who awoke me?"),
    MY_MASTER_HAS_INSTRUCTED_ME_TO_BE_YOUR_GUIDE_S1(2_151, "My master has instructed me to be your guide, $s1."),
    DID_YOU_CALL_ME_S1(2_250, "Did you call me, $s1?"),
    I_M_CONFUSED_MAYBE_IT_S_TIME_TO_GO_BACK(2_251, "I'm confused! Maybe it's time to go back."),
    THAT_SIGN(2_450, "That sign!"),
    THAT_BOX_WAS_SEALED_BY_MY_MASTER_S1_DON_T_TOUCH_IT(2_550, "That box was sealed by my master, $s1! Don't touch it!"),
    YOU_VE_ENDED_MY_IMMORTAL_LIFE_YOU_RE_PROTECTED_BY_THE_FEUDAL_LORD_AREN_T_YOU(
            2_551, "You've ended my immortal life! You're protected by the feudal lord, aren't you?"),
    DELIVERY_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE(4_151, "Delivery duty complete. \\n Go find the Newbie Guide."),
    ACQUISITION_OF_SOULSHOT_FOR_BEGINNERS_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE(
            4_152, "Acquisition of Soulshot for beginners complete. \\n Go find the Newbie Guide."),
    ACQUISITION_OF_WEAPON_EXCHANGE_COUPON_FOR_BEGINNERS_COMPLETE_N_GO_SPEAK_WITH_THE_NEWBIE_GUIDE(
            4_153, "Acquisition of Weapon Exchange coupon for beginners complete. \\n Go speak with the Newbie Guide."),
    ACQUISITION_OF_RACE_SPECIFIC_WEAPON_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE(
            4_154, "Acquisition of race-specific weapon complete. \\n Go find the Newbie Guide."),
    LAST_DUTY_COMPLETE_N_GO_FIND_THE_NEWBIE_GUIDE(4_155, "Last duty complete. \\n Go find the Newbie Guide."),
    S1_I_MUST_KILL_YOU_BLAME_YOUR_OWN_CURIOSITY(6_051, "$s1! I must kill you. Blame your own curiosity."),
    YOU_HAVE_GOOD_LUCK_I_SHALL_RETURN(6_052, "You have good luck. I shall return."),
    YOU_ARE_STRONG_THIS_WAS_A_MISTAKE(6_053, "You are strong. This was a mistake."),
    WHO_ARE_YOU_TO_JOIN_IN_THE_BATTLE_HOW_UPSETTING(6_054, "Who are you to join in the battle? How upsetting."),
    S1_DID_YOU_COME_TO_HELP_ME(6_451, "$s1, did you come to help me?"),
    DRATS_HOW_COULD_I_BE_SO_WRONG(6_551, "Drats! How could I be so wrong??"),
    S1_STEP_BACK_FROM_THE_CONFOUNDED_BOX_I_WILL_TAKE_IT_MYSELF(
            6_552, "$s1! Step back from the confounded box! I will take it myself!"),
    S1_I_WILL_BE_BACK_SOON_STAY_THERE_AND_DON_T_YOU_DARE_WANDER_OFF(
            6_553, "$s1! I will be back soon. Stay there and don't you dare wander off!"),
    GRR_I_VE_BEEN_HIT(6_554, "Grr. I've been hit... "),
    GRR_WHO_ARE_YOU_AND_WHY_HAVE_YOU_STOPPED_ME(6_555, "Grr! Who are you and why have you stopped me?"),
    I_AM_LATE(6_556, "I am late!"),
    GOOD_LUCK(6_557, "Good luck!"),
    HA_HA_HA(7_164, "Ha, ha, ha!..."),
    HELP_ME(8_058, "Help me!"),
    DON_T_MISS(8_059, "Don't miss!"),
    KEEP_PUSHING(8_060, "Keep pushing!"),
    FOR_SHILEN(8_564, "For Shilen!"),
    S1_WHY_WOULD_YOU_CHOOSE_THE_PATH_OF_DARKNESS(10_077, "$s1, why would you choose the path of darkness?!"),
    S1_HOW_DARE_YOU_DEFY_THE_WILL_OF_EINHASAD(10_078, "$s1! How dare you defy the will of Einhasad!"),
    THE_DOOR_TO_THE_3RD_FLOOR_OF_THE_ALTAR_IS_NOW_OPEN(10_079, "The door to the 3rd floor of the altar is now open."),
    YOU_S1_YOU_ATTACKED_WENDY_PREPARE_TO_DIE(11_450, "You, $s1, you attacked Wendy. Prepare to die!"),
    S1_YOUR_ENEMY_WAS_DRIVEN_OUT_I_WILL_NOW_WITHDRAW_AND_AWAIT_YOUR_NEXT_COMMAND(
            11_451, "$s1, your enemy was driven out. I will now withdraw and await your next command."),
    THIS_ENEMY_IS_FAR_TOO_POWERFUL_FOR_ME_TO_FIGHT_I_MUST_WITHDRAW(
            11_452, "This enemy is far too powerful for me to fight. I must withdraw."),
    THE_RADIO_SIGNAL_DETECTOR_IS_RESPONDING_A_SUSPICIOUS_PILE_OF_STONES_CATCHES_YOUR_EYE(
            11_453, "The radio signal detector is responding. # A suspicious pile of stones catches your eye."),
    HOW_DARE_YOU_CHALLENGE_ME(15_804, "... How dare you challenge me!"),
    THE_POWER_OF_LORD_BELETH_RULES_THE_WHOLE_WORLD(15_805, "The power of Lord Beleth rules the whole world...!"),
    I_HAVE_FULFILLED_MY_CONTRACT_WITH_TRADER_CREAMEES(16_405, "I have fulfilled my contract with Trader Creamees."),
    SEND_MY_SOUL_TO_LICH_KING_ICARUS(17_005, "Send my soul to Lich King Icarus..."),
    YOU_SHOULD_CONSIDER_GOING_BACK(17_151, "You should consider going back..."),
    INTRUDER_ALERT_THE_ALARM_WILL_SELF_DESTRUCT_IN_2_MINUTES(
            18_451, "Intruder Alert! The alarm will self-destruct in 2 minutes."),
    THE_ALARM_WILL_SELF_DESTRUCT_IN_60_SECONDS_ENTER_PASSCODE_TO_OVERRIDE(
            18_452, "The alarm will self-destruct in 60 seconds. Enter passcode to override."),
    THE_ALARM_WILL_SELF_DESTRUCT_IN_30_SECONDS_ENTER_PASSCODE_TO_OVERRIDE(
            18_453, "The alarm will self-destruct in 30 seconds. Enter passcode to override."),
    THE_ALARM_WILL_SELF_DESTRUCT_IN_10_SECONDS_ENTER_PASSCODE_TO_OVERRIDE(
            18_454, "The alarm will self-destruct in 10 seconds. Enter passcode to override."),
    RECORDER_CRUSHED(18_455, "Recorder crushed."),
    NEXT_TIME_YOU_WILL_NOT_ESCAPE(19_305, "Next time, you will not escape!"),
    S1_YOU_MAY_HAVE_WON_THIS_TIME_BUT_NEXT_TIME_I_WILL_SURELY_CAPTURE_YOU(
            19_306, "$s1! You may have won this time... But next time, I will surely capture you!"),
    INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN(19_504, "Intruder! Protect the Priests of Dawn!"),
    WHO_ARE_YOU_A_NEW_FACE_LIKE_YOU_CAN_T_APPROACH_THIS_PLACE(
            19_505, "Who are you?! A new face like you can't approach this place!"),
    HOW_DARE_YOU_INTRUDE_WITH_THAT_TRANSFORMATION_GET_LOST(
            19_506, "How dare you intrude with that transformation! Get lost!"),
    WHO_DARES_SUMMON_THE_MERCHANT_OF_MAMMON(19_604, "Who dares summon the Merchant of Mammon?!"),
    THE_ANCIENT_PROMISE_TO_THE_EMPEROR_HAS_BEEN_FULFILLED(
            19_605, "The ancient promise to the Emperor has been fulfilled."),
    FOR_THE_ETERNITY_OF_EINHASAD(19_606, "For the eternity of Einhasad!!!"),
    DEAR_SHILLIEN_S_OFFSPRINGS_YOU_ARE_NOT_CAPABLE_OF_CONFRONTING_US(
            19_607, "Dear Shillien's offsprings! You are not capable of confronting us!"),
    I_LL_SHOW_YOU_THE_REAL_POWER_OF_EINHASAD(19_608, "I'll show you the real power of Einhasad!"),
    DEAR_MILITARY_FORCE_OF_LIGHT_GO_DESTROY_THE_OFFSPRINGS_OF_SHILLIEN(
            19_609, "Dear Military Force of Light! Go destroy the offsprings of Shillien!!!"),
    MY_POWER_S_WEAKENING_HURRY_AND_TURN_ON_THE_SEALING_DEVICE(
            19_611, "My power's weakening.. Hurry and turn on the sealing device!!!"),
    ALL_4_SEALING_DEVICES_MUST_BE_TURNED_ON(19_612, "All 4 sealing devices must be turned on!!!"),
    LILITH_S_ATTACK_IS_GETTING_STRONGER_GO_AHEAD_AND_TURN_IT_ON(
            19_613, "Lilith's attack is getting stronger! Go ahead and turn it on!"),
    DEAR_S1_GIVE_ME_MORE_STRENGTH(19_614, "Dear $s1, give me more strength."),
    YOU_SUCH_A_FOOL_THE_VICTORY_OVER_THIS_WAR_BELONGS_TO_SHILIEN(
            19_615, "You, such a fool! The victory over this war belongs to Shilien!!!"),
    HOW_DARE_YOU_TRY_TO_CONTEND_AGAINST_ME_IN_STRENGTH_RIDICULOUS(
            19_616, "How dare you try to contend against me in strength? Ridiculous."),
    ANAKIM_IN_THE_NAME_OF_GREAT_SHILIEN_I_WILL_CUT_YOUR_THROAT(
            19_617, "Anakim! In the name of Great Shilien, I will cut your throat!"),
    YOU_CANNOT_BE_THE_MATCH_OF_LILITH_I_LL_TEACH_YOU_A_LESSON(
            19_618, "You cannot be the match of Lilith. I'll teach you a lesson!"),
    WE_WILL_BE_WITH_YOU_ALWAYS(19_805, "We will be with you always..."),
    YOU_ARE_NOT_THE_OWNER_OF_THAT_ITEM(19_806, "You are not the owner of that item."),
    IS_IT_A_LACKEY_OF_KAKAI(22_051, "Is it a lackey of Kakai?!"),
    TOO_LATE(22_052, "Too late!"),
    HOW_REGRETFUL_UNJUST_DISHONOR(22_055, "How regretful! Unjust dishonor!"),
    I_LL_GET_REVENGE_SOMEDAY(22_056, "I'll get revenge someday!!"),
    INDIGNANT_AND_UNFAIR_DEATH(22_057, "Indignant and unfair death!"),
    THE_CONCEALED_TRUTH_WILL_ALWAYS_BE_REVEALED(22_719, "The concealed truth will always be revealed...!"),
    COWARDLY_GUY(22_720, "Cowardly guy!"),
    I_AM_A_TREE_OF_NOTHING_A_TREE_THAT_KNOWS_WHERE_TO_RETURN(
            22_819, "I am a tree of nothing... a tree... that knows where to return..."),
    I_AM_A_CREATURE_THAT_SHOWS_THE_TRUTH_OF_THE_PLACE_DEEP_IN_MY_HEART(
            22_820, "I am a creature that shows the truth of the place deep in my heart..."),
    I_AM_A_MIRROR_OF_DARKNESS_A_VIRTUAL_IMAGE_OF_DARKNESS(
            22_821, "I am a mirror of darkness... a virtual image of darkness..."),
    I_ABSOLUTELY_CANNOT_GIVE_IT_TO_YOU_IT_IS_MY_PRECIOUS_JEWEL(
            22_933, "I absolutely cannot give it to you! It is my precious jewel!"),
    I_LL_TAKE_YOUR_LIVES_LATER(22_934, "I'll take your lives later!"),
    THAT_SWORD_IS_REALLY(22_935, "That sword is really...!"),
    NO_I_HAVEN_T_COMPLETELY_FINISHED_THE_COMMAND_FOR_DESTRUCTION_AND_SLAUGHTER_YET(
            22_936, "No! I haven't completely finished the command for destruction and slaughter yet!!!"),
    HOW_DARE_YOU_WAKE_ME_NOW_YOU_SHALL_DIE(22_937, "$s1! How dare you wake me! Now you shall die!"),
    START_DUEL(23_060, "START DUEL"),
    RULE_VIOLATION(23_061, "RULE VIOLATION"),
    I_LOSE(23_062, "I LOSE"),
    WHHIISSHH(23_063, "Whhiisshh!"),
    I_M_SORRY_LORD(23_065, "I'm sorry, Lord!"),
    WHISH_FIGHT(23_066, "Whish! Fight!"),
    LOST_SORRY_LORD(23_068, "Lost! Sorry, Lord!"),
    SO_SHALL_WE_START(23_072, "So shall we start?!"),
    UGH_I_LOST(23_074, "Ugh! I lost...!"),
    I_LL_WALK_ALL_OVER_YOU(23_075, "I'll walk all over you!"),
    UGH_CAN_THIS_BE_HAPPENING(23_077, "Ugh! Can this be happening?!"),
    WHO_DARES_TO_TRY_AND_STEAL_MY_NOBLE_BLOOD(23_434, "Who dares to try and steal my noble blood?"),
    S1_FINALLY_WE_MEET(23_651, "$s1! Finally, we meet!"),
    HMM_WHERE_DID_MY_FRIEND_GO(23_652, "Hmm, where did my friend go?"),
    BEST_OF_LUCK_WITH_YOUR_FUTURE_ENDEAVOURS(23_653, "Best of luck with your future endeavours."),
    S1_DID_YOU_WAIT_FOR_LONG(23_661, "$s1! Did you wait for long?"),
    DID_YOU_BRING_WHAT_I_ASKED_S1(23_671, "Did you bring what I asked, $s1?"),
    HMM_IS_SOMEONE_APPROACHING(23_681, "Hmm? Is someone approaching?"),
    GRAAAH_WE_RE_BEING_ATTACKED(23_682, "Graaah, we're being attacked!"),
    IN_THAT_CASE_I_WISH_YOU_GOOD_LUCK(23_683, "In that case, I wish you good luck."),
    S1_HAS_EVERYTHING_BEEN_FOUND(23_685, "$s1, has everything been found?"),
    SAFE_TRAVELS(23_687, "Safe travels!"),
    WHY_DO_YOU_OPPRESS_US_SO(31_603, "Why do you oppress us so?"),
    DON_T_INTERRUPT_MY_REST_AGAIN(33_409, "Don't interrupt my rest again"),
    YOU_RE_A_GREAT_DEVIL_NOW(33_410, "You're a great devil now..."),
    OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA(33_411, "Oh, it's not an opponent of mine. Ha, ha, ha!"),
    OH_GREAT_DEMON_KING(33_412, "Oh... Great Demon King..."),
    REVENGE_IS_OVERLORD_RAMSEBALIUS_OF_THE_EVIL_WORLD(33_413, "Revenge is Overlord Ramsebalius of the evil world!"),
    BONAPARTERIUS_ABYSS_KING_WILL_PUNISH_YOU(33_414, "Bonaparterius, Abyss King, will punish you"),
    OK_EVERYBODY_PRAY_FERVENTLY(33_415, "OK, everybody pray fervently!"),
    BOTH_HANDS_TO_HEAVEN_EVERYBODY_YELL_TOGETHER(33_416, "Both hands to heaven! Everybody yell together!"),
    ONE_TWO_MAY_YOUR_DREAMS_COME_TRUE(33_417, "One! Two! May your dreams come true!"),
    WHO_KILLED_MY_UNDERLING_DEVIL(33_418, "Who killed my underling devil?"),
    I_WILL_MAKE_YOUR_LOVE_COME_TRUE_LOVE_LOVE_LOVE(33_420, "I will make your love come true~ love, love, love~"),
    I_HAVE_WISDOM_IN_ME_I_AM_THE_BOX_OF_WISDOM(33_421, "I have wisdom in me. I am the box of wisdom!"),
    OH_OH_OH(33_422, "Oh, oh, oh!"),
    DO_YOU_WANT_US_TO_LOVE_YOU_OH(33_423, "Do you want us to love you? Oh."),
    WHO_IS_CALLING_THE_LORD_OF_DARKNESS(33_424, "Who is calling the Lord of Darkness!"),
    I_AM_A_GREAT_EMPIRE_BONAPARTERIUS(33_425, "I am a great empire, Bonaparterius!"),
    LET_YOUR_HEAD_DOWN_BEFORE_THE_LORD(33_426, "Let your head down before the Lord!"),
    WE_LL_TAKE_THE_PROPERTY_OF_THE_ANCIENT_EMPIRE(33_511, "We'll take the property of the ancient empire!"),
    SHOW_ME_THE_PRETTY_SPARKLING_THINGS_THEY_RE_ALL_MINE(
            33_512, "Show me the pretty sparkling things! They're all mine!"),
    PRETTY_GOOD(33_513, "Pretty good!"),
    HA_THAT_WAS_FUN_IF_YOU_WISH_TO_FIND_THE_KEY_SEARCH_THE_CORPSE(
            34_830, "Ha, that was fun! If you wish to find the key, search the corpse."),
    I_HAVE_THE_KEY_WHY_DON_T_YOU_COME_AND_TAKE_IT(34_831, "I have the key. Why don't you come and take it?"),
    YOU_FOOLS_WILL_GET_WHAT_S_COMING_TO_YOU(34_832, "You fools will get what's coming to you!"),
    SORRY_ABOUT_THIS_BUT_I_MUST_KILL_YOU_NOW(34_833, "Sorry about this, but I must kill you now."),
    YOU_GUYS_WOULDN_T_KNOW_THE_SEVEN_SEALS_ARE_ARRRGH(
            34_835, "You guys wouldn't know... the seven seals are... Arrrgh!"),
    I_SHALL_DRENCH_THIS_MOUNTAIN_WITH_YOUR_BLOOD(34_836, "I shall drench this mountain with your blood!"),
    THAT_DOESN_T_BELONG_TO_YOU_DON_T_TOUCH_IT(34_837, "That doesn't belong to you. Don't touch it!"),
    GET_OUT_OF_MY_SIGHT_YOU_INFIDELS(34_838, "Get out of my sight, you infidels!"),
    WE_DON_T_HAVE_ANY_FURTHER_BUSINESS_TO_DISCUSS_HAVE_YOU_SEARCHED_THE_CORPSE_FOR_THE_KEY(
            34_839, "We don't have any further business to discuss... Have you searched the corpse for the key?"),
    YOU_CHILDISH_FOOL_DO_YOU_THINK_YOU_CAN_CATCH_ME(40_306, "You childish fool, do you think you can catch me?"),
    I_MUST_DO_SOMETHING_ABOUT_THIS_SHAMEFUL_INCIDENT(40_307, "I must do something about this shameful incident..."),
    THE_SACRED_FLAME_IS_OURS(40_909, "The sacred flame is ours!"),
    ARRGHH_WE_SHALL_NEVER_SURRENDER(40_910, "Arrghh...we shall never.. surrender... "),
    AS_YOU_WISH_MASTER(40_913, "As you wish, master!"),
    MY_DEAR_FRIEND_OF_S1_WHO_HAS_GONE_ON_AHEAD_OF_ME(41_651, "My dear friend of $s1, who has gone on ahead of me!"),
    LISTEN_TO_TEJAKAR_GANDI_YOUNG_OROKA_THE_SPIRIT_OF_THE_SLAIN_LEOPARD_IS_CALLING_YOU_S1(
            41_652, "Listen to Tejakar Gandi, young Oroka! The spirit of the slain leopard is calling you, $s1!"),
    THE_STONE_THE_ELVEN_STONE_BROKE(42_048, "The stone... the Elven stone... broke..."),
    GIVE_ME_A_FAIRY_LEAF(42_111, "Give me a Fairy Leaf...!"),
    WHY_DO_YOU_BOTHER_ME_AGAIN(42_112, "Why do you bother me again?"),
    HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_WIND(42_113, "Hey, you've already drunk the essence of wind!"),
    LEAVE_NOW_BEFORE_YOU_INCUR_THE_WRATH_OF_THE_GUARDIAN_GHOST(
            42_114, "Leave now, before you incur the wrath of the guardian ghost..."),
    HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_A_STAR(42_115, "Hey, you've already drunk the essence of a star!"),
    HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_DUSK(42_116, "Hey, you've already drunk the essence of dusk!"),
    HEY_YOU_VE_ALREADY_DRUNK_THE_ESSENCE_OF_THE_ABYSS(42_117, "Hey, you've already drunk the essence of the abyss!"),
    HEY_IT_SEEMS_LIKE_YOU_NEED_MY_HELP_DOESN_T_IT(42_231, "Hey, it seems like you need my help, doesn't it?"),
    ALMOST_GOT_IT_OUCH_STOP_DAMN_THESE_BLOODY_MANACLES(
            42_232, "Almost got it... Ouch! Stop! Damn these bloody manacles!"),
    OH_THAT_SMARTS(42_233, "Oh, that smarts!"),
    HEY_MASTER_PAY_ATTENTION_I_M_DYING_OVER_HERE(42_234, "Hey, master! Pay attention! I'm dying over here!"),
    WHAT_HAVE_I_DONE_TO_DESERVE_THIS(42_235, "What have I done to deserve this?"),
    OH_THIS_IS_JUST_GREAT_WHAT_ARE_YOU_GOING_TO_DO_NOW(42_236, "Oh, this is just great! What are you going to do now?"),
    YOU_INCONSIDERATE_MORON_CAN_T_YOU_EVEN_TAKE_CARE_OF_LITTLE_OLD_ME(
            42_237, "You inconsiderate moron! Can't you even take care of little old me?!"),
    OH_NO_THE_MAN_WHO_EATS_ONE_S_SINS_HAS_DIED_PENITENCE_IS_FURTHER_AWAY(
            42_238, "Oh no! The man who eats one's sins has died! Penitence is further away~!"),
    USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH(
            42_239, "Using a special skill here could trigger a bloodbath!"),
    HEY_WHAT_DO_YOU_EXPECT_OF_ME(42_240, "Hey, what do you expect of me?"),
    UGGGGGH_PUSH_IT_S_NOT_COMING_OUT(42_241, "Ugggggh! Push! It's not coming out!"),
    AH_I_MISSED_THE_MARK(42_242, "Ah, I missed the mark!"),
    YAWWWWN_IT_S_SO_BORING_HERE_WE_SHOULD_GO_AND_FIND_SOME_ACTION(
            42_243, "Yawwwwn! It's so boring here. We should go and find some action!"),
    HEY_IF_YOU_CONTINUE_TO_WASTE_TIME_YOU_WILL_NEVER_FINISH_YOUR_PENANCE(
            42_244, "Hey, if you continue to waste time you will never finish your penance!"),
    I_KNOW_YOU_DON_T_LIKE_ME_THE_FEELING_IS_MUTUAL(42_245, "I know you don't like me. The feeling is mutual!"),
    I_NEED_A_DRINK(42_246, "I need a drink."),
    OH_THIS_IS_DRAGGING_ON_TOO_LONG_AT_THIS_RATE_I_WON_T_MAKE_IT_HOME_BEFORE_THE_SEVEN_SEALS_ARE_BROKEN(
            42_247,
            "Oh, this is dragging on too long... At this rate I won't make it home before the seven seals are broken."),
    S1_RECEIVED_A_S2_ITEM_AS_A_REWARD_FROM_THE_SEPARATED_SOUL(
            45_650, "$s1 received a $s2 item as a reward from the separated soul."),
    ATT_ATTACK_S1_RO_ROGUE_S2(46_350, "Att... attack... $s1.. Ro... rogue... $s2.."),
    BINGO(50_110, "##########Bingo!##########"),
    BLOOD_AND_HONOR(50_338, "Blood and honor!"),
    CURSE_OF_THE_GODS_ON_THE_ONE_THAT_DEFILES_THE_PROPERTY_OF_THE_EMPIRE(
            50_339, "Curse of the gods on the one that defiles the property of the empire!"),
    WAR_AND_DEATH(50_340, "War and death!"),
    AMBITION_AND_POWER(50_341, "Ambition and power!"),
    THE_FURNACE_WILL_GO_OUT_WATCH_AND_SEE(60_000, "The furnace will go out. Watch and see."),
    THERE_S_ABOUT_1_MINUTE_LEFT(60_001, "There's about 1 minute left!"),
    THERE_S_JUST_10_SECONDS_LEFT(60_002, "There's just 10 seconds left!"),
    NOW_LIGHT_THE_FURNACE_S_FIRE(60_003, "Now, light the furnace's fire."),
    TIME_IS_UP_AND_YOU_HAVE_FAILED_ANY_MORE_WILL_BE_DIFFICULT(
            60_004, "Time is up and you have failed. Any more will be difficult."),
    OH_YOU_VE_SUCCEEDED(60_005, "Oh, you've succeeded."),
    AH_IS_THIS_FAILURE_BUT_IT_LOOKS_LIKE_I_CAN_KEEP_GOING(
            60_006, "Ah, is this failure? But it looks like I can keep going."),
    AH_I_VE_FAILED_GOING_FURTHER_WILL_BE_DIFFICULT(60_007, "Ah, I've failed. Going further will be difficult."),
    FOR_THE_GLORY_OF_SOLINA(60_013, "For the glory of Solina!"),
    PUNISH_ALL_THOSE_WHO_TREAD_FOOTSTEPS_IN_THIS_PLACE(60_014, "Punish all those who tread footsteps in this place."),
    WE_ARE_THE_SWORD_OF_TRUTH_THE_SWORD_OF_SOLINA(60_015, "We are the sword of truth, the sword of Solina."),
    WE_RAISE_OUR_BLADES_FOR_THE_GLORY_OF_SOLINA(60_016, "We raise our blades for the glory of Solina."),
    HEY_DON_T_GO_SO_FAST(60_018, "Hey, don't go so fast."),
    IT_S_HARD_TO_FOLLOW(60_019, "It's hard to follow."),
    AH_I_THINK_I_REMEMBER_THIS_PLACE(60_021, "Ah... I think I remember this place."),
    AH_FRESH_AIR(60_022, "Ah! Fresh air!"),
    WHAT_WERE_YOU_DOING_HERE(60_023, "What were you doing here?"),
    I_GUESS_YOU_RE_THE_SILENT_TYPE_THEN_ARE_YOU_LOOKING_FOR_TREASURE_LIKE_ME(
            60_024, "I guess you're the silent type. Then are you looking for treasure like me?"),
    WHO_IS_CALLING_ME(60_403, "Who is calling me?"),
    CAN_LIGHT_EXIST_WITHOUT_DARKNESS(60_404, "Can light exist without darkness?"),
    YOU_CAN_T_AVOID_THE_EYES_OF_UDAN(60_903, "You can't avoid the eyes of Udan!"),
    UDAN_HAS_ALREADY_SEEN_YOUR_FACE(60_904, "Udan has already seen your face!"),
    THE_MAGICAL_POWER_OF_WATER_COMES_FROM_THE_POWER_OF_STORM_AND_HAIL_IF_YOU_DARE_TO_CONFRONT_IT_ONLY_DEATH_WILL_AWAIT_YOU(
            61_050,
            "The magical power of water comes from the power of storm and hail! If you dare to confront it, only death will await you!"),
    THE_POWER_OF_CONSTRAINT_IS_GETTING_WEAKER_YOUR_RITUAL_HAS_FAILED(
            61_051, "The power of constraint is getting weaker. Your ritual has failed!"),
    YOU_CAN_T_AVOID_THE_EYES_OF_ASEFA(61_503, "You can't avoid the eyes of Asefa!"),
    ASEFA_HAS_ALREADY_SEEN_YOUR_FACE(61_504, "Asefa has already seen your face!"),
    THE_MAGICAL_POWER_OF_FIRE_IS_ALSO_THE_POWER_OF_FLAMES_AND_LAVA_IF_YOU_DARE_TO_CONFRONT_IT_ONLY_DEATH_WILL_AWAIT_YOU(
            61_650,
            "The magical power of fire is also the power of flames and lava! If you dare to confront it, only death will await you!"),
    I_SMELL_SOMETHING_DELICIOUS(62_503, "I smell something delicious..."),
    OOOH(62_504, "Oooh!"),
    LISTEN_YOU_VILLAGERS_OUR_LIEGE_WHO_WILL_SOON_BECOME_A_LORD_HAS_DEFEATED_THE_HEADLESS_KNIGHT_YOU_CAN_NOW_REST_EASY(
            70_854,
            "Listen, you villagers. Our liege, who will soon become a lord, has defeated the Headless Knight. You can now rest easy!"),
    S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_GLUDIO_LONG_MAY_HE_REIGN(
            70_859, "$s1 has become lord of the Town of Gludio. Long may he reign!"),
    S1_HAS_BECOME_LORD_OF_THE_TOWN_OF_DION_LONG_MAY_HE_REIGN(
            70_959, "$s1 has become lord of the Town of Dion. Long may he reign!"),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GIRAN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GIRAN(
            71_059, "$s1 has become the lord of the Town of Giran. May there be glory in the territory of Giran! "),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_INNADRIL_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_INNADRIL(
            71_159,
            "$s1 has become the lord of the Town of Innadril. May there be glory in the territory of Innadril! "),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_OREN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_OREN(
            71_259, "$s1 has become the lord of the Town of Oren. May there be glory in the territory of Oren! "),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_ADEN_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_ADEN(
            71_351, "$s1 has become the lord of the Town of Aden. May there be glory in the territory of Aden! "),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_SCHUTTGART_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_SCHUTTGART(
            71_459,
            "$s1 has become the lord of the Town of Schuttgart. May there be glory in the territory of Schuttgart! "),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_GODDARD_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_GODDARD(
            71_559, "$s1 has become the lord of the Town of Goddard. May there be glory in the territory of Goddard!"),
    S1_HAS_BECOME_THE_LORD_OF_THE_TOWN_OF_RUNE_MAY_THERE_BE_GLORY_IN_THE_TERRITORY_OF_RUNE(
            71_659, "$s1 has become the lord of the Town of Rune. May there be glory in the territory of Rune! "),
    THE_CATAPULT_OF_GLUDIO_HAS_BEEN_DESTROYED(72_961, "The catapult of Gludio has been destroyed!"),
    THE_CATAPULT_OF_DION_HAS_BEEN_DESTROYED(72_962, "The catapult of Dion has been destroyed!"),
    THE_CATAPULT_OF_GIRAN_HAS_BEEN_DESTROYED(72_963, "The catapult of Giran has been destroyed!"),
    THE_CATAPULT_OF_OREN_HAS_BEEN_DESTROYED(72_964, "The catapult of Oren has been destroyed!"),
    THE_CATAPULT_OF_ADEN_HAS_BEEN_DESTROYED(72_965, "The catapult of Aden has been destroyed!"),
    THE_CATAPULT_OF_INNADRIL_HAS_BEEN_DESTROYED(72_966, "The catapult of Innadril has been destroyed!"),
    THE_CATAPULT_OF_GODDARD_HAS_BEEN_DESTROYED(72_967, "The catapult of Goddard has been destroyed!"),
    THE_CATAPULT_OF_RUNE_HAS_BEEN_DESTROYED(72_968, "The catapult of Rune has been destroyed!"),
    THE_CATAPULT_OF_SCHUTTGART_HAS_BEEN_DESTROYED(72_969, "The catapult of Schuttgart has been destroyed!"),
    YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS(73_461, "You have defeated $s2 of $s1 knights."),
    YOU_WEAKENED_THE_ENEMY_S_DEFENSE(73_462, "You weakened the enemy's defense!"),
    YOU_HAVE_DEFEATED_S2_OF_S1_WARRIORS_AND_ROGUES(73_561, "You have defeated $s2 of $s1 warriors and rogues."),
    YOU_WEAKENED_THE_ENEMY_S_ATTACK(73_562, "You weakened the enemy's attack!"),
    YOU_HAVE_DEFEATED_S2_OF_S1_ENEMIES(73_661, "You have defeated $s2 of $s1 enemies."),
    YOU_WEAKENED_THE_ENEMY_S_MAGIC(73_662, "You weakened the enemy's magic!"),
    YOU_HAVE_DEFEATED_S2_OF_S1_HEALERS_AND_BUFFERS(73_761, "You have defeated $s2 of $s1 healers and buffers."),
    YOU_HAVE_DEFEATED_S2_OF_S1_WARSMITHS_AND_OVERLORDS(73_861, "You have defeated $s2 of $s1 warsmiths and overlords."),
    YOU_DESTROYED_THE_ENEMY_S_PROFESSIONALS(73_862, "You destroyed the enemy's professionals!"),
    WHAT_S_THIS_WHY_AM_I_BEING_DISTURBED(99_700, "What's this? Why am I being disturbed?"),
    TA_DA_HERE_I_AM(99_701, "Ta-da! Here I am!"),
    WHAT_ARE_YOU_LOOKING_AT(99_702, "What are you looking at?"),
    ARE_YOU_MY_MOMMY(99_704, "Are you my mommy?"),
    FANCY_MEETING_YOU_HERE(99_705, "Fancy meeting you here!"),
    IMPRESSIVE_AREN_T_I(99_707, "Impressive, aren't I?"),
    OBEY_ME(99_708, "Obey me!!"),
    I_FEEL_DIFFERENT(99_711, "I feel different?"),
    I_M_BIGGER_NOW_BRING_IT_ON(99_712, "I'm bigger now! Bring it on!"),
    I_M_NOT_A_KID_ANYMORE(99_713, "I'm not a kid anymore!"),
    I_M_ALL_GROWN_UP_NOW(99_716, "I'm all grown up now!"),
    GOOD_JOB_NOW_WHAT_ARE_YOU_GOING_TO_DO(99_719, "Good job! Now what are you going to do?"),
    KEEP_IT_COMING(99_720, "Keep it coming!"),
    THAT_S_WHAT_I_M_TALKING_ABOUT(99_721, "That's what I'm talking about!"),
    MAY_I_HAVE_SOME_MORE(99_722, "May I have some more?"),
    THAT_HIT_THE_SPOT(99_723, "That hit the spot!"),
    I_THINK_IT_S_WORKING(99_725, "I think it's working!"),
    NECTAR_IS_SUBLIME(99_729, "Nectar is sublime!"),
    WHY_ARE_YOU_HITTING_ME_OUCH_STOP_IT_GIVE_ME_NECTAR(
            99_731, "Why are you hitting me? Ouch, stop it! Give me nectar!"),
    STOP_OR_I_LL_WILT(99_732, "Stop or I'll wilt!"),
    I_M_NOT_FULLY_GROWN_YET_HOW_ABOUT_SOME_NECTAR_TO_EASE_MY_PAIN(
            99_736, "I'm not fully grown yet! How about some nectar to ease my pain?"),
    THE_END_IS_NEAR(99_737, "The end is near!"),
    PRETTY_PLEASE_WITH_SUGAR_ON_TOP_GIVE_ME_SOME_NECTAR(
            99_738, "Pretty please... with sugar on top, give me some nectar!"),
    IF_I_DIE_WITHOUT_NECTAR_YOU_LL_GET_NOTHING(99_739, "If I die without nectar, you'll get nothing."),
    MY_HEART_YEARNS_FOR_MORE_MUSIC(99_754, "My heart yearns for more music."),
    I_THINK_I_BROKE_SOMETHING(99_757, "I think I broke something!"),
    YOU_CAN_T_HURT_ME_LIKE_THAT(99_762, "You can't hurt me like that!"),
    I_M_STRONGER_THAN_YOU_ARE(99_763, "I'm stronger than you are!"),
    YOU_CAN_ONLY_HURT_ME_THROUGH_MUSIC(99_766, "You can only hurt me through music!"),
    ONLY_MUSICAL_INSTRUMENTS_CAN_HURT_ME_NOTHING_ELSE(99_767, "Only musical instruments can hurt me! Nothing else!"),
    YOUR_SKILLS_ARE_IMPRESSIVE_BUT_SADLY_USELESS(99_768, "Your skills are impressive, but sadly, useless..."),
    YOU_GOT_ME(99_770, "You got me!"),
    NOW_LOOK_AT_WHAT_YOU_VE_DONE(99_771, "Now look at what you've done!"),
    YOU_WIN(99_772, "You win!"),
    GROSS_MY_GUTS_ARE_COMING_OUT(99_775, "Gross! My guts are coming out!"),
    NOW_LOOK_WHAT_YOU_HAVE_DONE(99_778, "Now look what you have done!"),
    BETTER_LUCK_NEXT_TIME(99_780, "Better luck next time!"),
    NICE_SHOT(99_781, "Nice shot!"),
    I_M_NOT_AFRAID_OF_YOU(99_782, "I'm not afraid of you!"),
    I_M_TOUGHER_THAN_I_LOOK(99_785, "I'm tougher than I look!"),
    GOOD_STRIKE(99_786, "Good strike!"),
    OH_MY_GOURD(99_787, "Oh my gourd!"),
    WHY_ME(99_789, "Why me?"),
    I_MUST_HAVE_NECTAR_TO_GROW(99_791, "I must have nectar to grow!"),
    PLEASE_GIVE_ME_SOME_NECTAR_I_M_HUNGRY(99_793, "Please give me some nectar! I'm hungry!"),
    IF_YOU_RAISE_ME_WELL_YOU_LL_GET_PRIZES_OR_NOT(99_797, "If you raise me well, you'll get prizes! Or not..."),
    THERE_S_NOTHING_YOU_CAN_T_SAY_I_CAN_T_LISTEN_TO_YOU_ANYMORE(
            528_551, "There's nothing you can't say. I can't listen to you anymore!"),
    YOU_ADVANCED_BRAVELY_BUT_GOT_SUCH_A_TINY_RESULT_HOHOHO(
            528_651, "You advanced bravely but got such a tiny result. Hohoho."),
    A_NON_PERMITTED_TARGET_HAS_BEEN_DISCOVERED(1_000_001, "A non-permitted target has been discovered."),
    INTRUDER_REMOVAL_SYSTEM_INITIATED(1_000_002, "Intruder removal system initiated."),
    REMOVING_INTRUDERS(1_000_003, "Removing intruders."),
    A_FATAL_ERROR_HAS_OCCURRED(1_000_004, "A fatal error has occurred."),
    SYSTEM_IS_BEING_SHUT_DOWN(1_000_005, "System is being shut down..."),
    EMPTY(1_000_006, "......"),
    WE_SHALL_SEE_ABOUT_THAT(1_000_007, "We shall see about that!"),
    I_WILL_DEFINITELY_REPAY_THIS_HUMILIATION(1_000_008, "I will definitely repay this humiliation!"),
    RETREAT(1_000_009, "Retreat!"),
    TACTICAL_RETREAT(1_000_010, "Tactical retreat!"),
    MASS_FLEEING(1_000_011, "Mass fleeing!"),
    IT_S_STRONGER_THAN_EXPECTED(1_000_012, "It's stronger than expected!"),
    I_LL_KILL_YOU_NEXT_TIME(1_000_013, "I'll kill you next time!"),
    I_LL_DEFINITELY_KILL_YOU_NEXT_TIME(1_000_014, "I'll definitely kill you next time!"),
    OH_HOW_STRONG(1_000_015, "Oh! How strong!"),
    INVADER(1_000_016, "Invader!"),
    THERE_IS_NO_REASON_FOR_YOU_TO_KILL_ME_I_HAVE_NOTHING_YOU_NEED(
            1_000_017, "There is no reason for you to kill me! I have nothing you need!"),
    SOMEDAY_YOU_WILL_PAY(1_000_018, "Someday you will pay!"),
    I_WON_T_JUST_STAND_STILL_WHILE_YOU_HIT_ME(1_000_019, "I won't just stand still while you hit me."),
    STOP_HITTING(1_000_020, "Stop hitting!"),
    IT_HURTS_TO_THE_BONE(1_000_021, "It hurts to the bone!"),
    AM_I_THE_NEIGHBORHOOD_DRUM_FOR_BEATING(1_000_022, "Am I the neighborhood drum for beating!"),
    FOLLOW_ME_IF_YOU_WANT(1_000_023, "Follow me if you want!"),
    SURRENDER(1_000_024, "Surrender!"),
    OH_I_M_DEAD(1_000_025, "Oh, I'm dead!"),
    I_LL_BE_BACK(1_000_026, "I'll be back!"),
    I_LL_GIVE_YOU_TEN_MILLION_ARENA_IF_YOU_LET_ME_LIVE(
            1_000_027, "I'll give you ten million arena if you let me live!"),
    S1_STOP_KIDDING_YOURSELF_ABOUT_YOUR_OWN_POWERLESSNESS(
            1_000_028, "$s1. Stop kidding yourself about your own powerlessness!"),
    S1_I_LL_MAKE_YOU_FEEL_WHAT_TRUE_FEAR_IS(1_000_029, "$s1. I'll make you feel what true fear is!"),
    YOU_RE_REALLY_STUPID_TO_HAVE_CHALLENGED_ME_S1_GET_READY(
            1_000_030, "You're really stupid to have challenged me. $s1! Get ready!"),
    S1_DO_YOU_THINK_THAT_S_GOING_TO_WORK(1_000_031, "$s1. Do you think that's going to work?!"),
    I_LL_MAKE_EVERYONE_FEEL_THE_SAME_SUFFERING_AS_ME(1_000_105, "I'll make everyone feel the same suffering as me!"),
    THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT(
            1_000_108, "Those who are afraid should get away and those who are brave should fight!"),
    IT_WILL_KILL_EVERYONE(1_000_138, "It... will... kill... everyone..."),
    I_LL_MAKE_YOU_FEEL_SUFFERING_LIKE_A_FLAME_THAT_IS_NEVER_EXTINGUISHED(
            1_000_152, "I'll make you feel suffering like a flame that is never extinguished!"),
    WHO_DARES_ENTER_THIS_PLACE(1_000_208, "Who dares enter this place?"),
    LEAVE_NOW(1_000_222, "Leave now!"),
    LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION(
            1_000_247, "Lord Shilen... some day... you will accomplish... this mission..."),
    THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN(1_000_268, "This place once belonged to Lord Shilen."),
    WHY_ARE_YOU_GETTING_IN_OUR_WAY(1_000_270, "Why are you getting in our way?"),
    GLORY_TO_ADEN_THE_KINGDOM_OF_THE_LION_GLORY_TO_SIR_GUSTAV_OUR_IMMORTAL_LORD(
            1_000_276, "Glory to Aden, the Kingdom of the Lion! Glory to Sir Gustav, our immortal lord!"),
    SOLDIERS_OF_GUSTAV_GO_FORTH_AND_DESTROY_THE_INVADERS(
            1_000_277, "Soldiers of Gustav, go forth and destroy the invaders!"),
    THIS_IS_UNBELIEVABLE_HAVE_I_REALLY_BEEN_DEFEATED_I_SHALL_RETURN_AND_TAKE_YOUR_HEAD(
            1_000_278, "This is unbelievable! Have I really been defeated? I shall return and take your head!"),
    S1_HOW_DARE_YOU_INTERRUPT_OUR_FIGHT_HEY_GUYS_HELP(
            1_000_288, "$s1! How dare you interrupt our fight! Hey guys, help!"),
    COME_OUT_YOU_CHILDREN_OF_DARKNESS(1_000_294, "Come out, you children of darkness!"),
    THIS_WORLD_WILL_SOON_BE_ANNIHILATED(1_000_303, "This world will soon be annihilated!"),
    A_CURSE_UPON_YOU(1_000_304, "A curse upon you!"),
    THE_DAY_OF_JUDGMENT_IS_NEAR(1_000_305, "The day of judgment is near!"),
    I_BESTOW_UPON_YOU_A_BLESSING(1_000_306, "I bestow upon you a blessing!"),
    THE_MAIN_EVENT_WILL_START_IN_2_MINUTES_PLEASE_REGISTER_NOW(
            1_000_317, "The main event will start in 2 minutes. Please register now."),
    THE_MAIN_EVENT_IS_NOW_STARTING(1_000_318, "The main event is now starting."),
    THAT_WILL_DO_I_LL_MOVE_YOU_TO_THE_OUTSIDE_SOON(1_000_380, "That will do! I'll move you to the outside soon."),
    S1_HEY_WE_RE_HAVING_A_DUEL_HERE(1_000_388, "$s1! Hey! We're having a duel here!"),
    THE_DUEL_IS_OVER_ATTACK(1_000_389, "The duel is over! Attack!"),
    FOUL_KILL_THE_COWARD(1_000_390, "Foul! Kill the coward!"),
    HOW_DARE_YOU_INTERRUPT_A_SACRED_DUEL_YOU_MUST_BE_TAUGHT_A_LESSON(
            1_000_391, "How dare you interrupt a sacred duel! You must be taught a lesson!"),
    DIE_YOU_COWARD(1_000_392, "Die, you coward!"),
    KILL_THE_COWARD(1_000_394, "Kill the coward!"),
    SHOW_YOURSELVES(1_000_403, "Show yourselves!"),
    FORCES_OF_DARKNESS_FOLLOW_ME(1_000_404, "Forces of darkness! Follow me!"),
    DESTROY_THE_ENEMY_MY_BROTHERS(1_000_405, "Destroy the enemy, my brothers!"),
    NOW_THE_FUN_STARTS(1_000_406, "Now the fun starts!"),
    ENOUGH_FOOLING_AROUND_GET_READY_TO_DIE(1_000_407, "Enough fooling around. Get ready to die!"),
    YOU_IDIOT_I_VE_JUST_BEEN_TOYING_WITH_YOU(1_000_408, "You idiot! I've just been toying with you!"),
    WITNESS_MY_TRUE_POWER(1_000_409, "Witness my true power!"),
    NOW_THE_BATTLE_BEGINS(1_000_410, "Now the battle begins!"),
    I_MUST_ADMIT_NO_ONE_MAKES_MY_BLOOD_BOIL_QUITE_LIKE_YOU_DO(
            1_000_411, "I must admit, no one makes my blood boil quite like you do!"),
    YOU_HAVE_MORE_SKILL_THAN_I_THOUGHT(1_000_412, "You have more skill than I thought!"),
    I_LL_DOUBLE_MY_STRENGTH(1_000_413, "I'll double my strength!"),
    PREPARE_TO_DIE(1_000_414, "Prepare to die!"),
    ALL_IS_LOST_PREPARE_TO_MEET_THE_GODDESS_OF_DEATH(1_000_415, "All is lost! Prepare to meet the goddess of death!"),
    ALL_IS_LOST_THE_PROPHECY_OF_DESTRUCTION_HAS_BEEN_FULFILLED(
            1_000_416, "All is lost! The prophecy of destruction has been fulfilled!"),
    THE_END_OF_TIME_HAS_COME_THE_PROPHECY_OF_DESTRUCTION_HAS_BEEN_FULFILLED(
            1_000_417, "The end of time has come! The prophecy of destruction has been fulfilled!"),
    S1_YOU_BRING_AN_ILL_WIND(1_000_418, "$s1! You bring an ill wind!"),
    S1_YOU_MIGHT_AS_WELL_GIVE_UP(1_000_419, "$s1! You might as well give up!"),
    YOU_DON_T_HAVE_ANY_HOPE_YOUR_END_HAS_COME(1_000_420, "You don't have any hope! Your end has come!"),
    THE_PROPHECY_OF_DARKNESS_HAS_BEEN_FULFILLED(1_000_421, "The prophecy of darkness has been fulfilled!"),
    AS_FORETOLD_IN_THE_PROPHECY_OF_DARKNESS_THE_ERA_OF_CHAOS_HAS_BEGUN(
            1_000_422, "As foretold in the prophecy of darkness, the era of chaos has begun!"),
    THE_PROPHECY_OF_DARKNESS_HAS_COME_TO_PASS(1_000_423, "The prophecy of darkness has come to pass!"),
    S1_I_GIVE_YOU_THE_BLESSING_OF_PROPHECY(1_000_424, "$s1! I give you the blessing of prophecy!"),
    S1_I_BESTOW_UPON_YOU_THE_AUTHORITY_OF_THE_ABYSS(1_000_425, "$s1! I bestow upon you the authority of the abyss!"),
    HERALD_OF_THE_NEW_ERA_OPEN_YOUR_EYES(1_000_426, "Herald of the new era, open your eyes!"),
    THE_DEFENDERS_OF_S1_CASTLE_WILL_BE_TELEPORTED_TO_THE_INNER_CASTLE(
            1_000_443, "The defenders of $s1 castle will be teleported to the inner castle."),
    THE_FESTIVAL_OF_DARKNESS_WILL_END_IN_TWO_MINUTES(1_000_453, "The Festival of Darkness will end in two minutes."),
    YOU_MAY_NOW_ENTER_THE_SEPULCHER(1_000_500, "You may now enter the Sepulcher."),
    IF_YOU_PLACE_YOUR_HAND_ON_THE_STONE_STATUE_IN_FRONT_OF_EACH_SEPULCHER_YOU_WILL_BE_ABLE_TO_ENTER(
            1_000_501,
            "If you place your hand on the stone statue in front of each sepulcher, you will be able to enter."),
    THE_MONSTERS_HAVE_SPAWNED(1_000_502, "The monsters have spawned!"),
    THANK_YOU_FOR_SAVING_ME(1_000_503, "Thank you for saving me."),
    S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH(
            1_000_520, "$s1!!!! You cannot hope to defeat me with your meager strength."),
    NOT_EVEN_THE_GODS_THEMSELVES_COULD_TOUCH_ME_BUT_YOU_S1_YOU_DARE_CHALLENGE_ME_IGNORANT_MORTAL(
            1_000_521,
            "Not even the gods themselves could touch me. But you, $s1, you dare challenge me?! Ignorant mortal!"),
    REQUIEM_OF_HATRED(1_000_522, "Requiem of Hatred"),
    FUGUE_OF_JUBILATION(1_000_523, "Fugue of Jubilation"),
    FRENETIC_TOCCATA(1_000_524, "Frenetic Toccata"),
    HYPNOTIC_MAZURKA(1_000_525, "Hypnotic Mazurka"),
    MOURNFUL_CHORALE_PRELUDE(1_000_526, "Mournful Chorale Prelude"),
    RONDO_OF_SOLITUDE(1_000_527, "Rondo of Solitude"),
    AN_OLD_BATTLEFIELD(1_010_057, "An old battlefield"),
    A_DELIVERY_FOR_MR_LECTOR_VERY_GOOD(1_010_201, "A delivery for Mr. Lector? Very good!"),
    I_NEED_A_BREAK(1_010_202, "I need a break!"),
    HELLO_MR_LECTOR_LONG_TIME_NO_SEE_MR_JACKSON(1_010_203, "Hello, Mr. Lector! Long time no see, Mr. Jackson!"),
    LULU(1_010_204, "Lulu!"),
    WHERE_HAS_HE_GONE(1_010_205, "Where has he gone?"),
    HAVE_YOU_SEEN_WINDAWOOD(1_010_206, "Have you seen Windawood?"),
    WHERE_DID_HE_GO(1_010_207, "Where did he go?"),
    THE_MOTHER_TREE_IS_SLOWLY_DYING(1_010_208, "The Mother Tree is slowly dying."),
    HOW_CAN_WE_SAVE_THE_MOTHER_TREE(1_010_209, "How can we save the Mother Tree?"),
    THE_MOTHER_TREE_IS_ALWAYS_SO_GORGEOUS(1_010_210, "The Mother Tree is always so gorgeous!"),
    LADY_MIRABEL_MAY_THE_PEACE_OF_THE_LAKE_BE_WITH_YOU(
            1_010_211, "Lady Mirabel, may the peace of the lake be with you!"),
    YOU_RE_A_HARD_WORKER_RAYLA(1_010_212, "You're a hard worker, Rayla!"),
    YOU_RE_A_HARD_WORKER(1_010_213, "You're a hard worker!"),
    THE_MASS_OF_DARKNESS_WILL_START_IN_A_COUPLE_OF_DAYS_PAY_MORE_ATTENTION_TO_THE_GUARD(
            1_010_214, "The mass of darkness will start in a couple of days. Pay more attention to the guard!"),
    HAVE_YOU_SEEN_TOROCCO_TODAY(1_010_215, "Have you seen Torocco today?"),
    HAVE_YOU_SEEN_TOROCCO(1_010_216, "Have you seen Torocco?"),
    WHERE_IS_THAT_FOOL_HIDING(1_010_217, "Where is that fool hiding?"),
    CARE_TO_GO_A_ROUND(1_010_218, "Care to go a round?"),
    HAVE_A_NICE_DAY_MR_GARITA_AND_MION(1_010_219, "Have a nice day, Mr. Garita and Mion!"),
    MR_LID_MURDOC_AND_AIRY_HOW_ARE_YOU_DOING(1_010_220, "Mr. Lid, Murdoc, and Airy! How are you doing?"),
    A_BLACK_MOON_NOW_DO_YOU_UNDERSTAND_THAT_HE_HAS_OPENED_HIS_EYES(
            1_010_221, "A black moon... Now do you understand that he has opened his eyes?"),
    CLOUDS_OF_BLOOD_ARE_GATHERING_SOON_IT_WILL_START_TO_RAIN_THE_RAIN_OF_CRIMSON_BLOOD(
            1_010_222, "Clouds of blood are gathering. Soon, it will start to rain. The rain of crimson blood..."),
    WHILE_THE_FOOLISH_LIGHT_WAS_ASLEEP_THE_DARKNESS_WILL_AWAKEN_FIRST_UH_HUH_HUH(
            1_010_223, "While the foolish light was asleep, the darkness will awaken first. Uh huh huh..."),
    CROAK_CROAK_FOOD_LIKE_S1_IN_THIS_PLACE(1_010_400, "Croak, Croak! Food like $s1 in this place?!"),
    S1_HOW_LUCKY_I_AM(1_010_401, "$s1, How lucky I am!"),
    PRAY_THAT_YOU_CAUGHT_A_WRONG_FISH_S1(1_010_402, "Pray that you caught a wrong fish $s1!"),
    DO_YOU_KNOW_WHAT_A_FROG_TASTES_LIKE(1_010_403, "Do you know what a frog tastes like?"),
    I_WILL_SHOW_YOU_THE_POWER_OF_A_FROG(1_010_404, "I will show you the power of a frog!"),
    I_WILL_SWALLOW_AT_A_MOUTHFUL(1_010_405, "I will swallow at a mouthful!"),
    UGH_NO_CHANCE_HOW_COULD_THIS_ELDER_PASS_AWAY_LIKE_THIS(
            1_010_406, "Ugh, no chance. How could this elder pass away like this!"),
    CROAK_CROAK_A_FROG_IS_DYING(1_010_407, "Croak! Croak! A frog is dying!"),
    A_FROG_TASTES_BAD_YUCK(1_010_408, "A frog tastes bad! Yuck!"),
    EEEK_I_FEEL_SICK_YOW(1_010_451, "Eeek... I feel sick...yow...!"),
    THE_POISON_DEVICE_HAS_NOW_BEEN_DESTROYED(1_010_479, "The poison device has now been destroyed."),
    THE_P_ATK_REDUCTION_DEVICE_HAS_NOW_BEEN_DESTROYED(
            1_010_480, "The P. Atk. reduction device has now been destroyed."),
    THE_DEFENSE_REDUCTION_DEVICE_HAS_BEEN_DESTROYED(1_010_481, "The Defense reduction device has been destroyed."),
    HOW_DARE_YOU_TRESPASS_INTO_MY_TERRITORY_HAVE_YOU_NO_FEAR(
            1_010_578, "How dare you trespass into my territory! Have you no fear?"),
    FOOLS_WHY_HAVEN_T_YOU_FLED_YET_PREPARE_TO_LEARN_A_LESSON(
            1_010_579, "Fools! Why haven't you fled yet? Prepare to learn a lesson!"),
    BWAH_HA_HA_YOUR_DOOM_IS_AT_HAND_BEHOLD_THE_ULTRA_SECRET_SUPER_WEAPON(
            1_010_580, "Bwah-ha-ha! Your doom is at hand! Behold the Ultra Secret Super Weapon!"),
    FOOLISH_INSIGNIFICANT_CREATURES_HOW_DARE_YOU_CHALLENGE_ME(
            1_010_581, "Foolish, insignificant creatures! How dare you challenge me! "),
    I_SEE_THAT_NONE_WILL_CHALLENGE_ME_NOW(1_010_582, "I see that none will challenge me now!"),
    URGGH_YOU_WILL_PAY_DEARLY_FOR_THIS_INSULT(1_010_583, "Urggh! You will pay dearly for this insult."),
    WHO_DARES_TO_COVET_THE_THRONE_OF_OUR_CASTLE_LEAVE_IMMEDIATELY_OR_YOU_WILL_PAY_THE_PRICE_OF_YOUR_AUDACITY_WITH_YOUR_VERY_OWN_BLOOD(
            1_010_623,
            "Who dares to covet the throne of our castle! Leave immediately or you will pay the price of your audacity with your very own blood!"),
    HMM_THOSE_WHO_ARE_NOT_OF_THE_BLOODLINE_ARE_COMING_THIS_WAY_TO_TAKE_OVER_THE_CASTLE_HUMPH_THE_BITTER_GRUDGES_OF_THE_DEAD_YOU_MUST_NOT_MAKE_LIGHT_OF_THEIR_POWER(
            1_010_624,
            "Hmm, those who are not of the bloodline are coming this way to take over the castle?! Humph! The bitter grudges of the dead. You must not make light of their power!"),
    AARGH_IF_I_DIE_THEN_THE_MAGIC_FORCE_FIELD_OF_BLOOD_WILL(
            1_010_625, "Aargh...! If I die, then the magic force field of blood will...!"),
    IT_S_NOT_OVER_YET_IT_WON_T_BE_OVER_LIKE_THIS_NEVER(
            1_010_626, "It's not over yet... It won't be... over... like this... Never..."),
    OOOH_WHO_POURED_NECTAR_ON_MY_HEAD_WHILE_I_WAS_SLEEPING(
            1_010_627, "Oooh! Who poured nectar on my head while I was sleeping?"),
    DE_ACTIVATE_THE_ALARM(1_010_631, "De-activate the alarm."),
    OH_NO_THE_DEFENSES_HAVE_FAILED_IT_IS_TOO_DANGEROUS_TO_REMAIN_INSIDE_THE_CASTLE_FLEE_EVERY_MAN_FOR_HIMSELF(
            1_010_632,
            "Oh no! The defenses have failed. It is too dangerous to remain inside the castle. Flee! Every man for himself!"),
    UNDECIDED(1_010_635, "Undecided"),
    HEH_HEH_I_SEE_THAT_THE_FEAST_HAS_BEGUN_BE_WARY_THE_CURSE_OF_THE_HELLMANN_FAMILY_HAS_POISONED_THIS_LAND(
            1_010_636,
            "Heh Heh... I see that the feast has begun! Be wary! The curse of the Hellmann family has poisoned this land!"),
    ARISE_MY_FAITHFUL_SERVANTS_YOU_MY_PEOPLE_WHO_HAVE_INHERITED_THE_BLOOD_IT_IS_THE_CALLING_OF_MY_DAUGHTER_THE_FEAST_OF_BLOOD_WILL_NOW_BEGIN(
            1_010_637,
            "Arise, my faithful servants! You, my people who have inherited the blood. It is the calling of my daughter. The feast of blood will now begin!"),
    GRARR_FOR_THE_NEXT_2_MINUTES_OR_SO_THE_GAME_ARENA_ARE_WILL_BE_CLEANED_THROW_ANY_ITEMS_YOU_DON_T_NEED_TO_THE_FLOOR_NOW(
            1_010_639,
            "Grarr! For the next 2 minutes or so, the game arena are will be cleaned. Throw any items you don't need to the floor now."),
    S1_MINUTE_S_ARE_REMAINING(1_010_643, "$s1 minute(s) are remaining."),
    I_MUST_ASK_LIBRARIAN_SOPHIA_ABOUT_THE_BOOK(1_029_351, "I must ask Librarian Sophia about the book."),
    THIS_LIBRARY_IT_S_HUGE_BUT_THERE_AREN_T_MANY_USEFUL_BOOKS_RIGHT(
            1_029_352, "This library... It's huge but there aren't many useful books, right?"),
    AN_UNDERGROUND_LIBRARY_I_HATE_DAMP_AND_SMELLY_PLACES(
            1_029_353, "An underground library... I hate damp and smelly places..."),
    THE_BOOK_THAT_WE_SEEK_IS_CERTAINLY_HERE_SEARCH_INCH_BY_INCH(
            1_029_354, "The book that we seek is certainly here. Search inch by inch."),
    WE_MUST_SEARCH_HIGH_AND_LOW_IN_EVERY_ROOM_FOR_THE_READING_DESK_THAT_CONTAINS_THE_BOOK_WE_SEEK(
            1_029_450,
            "We must search high and low in every room for the reading desk that contains the book we seek."),
    REMEMBER_THE_CONTENT_OF_THE_BOOKS_THAT_YOU_FOUND_YOU_CAN_T_TAKE_THEM_OUT_WITH_YOU(
            1_029_451, "Remember the content of the books that you found. You can't take them out with you."),
    IT_SEEMS_THAT_YOU_CANNOT_REMEMBER_TO_THE_ROOM_OF_THE_WATCHER_WHO_FOUND_THE_BOOK(
            1_029_452, "It seems that you cannot remember to the room of the watcher who found the book."),
    THE_GUARDIAN_OF_THE_SEAL_DOESN_T_SEEM_TO_GET_INJURED_AT_ALL_UNTIL_THE_BARRIER_IS_DESTROYED(
            1_029_550, "The guardian of the seal doesn't seem to get injured at all until the barrier is destroyed."),
    THE_DEVICE_LOCATED_IN_THE_ROOM_IN_FRONT_OF_THE_GUARDIAN_OF_THE_SEAL_IS_DEFINITELY_THE_BARRIER_THAT_CONTROLS_THE_GUARDIAN_S_POWER(
            1_029_551,
            "The device located in the room in front of the guardian of the seal is definitely the barrier that controls the guardian's power."),
    TO_REMOVE_THE_BARRIER_YOU_MUST_FIND_THE_RELICS_THAT_FIT_THE_BARRIER_AND_ACTIVATE_THE_DEVICE(
            1_029_552, "To remove the barrier, you must find the relics that fit the barrier and activate the device."),
    YOU_CANNOT_CARRY_A_WEAPON_WITHOUT_AUTHORIZATION(1_121_006, "You cannot carry a weapon without authorization!"),
    YOU_MAY_HAVE_BROKEN_OUR_ARROWS_BUT_YOU_WILL_NEVER_BREAK_OUR_WILL_ARCHERS_RETREAT(
            1_300_004, "You may have broken our arrows, but you will never break our will! Archers, retreat!"),
    AT_LAST_THE_MAGIC_FIELD_THAT_PROTECTS_THE_FORTRESS_HAS_WEAKENED_VOLUNTEERS_STAND_BACK(
            1_300_005, "At last! The Magic Field that protects the fortress has weakened! Volunteers, stand back!"),
    AIIEEEE_COMMAND_CENTER_THIS_IS_GUARD_UNIT_WE_NEED_BACKUP_RIGHT_AWAY(
            1_300_006, "Aiieeee! Command Center! This is guard unit! We need backup right away!"),
    EVERYONE_CONCENTRATE_YOUR_ATTACKS_ON_S1_SHOW_THE_ENEMY_YOUR_RESOLVE(
            1_300_012, "Everyone, concentrate your attacks on $s1! Show the enemy your resolve!"),
    ATTACKING_THE_ENEMY_S_REINFORCEMENTS_IS_NECESSARY_TIME_TO_DIE(
            1_300_013, "Attacking the enemy's reinforcements is necessary. Time to die!"),
    SPIRIT_OF_FIRE_UNLEASH_YOUR_POWER_BURN_THE_ENEMY(1_300_014, "Spirit of Fire, unleash your power! Burn the enemy!!"),
    I_FEEL_SO_MUCH_GRIEF_THAT_I_CAN_T_EVEN_TAKE_CARE_OF_MYSELF_THERE_ISN_T_ANY_REASON_FOR_ME_TO_STAY_HERE_ANY_LONGER(
            1_300_020,
            "I feel so much grief that I can't even take care of myself. There isn't any reason for me to stay here any longer."),
    OLYMPIAD_CLASS_FREE_TEAM_MATCH_IS_GOING_TO_BEGIN_IN_ARENA_S1_IN_A_MOMENT(
            1_300_132, "Olympiad class-free team match is going to begin in Arena $s1 in a moment."),
    WARRIORS_HAVE_YOU_COME_TO_HELP_THOSE_WHO_ARE_IMPRISONED_HERE(
            1_300_137, "Warriors, have you come to help those who are imprisoned here?"),
    YOUR_MIND_IS_GOING_BLANK(1_300_140, "Your mind is going blank..."),
    UGH_IT_HURTS_DOWN_TO_THE_BONES(1_300_141, "Ugh, it hurts down to the bones..."),
    I_CAN_T_STAND_IT_ANYMORE_AAH(1_300_142, "I can't stand it anymore. Aah..."),
    KYAAAK(1_300_143, "Kyaaak!"),
    GASP_HOW_CAN_THIS_BE(1_300_144, "Gasp! How can this be?"),
    I_LL_RIP_THE_FLESH_FROM_YOUR_BONES(1_300_145, "I'll rip the flesh from your bones!"),
    YOU_LL_FLOUNDER_IN_DELUSION_FOR_THE_REST_OF_YOUR_LIFE(
            1_300_146, "You'll flounder in delusion for the rest of your life!"),
    THERE_IS_NO_ESCAPE_FROM_THIS_PLACE(1_300_147, "There is no escape from this place!"),
    HOW_DARE_YOU(1_300_148, "How dare you!"),
    BEGIN_STAGE_1(1_300_150, "Begin stage 1!"),
    BEGIN_STAGE_2(1_300_151, "Begin stage 2!"),
    BEGIN_STAGE_3(1_300_152, "Begin stage 3!"),
    YOU_VE_DONE_IT_WE_BELIEVED_IN_YOU_WARRIOR_WE_WANT_TO_SHOW_OUR_SINCERITY_THOUGH_IT_IS_SMALL_PLEASE_GIVE_ME_SOME_OF_YOUR_TIME(
            1_300_153,
            "You've done it! We believed in you, warrior. We want to show our sincerity, though it is small. Please give me some of your time."),
    WHAT_A_PREDICAMENT_MY_ATTEMPTS_WERE_UNSUCCESSFUL(1_300_162, "What a predicament... my attempts were unsuccessful."),
    COURAGE_AMBITION_PASSION_MERCENARIES_WHO_WANT_TO_REALIZE_THEIR_DREAM_OF_FIGHTING_IN_THE_TERRITORY_WAR_COME_TO_ME_FORTUNE_AND_GLORY_ARE_WAITING_FOR_YOU(
            1_300_163,
            "Courage! Ambition! Passion! Mercenaries who want to realize their dream of fighting in the territory war, come to me! Fortune and glory are waiting for you!"),
    DO_YOU_WISH_TO_FIGHT_ARE_YOU_AFRAID_NO_MATTER_HOW_HARD_YOU_TRY_YOU_HAVE_NOWHERE_TO_RUN_BUT_IF_YOU_FACE_IT_HEAD_ON_OUR_MERCENARY_TROOP_WILL_HELP_YOU_OUT(
            1_300_164,
            "Do you wish to fight? Are you afraid? No matter how hard you try, you have nowhere to run. But if you face it head on, our mercenary troop will help you out!"),
    CHARGE_CHARGE_CHARGE(1_300_165, "Charge! Charge! Charge!"),
    OLYMPIAD_CLASS_FREE_INDIVIDUAL_MATCH_IS_GOING_TO_BEGIN_IN_ARENA_S1_IN_A_MOMENT(
            1_300_166, "Olympiad class-free individual match is going to begin in Arena $s1 in a moment."),
    OLYMPIAD_CLASS_INDIVIDUAL_MATCH_IS_GOING_TO_BEGIN_IN_ARENA_S1_IN_A_MOMENT(
            1_300_167, "Olympiad class individual match is going to begin in Arena $s1 in a moment."),
    IF_YOUR_MEANS_OF_ARRIVAL_WAS_A_BIT_UNCONVENTIONAL_THEN_I_LL_BE_SENDING_YOU_BACK_TO_RUNE_TOWNSHIP_WHICH_IS_THE_NEAREST_TOWN(
            1_600_019,
            "If your means of arrival was a bit unconventional, then I'll be sending you back to Rune Township, which is the nearest town."),
    S1_S_COMMAND_CHANNEL_HAS_LOOTING_RIGHTS(1_800_009, "# $s1's Command Channel has looting rights."),
    THANK_YOU_FOR_SAVING_ME_FROM_THE_CLUTCHES_OF_EVIL(1_800_024, "Thank you for saving me from the clutches of evil!"),
    THAT_IS_IT_FOR_TODAY_LET_S_RETREAT_EVERYONE_PULL_BACK(
            1_800_025, "That is it for today...let's retreat. Everyone pull back!"),
    THANK_YOU_FOR_THE_RESCUE_IT_S_A_SMALL_GIFT(1_800_026, "Thank you for the rescue. It's a small gift."),
    AN_ALARM_HAS_BEEN_SET_OFF_EVERYBODY_WILL_BE_IN_DANGER_IF_THEY_ARE_NOT_TAKEN_CARE_OF_IMMEDIATELY(
            1_800_031,
            "An alarm has been set off! Everybody will be in danger if they are not taken care of immediately!"),
    AH_I_M_HUNGRY(1_800_042, "Ah - I'm hungry!"),
    I_M_THE_REAL_ONE(1_800_043, "I'm the real one!"),
    PICK_ME(1_800_044, "Pick me!"),
    TRUST_ME(1_800_045, "Trust me!"),
    NOT_THAT_DUDE_I_M_THE_REAL_ONE(1_800_046, "Not that dude, I'm the real one!"),
    DON_T_BE_FOOLED_DON_T_BE_FOOLED_I_M_THE_REAL_ONE(1_800_047, "Don't be fooled! Don't be fooled! I'm the real one!!"),
    YOU_VE_BEEN_FOOLED(1_800_049, "You've been fooled!"),
    SORRY_BUT_I_M_THE_FAKE_ONE(1_800_050, "Sorry, but...I'm the fake one."),
    I_M_THE_REAL_ONE_PHEW(1_800_051, "I'm the real one! Phew!!"),
    CAN_T_YOU_EVEN_FIND_OUT(1_800_052, "Can't you even find out?"),
    FIND_ME(1_800_053, "Find me!"),
    HUH_HOW_DID_YOU_KNOW_IT_WAS_ME(1_800_054, "Huh?! How did you know it was me?"),
    EXCELLENT_CHOICE_TEEHEE(1_800_055, "Excellent choice! Teehee!"),
    YOU_VE_DONE_WELL(1_800_056, "You've done well!"),
    OH_VERY_SENSIBLE(1_800_057, "Oh... very sensible?"),
    DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH(1_800_067, "Demon King Beleth, give me the power! Aaahh!!!"),
    HUN_HUNGRY(1_800_073, "Hun.. hungry"),
    GUYS_SHOW_THEM_OUR_POWER(1_800_076, "Guys, show them our power!!!!"),
    YOU_HAVE_FINALLY_COME_HERE_BUT_YOU_WILL_NOT_BE_ABLE_TO_FIND_THE_SECRET_ROOM(
            1_800_077, "You have finally come here. But you will not be able to find the secret room!"),
    YOU_HAVE_DONE_WELL_IN_FINDING_ME_BUT_I_CANNOT_JUST_HAND_YOU_THE_KEY(
            1_800_078, "You have done well in finding me, but I cannot just hand you the key!"),
    S1_SECOND_S_REMAINING(1_800_079, "$s1 second(s) remaining."),
    MATCH_BEGINS_IN_S1_MINUTE_S_PLEASE_GATHER_AROUND_THE_ADMINISTRATOR(
            1_800_080, "Match begins in $s1 minute(s). Please gather around the administrator."),
    THE_MATCH_IS_AUTOMATICALLY_CANCELED_BECAUSE_YOU_ARE_TOO_FAR_FROM_THE_ADMISSION_MANAGER(
            1_800_081, "The match is automatically canceled because you are too far from the admission manager."),
    UGH_I_HAVE_BUTTERFLIES_IN_MY_STOMACH_THE_SHOW_STARTS_SOON(
            1_800_082, "Ugh, I have butterflies in my stomach.. The show starts soon..."),
    THANK_YOU_ALL_FOR_COMING_HERE_TONIGHT(1_800_083, "Thank you all for coming here tonight."),
    IT_IS_AN_HONOR_TO_HAVE_THE_SPECIAL_SHOW_TODAY(1_800_084, "It is an honor to have the special show today."),
    FANTASY_ISLE_IS_FULLY_COMMITTED_TO_YOUR_HAPPINESS(1_800_085, "Fantasy Isle is fully committed to your happiness."),
    NOW_I_D_LIKE_TO_INTRODUCE_THE_MOST_BEAUTIFUL_SINGER_IN_ADEN_PLEASE_WELCOME_LEYLA_MIRA(
            1_800_086, "Now I'd like to introduce the most beautiful singer in Aden. Please welcome...Leyla Mira!"),
    HERE_SHE_COMES(1_800_087, "Here she comes!"),
    THANK_YOU_VERY_MUCH_LEYLA(1_800_088, "Thank you very much, Leyla!"),
    NOW_WE_RE_IN_FOR_A_REAL_TREAT(1_800_089, "Now we're in for a real treat."),
    JUST_BACK_FROM_THEIR_WORLD_TOUR_PUT_YOUR_HANDS_TOGETHER_FOR_THE_FANTASY_ISLE_CIRCUS(
            1_800_090, "Just back from their world tour…put your hands together for the Fantasy Isle Circus!"),
    COME_ON_EVERYONE(1_800_091, "Come on ~ everyone"),
    DID_YOU_LIKE_IT_THAT_WAS_SO_AMAZING(1_800_092, "Did you like it? That was so amazing."),
    NOW_WE_ALSO_INVITED_INDIVIDUALS_WITH_SPECIAL_TALENTS(
            1_800_093, "Now we also invited individuals with special talents."),
    LET_S_WELCOME_THE_FIRST_PERSON_HERE(1_800_094, "Let's welcome the first person here!"),
    OH(1_800_095, ";;;;;;Oh"),
    OKAY_NOW_HERE_COMES_THE_NEXT_PERSON_COME_ON_UP_PLEASE(
            1_800_096, "Okay, now here comes the next person. Come on up please."),
    OH_IT_LOOKS_LIKE_SOMETHING_GREAT_IS_GOING_TO_HAPPEN_RIGHT(
            1_800_097, "Oh, it looks like something great is going to happen, right?"),
    OH_MY(1_800_098, "Oh, my ;;;;"),
    THAT_S_G_GREAT_NOW_HERE_COMES_THE_LAST_PERSON(1_800_099, "That's g- .. great. Now, here comes the last person."),
    NOW_THIS_IS_THE_END_OF_TODAY_S_SHOW(1_800_100, "Now this is the end of today's show."),
    HOW_WAS_IT_I_HOPE_YOU_ALL_ENJOYED_IT(1_800_101, "How was it? I hope you all enjoyed it."),
    PLEASE_REMEMBER_THAT_FANTASY_ISLE_IS_ALWAYS_PLANNING_A_LOT_OF_GREAT_SHOWS_FOR_YOU(
            1_800_102, "Please remember that Fantasy Isle is always planning a lot of great shows for you."),
    WELL_I_WISH_I_COULD_CONTINUE_ALL_NIGHT_LONG_BUT_THIS_IS_IT_FOR_TODAY_THANK_YOU(
            1_800_103, "Well, I wish I could continue all night long, but this is it for today. Thank you."),
    WE_LOVE_YOU(1_800_104, "We love you."),
    HOW_COME_PEOPLE_ARE_NOT_HERE_WE_ARE_ABOUT_TO_START_THE_SHOW_HMM(
            1_800_105, "How come people are not here... We are about to start the show.. Hmm"),
    IT_S_NOT_EASY_TO_OBTAIN(1_800_107, "It's not easy to obtain."),
    YOU_RE_OUT_OF_YOUR_MIND_COMING_HERE(1_800_108, "You're out of your mind coming here..."),
    ENEMY_INVASION_HURRY_UP(1_800_109, "Enemy invasion! Hurry up!"),
    PROCESS_SHOULDN_T_BE_DELAYED_BECAUSE_OF_ME(1_800_110, "Process... shouldn't... be delayed... because of me..."),
    ALRIGHT_NOW_LEODAS_IS_YOURS(1_800_111, "Alright, now Leodas is yours!"),
    WE_MIGHT_NEED_NEW_SLAVES_I_LL_BE_BACK_SOON_SO_WAIT(
            1_800_112, "We might need new slaves... I'll be back soon, so wait!"),
    TIME_RIFT_DEVICE_ACTIVATION_SUCCESSFUL(1_800_113, "Time rift device activation successful!"),
    DETONATOR_INITIALIZATION_TIME_SET_FOR_S1_MINUTE_S_FROM_NOW(
            1_800_117, "Detonator initialization- time set for $s1 minute(s) from now-"),
    ZZZZ_CITY_INTERFERENCE_ERROR_FORWARD_EFFECT_CREATED(
            1_800_118, "Zzzz- city interference error - forward effect created-"),
    ZZZZ_CITY_INTERFERENCE_ERROR_RECURRENCE_EFFECT_CREATED(
            1_800_119, "Zzzz- city interference error - recurrence effect created-"),
    GUARDS_ARE_COMING_RUN(1_800_120, "Guards are coming, run!"),
    NOW_I_CAN_ESCAPE_ON_MY_OWN(1_800_121, "Now I can escape on my own!"),
    HA_HA_YES_DIE_SLOWLY_WRITHING_IN_PAIN_AND_AGONY(1_800_124, "Ha-ha yes, die slowly writhing in pain and agony!"),
    MORE_NEED_MORE_SEVERE_PAIN(1_800_125, "More... need more... severe pain..."),
    AHH_MY_LIFE_IS_BEING_DRAINED_OUT(1_800_126, "Ahh! My life is being drained out!"),
    SOMETHING_IS_BURNING_INSIDE_MY_BODY(1_800_127, "Something is burning inside my body!"),
    S1_THANK_YOU_FOR_GIVING_ME_YOUR_LIFE(1_800_129, "$s1, thank you... for giving me your life..."),
    I_FAILED_PLEASE_FORGIVE_ME_DARION(1_800_130, "I failed... Please forgive me, Darion..."),
    S1_I_LL_BE_BACK_DON_T_GET_COMFORTABLE(1_800_131, "$s1, I'll be back... don't get comfortable..."),
    HA_HA_YOU_WERE_SO_AFRAID_OF_DEATH_LET_ME_SEE_IF_YOU_FIND_ME_IN_TIME_MAYBE_YOU_CAN_FIND_A_WAY(
            1_800_135,
            "HA-HA! You were so afraid of death... let me see... If you find me in time... maybe you can... find a way ..."),
    DON_T_KILL_ME_PLEASE_SOMETHING_S_STRANGLING_ME(1_800_136, "Don't kill me please.. Something's strangling me..."),
    I_VE_HAD_IT_UP_TO_HERE_WITH_YOU_I_LL_TAKE_CARE_OF_YOU(
            1_800_178, "I've had it up to here with you! I'll take care of you!"),
    EMERGENCY_EMERGENCY_THE_OUTER_WALL_IS_WEAKENING_RAPIDLY(
            1_800_197, "Emergency! Emergency! The outer wall is weakening rapidly!"),
    THERE_ARE_5_MINUTES_REMAINING_TO_REGISTER_FOR_KRATEI_S_CUBE_MATCH(
            1_800_203, "There are 5 minutes remaining to register for Kratei's cube match."),
    THERE_ARE_3_MINUTES_REMAINING_TO_REGISTER_FOR_KRATEI_S_CUBE_MATCH(
            1_800_204, "There are 3 minutes remaining to register for Kratei's cube match."),
    THERE_ARE_1_MINUTES_REMAINING_TO_REGISTER_FOR_KRATEI_S_CUBE_MATCH(
            1_800_205, "There are 1 minutes remaining to register for Kratei's cube match."),
    THE_MATCH_WILL_BEGIN_IN_S1_MINUTE_S(1_800_206, "The match will begin in $s1 minute(s)."),
    THE_MATCH_WILL_BEGIN_SHORTLY(1_800_207, "The match will begin shortly."),
    YOU_HAVE_S1_MINUTE_S_TO_REGISTER_FOR_THE_MATCH(1_800_208, "You have $s1 minute(s) to register for the match."),
    OHH_OH_OH(1_800_209, "Ohh...oh...oh..."),
    IT_S_S1(1_800_214, "...It's $s1..."),
    S1_IS_STRONG(1_800_215, "...$s1 is strong..."),
    IT_S_ALWAYS_S1(1_800_216, "...It's always $s1..."),
    S1_WON_T_DO(1_800_217, "...$s1 won't do..."),
    YOU_WILL_BE_CURSED_FOR_SEEKING_THE_TREASURE(1_800_218, "You will be cursed for seeking the treasure!"),
    THE_AIRSHIP_HAS_BEEN_SUMMONED_IT_WILL_AUTOMATICALLY_DEPART_IN_5_MINUTES(
            1_800_219, "The airship has been summoned. It will automatically depart in 5 minutes."),
    THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_ADEN_CONTINENT_IN_1_MINUTE(
            1_800_220,
            "The regularly scheduled airship has arrived. It will depart for the Aden continent in 1 minute."),
    THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_ADEN_CONTINENT_HAS_DEPARTED(
            1_800_221, "The regularly scheduled airship that flies to the Aden continent has departed."),
    THE_REGULARLY_SCHEDULED_AIRSHIP_HAS_ARRIVED_IT_WILL_DEPART_FOR_THE_GRACIA_CONTINENT_IN_1_MINUTE(
            1_800_222,
            "The regularly scheduled airship has arrived. It will depart for the Gracia continent in 1 minute."),
    THE_REGULARLY_SCHEDULED_AIRSHIP_THAT_FLIES_TO_THE_GRACIA_CONTINENT_HAS_DEPARTED(
            1_800_223, "The regularly scheduled airship that flies to the Gracia continent has departed."),
    HUH_THE_SKY_LOOKS_FUNNY_WHAT_S_THAT(1_800_225, "Huh? The sky looks funny. What's that?"),
    A_POWERFUL_SUBORDINATE_IS_BEING_HELD_BY_THE_BARRIER_ORB_THIS_REACTION_MEANS(
            1_800_226, "A powerful subordinate is being held by the Barrier Orb! This reaction means...!"),
    BE_CAREFUL_SOMETHING_S_COMING(1_800_227, "Be careful...! Something's coming...!"),
    THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_N_IF_NO_PARTY_ENTERS_WITHIN_S1_SECONDS_THE_ATTACK_ON_THE_HEART_OF_IMMORTALITY_WILL_FAIL(
            1_800_229,
            "There is no party currently challenging Ekimus. \\n If no party enters within $s1 seconds, the attack on the Heart of Immortality will fail..."),
    THE_SOUL_COFFIN_HAS_AWAKENED_EKIMUS_IF_S1_MORE_SOUL_COFFIN_S_ARE_CREATED_THE_DEFENSE_OF_THE_HEART_OF_IMMORTALITY_WILL_FAIL(
            1_800_232,
            "The Soul Coffin has awakened Ekimus. If $s1 more Soul Coffin(s) are created, the defense of the Heart of Immortality will fail..."),
    C_MON_C_MON_SHOW_YOUR_FACE_YOU_LITTLE_RATS_LET_ME_SEE_WHAT_THE_DOOMED_WEAKLINGS_ARE_SCHEMING(
            1_800_233,
            "C'mon, c'mon! Show your face, you little rats! Let me see what the doomed weaklings are scheming!"),
    KEU_I_WILL_LEAVE_FOR_NOW_BUT_DON_T_THINK_THIS_IS_OVER_THE_SEED_OF_INFINITY_CAN_NEVER_DIE(
            1_800_236,
            "Keu... I will leave for now... But don't think this is over... The Seed of Infinity can never die..."),
    HALL_OF_EROSION(1_800_241, "Hall of Erosion"),
    HEART_OF_IMMORTALITY(1_800_242, "Heart of Immortality"),
    ATTACK(1_800_243, "Attack"),
    DEFEND(1_800_244, "Defend"),
    CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE(
            1_800_245, "Congratulations! You have succeeded at $s1 $s2! The instance will shortly expire."),
    YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE(
            1_800_246, "You have failed at $s1 $s2... The instance will shortly expire."),
    S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR(
            1_800_247, "$s1's party has moved to a different location through the crack in the tumor!"),
    EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED(
            1_800_249, "Ekimus has sensed abnormal activity. \\nThe advancing party is forcefully expelled!"),
    I_SHALL_ACCEPT_YOUR_CHALLENGE_S1_COME_AND_DIE_IN_THE_ARMS_OF_IMMORTALITY(
            1_800_261, "I shall accept your challenge, $s1! Come and die in the arms of immortality!"),
    YOU_WILL_PARTICIPATE_IN_S1_S2_SHORTLY_BE_PREPARED_FOR_ANYTHING(
            1_800_262, "You will participate in $s1 $s2 shortly. Be prepared for anything."),
    YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN(
            1_800_263, "You can hear the undead of Ekimus rushing toward you. $s1 $s2, it has now begun!"),
    WITH_ALL_CONNECTIONS_TO_THE_TUMOR_SEVERED_EKIMUS_HAS_LOST_ITS_POWER_TO_CONTROL_THE_FERAL_HOUND(
            1_800_269,
            "With all connections to the tumor severed, Ekimus has lost its power to control the Feral Hound!"),
    WITH_THE_CONNECTION_TO_THE_TUMOR_RESTORED_EKIMUS_HAS_REGAINED_CONTROL_OVER_THE_FERAL_HOUND(
            1_800_270,
            "With the connection to the tumor restored, Ekimus has regained control over the Feral Hound..."),
    THE_ENEMIES_HAVE_ATTACKED_EVERYONE_COME_OUT_AND_FIGHT_URGH(
            1_800_273, "The enemies have attacked. Everyone come out and fight!!!! ... Urgh~!"),
    THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NIN_ORDER_TO_DRAW_OUT_THE_COWARDLY_COHEMENES_YOU_MUST_DESTROY_ALL_THE_TUMORS(
            1_800_274,
            "The tumor inside $s1 has been destroyed! \\nIn order to draw out the cowardly Cohemenes, you must destroy all the tumors!"),
    OBELISK_HAS_COLLAPSED_DON_T_LET_THE_ENEMIES_JUMP_AROUND_WILDLY_ANYMORE(
            1_800_295, "Obelisk has collapsed. Don't let the enemies jump around wildly anymore!!!!"),
    ENEMIES_ARE_TRYING_TO_DESTROY_THE_FORTRESS_EVERYONE_DEFEND_THE_FORTRESS(
            1_800_296, "Enemies are trying to destroy the fortress. Everyone defend the fortress!!!!"),
    COME_OUT_WARRIORS_PROTECT_SEED_OF_DESTRUCTION(1_800_297, "Come out, warriors. Protect Seed of Destruction."),
    ALL_THE_TUMORS_INSIDE_S1_HAVE_BEEN_DESTROYED_DRIVEN_INTO_A_CORNER_COHEMENES_APPEARS_CLOSE_BY(
            1_800_299,
            "All the tumors inside $s1 have been destroyed! Driven into a corner, Cohemenes appears close by!"),
    THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_NEARBY_UNDEAD_THAT_WERE_ATTACKING_SEED_OF_LIFE_START_LOSING_THEIR_ENERGY_AND_RUN_AWAY(
            1_800_300,
            "The tumor inside $s1 has been destroyed! \\nThe nearby Undead that were attacking Seed of Life start losing their energy and run away!"),
    THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE(
            1_800_301,
            "The tumor inside $s1 has completely revived. \\nRecovered nearby Undead are swarming toward Seed of Life..."),
    THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED(
            1_800_302, "The tumor inside $s1 that has provided energy \\n to Ekimus is destroyed!"),
    THE_TUMOR_INSIDE_S1_HAS_BEEN_COMPLETELY_RESURRECTED_N_AND_STARTED_TO_ENERGIZE_EKIMUS_AGAIN(
            1_800_303,
            "The tumor inside $s1 has been completely resurrected \\n and started to energize Ekimus again..."),
    THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_SPEED_THAT_EKIMUS_CALLS_OUT_HIS_PREY_HAS_SLOWED_DOWN(
            1_800_304,
            "The tumor inside $s1 has been destroyed! \\nThe speed that Ekimus calls out his prey has slowed down!"),
    THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NEKIMUS_STARTED_TO_REGAIN_HIS_ENERGY_AND_IS_DESPERATELY_LOOKING_FOR_HIS_PREY(
            1_800_305,
            "The tumor inside $s1 has completely revived. \\nEkimus started to regain his energy and is desperately looking for his prey..."),
    BRING_MORE_MORE_SOULS(1_800_306, "Bring more, more souls...!"),
    MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_WE_RE_GATHERING_BRAVE_ADVENTURERS_TO_ATTACK_TIAT_S_MOUNTED_TROOP_THAT_S_ROOTED_IN_THE_SEED_OF_DESTRUCTION(
            1_800_695,
            "Messenger, inform the patrons of the Keucereus Alliance Base! We're gathering brave adventurers to attack Tiat's Mounted Troop that's rooted in the Seed of Destruction."),
    MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_THE_SEED_OF_DESTRUCTION_IS_CURRENTLY_SECURED_UNDER_THE_FLAG_OF_THE_KEUCEREUS_ALLIANCE(
            1_800_696,
            "Messenger, inform the patrons of the Keucereus Alliance Base! The Seed of Destruction is currently secured under the flag of the Keucereus Alliance!"),
    MESSENGER_INFORM_THE_BROTHERS_IN_KUCEREUS_CLAN_OUTPOST_BRAVE_ADVENTURERS_WHO_HAVE_CHALLENGED_THE_SEED_OF_INFINITY_ARE_CURRENTLY_INFILTRATING_THE_HALL_OF_EROSION_THROUGH_THE_DEFENSIVELY_WEAK_HALL_OF_SUFFERING(
            1_800_698,
            "Messenger, inform the brothers in Kucereus' clan outpost! Brave adventurers who have challenged the Seed of Infinity are currently infiltrating the Hall of Erosion through the defensively weak Hall of Suffering!"),
    MESSENGER_INFORM_THE_BROTHERS_IN_KUCEREUS_CLAN_OUTPOST_SWEEPING_THE_SEED_OF_INFINITY_IS_CURRENTLY_COMPLETE_TO_THE_HEART_OF_THE_SEED_EKIMUS_IS_BEING_DIRECTLY_ATTACKED_AND_THE_UNDEAD_REMAINING_IN_THE_HALL_OF_SUFFERING_ARE_BEING_ERADICATED(
            1_800_699,
            "Messenger, inform the brothers in Kucereus' clan outpost! Sweeping the Seed of Infinity is currently complete to the Heart of the Seed. Ekimus is being directly attacked, and the Undead remaining in the Hall of Suffering are being eradicated!"),
    MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_THE_SEED_OF_INFINITY_IS_CURRENTLY_SECURED_UNDER_THE_FLAG_OF_THE_KEUCEREUS_ALLIANCE(
            1_800_700,
            "Messenger, inform the patrons of the Keucereus Alliance Base! The Seed of Infinity is currently secured under the flag of the Keucereus Alliance!"),
    MESSENGER_INFORM_THE_PATRONS_OF_THE_KEUCEREUS_ALLIANCE_BASE_THE_RESURRECTED_UNDEAD_IN_THE_SEED_OF_INFINITY_ARE_POURING_INTO_THE_HALL_OF_SUFFERING_AND_THE_HALL_OF_EROSION(
            1_800_702,
            "Messenger, inform the patrons of the Keucereus Alliance Base! The resurrected Undead in the Seed of Infinity are pouring into the Hall of Suffering and the Hall of Erosion!"),
    MESSENGER_INFORM_THE_BROTHERS_IN_KUCEREUS_CLAN_OUTPOST_EKIMUS_IS_ABOUT_TO_BE_REVIVED_BY_THE_RESURRECTED_UNDEAD_IN_SEED_OF_INFINITY_SEND_ALL_REINFORCEMENTS_TO_THE_HEART_AND_THE_HALL_OF_SUFFERING(
            1_800_703,
            "Messenger, inform the brothers in Kucereus' clan outpost! Ekimus is about to be revived by the resurrected Undead in Seed of Infinity. Send all reinforcements to the Heart and the Hall of Suffering!"),
    STABBING_THREE_TIMES(1_800_704, "Stabbing three times!"),
    IT_S_HURTING_I_M_IN_PAIN_WHAT_CAN_I_DO_FOR_THE_PAIN(
            1_800_718, "It's hurting... I'm in pain... What can I do for the pain..."),
    NO_WHEN_I_LOSE_THAT_ONE_I_LL_BE_IN_MORE_PAIN(1_800_719, "No... When I lose that one... I'll be in more pain..."),
    HAHAHAH_I_CAPTURED_SANTA_CLAUS_THERE_WILL_BE_NO_GIFTS_THIS_YEAR(
            1_800_720, "Hahahah!!! I captured Santa Claus!! There will be no gifts this year!!!"),
    NOW_WHY_DON_T_YOU_TAKE_UP_THE_CHALLENGE(1_800_721, "Now! Why don’t you take up the challenge?"),
    COME_ON_I_LL_TAKE_ALL_OF_YOU_ON(1_800_722, "Come on, I'll take all of you on! "),
    HOW_ABOUT_IT_I_THINK_I_WON(1_800_723, "How about it? I think I won?"),
    NOW_THOSE_OF_YOU_WHO_LOST_GO_AWAY(1_800_724, "Now!! Those of you who lost, go away!"),
    WHAT_A_BUNCH_OF_LOSERS(1_800_725, "What a bunch of losers."),
    I_GUESS_YOU_CAME_TO_RESCUE_SANTA_BUT_YOU_PICKED_THE_WRONG_PERSON(
            1_800_726, "I guess you came to rescue Santa. But you picked the wrong person."),
    AH_OKAY(1_800_727, "Ah, okay..."),
    AGH_I_WASN_T_GOING_TO_DO_THAT(1_800_728, "Agh!! I wasn’t going to do that!"),
    YOU_RE_CURSED_OH_WHAT(1_800_729, "You’re cursed!! Oh.. What?"),
    STOP_IT_NO_MORE_I_DID_IT_BECAUSE_I_WAS_TOO_LONELY(
            1_800_731, "Stop it, no more... I did it because I was too lonely..."),
    I_HAVE_TO_RELEASE_SANTA_HOW_INFURIATING(1_800_732, "I have to release Santa... How infuriating!!!"),
    I_HATE_HAPPY_MERRY_CHRISTMAS(1_800_733, "I hate happy Merry Christmas!!! "),
    OH_I_M_BORED(1_800_734, "Oh. I'm bored."),
    SHALL_I_GO_TO_TAKE_A_LOOK_IF_SANTA_IS_STILL_THERE_HEHE(
            1_800_735, "Shall I go to take a look if Santa is still there? Hehe"),
    OH_HO_HO_MERRY_CHRISTMAS(1_800_736, "Oh ho ho.... Merry Christmas!! "),
    SANTA_COULD_GIVE_NICE_PRESENTS_ONLY_IF_HE_S_RELEASED_FROM_THE_TURKEY(
            1_800_737, "Santa could give nice presents only if he's released from the Turkey..."),
    OH_HO_HO_OH_HO_HO_THANK_YOU_LADIES_AND_GENTLEMEN_I_WILL_REPAY_YOU_FOR_SURE(
            1_800_738, "Oh ho ho... Oh ho ho... Thank you. Ladies and gentlemen! I will repay you for sure."),
    MERRY_CHRISTMAS_YOU_RE_DOING_A_GOOD_JOB(1_800_739, "Merry Christmas~ You’re doing a good job. "),
    MERRY_CHRISTMAS_THANK_YOU_FOR_RESCUING_ME_FROM_THAT_WRETCHED_TURKEY(
            1_800_740, "Merry Christmas~ Thank you for rescuing me from that wretched Turkey. "),
    S1_I_HAVE_PREPARED_A_GIFT_FOR_YOU(1_800_741, "$s1 . I have prepared a gift for you. "),
    I_HAVE_A_GIFT_FOR_S1(1_800_742, "I have a gift for $s1."),
    TAKE_A_LOOK_AT_THE_INVENTORY_I_HOPE_YOU_LIKE_THE_GIFT_I_GAVE_YOU(
            1_800_743, "Take a look at the inventory. I hope you like the gift I gave you. "),
    TAKE_A_LOOK_AT_THE_INVENTORY_PERHAPS_THERE_MIGHT_BE_A_BIG_PRESENT(
            1_800_744, "Take a look at the inventory. Perhaps there might be a big present~"),
    I_M_TIRED_OF_DEALING_WITH_YOU_I_M_LEAVING(1_800_745, "I’m tired of dealing with you. I’m leaving."),
    WHEN_ARE_YOU_GOING_TO_STOP_I_SLOWLY_STARTED_TO_BE_TIRED_OF_IT(
            1_800_746, "When are you going to stop? I slowly started to be tired of it."),
    MESSAGE_FROM_SANTA_CLAUS_MANY_BLESSINGS_TO_S1_WHO_SAVED_ME(
            1_800_747, "Message from Santa Claus: Many blessings to $s1, who saved me~"),
    GRUNT_WHAT_S_WRONG_WITH_ME(1_800_828, "Grunt... What's... wrong with me..."),
    GRUNT_OH(1_800_829, "...Grunt... Oh..."),
    THE_GRAVE_ROBBER_WARRIOR_HAS_BEEN_FILLED_WITH_DARK_ENERGY_AND_IS_ATTACKING_YOU(
            1_800_830, "The grave robber warrior has been filled with dark energy and is attacking you!"),
    WAIT_WAIT_STOP_SAVE_ME_AND_I_LL_GIVE_YOU_10_000_000_ADENA(
            1_800_832, "Wait... Wait! Stop! Save me, and I'll give you 10,000,000 adena!!"),
    I_DON_T_WANT_TO_FIGHT(1_800_833, "I... don't want to fight..."),
    IS_THIS_REALLY_NECESSARY(1_800_834, "Is this really necessary...?"),
    TH_THANKS_I_COULD_HAVE_BECOME_GOOD_FRIENDS_WITH_YOU(
            1_800_835, "Th... Thanks... I could have become good friends with you..."),
    I_LL_GIVE_YOU_10_000_000_ADENA_LIKE_I_PROMISED_I_MIGHT_BE_AN_ORC_WHO_KEEPS_MY_PROMISES(
            1_800_836, "I'll give you 10,000,000 adena, like I promised! I might be an orc who keeps my promises!"),
    THANKS_BUT_THAT_THING_ABOUT_10_000_000_ADENA_WAS_A_LIE_SEE_YA(
            1_800_837, "Thanks, but that thing about 10,000,000 adena was a lie! See ya!!"),
    YOU_RE_PRETTY_DUMB_TO_BELIEVE_ME(1_800_838, "You're pretty dumb to believe me!"),
    UGH_A_CURSE_UPON_YOU(1_800_839, "Ugh... A curse upon you...!"),
    I_REALLY_DIDN_T_WANT_TO_FIGHT(1_800_840, "I really... didn't want... to fight..."),
    S1_THAT_STRANGER_MUST_BE_DEFEATED_HERE_IS_THE_ULTIMATE_HELP(
            1_800_845, "$s1! That stranger must be defeated. Here is the ultimate help!"),
    LOOK_HERE_S1_DON_T_FALL_TOO_FAR_BEHIND(1_800_846, "Look here!! $s1. Don't fall too far behind."),
    WHO_HAS_AWAKENED_US_FROM_OUR_SLUMBER(1_800_848, "Who has awakened us from our slumber?"),
    ALL_WILL_PAY_A_SEVERE_PRICE_TO_ME_AND_THESE_HERE(1_800_849, "All will pay a severe price to me and these here."),
    SHYEED_S_CRY_IS_STEADILY_DYING_DOWN(1_800_850, "Shyeed's cry is steadily dying down."),
    OH_GIANTS_AN_INTRUDER_HAS_BEEN_DISCOVERED(1_800_861, "Oh giants, an intruder has been discovered."),
    ALL_IS_VANITY_BUT_THIS_CANNOT_BE_THE_END(1_800_862, "All is vanity! but this cannot be the end!"),
    INTRUDER_DETECTED(1_800_865, " Intruder detected "),
    THE_CANDLES_CAN_LEAD_YOU_TO_ZAKEN_DESTROY_HIM(1_800_866, "The candles can lead you to Zaken. Destroy him"),
    WHO_DARES_AWAKEN_THE_MIGHTY_ZAKEN(1_800_867, "Who dares awaken the mighty Zaken?"),
    SORRY_BUT_THIS_IS_ALL_I_HAVE_GIVE_ME_A_BREAK(1_800_871, "Sorry but this is all I have.. Give me a break!"),
    YOU_GUYS_ARE_DETECTED(1_800_875, "You guys are detected!"),
    WHAT_KIND_OF_CREATURES_ARE_YOU(1_800_876, "What kind of creatures are you!"),
    LIFE_STONE_FROM_THE_BEGINNING_ACQUIRED(1_800_878, "Life Stone from the Beginning acquired"),
    WHEN_INVENTORY_WEIGHT_NUMBER_ARE_MORE_THAN_80_THE_LIFE_STONE_FROM_THE_BEGINNING_CANNOT_BE_ACQUIRED(
            1_800_879,
            "When inventory weight/number are more than 80%, the Life Stone from the Beginning cannot be acquired."),
    TWENTY_MINUTES_ARE_ADDED_TO_THE_REMAINING_TIME_IN_THE_INSTANT_ZONE(
            1_800_881, "20 minutes are added to the remaining time in the Instant Zone."),
    HURRY_HURRY(1_800_882, "Hurry hurry"),
    I_AM_NOT_THAT_TYPE_OF_PERSON_WHO_STAYS_IN_ONE_PLACE_FOR_A_LONG_TIME(
            1_800_883, "I am not that type of person who stays in one place for a long time"),
    IT_S_HARD_FOR_ME_TO_KEEP_STANDING_LIKE_THIS(1_800_884, "It's hard for me to keep standing like this"),
    WHY_DON_T_I_GO_THAT_WAY_THIS_TIME(1_800_885, "Why don't I go that way this time"),
    WELCOME(1_800_886, "Welcome!"),
    LISTEN_OH_TANTAS_I_HAVE_RETURNED_THE_PROPHET_YUGOROS_OF_THE_BLACK_ABYSS_IS_WITH_ME_SO_DO_NOT_BE_AFRAID(
            1_801_077,
            "Listen, oh Tantas! I have returned! The Prophet Yugoros of the Black Abyss is with me, so do not be afraid!"),
    WELCOME_S1_LET_US_SEE_IF_YOU_HAVE_BROUGHT_A_WORTHY_OFFERING_FOR_THE_BLACK_ABYSS(
            1_801_078, "Welcome, $s1! Let us see if you have brought a worthy offering for the Black Abyss!"),
    WHAT_A_FORMIDABLE_FOE_BUT_I_HAVE_THE_ABYSS_WEED_GIVEN_TO_ME_BY_THE_BLACK_ABYSS_LET_ME_SEE(
            1_801_079,
            "What a formidable foe! But I have the Abyss Weed given to me by the Black Abyss! Let me see..."),
    NO_HOW_DARE_YOU_STOP_ME_FROM_USING_THE_ABYSS_WEED_DO_YOU_KNOW_WHAT_YOU_HAVE_DONE(
            1_801_081, "No! How dare you stop me from using the Abyss Weed... Do you know what you have done?!"),
    LISTEN_OH_TANTAS_THE_BLACK_ABYSS_IS_FAMISHED_FIND_SOME_FRESH_OFFERINGS(
            1_801_083, "Listen, oh Tantas! The Black Abyss is famished! Find some fresh offerings!"),
    AH_HOW_COULD_I_LOSE_OH_BLACK_ABYSS_RECEIVE_ME(
            1_801_084, "Ah... How could I lose... Oh, Black Abyss, receive me..."),
    BEGIN_STAGE_4(1_801_089, "Begin stage 4"),
    TIME_REMAINING_UNTIL_NEXT_BATTLE(1_801_090, "Time remaining until next battle"),
    S1_MAY_THE_PROTECTION_OF_THE_GODS_BE_UPON_YOU(1_801_096, "$s1. May the protection of the gods be upon you!"),
    FREYA_HAS_STARTED_TO_MOVE(1_801_097, "Freya has started to move."),
    HOW_COULD_I_FALL_IN_A_PLACE_LIKE_THIS(1_801_098, "How could I... fall... in a place like this..."),
    I_CAN_FINALLY_TAKE_A_BREATHER_BY_THE_WAY_WHO_ARE_YOU_HMM_I_THINK_I_KNOW_WHO_SENT_YOU(
            1_801_099, "I can finally take a breather. By the way, who are you? Hmm... I think I know who sent you. "),
    BATTLE_END_LIMIT_TIME(1_801_110, "Battle end limit time"),
    STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE(1_801_111, "Strong magic power can be felt from somewhere!!"),
    HOW_DARE_YOU_ATTACK_MY_RECRUITS(1_801_112, "How dare you attack my recruits!!"),
    WHO_IS_DISRUPTING_THE_ORDER(1_801_113, "Who is disrupting the order?!"),
    THE_DRILLMASTER_IS_DEAD(1_801_114, "The drillmaster is dead!"),
    LINE_UP_THE_RANKS(1_801_115, "Line up the ranks!!"),
    I_BROUGHT_THE_FOOD(1_801_116, "I brought the food."),
    COME_AND_EAT(1_801_117, "Come and eat."),
    LOOKS_DELICIOUS(1_801_118, "Looks delicious."),
    LET_S_GO_EAT(1_801_119, "Let's go eat."),
    ARCHER_GIVE_YOUR_BREATH_FOR_THE_INTRUDER(1_801_120, "Archer. Give your breath for the intruder!"),
    MY_KNIGHTS_SHOW_YOUR_LOYALTY(1_801_121, "My knights. Show your loyalty!!"),
    I_CAN_TAKE_IT_NO_LONGER(1_801_122, "I can take it no longer!!!"),
    ARCHER_HEED_MY_CALL(1_801_123, "Archer. Heed my call!"),
    THE_SPACE_FEELS_LIKE_ITS_GRADUALLY_STARTING_TO_SHAKE(
            1_801_124, "The space feels like its gradually starting to shake."),
    I_CAN_NO_LONGER_STAND_BY(1_801_125, "I can no longer stand by."),
    MAGUEN_APPEARANCE(1_801_149, "Maguen appearance!!!"),
    ENOUGH_MAGUEN_PLASMA_BISTAKON_HAVE_GATHERED(1_801_150, "Enough Maguen Plasma - Bistakon have gathered."),
    ENOUGH_MAGUEN_PLASMA_COKRAKON_HAVE_GATHERED(1_801_151, "Enough Maguen Plasma - Cokrakon have gathered."),
    ENOUGH_MAGUEN_PLASMA_LEPTILIKON_HAVE_GATHERED(1_801_152, "Enough Maguen Plasma - Leptilikon have gathered."),
    THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_AND_ARE_HARMONIZED(
            1_801_153, "The plasmas have filled the aeroscope and are harmonized."),
    THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_BUT_THEY_ARE_RAMMING_INTO_EACH_OTHER_EXPLODING_AND_DYING(
            1_801_154,
            "The plasmas have filled the aeroscope but they are ramming into each other, exploding, and dying."),
    AMAZING_S1_TOOK_100_OF_THESE_SOUL_STONE_FRAGMENTS_WHAT_A_COMPLETE_SWINDLER(
            1_801_155, "Amazing. $s1 took 100 of these soul stone fragments. What a complete swindler."),
    HMM_HEY_DID_YOU_GIVE_S1_SOMETHING_BUT_IT_WAS_JUST_1_HAHA(
            1_801_156, "Hmm? Hey, did you give $s1 something? But it was just 1. Haha."),
    S1_PULLED_ONE_WITH_S2_DIGITS_LUCKY_NOT_BAD(1_801_157, "$s1 pulled one with $s2 digits. Lucky~ Not bad~"),
    IT_S_BETTER_THAN_LOSING_IT_ALL_RIGHT_OR_DOES_THIS_FEEL_WORSE(
            1_801_158, "It's better than losing it all, right? Or does this feel worse?"),
    AHEM_S1_HAS_NO_LUCK_AT_ALL_TRY_PRAYING(1_801_159, "Ahem~! $s1 has no luck at all. Try praying."),
    AH_IT_S_OVER_WHAT_KIND_OF_GUY_IS_THAT_DAMN_FINE_YOU_S1_TAKE_IT_AND_GET_OUTTA_HERE(
            1_801_160, "Ah... It's over. What kind of guy is that? Damn... Fine, you $s1, take it and get outta here."),
    A_BIG_PIECE_IS_MADE_UP_OF_LITTLE_PIECES_SO_HERE_S_A_LITTLE_PIECE(
            1_801_161, "A big piece is made up of little pieces. So here's a little piece~"),
    YOU_DON_T_FEEL_BAD_RIGHT_ARE_YOU_SAD_BUT_DON_T_CRY(
            1_801_162, "You don't feel bad, right? Are you sad? But don't cry~"),
    OK_WHO_S_NEXT_IT_ALL_DEPENDS_ON_YOUR_FATE_AND_LUCK_RIGHT_AT_LEAST_COME_AND_TAKE_A_LOOK(
            1_801_163, "OK~ Who's next? It all depends on your fate and luck, right? At least come and take a look."),
    NO_ONE_ELSE_DON_T_WORRY_I_DON_T_BITE_HAHA(1_801_164, "No one else? Don't worry~ I don't bite. Haha~!"),
    THERE_WAS_SOMEONE_WHO_WON_10_000_FROM_ME_A_WARRIOR_SHOULDN_T_JUST_BE_GOOD_AT_FIGHTING_RIGHT_YOU_VE_GOTTA_BE_GOOD_IN_EVERYTHING(
            1_801_165,
            "There was someone who won 10,000 from me. A warrior shouldn't just be good at fighting, right? You've gotta be good in everything."),
    OK_MASTER_OF_LUCK_THAT_S_YOU_HAHA_WELL_ANYONE_CAN_COME_AFTER_ALL(
            1_801_166, "OK~ Master of luck? That's you? Haha~! Well, anyone can come after all."),
    SHEDDING_BLOOD_IS_A_GIVEN_ON_THE_BATTLEFIELD_AT_LEAST_IT_S_SAFE_HERE(
            1_801_167, "Shedding blood is a given on the battlefield. At least it's safe here."),
    GASP(1_801_168, "Gasp!"),
    IS_IT_STILL_LONG_OFF(1_801_169, "Is it still long off?"),
    IS_ERMIAN_WELL_EVEN_I_CAN_T_BELIEVE_THAT_I_SURVIVED_IN_A_PLACE_LIKE_THIS(
            1_801_170, "Is Ermian well? Even I can't believe that I survived in a place like this..."),
    I_DON_T_KNOW_HOW_LONG_IT_S_BEEN_SINCE_I_PARTED_COMPANY_WITH_YOU_TIME_DOESN_T_SEEM_TO_MOVE_IT_JUST_FEELS_TOO_LONG(
            1_801_171,
            "I don't know how long it's been since I parted company with you... Time doesn't seem to move... It just feels too long..."),
    SORRY_TO_SAY_THIS_BUT_THE_PLACE_YOU_STRUCK_ME_BEFORE_NOW_HURTS_GREATLY(
            1_801_172, "Sorry to say this, but... The place you struck me before now hurts greatly..."),
    UGH_I_M_SORRY_IT_LOOKS_LIKE_THIS_IS_IT_FOR_ME_I_WANTED_TO_LIVE_AND_SEE_MY_FAMILY(
            1_801_173, "Ugh... I'm sorry... It looks like this is it for me... I wanted to live and see my family..."),
    WHERE_ARE_YOU_I_CAN_T_SEE_ANYTHING(1_801_174, "Where are you? I can't see anything."),
    WHERE_ARE_YOU_REALLY_I_CAN_T_FOLLOW_YOU_LIKE_THIS(
            1_801_175, "Where are you, really? I can't follow you like this."),
    I_M_SORRY_THIS_IS_IT_FOR_ME(1_801_176, "I'm sorry... This is it for me."),
    SOB_TO_SEE_ERMIAN_AGAIN_CAN_I_GO_TO_MY_FAMILY_NOW(
            1_801_177, "Sob~ To see Ermian again... Can I go to my family now?"),
    MAGIC_POWER_SO_STRONG_THAT_IT_COULD_MAKE_YOU_LOSE_YOUR_MIND_CAN_BE_FELT_FROM_SOMEWHERE(
            1_801_189, "Magic power so strong that it could make you lose your mind can be felt from somewhere!!"),
    EVEN_THOUGH_YOU_BRING_SOMETHING_CALLED_A_GIFT_AMONG_YOUR_HUMANS_IT_WOULD_JUST_BE_PROBLEMATIC_FOR_ME(
            1_801_190,
            "Even though you bring something called a gift among your humans, it would just be problematic for me..."),
    I_JUST_DON_T_KNOW_WHAT_EXPRESSION_I_SHOULD_HAVE_IT_APPEARED_ON_ME_ARE_HUMAN_S_EMOTIONS_LIKE_THIS_FEELING(
            1_801_191,
            "I just don't know what expression I should have it appeared on me. Are human's emotions like this feeling?"),
    THE_FEELING_OF_THANKS_IS_JUST_TOO_MUCH_DISTANT_MEMORY_FOR_ME(
            1_801_192, "The feeling of thanks is just too much distant memory for me..."),
    BUT_I_KIND_OF_MISS_IT_LIKE_I_HAD_FELT_THIS_FEELING_BEFORE(
            1_801_193, "But I kind of miss it... Like I had felt this feeling before..."),
    I_AM_ICE_QUEEN_FREYA_THIS_FEELING_AND_EMOTION_ARE_NOTHING_BUT_A_PART_OF_MELISSA_A_MEMORIES(
            1_801_194,
            "I am Ice Queen Freya... This feeling and emotion are nothing but a part of Melissa'a memories."),
    DEAR_S1_THINK_OF_THIS_AS_MY_APPRECIATION_FOR_THE_GIFT_TAKE_THIS_WITH_YOU_THERE_S_NOTHING_STRANGE_ABOUT_IT_IT_S_JUST_A_BIT_OF_MY_CAPRICIOUSNESS(
            1_801_195,
            "Dear $s1... Think of this as my appreciation for the gift. Take this with you. There's nothing strange about it. It's just a bit of my capriciousness..."),
    WHO_S_THERE_IF_YOU_DISTURB_THE_TEMPER_OF_THE_GREAT_LAND_DRAGON_ANTHARAS_I_WILL_NEVER_FORGIVE_YOU(
            1_811_137,
            "Who's there? If you disturb the temper of the great Land Dragon Antharas, I will never forgive you!"),
    THE_EVIL_LAND_DRAGON_ANTHARAS_HAS_BEEN_DEFEATED(1_900_150, "The evil Land Dragon Antharas has been defeated! "),
    THE_EVIL_FIRE_DRAGON_VALAKAS_HAS_BEEN_DEFEATED(1_900_151, "The evil Fire Dragon Valakas has been defeated! "),
    SHOW_RESPECT_TO_THE_HEROES_WHO_DEFEATED_THE_EVIL_DRAGON_AND_PROTECTED_THIS_ADEN_WORLD(
            1_900_172, "Show respect to the heroes who defeated the evil dragon and protected this Aden world!"),
    SHOUT_TO_CELEBRATE_THE_VICTORY_OF_THE_HEROES(1_900_173, "Shout to celebrate the victory of the heroes!"),
    PRAISE_THE_ACHIEVEMENT_OF_THE_HEROES_AND_RECEIVE_NEVIT_S_BLESSING(
            1_900_174, "Praise the achievement of the heroes and receive Nevit's blessing!"),
    THOSE_WHO_SET_FOOT_IN_THIS_PLACE_SHALL_NOT_LEAVE_ALIVE(
            1_911_116, "Those who set foot in this place shall not leave alive."),
    IF_YOU_WISH_TO_SEE_HELL_I_WILL_GRANT_YOU_YOUR_WISH(
            1_911_118, "If you wish to see hell, I will grant you your wish."),
    TIME_REMAINING(1_911_120, "Time Remaining : ");

    private static final Map<Integer, NpcStringId> BY_ID =
            Arrays.stream(values()).collect(Collectors.toUnmodifiableMap(NpcStringId::getId, Function.identity()));

    private final int id;
    private final String text;

    /** @return {@code null} when this server says no such string */
    public static NpcStringId of(int id) {
        return BY_ID.get(id);
    }

    public boolean hasParameters() {
        return text.contains("$s");
    }
}
