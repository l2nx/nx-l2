/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.block.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.block.Blocks;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class UseBlockListHandler implements ContextCommandHandler<Player, UseBlockList> {
    private final Blocks blocks;

    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, UseBlockList command) {
        if (command.action() == null) {
            return;
        }
        // The list is a message for every name on it, and a blocked player is told each time.
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }
        switch (command.action()) {
            case BLOCK -> blocks.block(player, command.name());
            case UNBLOCK -> blocks.unblock(player, command.name());
            case LIST -> blocks.list(player);
            case SHOW -> blocks.show(player);
            case REFUSE_ALL -> {
                player.tell(MessageKey.IN_MESSAGE_REFUSAL_MODE);
                BlockLists.refuseAll(player, true);
            }
            case ACCEPT_ALL -> {
                player.tell(MessageKey.MESSAGE_ACCEPTANCE_MODE);
                BlockLists.refuseAll(player, false);
            }
        }
    }
}
