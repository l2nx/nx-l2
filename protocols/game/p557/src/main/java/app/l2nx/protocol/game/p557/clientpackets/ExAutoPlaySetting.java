/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/** {@code potionPercent} and {@code petPotionPercent} are HP percentages below which a potion is drunk. */
@Builder(toBuilder = true)
public record ExAutoPlaySetting(
        int options,
        boolean active,
        boolean pickUp,
        int nextTargetMode,
        boolean shortRange,
        int potionPercent,
        int petPotionPercent,
        boolean respectfulHunting,
        int macroIndex)
        implements GameClientPacket {
    public static ExAutoPlaySetting decode(ByteBuf body) {
        return Bodies.parse(
                "ExAutoPlaySetting",
                body,
                in -> ExAutoPlaySetting.builder()
                        .options(in.readUnsignedShortLE())
                        .active(in.readByte() != 0)
                        .pickUp(in.readByte() != 0)
                        .nextTargetMode(in.readUnsignedShortLE())
                        .shortRange(in.readByte() != 0)
                        .potionPercent(in.readIntLE())
                        .petPotionPercent(in.readIntLE())
                        .respectfulHunting(in.readByte() != 0)
                        .macroIndex(in.readByte())
                        .build());
    }

    @Override
    public void encode(ByteBuf out) {
        GameClientExOpcode.EX_AUTO_PLAY_SETTING.write(out);
        out.writeShortLE(options);
        out.writeByte(active ? 1 : 0);
        out.writeByte(pickUp ? 1 : 0);
        out.writeShortLE(nextTargetMode);
        out.writeByte(shortRange ? 1 : 0);
        out.writeIntLE(potionPercent);
        out.writeIntLE(petPotionPercent);
        out.writeByte(respectfulHunting ? 1 : 0);
        out.writeByte(macroIndex);
    }
}
