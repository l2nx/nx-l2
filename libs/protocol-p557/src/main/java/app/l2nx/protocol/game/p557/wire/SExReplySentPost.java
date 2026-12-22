/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Wire;
import app.l2nx.protocol.game.p557.serverpackets.Item;
import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * An opened sent mail.
 *
 * @param receiverName {@code null} reaches the client as an empty string, as do {@code subject} and {@code body}
 * @param codAdena the amount the receiver pays, 0 without cash on delivery
 */
@Builder(toBuilder = true)
public record SExReplySentPost(
        int mailId,
        boolean codPending,
        String receiverName,
        String subject,
        String body,
        List<Item> attachments,
        long codAdena,
        boolean withItems,
        boolean returned)
        implements WirePacket {
    public SExReplySentPost {
        attachments = List.copyOf(attachments);
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x0AE);
        out.writeIntLE(0);
        out.writeIntLE(mailId);
        out.writeIntLE(codPending ? 1 : 0);
        Wire.writeString(out, receiverName);
        Wire.writeString(out, subject);
        Wire.writeString(out, body);
        out.writeIntLE(attachments.size());
        for (Item item : attachments) {
            ItemList.write(out, item);
            out.writeIntLE(item.objectId());
        }
        out.writeLongLE(codAdena);
        out.writeIntLE(withItems ? 1 : 0);
        out.writeIntLE(returned ? 1 : 0);
    }
}
