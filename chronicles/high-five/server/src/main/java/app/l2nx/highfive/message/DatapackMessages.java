/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.message;

import java.util.Map;

/** The messages the datapack names by their High Five number: conditions of items and skills, zones, map regions and the punishments of bots. */
public final class DatapackMessages {
    private static final Map<Integer, MessageKey> KEYS = Map.ofEntries(
            Map.entry(109, MessageKey.INVALID_TARGET),
            Map.entry(113, MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS),
            Map.entry(114, MessageKey.YOU_HAVE_ENTERED_THE_SHADOW_OF_THE_MOTHER_TREE),
            Map.entry(115, MessageKey.YOU_HAVE_LEFT_THE_SHADOW_OF_THE_MOTHER_TREE),
            Map.entry(129, MessageKey.YOUR_INVENTORY_IS_FULL),
            Map.entry(144, MessageKey.THAT_IS_AN_INCORRECT_TARGET),
            Map.entry(324, MessageKey.YOUR_FORCE_HAS_REACHED_MAXIMUM_CAPACITY),
            Map.entry(600, MessageKey.YOU_MAY_NOT_EQUIP_A_PET_ITEM),
            Map.entry(1_054, MessageKey.YOU_HAVE_ENTERED_A_MYSTICAL_LAND),
            Map.entry(1_055, MessageKey.YOU_HAVE_LEFT_A_MYSTICAL_LAND),
            Map.entry(1_518, MessageKey.YOU_DO_NOT_MEET_THE_REQUIRED_CONDITION_TO_EQUIP_THAT_ITEM),
            Map.entry(
                    1_685,
                    MessageKey.YOU_ARE_UNABLE_TO_EQUIP_THIS_ITEM_WHEN_YOUR_PK_COUNT_IS_GREATER_THAN_OR_EQUAL_TO_ONE),
            Map.entry(1_902, MessageKey.INCOMPATIBLE_ITEM_GRADE_THIS_ITEM_CANNOT_BE_USED),
            Map.entry(2_163, MessageKey.SOUL_CANNOT_BE_INCREASED_ANYMORE),
            Map.entry(2_195, MessageKey.YOU_DO_NOT_HAVE_ENOUGH_SOULS),
            Map.entry(2_292, MessageKey.AGATHION_SKILLS_CAN_BE_USED_ONLY_WHEN_YOUR_AGATHION_IS_SUMMONED),
            Map.entry(2_453, MessageKey.THE_CLOAK_CANNOT_BE_EQUIPPED_BECAUSE_YOUR_ARMOR_SET_IS_NOT_COMPLETE),
            Map.entry(
                    2_721, MessageKey.YOU_ARE_TOO_HIGH_TO_PERFORM_THIS_ACTION_PLEASE_LOWER_YOUR_ALTITUDE_AND_TRY_AGAIN),
            Map.entry(
                    2_955,
                    MessageKey
                            .THE_TERRITORY_WAR_EXCLUSIVE_DISGUISE_AND_TRANSFORMATION_CAN_BE_USED_20_MINUTES_BEFORE_THE_START_OF_THE_TERRITORY_WAR_TO_10_MINUTES_AFTER_ITS_END),
            Map.entry(
                    2_473,
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_CHATTING_WILL_BE_BLOCKED_FOR_10_MINUTES),
            Map.entry(
                    2_474,
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_PARTY_PARTICIPATION_WILL_BE_BLOCKED_FOR_60_MINUTES),
            Map.entry(
                    2_477,
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_ACTIONS_WILL_BE_RESTRICTED_FOR_120_MINUTES),
            Map.entry(
                    2_478,
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_YOUR_ACTIONS_WILL_BE_RESTRICTED_FOR_180_MINUTES),
            Map.entry(
                    2_480,
                    MessageKey
                            .YOU_HAVE_BEEN_REPORTED_AS_AN_ILLEGAL_PROGRAM_USER_SO_MOVEMENT_IS_PROHIBITED_FOR_120_MINUTES),
            Map.entry(910, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_TALKING_ISLAND_VILLAGE),
            Map.entry(911, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_GLUDIN_VILLAGE),
            Map.entry(912, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_GLUDIO),
            Map.entry(913, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_NEUTRAL_ZONE),
            Map.entry(914, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_ELVEN_VILLAGE),
            Map.entry(915, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_DARK_ELF_VILLAGE),
            Map.entry(916, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_DION),
            Map.entry(917, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_FLORAN_VILLAGE),
            Map.entry(918, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_GIRAN),
            Map.entry(919, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_GIRAN_HARBOR),
            Map.entry(920, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_ORC_VILLAGE),
            Map.entry(921, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_DWARVEN_VILLAGE),
            Map.entry(922, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_OREN),
            Map.entry(923, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_HUNTERS_VILLAGE),
            Map.entry(924, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_ADEN_CASTLE_TOWN),
            Map.entry(925, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_COLISEUM),
            Map.entry(926, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_HEINE),
            Map.entry(1_222, MessageKey.CURRENT_LOCATION_S1_S2_S3_GM_CONSULTATION_AREA),
            Map.entry(1_537, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_RUNE_VILLAGE),
            Map.entry(1_538, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_GODDARD),
            Map.entry(1_643, MessageKey.CURRENT_LOCATION_S1_S2_S3_DIMENSIONAL_GAP),
            Map.entry(1_659, MessageKey.CURRENT_LOCATION_S1_S2_S3_CEMETERY_OF_THE_EMPIRE),
            Map.entry(1_714, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_TOWN_OF_SCHUTTGART),
            Map.entry(1_924, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_PRIMEVAL_ISLE),
            Map.entry(2_189, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_KAMAEL_VILLAGE),
            Map.entry(2_190, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_SOUTH_END_OF_THE_WASTELANDS),
            Map.entry(2_259, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_FANTASY_ISLE),
            Map.entry(2_293, MessageKey.CURRENT_LOCATION_S1_S2_S3_INSIDE_THE_STEEL_CITADEL),
            Map.entry(2_321, MessageKey.CURRENT_LOCATION_INSIDE_KAMALOKA),
            Map.entry(2_322, MessageKey.CURRENT_LOCATION_INSIDE_NIA_KAMALOKA),
            Map.entry(2_323, MessageKey.CURRENT_LOCATION_INSIDE_RIM_KAMALOKA),
            Map.entry(2_710, MessageKey.CURRENT_LOCATION_S1_S2_S3_NEAR_THE_KEUCEREUS_ALLIANCE_BASE),
            Map.entry(2_711, MessageKey.CURRENT_LOCATION_S1_S2_S3_INSIDE_THE_SEED_OF_INFINITY),
            Map.entry(2_712, MessageKey.CURRENT_LOCATION_S1_S2_S3_OUTSIDE_THE_SEED_OF_INFINITY),
            Map.entry(2_716, MessageKey.CURRENT_LOCATION_S1_S2_S3_INSIDE_AERIAL_CLEFT),
            Map.entry(3_065, MessageKey.CURRENT_LOCATION_INSIDE_THE_CHAMBER_OF_DELUSION),
            Map.entry(3_170, MessageKey.CURRENT_LOCATION_S1_S2_S3_OUTSIDE_THE_SEED_OF_ANNIHILATION));

    private DatapackMessages() {}

    /** @throws IllegalArgumentException for a number no key is known for */
    public static MessageKey key(int number) {
        final MessageKey key = KEYS.get(number);
        if (key == null) {
            throw new IllegalArgumentException("The datapack names the message " + number + ", which has no key here");
        }
        return key;
    }
}
