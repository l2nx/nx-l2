/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;

/** The client sends it after every change of its bag, with all the items in it. */
public record CExSaveInventoryOrder(List<Place> places) implements WirePacket {
    public static final int EX_OPCODE = 0x024;

    private static final int PLACE_BYTES = 2 * Integer.BYTES;

    public CExSaveInventoryOrder {
        places = List.copyOf(places);
    }

    public record Place(int objectId, int slot) {}

    public static CExSaveInventoryOrder decode(ByteBuf body) {
        return Bodies.parse("CExSaveInventoryOrder", body, in -> {
            final int count = Bodies.count(in.readIntLE(), in, PLACE_BYTES);
            final List<Place> places = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                places.add(new Place(in.readIntLE(), in.readIntLE()));
            }
            return new CExSaveInventoryOrder(places);
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(places.size());
        for (Place place : places) {
            out.writeIntLE(place.objectId());
            out.writeIntLE(place.slot());
        }
    }
}
