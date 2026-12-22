/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.entity.item.holders.ItemInfo;
import app.l2nx.highfive.item.view.InventoryShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.network.codec.PacketWriter;
import java.util.List;

/** The item list and the list of quest items, which the client keeps apart. */
public class InventoryContent extends AbstractItemPacket {
    private final ServerPackets list;
    private final Boolean opens;
    private final List<ItemInfo> items;
    private final InventoryShown.Block block;

    private InventoryContent(ServerPackets list, Boolean opens, List<ItemInfo> items, InventoryShown.Block block) {
        this.list = list;
        this.opens = opens;
        this.items = items;
        this.block = block;
    }

    public static InventoryContent items(List<ItemInfo> items, boolean opens, InventoryShown.Block block) {
        return new InventoryContent(ServerPackets.ITEM_LIST, opens, items, block);
    }

    public static InventoryContent questItems(List<ItemInfo> items, InventoryShown.Block block) {
        return new InventoryContent(ServerPackets.EX_QUEST_ITEM_LIST, null, items, block);
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        list.writeId(this, buffer);
        if (opens != null) {
            buffer.writeShort(opens);
        }
        buffer.writeShort(items.size());
        for (ItemInfo item : items) {
            writeItem(item, buffer);
        }
        writeBlock(block, buffer);
    }

    private static void writeBlock(InventoryShown.Block block, PacketWriter buffer) {
        if (block == null) {
            buffer.writeShort(0);
            return;
        }
        buffer.writeShort(block.itemTemplateIds().size());
        buffer.writeByte(block.allows() ? 1 : 0);
        for (int itemTemplateId : block.itemTemplateIds()) {
            buffer.writeInt(itemTemplateId);
        }
    }
}
