/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record SRadarControl(int action, int mark, int x, int y, int z) implements WirePacket {
    public static final int SHOW = 0;
    public static final int REMOVE = 1;
    public static final int REMOVE_ALL = 2;
    public static final int ARROW = 1;
    public static final int FLAG = 2;

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xF1);
        out.writeIntLE(action);
        out.writeIntLE(mark);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
    }
}
