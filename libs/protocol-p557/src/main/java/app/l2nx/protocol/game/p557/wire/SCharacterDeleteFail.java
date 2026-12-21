/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record SCharacterDeleteFail(int reason) implements WirePacket {
    public static final int DELETION_FAILED = 1;
    public static final int CLAN_MEMBER = 2;
    public static final int CLAN_LEADER = 3;

    public static SCharacterDeleteFail read(ByteBuf body) {
        return new SCharacterDeleteFail(Bodies.parse("SCharacterDeleteFail", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x1E);
        out.writeIntLE(reason);
    }
}
