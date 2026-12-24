/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.character.command.EndMovie;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class MovieDecoders {
    private MovieDecoders() {}

    public static Object end(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("EndScenePlayer", frame, in -> new EndMovie(in.readIntLE()));
    }
}
