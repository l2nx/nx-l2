/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.vitality.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.config.GameSettings;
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
        if (GameSettings.NEVIT.get().enabled()) {
            Recommendations.show(player);
            Recommendations.show(target);
        }
    }
}
