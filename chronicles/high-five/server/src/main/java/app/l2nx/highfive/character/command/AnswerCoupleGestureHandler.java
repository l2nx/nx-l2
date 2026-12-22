/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.character.CoupleGestures;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.session.GameContexts;
import org.springframework.stereotype.Component;

@Component
class AnswerCoupleGestureHandler implements ContextCommandHandler<Player, AnswerCoupleGesture> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player asked, AnswerCoupleGesture command) {
        CoupleGestures.answer(asked, command.answer());
    }
}
