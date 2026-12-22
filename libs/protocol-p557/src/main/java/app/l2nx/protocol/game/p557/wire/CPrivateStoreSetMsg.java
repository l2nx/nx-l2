/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** Writes the sign of a store: 0x97 of a selling one, 0x9D of a buying one, 0xD0:0x47 of a package. */
public record CPrivateStoreSetMsg(String title) {
    public static final int SELL_OPCODE = 0x97;
    public static final int BUY_OPCODE = 0x9D;
    public static final int PACKAGE_EX_OPCODE = 0x47;

    private static final int MAX_TITLE = 512;

    public static CPrivateStoreSetMsg decode(ByteBuf body) {
        return Bodies.parse("CPrivateStoreSetMsg", body, in -> new CPrivateStoreSetMsg(Wire.readString(in, MAX_TITLE)));
    }
}
