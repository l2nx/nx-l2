/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.duel.DuelAnswer;
import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.duel.DuelRefusals;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.duel.Duels.DuelRefusal;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;
import app.l2nx.highfive.session.GameContexts;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

@Component
class AnswerDuelChallengeHandler implements ContextCommandHandler<Player, AnswerDuelChallenge> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, AnswerDuelChallenge command) {
        final boolean accepted = command.answer() == DuelAnswer.ACCEPTED;
        final ReceivedRequest<DuelChallenge> received = PlayerRequests.take(player, DuelChallenge.class, accepted);
        if (received == null) {
            return;
        }
        final Player challenger = received.from();
        final boolean party = received.request().partyDuel();
        switch (command.answer()) {
            case ACCEPTED -> accept(player, challenger, party);
            case REFUSES_ALL ->
                challenger.tell(MessageShown.builder(
                                MessageKey.C1_IS_SET_TO_REFUSE_DUEL_REQUESTS_AND_CANNOT_RECEIVE_A_DUEL_REQUEST)
                        .player(player.getAppearance().getVisibleName())
                        .build());
            case DECLINED ->
                challenger.tell(
                        party
                                ? MessageShown.of(MessageKey.THE_OPPOSING_PARTY_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL)
                                : MessageShown.builder(MessageKey.C1_HAS_DECLINED_YOUR_CHALLENGE_TO_A_DUEL)
                                        .player(player.getAppearance().getVisibleName())
                                        .build());
        }
    }

    private static void accept(Player player, Player challenger, boolean party) {
        final MessageShown refusal = refusalOf(challenger, player, party);
        if (refusal != null) {
            player.tell(refusal);
            challenger.tell(refusal);
            return;
        }
        player.tell(MessageShown.builder(
                        party
                                ? MessageKey
                                        .YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_TO_A_PARTY_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS
                                : MessageKey
                                        .YOU_HAVE_ACCEPTED_C1_S_CHALLENGE_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS)
                .text(challenger.getName())
                .build());
        challenger.tell(MessageShown.builder(
                        party
                                ? MessageKey
                                        .S1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_DUEL_AGAINST_THEIR_PARTY_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS
                                : MessageKey
                                        .C1_HAS_ACCEPTED_YOUR_CHALLENGE_TO_A_DUEL_THE_DUEL_WILL_BEGIN_IN_A_FEW_MOMENTS)
                .text(player.getName())
                .build());
        DuelManager.getInstance().addDuel(challenger, player, party ? 1 : 0);
    }

    /**
     * The challenge was checked when it was made; a fight or a store may have begun since.
     *
     * @return {@code null} when the duel can start
     */
    private static MessageShown refusalOf(Player challenger, Player player, boolean party) {
        if (party && !leadTwoParties(challenger, player)) {
            return MessageShown.of(MessageKey.YOU_ARE_UNABLE_TO_REQUEST_A_DUEL_AT_THIS_TIME);
        }
        // A party is challenged through any of its members, so its leader may be anywhere.
        if (!party && !challenger.isInsideRadius2D(player, ChallengeToDuelHandler.MAX_DISTANCE)) {
            return DuelRefusals.tooFarAway(player);
        }

        return Stream.of(challenger, player)
                .flatMap(side -> party ? side.getParty().getMembers().stream() : Stream.of(side))
                .map(AnswerDuelChallengeHandler::refusalOf)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    private static MessageShown refusalOf(Player duelist) {
        final DuelRefusal refusal = Duels.refusalOf(duelist);
        return (refusal == null) ? null : DuelRefusals.message(refusal, duelist);
    }

    /** A party may have changed since the challenge. */
    private static boolean leadTwoParties(Player challenger, Player player) {
        final Party challengers = challenger.getParty();
        final Party challenged = player.getParty();
        return (challengers != null)
                && (challenged != null)
                && challengers.isLeader(challenger)
                && challenged.isLeader(player);
    }
}
