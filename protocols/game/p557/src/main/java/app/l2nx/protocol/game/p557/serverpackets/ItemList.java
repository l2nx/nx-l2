/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import app.l2nx.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The character's whole inventory, quest items aside, in two parts under one opcode: a {@link Header} with the total,
 * then a {@link Page} with the items. The list is complete once the pages hold the header's total.
 */
public sealed interface ItemList extends GameServerPacket {
    int HEADER = 1;
    int PAGE = 2;

    static ItemList read(ByteBuf body) {
        return Bodies.parse("ItemList", body, in -> {
            final int part = in.readUnsignedByte();
            return switch (part) {
                case HEADER -> Header.read(in);
                case PAGE -> Page.read(in);
                default -> throw new PacketDecodeException("ItemList part " + part + " is unknown");
            };
        });
    }

    /**
     * @param blockMode the client code of the item use block, null when no item is blocked
     * @param blockedItemIds item ids the block applies to
     */
    record Header(boolean showWindow, Integer blockMode, List<Integer> blockedItemIds, int total) implements ItemList {
        public Header {
            blockedItemIds = List.copyOf(Objects.requireNonNull(blockedItemIds, "blockedItemIds"));
            if (blockedItemIds.isEmpty() != (blockMode == null)) {
                throw new IllegalArgumentException("A block mode goes with blocked item ids, and only with them");
            }
        }

        private static Header read(ByteBuf in) {
            final boolean showWindow = in.readUnsignedShortLE() != 0;
            final int blocked = Bodies.count(in.readUnsignedShortLE(), in, Integer.BYTES);
            Integer blockMode = null;
            final List<Integer> blockedItemIds = new ArrayList<>(blocked);
            if (blocked > 0) {
                blockMode = (int) in.readUnsignedByte();
                for (int i = 0; i < blocked; i++) {
                    blockedItemIds.add(in.readIntLE());
                }
            }
            return new Header(showWindow, blockMode, blockedItemIds, in.readIntLE());
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(GameServerOpcode.ITEM_LIST.opcode());
            out.writeByte(HEADER);
            out.writeShortLE(showWindow ? 1 : 0);
            out.writeShortLE(blockedItemIds.size());
            if (blockMode != null) {
                out.writeByte(blockMode);
                blockedItemIds.forEach(out::writeIntLE);
            }
            out.writeIntLE(total);
        }
    }

    record Page(int total, List<Item> items) implements ItemList {
        public Page {
            items = List.copyOf(Objects.requireNonNull(items, "items"));
        }

        private static Page read(ByteBuf in) {
            final int total = in.readIntLE();
            final int count = Bodies.count(in.readIntLE(), in, Item.MIN_BYTES);
            final List<Item> items = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                items.add(Item.read(in));
            }
            return new Page(total, items);
        }

        @Override
        public void write(ByteBuf out) {
            out.writeByte(GameServerOpcode.ITEM_LIST.opcode());
            out.writeByte(PAGE);
            out.writeIntLE(total);
            out.writeIntLE(items.size());
            items.forEach(item -> item.write(out));
        }
    }
}
