/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.sevensigns.command.OpenMap;
import io.netty.buffer.ByteBuf;

public final class SevenSignsDecoders {
    private SevenSignsDecoders() {}

    public static Object openMap(ByteBuf frame, GameConnection connection) {
        return OpenMap.INSTANCE;
    }
}
