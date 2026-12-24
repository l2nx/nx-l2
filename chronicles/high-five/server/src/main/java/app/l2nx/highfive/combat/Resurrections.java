/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.combat;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.stats.Formulas;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import java.time.Duration;

/** Raising the dead by somebody else, with the consent of the player: one offer at a time, for itself or for its pet. */
public final class Resurrections {
    private static final ComponentKey<Offer> OFFER = ComponentKey.of(Offer.class);
    private static final ComponentKey<Charm> CHARM = ComponentKey.of(Charm.class);
    private static final Duration TIME_OF_THE_CHARM = Duration.ofMinutes(1);

    private Resurrections() {}

    /** @param percent of the lost experience that comes back */
    private record Offer(boolean forThePet, double percent) {}

    /** The Charm of Courage: a siege participant with it is asked to rise where they fall. */
    private record Charm() {}

    public static void takeCharm(Player player) {
        CHARM.attach(player, new Charm());
    }

    /** By any death. */
    public static void spendCharm(Player player) {
        CHARM.detach(player);
    }

    public static boolean hasCharm(Player player) {
        return CHARM.get(player) != null;
    }

    /** @param power of the skill, before what the healer adds to it */
    public static void offer(Player player, Player healer, boolean forThePet, int power) {
        if (player.isResurrectionBlocked()) {
            return;
        }
        final Offer earlier = openOf(player);
        if (earlier != null) {
            healer.tell(refusal(earlier, forThePet));
            return;
        }
        if (!isDead(player, forThePet)) {
            return;
        }

        final double percent = Formulas.calculateSkillResurrectRestorePercent(power, healer);
        final Question.QuestionBuilder question =
                Question.builder().asker(Resurrections.class).answered(yes -> answer(player, yes));
        if (hasCharm(player)) {
            question.text(MessageKey.YOUR_CHARM_OF_COURAGE_IS_TRYING_TO_RESURRECT_YOU_WOULD_YOU_LIKE_TO_RESURRECT_NOW)
                    .time(TIME_OF_THE_CHARM);
        } else {
            question.text(
                            MessageKey
                                    .C1_IS_MAKING_AN_ATTEMPT_TO_RESURRECT_YOU_IF_YOU_CHOOSE_THIS_PATH_S2_EXPERIENCE_POINTS_WILL_BE_RETURNED_TO_YOU_DO_YOU_WANT_TO_BE_RESURRECTED)
                    .param(new MessageParam.PlayerName(healer.getAppearance().getVisibleName()))
                    .param(new MessageParam.Text(
                            Integer.toString((int) Math.round(LostExp.of(player) * percent / 100))));
        }
        OFFER.attach(player, new Offer(forThePet, percent));
        Questions.ask(player, question.build());
    }

    private static MessageKey refusal(Offer earlier, boolean forThePet) {
        if (earlier.forThePet() == forThePet) {
            return MessageKey.RESURRECTION_HAS_ALREADY_BEEN_PROPOSED;
        }
        return forThePet
                ? MessageKey.A_PET_CANNOT_BE_RESURRECTED_WHILE_IT_S_OWNER_IS_IN_THE_PROCESS_OF_RESURRECTING
                : MessageKey.WHILE_A_PET_IS_BEING_RESURRECTED_IT_CANNOT_HELP_IN_RESURRECTING_ITS_MASTER;
    }

    public static boolean isOffered(Player player) {
        return openOf(player) != null;
    }

    public static boolean isOfferedForThePet(Player player) {
        final Offer offer = openOf(player);
        return (offer != null) && offer.forThePet();
    }

    /** The player is alive again, or has left its body behind. */
    public static void withdraw(Player player) {
        OFFER.detach(player);
        Questions.withdraw(player, Resurrections.class);
    }

    // The window of a charm closes by itself, and with it the offer; one for a pet ends with the pet.
    private static Offer openOf(Player player) {
        final Offer offer = OFFER.get(player);
        return (offer != null) && Questions.isOpen(player, Resurrections.class) && isDead(player, offer.forThePet())
                ? offer
                : null;
    }

    private static void answer(Player player, boolean yes) {
        final Offer offer = OFFER.get(player);
        OFFER.detach(player);
        if (!yes || !isDead(player, offer.forThePet())) {
            return;
        }
        final Creature dead = offer.forThePet() ? player.getSummon() : player;
        if (offer.percent() > 0) {
            dead.doRevive(offer.percent());
        } else {
            dead.doRevive();
        }
    }

    private static boolean isDead(Player player, boolean forThePet) {
        return forThePet ? player.hasPet() && player.getSummon().isDead() : player.isDead();
    }
}
