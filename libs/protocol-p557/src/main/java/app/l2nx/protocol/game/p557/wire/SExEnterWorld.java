/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * @param unixTime of the server, in seconds
 * @param zoneOffsetSeconds of the server east of UTC, daylight saving included; the wire carries it negated
 * @param daylightSeconds the part of the offset that is daylight saving
 */
@Builder(toBuilder = true)
public record SExEnterWorld(int unixTime, int zoneOffsetSeconds, int daylightSeconds) implements WirePacket {
    // The level up to which the client offers free teleports: High Five has none.
    private static final int FREE_TELEPORT_LEVEL = 0;

    public static SExEnterWorld read(ByteBuf body) {
        return Bodies.parse("SExEnterWorld", body, in -> {
            final SExEnterWorld packet = builder()
                    .unixTime(in.readIntLE())
                    .zoneOffsetSeconds(-in.readIntLE())
                    .daylightSeconds(in.readIntLE())
                    .build();
            in.skipBytes(Integer.BYTES);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x1CA);
        out.writeIntLE(unixTime);
        out.writeIntLE(-zoneOffsetSeconds);
        out.writeIntLE(daylightSeconds);
        out.writeIntLE(FREE_TELEPORT_LEVEL);
    }
}
