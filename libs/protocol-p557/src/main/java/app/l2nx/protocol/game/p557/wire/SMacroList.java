/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** The macros of the player, each in a packet of its own. */
public sealed interface SMacroList extends WirePacket {
    int OPCODE = 0xE8;

    /**
     * One macro of the list.
     *
     * @param count of all macros
     * @param macro {@code null} when there are none
     */
    record Entry(int count, Macro macro) implements SMacroList {
        private static final int LISTED = 1;

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(LISTED);
            out.writeIntLE(0);
            out.writeByte(count);
            out.writeByte(macro == null ? 0 : 1);
            if (macro != null) {
                macro.write(out);
            }
        }
    }

    /** The client drops a macro. */
    record Deleted(int macroId) implements SMacroList {
        private static final int DELETED = 0;

        @Override
        public void write(ByteBuf out) {
            out.writeByte(OPCODE);
            out.writeByte(DELETED);
            out.writeIntLE(macroId);
            out.writeByte(0);
            // As the reference server sends it: a macro is named, and nothing of it follows.
            out.writeByte(1);
        }
    }
}
