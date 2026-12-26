/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.util.LocationUtil;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import org.apache.commons.lang3.ArrayUtils;

/** What each member of a group has to meet before a reflection is made for them, beside what no reflection does without. */
@FunctionalInterface
public interface EntryRule {
    /** @return what the group reads; {@code null} when the member may enter */
    ViewEvent refusalOf(Player leader, Player member);

    static EntryRule fromLevel(int least) {
        return meeting(
                member -> member.getLevel() >= least,
                MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
    }

    static EntryRule upToLevel(int most) {
        return meeting(
                member -> member.getLevel() <= most,
                MessageKey.C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY);
    }

    /** Near the leader, the height counted in. */
    static EntryRule near(int range) {
        return naming(
                (leader, member) -> LocationUtil.checkIfInRange(range, leader, member, true),
                MessageKey.C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_THEREFORE_IT_CANNOT_BE_PROCESSED);
    }

    /**
     * For one run until the reset over all dungeons of a kind, name all their templates: the entry itself asks only for
     * its own.
     */
    static EntryRule noneLocked(int... templates) {
        return meeting(
                member -> Reentries.lockedNow(member).stream()
                        .noneMatch(locked -> ArrayUtils.contains(templates, locked)),
                MessageKey.C1_MAY_NOT_RE_ENTER_YET);
    }

    /** @param refusal names the member */
    static EntryRule meeting(Predicate<Player> condition, MessageKey refusal) {
        return naming((_, member) -> condition.test(member), refusal);
    }

    private static EntryRule naming(BiPredicate<Player, Player> condition, MessageKey refusal) {
        return (leader, member) -> condition.test(leader, member)
                ? null
                : MessageShown.builder(refusal)
                        .player(member.getAppearance().getVisibleName())
                        .build();
    }
}
