/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** @param serverTime the server's clock in Unix seconds */
@Builder(toBuilder = true)
public record SExShowReceivedPostList(int serverTime, List<Mail> mails) implements WirePacket {
    // Sent by every known server, what the client makes of them is unknown.
    private static final int UNKNOWN_100 = 100;
    private static final int UNKNOWN_1000 = 1_000;

    public SExShowReceivedPostList {
        mails = List.copyOf(mails);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0AB);
        out.writeIntLE(serverTime);
        out.writeIntLE(mails.size());
        mails.forEach(mail -> mail.write(out));
        out.writeIntLE(UNKNOWN_100);
        out.writeIntLE(UNKNOWN_1000);
    }

    /**
     * @param senderType 0 for a player's mail, any other value for a mail of the server
     * @param subject {@code null} reaches the client as an empty string
     * @param senderName {@code null} reaches the client as an empty string
     * @param expiresAt Unix seconds
     */
    @Builder(toBuilder = true)
    public record Mail(
            int senderType,
            int mailId,
            String subject,
            String senderName,
            boolean codPending,
            int expiresAt,
            boolean unread,
            boolean withItems,
            boolean returned) {
        /** Of a mail without its strings. */
        public static final int BYTES = 9 * Integer.BYTES;

        private void write(ByteBuf out) {
            out.writeIntLE(senderType);
            out.writeIntLE(mailId);
            Wire.writeString(out, subject);
            Wire.writeString(out, senderName);
            out.writeIntLE(codPending ? 1 : 0);
            out.writeIntLE(expiresAt);
            out.writeIntLE(unread ? 1 : 0);
            // 0 only for a letter of the item broker.
            out.writeIntLE(1);
            out.writeIntLE(withItems ? 1 : 0);
            out.writeIntLE(returned ? 1 : 0);
            out.writeIntLE(0);
        }
    }
}
