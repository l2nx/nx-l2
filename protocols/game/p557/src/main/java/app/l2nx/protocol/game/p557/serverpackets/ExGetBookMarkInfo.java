/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.Wire;
import app.l2nx.protocol.game.p557.OptionalText;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * The character's whole list of teleport bookmarks (My Teleports).
 *
 * @param slots how many teleport bookmarks the character may save
 */
@Builder(toBuilder = true)
public record ExGetBookMarkInfo(int slots, List<TeleportBookmark> bookmarks) implements GameServerPacket {
    public ExGetBookMarkInfo {
        bookmarks = List.copyOf(Objects.requireNonNull(bookmarks, "bookmarks"));
    }

    public static ExGetBookMarkInfo read(ByteBuf body) {
        return Bodies.parse("ExGetBookMarkInfo", body, in -> {
            in.skipBytes(4);
            final int slots = in.readIntLE();
            final int count = Bodies.count(in.readIntLE(), in, TeleportBookmark.MIN_BYTES);
            final List<TeleportBookmark> bookmarks = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                bookmarks.add(TeleportBookmark.read(in));
            }
            return ExGetBookMarkInfo.builder().slots(slots).bookmarks(bookmarks).build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        GameServerExOpcode.EX_USER_BOOKMARK.write(out);
        out.writeIntLE(0);
        out.writeIntLE(slots);
        out.writeIntLE(bookmarks.size());
        bookmarks.forEach(bookmark -> bookmark.write(out));
    }

    /**
     * @param name null when the player saved the point without a name
     * @param tag null when the player saved the point without a tag
     */
    @Builder(toBuilder = true)
    public record TeleportBookmark(int id, int x, int y, int z, String name, int icon, String tag) {
        private static final int MIN_BYTES = (4 * Integer.BYTES) + Short.BYTES + Integer.BYTES + Short.BYTES;

        public TeleportBookmark {
            OptionalText.requireNotEmpty(name, "name");
            OptionalText.requireNotEmpty(tag, "tag");
        }

        private static TeleportBookmark read(ByteBuf in) {
            return TeleportBookmark.builder()
                    .id(in.readIntLE())
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .name(OptionalText.read(in))
                    .icon(in.readIntLE())
                    .tag(OptionalText.read(in))
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(id);
            out.writeIntLE(x);
            out.writeIntLE(y);
            out.writeIntLE(z);
            Wire.writeString(out, name);
            out.writeIntLE(icon);
            Wire.writeString(out, tag);
        }
    }
}
