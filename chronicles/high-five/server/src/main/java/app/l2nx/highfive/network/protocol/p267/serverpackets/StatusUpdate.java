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

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.network.codec.PacketWriter;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import java.util.ArrayList;
import java.util.List;

public class StatusUpdate extends ServerPacket implements CrowdEvent {
    public static final int LEVEL = SStatusUpdate.LEVEL;
    public static final int EXP = SStatusUpdate.EXP;
    public static final int STR = SStatusUpdate.STR;
    public static final int DEX = SStatusUpdate.DEX;
    public static final int CON = SStatusUpdate.CON;
    public static final int INT = SStatusUpdate.INT;
    public static final int WIT = SStatusUpdate.WIT;
    public static final int MEN = SStatusUpdate.MEN;
    public static final int CUR_HP = SStatusUpdate.CUR_HP;
    public static final int MAX_HP = SStatusUpdate.MAX_HP;
    public static final int CUR_MP = SStatusUpdate.CUR_MP;
    public static final int MAX_MP = SStatusUpdate.MAX_MP;
    public static final int SP = SStatusUpdate.SP;
    public static final int CUR_LOAD = SStatusUpdate.CUR_LOAD;
    public static final int MAX_LOAD = SStatusUpdate.MAX_LOAD;
    public static final int P_ATK = SStatusUpdate.P_ATK;
    public static final int ATK_SPD = SStatusUpdate.ATK_SPD;
    public static final int P_DEF = SStatusUpdate.P_DEF;
    public static final int EVASION = SStatusUpdate.EVASION;
    public static final int ACCURACY = SStatusUpdate.ACCURACY;
    public static final int CRITICAL = SStatusUpdate.CRITICAL;
    public static final int M_ATK = SStatusUpdate.M_ATK;
    public static final int CAST_SPD = SStatusUpdate.CAST_SPD;
    public static final int M_DEF = SStatusUpdate.M_DEF;
    public static final int PVP_FLAG = SStatusUpdate.PVP_FLAG;
    public static final int KARMA = SStatusUpdate.KARMA;
    public static final int CUR_CP = SStatusUpdate.CUR_CP;
    public static final int MAX_CP = SStatusUpdate.MAX_CP;

    private final int objectId;
    private final List<Attribute> attributes = new ArrayList<>();

    private static class Attribute {
        /**
         * id values 09 - current health 0a - max health 0b - current mana 0c - max mana
         */
        public int id;

        public int value;

        Attribute(int pId, int pValue) {
            id = pId;
            value = pValue;
        }
    }

    /**
     * If you have access to object itself use {@link StatusUpdate#StatusUpdate(WorldObject)}.
     * @param objectId
     */
    public StatusUpdate(int objectId) {
        this.objectId = objectId;
    }

    /**
     * Create {@link StatusUpdate} packet for given {@link WorldObject}.
     * @param object
     */
    public StatusUpdate(WorldObject object) {
        objectId = object.getObjectId();
    }

    public void addAttribute(int id, int level) {
        attributes.add(new Attribute(id, level));
    }

    /**
     * Writes the layout itself, held equal to the wire record by a golden test: a status update is serialized once per
     * listener, and going through the record would copy the attribute list for each of them.
     */
    @Override
    public void writeImpl(GameClient client, PacketWriter buffer) {
        ServerPackets.STATUS_UPDATE.writeId(this, buffer);
        buffer.writeInt(objectId);
        buffer.writeInt(attributes.size());
        for (Attribute temp : attributes) {
            buffer.writeInt(temp.id);
            buffer.writeInt(temp.value);
        }
    }

    @Override
    public Kind crowdKind() {
        return Kind.OTHER;
    }
}
