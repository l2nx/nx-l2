/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.friend.command.AnswerFriendInvitation;
import app.l2nx.highfive.friend.command.EndFriendship;
import app.l2nx.highfive.friend.command.InviteFriend;
import app.l2nx.highfive.friend.command.ListFriends;
import app.l2nx.highfive.friend.command.SayToFriend;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class FriendDecoders {
    private FriendDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        return new InviteFriend(Wire.readString(frame));
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAnswerFriendInvite", frame, in -> new AnswerFriendInvitation(in.readIntLE() == 1));
    }

    public static Object end(ByteBuf frame, GameConnection connection) {
        return new EndFriendship(Wire.readString(frame));
    }

    public static Object list(ByteBuf frame, GameConnection connection) {
        return new ListFriends();
    }

    public static Object say(ByteBuf frame, GameConnection connection) {
        final String text = Wire.readString(frame);
        return new SayToFriend(Wire.readString(frame), text);
    }
}
