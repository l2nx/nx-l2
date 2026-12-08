/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.CodeTable;
import app.l2nx.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Changes to the character's inventory after {@link ItemList}. The header reads like the item list page: a part byte
 * and a total in front of the count; servers send 0 or 1 in the total, the client relies on the count.
 */
public record InventoryUpdate(int part, int total, List<Change> changes) implements GameServerPacket {
    public InventoryUpdate {
        changes = List.copyOf(Objects.requireNonNull(changes, "changes"));
    }

    public static InventoryUpdate read(ByteBuf body) {
        return Bodies.parse("InventoryUpdate", body, in -> {
            final int part = in.readUnsignedByte();
            final int total = in.readIntLE();
            final int count = Bodies.count(in.readIntLE(), in, Short.BYTES + Item.MIN_BYTES);
            final List<Change> changes = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                final int code = in.readUnsignedShortLE();
                final ChangeType type = ChangeType.of(code);
                if (type == null) {
                    throw new PacketDecodeException("InventoryUpdate change " + code + " is unknown");
                }
                changes.add(new Change(type, Item.read(in)));
            }
            return new InventoryUpdate(part, total, changes);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.INVENTORY_UPDATE.opcode());
        out.writeByte(part);
        out.writeIntLE(total);
        out.writeIntLE(changes.size());
        for (Change change : changes) {
            out.writeShortLE(change.type().code());
            change.item().write(out);
        }
    }

    public record Change(ChangeType type, Item item) {
        public Change {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(item, "item");
        }
    }

    public enum ChangeType {
        ADDED(1),
        MODIFIED(2),
        REMOVED(3);

        private static final CodeTable<ChangeType> BY_CODE = new CodeTable<>(values(), ChangeType::code);

        private final int code;

        ChangeType(int code) {
            this.code = code;
        }

        public int code() {
            return code;
        }

        /** @return {@code null} for a code the client does not know */
        public static ChangeType of(int code) {
            return BY_CODE.of(code);
        }
    }
}
