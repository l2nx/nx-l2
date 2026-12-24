/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.html.DialogWindows;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Slf4j
@Component
class WriteOnBoardHandler implements ContextCommandHandler<Player, WriteOnBoard> {
    private static final int LOGGED_LENGTH = 100;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, WriteOnBoard command) {
        // Before the form check, so a flood of forged writes is throttled before it is logged.
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.FOLLOW_LINK)) {
            return;
        }
        final String[] inputs = command.inputs().toArray(String[]::new);
        // The boards trust the fixed inputs of their forms, so a write runs only as the server issued it.
        if (!DialogWindows.admitsForm(player, ArrayUtils.addFirst(inputs, command.board()))) {
            // Only the board: the inputs of a write that matches no form cannot be told from the player's text, and
            // control characters would forge log lines.
            log.warn(
                    "{} sent a community board write the server did not issue: [{}]",
                    player,
                    StringUtils.abbreviate(command.board().replaceAll("\\p{Cntrl}", "?"), LOGGED_LENGTH));
            return;
        }

        CommunityBoardHandler.getInstance()
                .handleWriteCommand(player, command.board(), inputs[0], inputs[1], inputs[2], inputs[3], inputs[4]);
    }
}
