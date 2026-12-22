/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** What the character wears itself, by the client's slot. A slot that is not told keeps what the client has there. */
@Builder(toBuilder = true)
public record SExUserInfoEquipSlot(int objectId, List<Slot> slots) implements WirePacket {
    private static final int CLIENT_SLOTS = 60;
    private static final int MASK_BYTES = 8;
    private static final int SLOT_BYTES = 2 + (6 * 4);

    public SExUserInfoEquipSlot {
        slots = List.copyOf(slots);
        for (int i = 1; i < slots.size(); i++) {
            if (slots.get(i - 1).slot() >= slots.get(i).slot()) {
                throw new IllegalArgumentException("The slots must ascend, each told once");
            }
        }
    }

    /** @param itemObjectId 0 with every other field 0 for an empty slot */
    @Builder(toBuilder = true)
    public record Slot(int slot, int itemObjectId, int itemId, int augmentationOption1, int augmentationOption2) {
        public Slot {
            if ((slot < 0) || (slot >= CLIENT_SLOTS)) {
                throw new IllegalArgumentException("The client has no slot " + slot);
            }
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x159);
        out.writeIntLE(objectId);
        out.writeShortLE(CLIENT_SLOTS);
        final byte[] mask = new byte[MASK_BYTES];
        for (Slot slot : slots) {
            mask[slot.slot() >> 3] |= (byte) (0x80 >> (slot.slot() & 7));
        }
        out.writeBytes(mask);
        for (Slot slot : slots) {
            out.writeShortLE(SLOT_BYTES);
            out.writeIntLE(slot.itemObjectId());
            out.writeIntLE(slot.itemId());
            out.writeIntLE(slot.augmentationOption1());
            out.writeIntLE(slot.augmentationOption2());
            // A third option and the item whose looks it takes.
            out.writeZero(2 * 4);
        }
    }
}
