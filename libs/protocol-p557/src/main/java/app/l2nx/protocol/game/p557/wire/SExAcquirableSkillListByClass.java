/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import io.netty.buffer.ByteBuf;
import java.util.List;
import lombok.Builder;

/**
 * What a trainer teaches. The layout is that of the reference server, no frame of it was recorded.
 *
 * @param withSubunit the skills of a unit of the clan have a field more
 */
public record SExAcquirableSkillListByClass(int kind, boolean withSubunit, List<Offer> offers) implements WirePacket {
    public SExAcquirableSkillListByClass {
        offers = List.copyOf(offers);
    }

    @Builder(toBuilder = true)
    public record Offer(int skillId, int level, int characterLevel, long points, int condition) {}

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xFE);
        out.writeShortLE(0xFD);
        out.writeShortLE(kind);
        out.writeShortLE(offers.size());
        for (Offer offer : offers) {
            out.writeIntLE(offer.skillId());
            out.writeShortLE(offer.level());
            // The highest level on offer: a trainer teaches one level at a time.
            out.writeShortLE(offer.level());
            out.writeByte(offer.characterLevel());
            out.writeLongLE(offer.points());
            out.writeByte(offer.condition());
            if (withSubunit) {
                out.writeShortLE(0);
            }
        }
    }
}
