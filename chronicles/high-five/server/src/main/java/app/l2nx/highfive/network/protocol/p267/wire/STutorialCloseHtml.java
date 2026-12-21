/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import io.netty.buffer.ByteBuf;

public record STutorialCloseHtml() implements WirePacket {
    public static final STutorialCloseHtml INSTANCE = new STutorialCloseHtml();

    public static STutorialCloseHtml read(ByteBuf body) {
        return INSTANCE;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xA9);
    }
}
