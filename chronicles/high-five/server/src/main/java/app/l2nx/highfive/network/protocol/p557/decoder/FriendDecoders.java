/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.friend.command.AnswerFriendInvitation;
import app.l2nx.highfive.friend.command.EndFriendship;
import app.l2nx.highfive.friend.command.InviteFriend;
import app.l2nx.highfive.friend.command.ListFriends;
import app.l2nx.highfive.friend.command.SayToFriend;
import app.l2nx.highfive.friend.command.ShowFriends;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.wire.CFriendAddReply;
import app.l2nx.protocol.game.p557.wire.CFriendAddRequest;
import app.l2nx.protocol.game.p557.wire.CFriendRemove;
import app.l2nx.protocol.game.p557.wire.CL2FriendSay;
import io.netty.buffer.ByteBuf;

public final class FriendDecoders {
    private FriendDecoders() {}

    public static Object invite(ByteBuf frame, GameConnection connection) {
        return new InviteFriend(CFriendAddRequest.decode(frame).name());
    }

    public static Object answer(ByteBuf frame, GameConnection connection) {
        return new AnswerFriendInvitation(CFriendAddReply.decode(frame).response() == 1);
    }

    public static Object end(ByteBuf frame, GameConnection connection) {
        return new EndFriendship(CFriendRemove.decode(frame).name());
    }

    public static Object list(ByteBuf frame, GameConnection connection) {
        return new ListFriends();
    }

    public static Object show(ByteBuf frame, GameConnection connection) {
        return new ShowFriends();
    }

    public static Object say(ByteBuf frame, GameConnection connection) {
        final CL2FriendSay packet = CL2FriendSay.decode(frame);
        return new SayToFriend(packet.receiverName(), packet.text());
    }
}
