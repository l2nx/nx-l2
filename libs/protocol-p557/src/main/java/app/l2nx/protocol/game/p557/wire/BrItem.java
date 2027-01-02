/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** What a product of the item mall consists of: one item here, a list in the packets. */
@Builder(toBuilder = true)
public record BrItem(int templateId, int count, int weight, boolean tradable) {
    void write(ByteBuf out) {
        out.writeIntLE(templateId);
        out.writeIntLE(count);
        out.writeIntLE(weight);
        out.writeIntLE(tradable ? 1 : 0);
    }
}
