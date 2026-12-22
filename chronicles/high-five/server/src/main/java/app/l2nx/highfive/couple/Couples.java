/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import org.springframework.stereotype.Component;

/** What two players are to each other, from the proposal over the engagement to the wedding. */
@Component
public class Couples implements PlayerLifecycle {
    private static final ComponentKey<Proposal> PROPOSAL = ComponentKey.of(Proposal.class);
    private static final ComponentKey<Vow> VOW = ComponentKey.of(Vow.class);
    private static final ComponentKey<Bond> BOND = ComponentKey.of(Bond.class);

    /** How long the client shows the question. */
    public static final int PROPOSAL_MILLIS = 15_000;
    /** An answer on its way when the question closes still counts. */
    private static final int LATE_ANSWER_MILLIS = 5_000;

    public static boolean isInCouple(Player player) {
        return BOND.get(player) != null;
    }

    public static boolean isMarried(Player player) {
        final Bond bond = BOND.get(player);
        return (bond != null) && bond.married();
    }

    /** The player is in a couple. */
    public static int partnerOf(Player player) {
        return BOND.get(player).partner();
    }

    /** The player is in a couple. */
    public static long coupleOf(Player player) {
        return BOND.get(player).couple();
    }

    public static void engage(Player player, Couple couple) {
        final int partner =
                couple.getPlayer1Id() == player.getObjectId() ? couple.getPlayer2Id() : couple.getPlayer1Id();
        BOND.attach(player, new Bond(couple.getId(), partner, couple.getMaried()));
    }

    public static void part(Player player) {
        BOND.detach(player);
        VOW.detach(player);
    }

    public static void propose(Player suitor, Player asked) {
        PROPOSAL.attach(asked, new Proposal(suitor.getObjectId(), ClockBridge.gameMillis() + PROPOSAL_MILLIS));
    }

    /** An open one: the player is still looking at the question. */
    public static boolean hasProposal(Player player) {
        final Proposal proposal = PROPOSAL.get(player);
        return (proposal != null) && (ClockBridge.gameMillis() < proposal.until());
    }

    /** Somebody has proposed to the player. */
    public static void answerProposal(Player player, boolean accepted) {
        final Proposal proposal = PROPOSAL.get(player);
        PROPOSAL.detach(player);
        final Player suitor = World.getPlayer(proposal.suitor());
        if ((suitor == null) || (ClockBridge.gameMillis() > (proposal.until() + LATE_ANSWER_MILLIS))) {
            return;
        }
        if (accepted) {
            CoupleManager.getInstance().createCouple(suitor, player);
            suitor.tell(ServerText.ENGAGEMENT_ACCEPTED);
        } else {
            suitor.tell(ServerText.ENGAGEMENT_DENIED);
        }
    }

    /** The player asks the partner to marry. */
    public static void giveVow(Player player) {
        VOW.attach(player, new Vow());
    }

    public static boolean hasGivenVow(Player player) {
        return VOW.get(player) != null;
    }

    public static void refuseToMarry(Player player, Player partner) {
        VOW.detach(player);
        VOW.detach(partner);
    }

    /** The two are a couple. */
    public static void marry(Player player, Player partner) {
        final Couple couple = CoupleManager.getInstance().getCouple(coupleOf(player));
        couple.marry();
        engage(player, couple);
        engage(partner, couple);
        VOW.detach(player);
        VOW.detach(partner);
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
            partner.tell(ServerText.PARTNER_LOGGED_IN);
        }
    }

    /**
     * Somebody asked the player to get engaged and waits for the answer.
     * @param until game time in milliseconds when the client closes the question
     */
    private record Proposal(int suitor, long until) {}

    /** The player has asked the partner to marry and waits for the answer. */
    private record Vow() {}

    /** The player is engaged or married. */
    private record Bond(long couple, int partner, boolean married) {}
}
