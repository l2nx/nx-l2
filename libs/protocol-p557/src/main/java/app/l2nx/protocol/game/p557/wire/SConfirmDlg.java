/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import io.netty.buffer.ByteBuf;

/**
 * @param time in milliseconds, zero for a window that stays
 * @param requesterId the client sends it back with the answer
 */
public record SConfirmDlg(SSystemMsg message, int time, int requesterId) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF3);
        out.writeIntLE(message.id());
        out.writeIntLE(message.params().size());
        for (SystemMessageParam param : message.params()) {
            out.writeIntLE(param.type());
            param.writeValue(out);
        }
        out.writeIntLE(time);
        out.writeIntLE(requesterId);
    }
}
