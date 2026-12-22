/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

public record SExShowSeedMapInfo(List<Seed> seeds) implements WirePacket {
    public SExShowSeedMapInfo {
        seeds = List.copyOf(seeds);
    }

    /** @param stageMessage the system message that names its stage */
    @Builder(toBuilder = true)
    public record Seed(int id, int stageMessage) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0A2);
        out.writeIntLE(seeds.size());
        for (Seed seed : seeds) {
            out.writeIntLE(seed.id());
            out.writeIntLE(seed.stageMessage());
        }
    }
}
