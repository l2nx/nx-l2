/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel;

import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** What a challenger is told about somebody who cannot fight a duel now. */
public final class DuelRefusals {
    private DuelRefusals() {}

    public static MessageShown message(DuelRefusal refusal, Player duelist) {
        return MessageShown.builder(keyOf(refusal))
                .player(duelist.getAppearance().getVisibleName())
                .build();
    }

    public static MessageShown tooFarAway(Player challenged) {
        return MessageShown.builder(MessageKey.C1_CANNOT_RECEIVE_A_DUEL_CHALLENGE_BECAUSE_C1_IS_TOO_FAR_AWAY)
                .text(challenged.getName())
                .build();
    }

    private static MessageKey keyOf(DuelRefusal refusal) {
        return switch (refusal) {
            case IN_BATTLE -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_ENGAGED_IN_BATTLE;
            case HP_OR_MP_BELOW_HALF -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_S_HP_OR_MP_IS_BELOW_50;
            case ALREADY_IN_A_DUEL -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_ALREADY_ENGAGED_IN_A_DUEL;
            case IN_THE_OLYMPIAD -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_PARTICIPATING_IN_THE_OLYMPIAD;
            case HOLDS_A_CURSED_WEAPON -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_IN_A_CHAOTIC_STATE;
            case IN_A_PRIVATE_STORE ->
                MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_ENGAGED_IN_A_PRIVATE_STORE_OR_MANUFACTURE;
            case RIDING -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_RIDING_A_BOAT_STEED_OR_STRIDER;
            case FISHING -> MessageKey.C1_CANNOT_DUEL_BECAUSE_C1_IS_CURRENTLY_FISHING;
            case PROHIBITED_AREA ->
                MessageKey
                        .C1_CANNOT_MAKE_A_CHALLENGE_TO_A_DUEL_BECAUSE_C1_IS_CURRENTLY_IN_A_DUEL_PROHIBITED_AREA_PEACEFUL_ZONE_SEVEN_SIGNS_ZONE_NEAR_WATER_RESTART_PROHIBITED_AREA;
        };
    }
}
