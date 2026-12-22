/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.character.command.CheckCharacterName;
import app.l2nx.highfive.character.command.CreateCharacter;
import app.l2nx.highfive.character.command.DeleteCharacter;
import app.l2nx.highfive.character.command.ListCharacters;
import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.Logout;
import app.l2nx.highfive.character.command.Restart;
import app.l2nx.highfive.character.command.RestoreCharacter;
import app.l2nx.highfive.character.command.SelectCharacter;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.protocol.game.p557.clientpackets.CCharacterSelect;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.CCharacterDelete;
import app.l2nx.protocol.game.p557.wire.CExCheckCharName;
import app.l2nx.protocol.game.p557.wire.CRestoreCharacter;
import io.netty.buffer.ByteBuf;

public final class CharacterDecoders {
    private CharacterDecoders() {}

    public static Object characterSelect(ByteBuf frame, GameConnection connection) {
        return new SelectCharacter(CCharacterSelect.decode(frame).slot());
    }

    /** Race and base stats follow from the class and are not taken from the client. */
    public static Object characterCreate(ByteBuf frame, GameConnection connection) {
        final CCharacterCreate packet = CCharacterCreate.decode(frame);
        return CreateCharacter.builder()
                .name(packet.name())
                .female(packet.female())
                .classId(packet.classId())
                .hairStyle(packet.hairStyle())
                .hairColor(packet.hairColor())
                .face(packet.face())
                .build();
    }

    public static Object characterDelete(ByteBuf frame, GameConnection connection) {
        return new DeleteCharacter(CCharacterDelete.decode(frame).slot());
    }

    public static Object restoreCharacter(ByteBuf frame, GameConnection connection) {
        return new RestoreCharacter(CRestoreCharacter.decode(frame).slot());
    }

    public static Object characterBack(ByteBuf frame, GameConnection connection) {
        return new ListCharacters();
    }

    public static Object logout(ByteBuf frame, GameConnection connection) {
        return Logout.INSTANCE;
    }

    public static Object restart(ByteBuf frame, GameConnection connection) {
        return Restart.INSTANCE;
    }

    public static Object newCharacter(ByteBuf frame, GameConnection connection) {
        return new ListStartingClasses();
    }

    public static Object checkCharName(ByteBuf frame, GameConnection connection) {
        return new CheckCharacterName(CExCheckCharName.decode(frame).name());
    }
}
