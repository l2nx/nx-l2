/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.communityboard.command.OpenBoard;
import app.l2nx.highfive.communityboard.command.WriteOnBoard;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.stream.Stream;

public final class BoardDecoders {
    private BoardDecoders() {}

    public static Object open(ByteBuf frame, GameConnection connection) {
        return OpenBoard.INSTANCE;
    }

    public static Object write(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestBBSwrite",
                frame,
                in -> new WriteOnBoard(
                        Wire.readString(in),
                        Stream.generate(() -> Wire.readString(in))
                                .limit(WriteOnBoard.INPUTS)
                                .toList()));
    }
}
