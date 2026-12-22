/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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

import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.network.codec.PacketWriter;

public class SpecialCamera extends ServerPacket implements CrowdEvent {
    private final int id;
    private final int force;
    private final int angle1;
    private final int angle2;
    private final int time;
    private final int duration;
    private final int relYaw;
    private final int relPitch;
    private final int isWide;
    private final int relAngle;
    private final int unk;

    public SpecialCamera(CameraMoved event) {
        id = event.target();
        force = event.distance();
        angle1 = event.yaw();
        angle2 = event.pitch();
        time = Math.toIntExact(event.travel().toMillis());
        duration = Math.toIntExact(event.stay().toMillis());
        relYaw = event.turn();
        relPitch = event.rise();
        isWide = event.wide() ? 1 : 0;
        relAngle = event.relativeAngle();
        unk = event.unknown();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.SPECIAL_CAMERA.writeId(this, buffer);
        buffer.writeInt(id);
        buffer.writeInt(force);
        buffer.writeInt(angle1);
        buffer.writeInt(angle2);
        buffer.writeInt(time);
        buffer.writeInt(duration);
        buffer.writeInt(relYaw);
        buffer.writeInt(relPitch);
        buffer.writeInt(isWide);
        buffer.writeInt(relAngle);
        buffer.writeInt(unk);
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
