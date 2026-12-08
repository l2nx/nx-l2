/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

/** The client opens the My Teleports window; the server answers with {@code ExGetBookMarkInfo}. */
public record RequestBookMarkSlotInfo() implements ExUserBookmark {
    public static final int SUB_ID = 0;
    public static final RequestBookMarkSlotInfo INSTANCE = new RequestBookMarkSlotInfo();

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_USER_BOOKMARK.write(out);
        out.writeIntLE(SUB_ID);
    }
}
