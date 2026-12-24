/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.teleport.command.ChangeBookmark;
import app.l2nx.highfive.teleport.command.DeleteBookmark;
import app.l2nx.highfive.teleport.command.SaveBookmark;
import app.l2nx.highfive.teleport.command.ShowBookmarks;
import app.l2nx.highfive.teleport.command.TeleportToBookmark;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import org.apache.commons.lang3.StringUtils;

/** One opcode for all that is done with the places a player keeps to teleport to; a number says what. */
public final class BookmarkDecoders {
    private BookmarkDecoders() {}

    public static Object bookmark(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("Bookmark packet", frame, in -> switch (in.readIntLE()) {
            case 0 -> ShowBookmarks.INSTANCE;
            case 1 -> new SaveBookmark(Wire.readString(in), in.readIntLE(), tag(in));
            case 2 -> new ChangeBookmark(in.readIntLE(), Wire.readString(in), in.readIntLE(), tag(in));
            case 3 -> new DeleteBookmark(in.readIntLE());
            case 4 -> new TeleportToBookmark(in.readIntLE());
            // A place dragged to another slot: the game keeps no order of them.
            case 5 -> OpcodeTable.IGNORED;
            default -> throw new PacketDecodeException("No request about the kept places has this number");
        });
    }

    private static String tag(ByteBuf in) {
        return StringUtils.trimToNull(Wire.readString(in));
    }
}
