/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.network.codec.PacketWriter;

/**
 * @author KenM
 */
public class StaticObjectInfo extends ServerPacket {
    private final int staticObjectId;
    private final int objectId;
    private final int type;
    private final boolean targetable;
    private final int meshIndex;
    private final boolean closed;
    private final boolean enemy;
    private final int maxHp;
    private final int currentHp;
    private final boolean showHp;
    private final int damageGrade;

    public StaticObjectInfo(StaticObjectShown object) {
        staticObjectId = object.staticId();
        objectId = object.handle();
        type = 0;
        targetable = true;
        meshIndex = object.meshIndex();
        closed = false;
        enemy = false;
        maxHp = 0;
        currentHp = 0;
        showHp = false;
        damageGrade = 0;
    }

    public StaticObjectInfo(DoorShown door) {
        staticObjectId = door.doorId();
        objectId = door.handle();
        type = 1;
        targetable = door.targetable();
        meshIndex = door.meshIndex();
        closed = !door.open();
        enemy = door.enemy();
        maxHp = door.maxHp();
        currentHp = door.hp();
        showHp = door.showHp();
        damageGrade = door.damage();
    }

    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.STATIC_OBJECT.writeId(this, buffer);
        buffer.writeInt(staticObjectId);
        buffer.writeInt(objectId);
        buffer.writeInt(type);
        buffer.writeInt(targetable);
        buffer.writeInt(meshIndex);
        buffer.writeInt(closed);
        buffer.writeInt(enemy);
        buffer.writeInt(currentHp);
        buffer.writeInt(maxHp);
        buffer.writeInt(showHp);
        buffer.writeInt(damageGrade);
    }
}
