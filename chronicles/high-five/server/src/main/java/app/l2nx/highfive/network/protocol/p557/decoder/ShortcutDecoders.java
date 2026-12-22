/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.protocol.game.p557.wire.CDelShortcut;
import app.l2nx.protocol.game.p557.wire.CShortcutReg;
import io.netty.buffer.ByteBuf;

public final class ShortcutDecoders {
    private static final ShortcutType[] TYPES = ShortcutType.values();

    private ShortcutDecoders() {}

    public static Object register(ByteBuf frame, GameConnection connection) {
        final CShortcutReg packet = CShortcutReg.decode(frame);
        return PlaceShortcut.builder()
                .type(type(packet.kind()))
                .position(packet.position())
                .id(packet.id())
                .level(P557SkillLevel.read(packet.level(), packet.subLevel()))
                .ofSummon(packet.characterType() == ShownShortcut.OF_SUMMON)
                .build();
    }

    public static Object remove(ByteBuf frame, GameConnection connection) {
        return new RemoveShortcut(CDelShortcut.decode(frame).position());
    }

    private static ShortcutType type(int number) {
        return ((number > 0) && (number < TYPES.length)) ? TYPES[number] : ShortcutType.NONE;
    }
}
