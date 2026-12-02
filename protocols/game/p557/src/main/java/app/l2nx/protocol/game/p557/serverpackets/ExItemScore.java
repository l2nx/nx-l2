/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * The character's gear score (Combat Power) and the shares it is made of.
 */
@Builder(toBuilder = true)
public record ExItemScore(
        int gearScore, int equipment, int relics, int relicCollection, int adenLab, int ensoul, int bless)
        implements GameServerPacket {
    public static ExItemScore read(ByteBuf body) {
        return Bodies.parse(
                "ExItemScore",
                body,
                in -> ExItemScore.builder()
                        .gearScore(in.readIntLE())
                        .equipment(in.readIntLE())
                        .relics(in.readIntLE())
                        .relicCollection(in.readIntLE())
                        .adenLab(in.readIntLE())
                        .ensoul(in.readIntLE())
                        .bless(in.readIntLE())
                        .build());
    }

    @Override
    public void write(ByteBuf out) {
        GameServerExOpcode.EX_ITEM_SCORE.write(out);
        out.writeIntLE(gearScore);
        out.writeIntLE(equipment);
        out.writeIntLE(relics);
        out.writeIntLE(relicCollection);
        out.writeIntLE(adenLab);
        out.writeIntLE(ensoul);
        out.writeIntLE(bless);
    }
}
