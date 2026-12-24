/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** @param helm {@code null} for an airship that nobody steers */
@Builder(toBuilder = true)
public record SExAirshipInfo(int objectId, int x, int y, int z, int heading, int speed, int rotationSpeed, Helm helm)
        implements WirePacket {
    private static final int HELM_INTS = 9;

    /** @param captainId {@code null} while the helm is free */
    @Builder(toBuilder = true)
    public record Helm(int objectId, Integer captainId, int fuel, int maxFuel) {
        // On the deck, from the middle of the airship.
        private static final int[] PLACE = {366, 0, 107};
        private static final int[] PLACE_OF_CAPTAIN = {348, 0, 105};

        private void write(ByteBuf out) {
            out.writeIntLE(objectId);
            for (int coordinate : PLACE) {
                out.writeIntLE(coordinate);
            }
            for (int coordinate : PLACE_OF_CAPTAIN) {
                out.writeIntLE(coordinate);
            }
            out.writeIntLE(fuel);
            out.writeIntLE(maxFuel);
        }
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0x061);
        out.writeIntLE(objectId);
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeIntLE(heading);
        out.writeIntLE((helm == null) || (helm.captainId() == null) ? 0 : helm.captainId());
        out.writeIntLE(speed);
        out.writeIntLE(rotationSpeed);
        if (helm == null) {
            out.writeZero(HELM_INTS * Integer.BYTES);
        } else {
            helm.write(out);
        }
    }
}
