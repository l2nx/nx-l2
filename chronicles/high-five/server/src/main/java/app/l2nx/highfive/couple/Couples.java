/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.couple.model.Bond;
import app.l2nx.highfive.couple.model.Proposal;
import app.l2nx.highfive.couple.model.Vow;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import org.springframework.stereotype.Component;

/** What two players are to each other, from the proposal over the engagement to the wedding. */
@Component
public class Couples implements PlayerLifecycle {
    /** How long the client shows the question. */
    public static final int PROPOSAL_MILLIS = 15_000;
    /** An answer on its way when the question closes still counts. */
    private static final int LATE_ANSWER_MILLIS = 5_000;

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
        Vow.KEY.detach(player);
    }

    public static void propose(Player suitor, Player asked) {
        Proposal.KEY.attach(asked, new Proposal(suitor.getObjectId(), ClockBridge.gameMillis() + PROPOSAL_MILLIS));
    }

    /** An open one: the player is still looking at the question. */
    public static boolean hasProposal(Player player) {
        final Proposal proposal = Proposal.KEY.get(player);
        return (proposal != null) && (ClockBridge.gameMillis() < proposal.until());
    }

    /** Somebody has proposed to the player. */
    public static void answerProposal(Player player, boolean accepted) {
        final Proposal proposal = Proposal.KEY.get(player);
        Proposal.KEY.detach(player);
        final Player suitor = World.getPlayer(proposal.suitor());
        if ((suitor == null) || (ClockBridge.gameMillis() > (proposal.until() + LATE_ANSWER_MILLIS))) {
            return;
        }
        if (accepted) {
            CoupleManager.getInstance().createCouple(suitor, player);
            suitor.sendMessage("Request to Engage has been >ACCEPTED<");
        } else {
            suitor.sendMessage("Request to Engage has been >DENIED<!");
        }
    }

    /** The player asks the partner to marry. */
    public static void giveVow(Player player) {
        Vow.KEY.attach(player, new Vow());
    }

    public static boolean hasGivenVow(Player player) {
        return Vow.KEY.get(player) != null;
    }

    public static void refuseToMarry(Player player, Player partner) {
        Vow.KEY.detach(player);
        Vow.KEY.detach(partner);
    }

    /** The two are a couple. */
    public static void marry(Player player, Player partner) {
        final Couple couple = CoupleManager.getInstance().getCouple(coupleOf(player));
        couple.marry();
        engage(player, couple);
        engage(partner, couple);
        Vow.KEY.detach(player);
        Vow.KEY.detach(partner);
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
