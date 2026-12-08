/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import io.netty.buffer.ByteBuf;

/** Teleport to a saved teleport bookmark; the id is the one {@code ExGetBookMarkInfo} listed. */
public record RequestTeleportBookMark(int bookmarkId) implements ExUserBookmark {
    public static final int SUB_ID = 4;

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_USER_BOOKMARK.write(out);
        out.writeIntLE(SUB_ID);
        out.writeIntLE(bookmarkId);
    }
}
