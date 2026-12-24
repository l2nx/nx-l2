/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.OpcodeTable;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.shortcut.Macro;
import app.l2nx.highfive.shortcut.MacroType;
import app.l2nx.highfive.shortcut.ShortcutType;
import app.l2nx.highfive.shortcut.ShownShortcut;
import app.l2nx.highfive.shortcut.command.DeleteMacro;
import app.l2nx.highfive.shortcut.command.LoadKeyMapping;
import app.l2nx.highfive.shortcut.command.PlaceShortcut;
import app.l2nx.highfive.shortcut.command.RemoveShortcut;
import app.l2nx.highfive.shortcut.command.SaveKeyMapping;
import app.l2nx.highfive.shortcut.command.SaveMacro;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

public final class ShortcutDecoders {
    // Enough to answer a text that is too long.
    private static final int MAX_TEXT = 512;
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

    public static Object makeMacro(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestMakeMacro", frame, in -> {
            final Macro.MacroBuilder macro = Macro.builder()
                    .id(in.readIntLE())
                    .name(Wire.readString(in, MAX_TEXT))
                    .description(Wire.readString(in, MAX_TEXT))
                    .acronym(Wire.readString(in, MAX_TEXT))
                    .icon(in.readByte());
            final int count = Math.min(in.readUnsignedByte(), Macro.MAX_STEPS);
            final List<Macro.Step> steps = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                // The number of the step, which its place in the list gives.
                in.skipBytes(1);
                steps.add(Macro.Step.builder()
                        .type(MacroType.of(in.readUnsignedByte()))
                        .first(in.readIntLE())
                        .second(in.readByte())
                        .text(Wire.readString(in, MAX_TEXT))
                        .build());
            }
            return new SaveMacro(macro.steps(steps).build());
        });
    }

    public static Object deleteMacro(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestDeleteMacro", frame, in -> new DeleteMacro(in.readIntLE()));
    }

    public static Object loadKeyMapping(ByteBuf frame, GameConnection connection) {
        return new LoadKeyMapping(P267Adapter.ID);
    }

    /** An empty one leaves the stored mapping as it is: whether the player means it is not known of this client. */
    public static Object saveKeyMapping(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestSaveKeyMapping", frame, in -> {
            final int length = Bodies.count(in.readIntLE(), in, Byte.BYTES);
            if (length == 0) {
                return OpcodeTable.IGNORED;
            }
            final byte[] mapping = new byte[length];
            in.readBytes(mapping);
            return new SaveKeyMapping(P267Adapter.ID, mapping);
        });
    }

    private static ShortcutType type(int number) {
        return ((number > 0) && (number < TYPES.length)) ? TYPES[number] : ShortcutType.NONE;
    }
}
