/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.login.command.AskSecondaryPassword;
import app.l2nx.highfive.login.command.EnterSecondaryPassword;
import app.l2nx.highfive.login.command.SetSecondaryPassword;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class SecondaryPasswordDecoders {
    private SecondaryPasswordDecoders() {}

    public static Object ask(ByteBuf frame, GameConnection connection) {
        return AskSecondaryPassword.INSTANCE;
    }

    public static Object enter(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestEx2ndPasswordVerify", frame, in -> new EnterSecondaryPassword(Wire.readString(in)));
    }

    public static Object set(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestEx2ndPasswordReq", frame, in -> {
            final int kind = in.readByte();
            final String password = Wire.readString(in);
            return switch (kind) {
                case 0 -> new SetSecondaryPassword(null, password);
                case 2 -> new SetSecondaryPassword(password, Wire.readString(in));
                default -> throw new PacketDecodeException("A second password of the kind " + kind);
            };
        });
    }
}
