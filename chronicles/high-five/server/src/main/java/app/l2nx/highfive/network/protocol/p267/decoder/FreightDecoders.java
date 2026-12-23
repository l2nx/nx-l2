/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.freight.command.SendFreight;
import app.l2nx.highfive.freight.command.ShowSendableFreight;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class FreightDecoders {
    private FreightDecoders() {}

    public static Object sendable(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestPackageSendableItemList", frame, in -> new ShowSendableFreight(in.readIntLE()));
    }

    public static Object send(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestPackageSend",
                frame,
                in -> new SendFreight(in.readIntLE(), WarehouseDecoders.items("RequestPackageSend", in)));
    }
}
