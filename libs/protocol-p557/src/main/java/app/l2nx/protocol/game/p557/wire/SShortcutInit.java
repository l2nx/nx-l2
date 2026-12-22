/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;

public record SShortcutInit(List<Shortcut> shortcuts) implements WirePacket {
    public SShortcutInit {
        shortcuts = List.copyOf(shortcuts);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0x45);
        out.writeIntLE(shortcuts.size());
        shortcuts.forEach(shortcut -> shortcut.write(out));
    }
}
