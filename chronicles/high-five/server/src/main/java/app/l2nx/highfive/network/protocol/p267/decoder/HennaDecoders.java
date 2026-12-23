/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.henna.command.DrawHenna;
import app.l2nx.highfive.henna.command.EraseHenna;
import app.l2nx.highfive.henna.command.PreviewHenna;
import app.l2nx.highfive.henna.command.PreviewHennaErasure;
import app.l2nx.highfive.henna.command.ShowDrawnHennas;
import app.l2nx.highfive.henna.command.ShowHennaOffers;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;

public final class HennaDecoders {
    private HennaDecoders() {}

    public static Object offers(ByteBuf frame, GameConnection connection) {
        return new ShowHennaOffers();
    }

    public static Object preview(ByteBuf frame, GameConnection connection) {
        return henna("RequestHennaItemInfo", frame, PreviewHenna::new);
    }

    public static Object draw(ByteBuf frame, GameConnection connection) {
        return henna("RequestHennaEquip", frame, DrawHenna::new);
    }

    public static Object drawn(ByteBuf frame, GameConnection connection) {
        return new ShowDrawnHennas();
    }

    public static Object previewErasure(ByteBuf frame, GameConnection connection) {
        return henna("RequestHennaItemRemoveInfo", frame, PreviewHennaErasure::new);
    }

    public static Object erase(ByteBuf frame, GameConnection connection) {
        return henna("RequestHennaRemove", frame, EraseHenna::new);
    }

    private static Object henna(String packet, ByteBuf frame, IntFunction<Object> command) {
        return Bodies.parse(packet, frame, in -> command.apply(in.readIntLE()));
    }
}
