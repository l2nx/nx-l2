/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record ExSendSelectedQuestZoneID(int questZoneId) implements GameClientPacket {
    public static ExSendSelectedQuestZoneID decode(ByteBuf body) {
        return Bodies.parse("ExSendSelectedQuestZoneID", body, in -> new ExSendSelectedQuestZoneID(in.readIntLE()));
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_SELECTED_QUEST_ZONEID.write(out);
        out.writeIntLE(questZoneId);
    }
}
