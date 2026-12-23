/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

@Builder
public record SAllianceInfo(
        String name, int total, int online, String leaderClanName, String leaderName, List<Pledge> pledges)
        implements WirePacket {
    @Builder
    public record Pledge(String name, int level, String leaderName, int total, int online) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xB5);
        Wire.writeString(out, name);
        out.writeIntLE(total);
        out.writeIntLE(online);
        Wire.writeString(out, leaderClanName);
        Wire.writeString(out, leaderName);
        out.writeIntLE(pledges.size());
        for (Pledge pledge : pledges) {
            Wire.writeString(out, pledge.name());
            out.writeIntLE(0);
            out.writeIntLE(pledge.level());
            Wire.writeString(out, pledge.leaderName());
            out.writeIntLE(pledge.total());
            out.writeIntLE(pledge.online());
        }
    }
}
