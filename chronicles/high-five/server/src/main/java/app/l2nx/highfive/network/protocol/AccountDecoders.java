/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.RecolorTitle;
import app.l2nx.highfive.character.command.ResetTitle;
import app.l2nx.highfive.mail.command.AddMailContact;
import app.l2nx.highfive.mail.command.RemoveMailContact;
import app.l2nx.highfive.mail.command.ShowMailContacts;
import app.l2nx.highfive.mail.command.ShowMailFriends;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.npcservice.command.TakePremiumItem;
import app.l2nx.highfive.replication.command.ResendSurroundings;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public final class AccountDecoders {
    private AccountDecoders() {}

    public static Object addContact(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestExAddContactToContactList", frame, in -> new AddMailContact(Wire.readString(in)));
    }

    public static Object removeContact(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestExDeleteContactFromContactList", frame, in -> new RemoveMailContact(Wire.readString(in)));
    }

    public static Object contacts(ByteBuf frame, GameConnection connection) {
        return ShowMailContacts.INSTANCE;
    }

    public static Object recolorTitle(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestChangeNicknameColor", frame, in -> {
            final int color = in.readIntLE();
            final String title = Wire.readString(in);
            return new RecolorTitle(in.readIntLE(), color, title);
        });
    }

    public static Object resetTitle(ByteBuf frame, GameConnection connection) {
        return ResetTitle.INSTANCE;
    }

    public static Object takePremiumItem(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestWithDrawPremiumItem",
                frame,
                in -> new TakePremiumItem(in.readIntLE(), in.readIntLE(), in.readLongLE()));
    }

    public static Object startingClasses(ByteBuf frame, GameConnection connection) {
        return new ListStartingClasses();
    }

    public static Object mailFriends(ByteBuf frame, GameConnection connection) {
        return ShowMailFriends.INSTANCE;
    }

    public static Object surroundings(ByteBuf frame, GameConnection connection) {
        return ResendSurroundings.INSTANCE;
    }
}
