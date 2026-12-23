/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.vitality.Recommendations;
import org.springframework.stereotype.Component;

@Component
class RecommendHandler implements ContextCommandHandler<Player, Recommend> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, Recommend command) {
        final WorldObject selected = player.getTarget();
        final MessageKey refusal = refusal(player, selected);
        if (refusal != null) {
            player.tell(refusal);
            return;
        }
        // The player has selected somebody else since.
        if (selected.getObjectId() != command.targetHandle()) {
            return;
        }
        recommend(player, (Player) selected);
    }

    /** @return {@code null} when the player may recommend whom it has selected */
    private static MessageKey refusal(Player player, WorldObject selected) {
        if (selected == null) {
            return MessageKey.SELECT_TARGET;
        }
        if (!(selected instanceof Player target)) {
            return MessageKey.THAT_IS_AN_INCORRECT_TARGET;
        }
        if (target == player) {
            return MessageKey.YOU_CANNOT_RECOMMEND_YOURSELF;
        }
        if (Recommendations.leftToGive(player) <= 0) {
            return MessageKey.YOU_ARE_OUT_OF_RECOMMENDATIONS_TRY_AGAIN_LATER;
        }
        if (Recommendations.receivedBy(target) >= Recommendations.MAX_RECEIVED) {
            return MessageKey.YOUR_SELECTED_TARGET_CAN_NO_LONGER_RECEIVE_A_RECOMMENDATION;
        }
        return null;
    }

    private static void recommend(Player player, Player target) {
        Recommendations.recommend(player, target);
        player.tell(MessageShown.builder(MessageKey.YOU_HAVE_RECOMMENDED_C1_YOU_HAVE_S2_RECOMMENDATIONS_LEFT)
                .player(target.getAppearance().getVisibleName())
                .number(Recommendations.leftToGive(player))
                .build());
        target.tell(MessageShown.builder(MessageKey.YOU_HAVE_BEEN_RECOMMENDED_BY_C1)
                .player(player.getAppearance().getVisibleName())
                .build());
        target.broadcastUserInfo();
        if (PlayerConfig.NEVIT_ENABLED) {
            Recommendations.show(player);
            Recommendations.show(target);
        }
    }
}
