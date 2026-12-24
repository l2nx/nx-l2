/*
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.network.codec.PacketWriter;

public class ExAirShipInfo extends ServerPacket {
    /** The helm, the places of the helm and of the captain, the fuel and the most of it. */
    private static final int WITHOUT_HELM = 9;

    private final VehicleShown event;

    public ExAirShipInfo(VehicleShown event) {
        this.event = event;
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.EX_AIRSHIP_INFO.writeId(this, buffer);
        buffer.writeInt(event.handle());
        buffer.writeInt(event.place().x());
        buffer.writeInt(event.place().y());
        buffer.writeInt(event.place().z());
        buffer.writeInt(event.place().heading());
        final VehicleShown.HelmView helm = event.helm();
        buffer.writeInt((helm == null) || (helm.captain() == null) ? 0 : helm.captain());
        buffer.writeInt(event.speed());
        buffer.writeInt(event.rotationSpeed());
        if (helm == null) {
            for (int i = 0; i < WITHOUT_HELM; i++) {
                buffer.writeInt(0);
            }
            return;
        }
        buffer.writeInt(helm.handle());
        // TODO: unhardcode these!
        buffer.writeInt(0x16e); // Controller X
        buffer.writeInt(0x00); // Controller Y
        buffer.writeInt(0x6b); // Controller Z
        buffer.writeInt(0x15c); // Captain X
        buffer.writeInt(0x00); // Captain Y
        buffer.writeInt(0x69); // Captain Z
        buffer.writeInt(helm.fuel());
        buffer.writeInt(helm.maxFuel());
    }
}
