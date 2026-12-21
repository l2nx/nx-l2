/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param failReason 0 after a good login */
@Builder(toBuilder = true)
public record SLoginResult(boolean success, int failReason) implements WirePacket {
    public static final SLoginResult SUCCESS = new SLoginResult(true, 0);
    /** "System error, please log in again later." */
    public static final SLoginResult SYSTEM_ERROR_LOGIN_LATER = new SLoginResult(false, 1);

    public static SLoginResult read(ByteBuf body) {
        return Bodies.parse("SLoginResult", body, in -> new SLoginResult(in.readIntLE() != 0, in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x0A);
        out.writeIntLE(success ? -1 : 0);
        out.writeIntLE(failReason);
    }
}
