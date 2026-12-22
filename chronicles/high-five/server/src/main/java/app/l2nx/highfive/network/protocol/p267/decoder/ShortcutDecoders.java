/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.entity.actor.enums.player.ShortcutType;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public final class ShortcutDecoders {
    private static final ShortcutType[] TYPES = ShortcutType.values();

    private ShortcutDecoders() {}

    public static Object register(ByteBuf frame, GameConnection connection) {
        return Bodies.parse(
                "RequestShortcutReg",
                frame,
                in -> PlaceShortcut.builder()
                        .type(type(in.readIntLE()))
                        .position(in.readIntLE())
                        .id(in.readIntLE())
                        .level(in.readIntLE())
                        .ofSummon(in.readIntLE() == ShownShortcut.OF_SUMMON)
                        .build());
    }

    public static Object remove(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestShortcutDel", frame, in -> new RemoveShortcut(in.readIntLE()));
    }

    private static ShortcutType type(int number) {
        return ((number > 0) && (number < TYPES.length)) ? TYPES[number] : ShortcutType.NONE;
    }
}
