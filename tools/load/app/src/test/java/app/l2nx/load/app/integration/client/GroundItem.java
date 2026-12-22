/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

@Builder(toBuilder = true)
public record GroundItem(int objectId, int templateId) {
    static GroundItem read(ByteBuf in) {
        return builder().objectId(in.readIntLE()).templateId(in.readIntLE()).build();
    }
}
