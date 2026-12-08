/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

/**
 * The requests of the My Teleports window, one ex opcode told apart by the sub-id after it. Saving, changing and
 * deleting a teleport bookmark have no record.
 */
public sealed interface ExUserBookmark extends GameClientPacket
        permits RequestBookMarkSlotInfo, RequestTeleportBookMark {
    /** @return {@code null} when the sub-id has no record */
    static ExUserBookmark decode(ByteBuf body) {
        return Bodies.parse("ExUserBookmark", body, in -> {
            final int subId = in.readIntLE();
            return switch (subId) {
                case RequestBookMarkSlotInfo.SUB_ID -> RequestBookMarkSlotInfo.INSTANCE;
                case RequestTeleportBookMark.SUB_ID -> new RequestTeleportBookMark(in.readIntLE());
                default -> null;
            };
        });
    }
}
