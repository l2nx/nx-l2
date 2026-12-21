/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import io.netty.buffer.ByteBuf;

/** A record l2-protocol does not have yet, in the form it moves there. */
// TODO: delete the package once l2-protocol has its records (l2nx/nx-gs-adapter#93).
public interface WirePacket {
    void write(ByteBuf out);
}
