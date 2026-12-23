/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.Objects;

public record SShortcutRegister(Shortcut shortcut) implements WirePacket {
    public SShortcutRegister {
        Objects.requireNonNull(shortcut, "shortcut");
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x44);
        shortcut.write(out);
        if (shortcut.kind() == Shortcut.Kind.SKILL) {
            // Here a skill has two fields more than in the list, always zero, as a real 557 client confirms.
            out.writeZero(2 * 4);
        }
    }
}
