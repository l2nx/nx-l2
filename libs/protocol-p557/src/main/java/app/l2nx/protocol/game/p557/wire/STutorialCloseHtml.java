/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

public record STutorialCloseHtml() implements WirePacket {
    public static final int OPCODE = 0xA9;
    public static final STutorialCloseHtml INSTANCE = new STutorialCloseHtml();

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
    }
}
