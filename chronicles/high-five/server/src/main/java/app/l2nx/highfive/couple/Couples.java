/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import app.l2nx.highfive.couple.model.Bond;
import app.l2nx.highfive.couple.model.Proposal;
import app.l2nx.highfive.couple.model.Vows;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import org.springframework.stereotype.Component;

/** What two players are to each other, from the proposal over the engagement to the wedding. */
@Component
public class Couples implements PlayerLifecycle {
    public static boolean isInCouple(Player player) {
        return Bond.KEY.get(player) != null;
    }

    public static boolean isMarried(Player player) {
        final Bond bond = Bond.KEY.get(player);
        return (bond != null) && bond.married();
    }

    /** The player is in a couple. */
    public static int partnerOf(Player player) {
        return Bond.KEY.get(player).partner();
    }

    /** The player is in a couple. */
    public static long coupleOf(Player player) {
        return Bond.KEY.get(player).couple();
    }

    public static void engage(Player player, Couple couple) {
        final int partner =
                couple.getPlayer1Id() == player.getObjectId() ? couple.getPlayer2Id() : couple.getPlayer1Id();
        Bond.KEY.attach(player, new Bond(couple.getId(), partner, couple.getMaried()));
    }

    public static void part(Player player) {
        Bond.KEY.detach(player);
        Vows.KEY.detach(player);
    }

    public static void propose(Player suitor, Player asked) {
        Proposal.KEY.attach(asked, new Proposal(suitor.getObjectId()));
    }

    public static boolean hasProposal(Player player) {
        return Proposal.KEY.get(player) != null;
    }

    /** Somebody has proposed to the player. */
    public static void answerProposal(Player player, boolean accepted) {
        final Player suitor = World.getPlayer(Proposal.KEY.get(player).suitor());
        Proposal.KEY.detach(player);
        if (suitor == null) {
            return;
        }
        if (accepted) {
            CoupleManager.getInstance().createCouple(suitor, player);
            suitor.sendMessage("Request to Engage has been >ACCEPTED<");
        } else {
            suitor.sendMessage("Request to Engage has been >DENIED<!");
        }
    }

    public static void askToMarry(Player player, Player partner) {
        Vows.KEY.attach(player, new Vows(true, false));
        Vows.KEY.attach(partner, new Vows(hasGivenVow(partner), true));
    }

    public static boolean hasGivenVow(Player player) {
        final Vows vows = Vows.KEY.get(player);
        return (vows != null) && vows.given();
    }

    public static boolean isAskedToMarry(Player player) {
        final Vows vows = Vows.KEY.get(player);
        return (vows != null) && vows.asked();
    }

    /** The player has seen that the partner asks. */
    public static void openQuestion(Player player) {
        Vows.KEY.detach(player);
    }

    public static void refuseToMarry(Player player, Player partner) {
        Vows.KEY.detach(player);
        Vows.KEY.detach(partner);
    }

    /** The two are a couple. */
    public static void marry(Player player, Player partner) {
        final Couple couple = CoupleManager.getInstance().getCouple(coupleOf(player));
        couple.marry();
        engage(player, couple);
        engage(partner, couple);
        Vows.KEY.detach(player);
        Vows.KEY.detach(partner);
    }

    @Override
    public void entered(Player player) {
        final int id = player.getObjectId();
        for (Couple couple : CoupleManager.getInstance().getCouples()) {
            if ((couple.getPlayer1Id() == id) || (couple.getPlayer2Id() == id)) {
                engage(player, couple);
            }
        }
        final Player partner = isInCouple(player) ? World.getPlayer(partnerOf(player)) : null;
        if (partner != null) {
            partner.sendMessage("Your partner has logged in.");
        }
    }
}
