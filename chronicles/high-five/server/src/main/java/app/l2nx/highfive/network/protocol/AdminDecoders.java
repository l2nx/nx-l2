/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.admin.command.InspectPlayer;
import app.l2nx.highfive.admin.command.InspectPlayer.Subject;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class AdminDecoders {
    private AdminDecoders() {}

    /** One more number follows, its meaning is not known. */
    public static Object inspect(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestGMCommand", frame, in -> new InspectPlayer(Wire.readString(in), subject(in.readIntLE())));
    }

    private static Subject subject(int number) {
        return switch (number) {
            case 1 -> Subject.STATE;
            case 2 -> Subject.CLAN;
            case 3 -> Subject.SKILLS;
            case 4 -> Subject.QUESTS;
            case 5 -> Subject.INVENTORY;
            case 6 -> Subject.WAREHOUSE;
            default -> throw new PacketDecodeException("The window " + number + " of a game master");
        };
    }
}
