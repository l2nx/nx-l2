/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p267.game;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;

/** The frames of one game connection for what no intent or observation covers; called on the event loop. */
public interface GameFrames {
    GameFrames NONE = new GameFrames() {
        @Override
        public void opened(Consumer<Consumer<ByteBuf>> sender) {}

        @Override
        public void received(ByteBuf frame) {}
    };

    /**
     * The server has accepted the session.
     *
     * @param sender sends the frame its argument writes, opcode first; any thread may call it
     */
    void opened(Consumer<Consumer<ByteBuf>> sender);

    /**
     * A frame has arrived, and the client has not handled it yet.
     *
     * @param frame starts at the opcode; an implementation must not move its reader index
     */
    void received(ByteBuf frame);
}
