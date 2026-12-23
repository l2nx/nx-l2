/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.admin.command.UseAdminCommand;
import app.l2nx.highfive.chat.command.RunUserCommand;
import app.l2nx.highfive.chat.command.SendChat;
import app.l2nx.highfive.chat.command.StopSnooping;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.P557ChatTypes;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.game.p557.wire.CBuilderCommand;
import app.l2nx.protocol.game.p557.wire.CSay2;
import app.l2nx.protocol.game.p557.wire.CSnoopQuit;
import io.netty.buffer.ByteBuf;

public final class ChatDecoders {
    private ChatDecoders() {}

    public static Object userCommand(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("BypassUserCmd", frame, in -> new RunUserCommand(in.readIntLE()));
    }

    /** A channel no client of this protocol has stays without a type, and the handler closes the connection. */
    public static Object say2(ByteBuf frame, GameConnection connection) {
        final CSay2 packet = CSay2.decode(frame);
        if (P557ChatTypes.isClientOnly(packet.channel())) {
            connection.metrics().unsupportedInbound(P557Adapter.ID, "SAY2 channel " + packet.channel());
            return OpcodeTable.IGNORED;
        }
        return SendChat.builder()
                .text(packet.text())
                .type(P557ChatTypes.type(packet.channel()))
                .target(packet.target())
                .build();
    }

    public static Object snoopQuit(ByteBuf frame, GameConnection connection) {
        return new StopSnooping(CSnoopQuit.decode(frame).snoopedId());
    }

    public static Object adminCommand(ByteBuf frame, GameConnection connection) {
        return new UseAdminCommand(CBuilderCommand.decode(frame).line());
    }
}
