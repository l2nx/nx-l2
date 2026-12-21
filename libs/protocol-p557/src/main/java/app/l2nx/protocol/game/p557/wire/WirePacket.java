/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;

/** A record l2-protocol does not have yet, or has incomplete, in the form it moves there: opcode and body. */
public interface WirePacket {
    void write(ByteBuf out);
}
