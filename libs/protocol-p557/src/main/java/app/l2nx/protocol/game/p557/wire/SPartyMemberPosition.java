/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/** Where the members are, for the map. */
public record SPartyMemberPosition(List<Place> places) implements WirePacket {
    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xBA);
        out.writeIntLE(places.size());
        for (Place place : places) {
            out.writeIntLE(place.objectId());
            out.writeIntLE(place.x());
            out.writeIntLE(place.y());
            out.writeIntLE(place.z());
        }
    }

    @Builder(toBuilder = true)
    public record Place(int objectId, int x, int y, int z) {}
}
