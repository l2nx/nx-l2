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
