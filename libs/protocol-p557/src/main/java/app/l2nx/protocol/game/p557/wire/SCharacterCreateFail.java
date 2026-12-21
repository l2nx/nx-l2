/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record SCharacterCreateFail(int reason) implements WirePacket {
    public static final int CREATION_FAILED = 0;
    public static final int TOO_MANY_CHARACTERS = 1;
    public static final int NAME_ALREADY_EXISTS = 2;
    public static final int NAME_TOO_LONG = 3;
    public static final int INCORRECT_NAME = 4;

    public static SCharacterCreateFail read(ByteBuf body) {
        return new SCharacterCreateFail(Bodies.parse("SCharacterCreateFail", body, ByteBuf::readIntLE));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x10);
        out.writeIntLE(reason);
    }
}
