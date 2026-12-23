/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

/** A party of a command channel. */
public record ChannelParty(String leaderName, int leaderObjectId, int members) {
    void write(ByteBuf out) {
        Wire.writeString(out, leaderName);
        out.writeIntLE(leaderObjectId);
        out.writeIntLE(members);
    }
}
