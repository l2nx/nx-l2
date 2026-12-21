/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557;

import app.l2nx.highfive.character.command.CheckCharacterName;
import app.l2nx.highfive.character.command.CreateCharacter;
import app.l2nx.highfive.character.command.DeleteCharacter;
import app.l2nx.highfive.character.command.ListCharacters;
import app.l2nx.highfive.character.command.ListStartingClasses;
import app.l2nx.highfive.character.command.Restart;
import app.l2nx.highfive.character.command.RestoreCharacter;
import app.l2nx.highfive.character.command.SelectCharacter;
import app.l2nx.highfive.login.command.Authenticate;
import app.l2nx.highfive.network.protocol.InboundDecoder;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.OpcodeTable.RouteKind;
import app.l2nx.highfive.network.protocol.p557.decoder.CharacterDecoders;
import app.l2nx.highfive.network.protocol.p557.decoder.LoginDecoders;
import app.l2nx.protocol.game.p557.clientpackets.GameClientExOpcode;
import app.l2nx.protocol.game.p557.clientpackets.GameClientOpcode;
import app.l2nx.protocol.game.p557.wire.CCharacterCreate;
import app.l2nx.protocol.game.p557.wire.CCharacterDelete;
import app.l2nx.protocol.game.p557.wire.CExCharacterBack;
import app.l2nx.protocol.game.p557.wire.CExCheckCharName;
import app.l2nx.protocol.game.p557.wire.CNewCharacter;
import app.l2nx.protocol.game.p557.wire.CRestart;
import app.l2nx.protocol.game.p557.wire.CRestoreCharacter;

/**
 * Every opcode the client can send has a route, the ones without a command an ignored one: the client sends more kinds
 * of packets just entering the world than the unknown opcodes a connection survives.
 */
final class P557Inbound {
    static final int EX_PREFIX = 0xD0;
    /** The highest extended opcode seen from the client, sent by its interface scripts. */
    static final int LAST_EX_OPCODE = 0x348;

    private static final InboundDecoder PING_ANSWER = (frame, connection) -> OpcodeTable.CONSUMED;

    private P557Inbound() {}

    static OpcodeTable build() {
        final OpcodeTable.Builder table = OpcodeTable.builder(EX_PREFIX);
        table.preAuthCommand(GameClientOpcode.LOGIN.opcode(), Authenticate.class, LoginDecoders::login);
        // The client's answer to the ping only proves the connection alive; any read already resets the idle timer.
        table.route(GameClientOpcode.NET_PING.opcode(), RouteKind.CONNECTION, PING_ANSWER);
        table.command(
                GameClientOpcode.CHARACTER_SELECT.opcode(), SelectCharacter.class, CharacterDecoders::characterSelect);
        table.command(CCharacterCreate.OPCODE, CreateCharacter.class, CharacterDecoders::characterCreate);
        table.command(CCharacterDelete.OPCODE, DeleteCharacter.class, CharacterDecoders::characterDelete);
        table.command(CNewCharacter.OPCODE, ListStartingClasses.class, CharacterDecoders::newCharacter);
        table.command(CRestart.OPCODE, Restart.class, CharacterDecoders::restart);
        table.command(CRestoreCharacter.OPCODE, RestoreCharacter.class, CharacterDecoders::restoreCharacter);
        table.exCommand(CExCharacterBack.EX_OPCODE, ListCharacters.class, CharacterDecoders::characterBack);
        table.exCommand(CExCheckCharName.EX_OPCODE, CheckCharacterName.class, CharacterDecoders::checkCharName);
        for (int opcode = 0; opcode < EX_PREFIX; opcode++) {
            if (!table.has(opcode)) {
                table.route(opcode, RouteKind.IGNORE, unsupported(name(opcode)));
            }
        }
        for (int opcode = 0; opcode <= LAST_EX_OPCODE; opcode++) {
            if (!table.hasEx(opcode)) {
                table.exRoute(opcode, RouteKind.IGNORE, unsupported(exName(opcode)));
            }
        }
        return table.build();
    }

    private static InboundDecoder unsupported(String name) {
        return (frame, connection) -> {
            connection.metrics().unsupportedInbound(P557Adapter.ID, name);
            return OpcodeTable.IGNORED;
        };
    }

    private static String name(int opcode) {
        final GameClientOpcode known = GameClientOpcode.of(opcode);
        return known == null ? "0x%02X".formatted(opcode) : known.name();
    }

    private static String exName(int opcode) {
        final GameClientExOpcode known = GameClientExOpcode.of(opcode);
        return known == null ? "0x%02X:0x%02X".formatted(EX_PREFIX, opcode) : known.name();
    }
}
