/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.reflection.command.ShowReentryLocks;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class ReflectionDecoders {
    private ReflectionDecoders() {}

    public static Object reentryLocks(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestInzoneWaitingTime", frame, in -> new ShowReentryLocks(in.readByte() != 0));
    }
}
