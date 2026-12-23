/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.crash;

import app.l2nx.load.app.integration.client.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.channel.EventLoop;

/** Sees which level of the death penalty it has. */
final class VictimClient extends GameClient {
    private static final int STATUS_ICONS = 0xF9;

    private volatile int penalty = -1;

    VictimClient(EventLoop loop, String name) {
        super(loop, name, name, null, 0);
    }

    /** The level of its icon, 0 for none; -1 before the server has shown it. */
    int penalty() {
        return penalty;
    }

    @Override
    protected void received(int opcode, ByteBuf body) {
        final ByteBuf own = body.slice();
        super.received(opcode, body);
        if (opcode == STATUS_ICONS) {
            own.skipBytes(7 * Integer.BYTES); // charges, weight, chat, danger, weapon, armor, charm of courage
            penalty = own.readIntLE();
        }
    }
}
