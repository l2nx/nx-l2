/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import lombok.Builder;

/**
 * A creature died. Paid revival is not carried: write sends it switched off.
 *
 * @param restartPoints the restart points offered, as a set of the flags {@link #TOWN} to {@link #IN_PLACE}
 */
@Builder(toBuilder = true)
public record Die(int objectId, long restartPoints, boolean sweepable, int featherDelay, boolean hideAnimation)
        implements GameServerPacket {
    public static final long TOWN = 1;
    public static final long CLAN_HALL = 2;
    public static final long CASTLE = 4;
    public static final long FORTRESS = 8;
    public static final long SIEGE_HQ = 16;
    public static final long IN_PLACE = 32;

    private static final int[] PAID_REVIVAL_OFF = {1, 0, -1, 0, -1};
    private static final int AFTER_ANIMATION = 4 + (PAID_REVIVAL_OFF.length * 4) + 4;

    public static Die read(ByteBuf body) {
        return Bodies.parse("Die", body, in -> {
            final Die packet = Die.builder()
                    .objectId(in.readIntLE())
                    .restartPoints(in.readLongLE())
                    .sweepable(in.readIntLE() != 0)
                    .featherDelay(in.readIntLE())
                    .hideAnimation(in.readByte() != 0)
                    .build();
            in.skipBytes(AFTER_ANIMATION);
            return packet;
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.DIE.opcode());
        out.writeIntLE(objectId);
        out.writeLongLE(restartPoints);
        out.writeIntLE(sweepable ? 1 : 0);
        out.writeIntLE(featherDelay);
        out.writeByte(hideAnimation ? 1 : 0);
        out.writeIntLE(0);
        for (int value : PAID_REVIVAL_OFF) {
            out.writeIntLE(value);
        }
        out.writeIntLE(0);
    }
}
