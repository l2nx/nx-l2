/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.util.PacketLimit;

public class RequestBlock extends ClientPacket {
    private static final int BLOCK = 0;
    private static final int UNBLOCK = 1;
    private static final int BLOCKLIST = 2;
    private static final int ALLBLOCK = 3;
    private static final int ALLUNBLOCK = 4;

    private String name;
    private Integer type;

    @Override
    protected void readImpl() {
        type = readInt(); // 0x00 - block, 0x01 - unblock, 0x03 - allblock, 0x04 - allunblock
        if ((type == BLOCK) || (type == UNBLOCK)) {
            name = readString();
        }
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        // The list is a message for every name on it, and a blocked player is told each time.
        if (!getClient().getFloodProtectors().admits(PacketLimit.COSTLY_READ)) {
            player.tell(ServerText.DOING_THAT_TOO_FAST);
            return;
        }

        switch (type) {
            case BLOCK: {
                BlockList.addToBlockList(player, name);
                break;
            }
            case UNBLOCK: {
                BlockList.removeFromBlockList(player, name);
                break;
            }
            case BLOCKLIST: {
                BlockList.sendListToOwner(player);
                break;
            }
            case ALLBLOCK: {
                player.tell(MessageKey.IN_MESSAGE_REFUSAL_MODE);
                BlockList.setBlockAll(player, true);
                break;
            }
            case ALLUNBLOCK: {
                player.tell(MessageKey.MESSAGE_ACCEPTANCE_MODE);
                BlockList.setBlockAll(player, false);
                break;
            }
            default: {
                warn("Unknown 0xA9 block type: {}", type);
            }
        }
    }
}
