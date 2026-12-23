/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.protocol.p267.game;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;

/** Which object holds an item template: the client uses an item by its object id. Reads two packets l2-protocol lacks. */
final class Inventory {
    static final int ITEM_LIST = 0x11;
    static final int INVENTORY_UPDATE = 0x21;
    static final int NO_OBJECT = 0;

    /** Behind the object id and the template id: count, slot, enchant, elements and the rest of an item. */
    private static final int ITEM_TAIL = 60;

    private static final int REMOVED = 3;

    private final Int2IntOpenHashMap objectIds = new Int2IntOpenHashMap();

    int objectId(int itemTemplateId) {
        return objectIds.getOrDefault(itemTemplateId, NO_OBJECT);
    }

    void list(ByteBuf body) {
        Bodies.parse("item list", body, in -> {
            objectIds.clear();
            in.skipBytes(Short.BYTES);
            for (int left = in.readUnsignedShortLE(); left > 0; left--) {
                final int objectId = in.readIntLE();
                objectIds.put(in.readIntLE(), objectId);
                in.skipBytes(ITEM_TAIL);
            }
            return null;
        });
    }

    /** @return the templates of the changed items */
    IntList update(ByteBuf body) {
        return Bodies.parse("inventory update", body, in -> {
            final IntList changed = new IntArrayList();
            for (int left = in.readUnsignedShortLE(); left > 0; left--) {
                final int change = in.readUnsignedShortLE();
                final int objectId = in.readIntLE();
                final int itemTemplateId = in.readIntLE();
                in.skipBytes(ITEM_TAIL);
                if (change != REMOVED) {
                    objectIds.put(itemTemplateId, objectId);
                } else if (objectId(itemTemplateId) == objectId) {
                    objectIds.remove(itemTemplateId);
                }
                changed.add(itemTemplateId);
            }
            return changed;
        });
    }
}
