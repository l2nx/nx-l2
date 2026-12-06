/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;

/**
 * Every abnormal on the user's own character, the full set in each packet. Read takes entries to the end of the body
 * and ignores the count: servers count abnormals they then skip, so the count can exceed the entries.
 */
@Builder(toBuilder = true)
public record AbnormalStatusUpdate(List<Abnormal> abnormals) implements GameServerPacket {
    /** A remaining time at or above it travels as this short marker followed by an int. */
    private static final int WIDE_REMAINING = 0x7FFF;

    private static final int NO_REMAINING = -1;

    public AbnormalStatusUpdate {
        abnormals = List.copyOf(Objects.requireNonNull(abnormals, "abnormals"));
        if (abnormals.size() > 0xFFFF) {
            throw new IllegalArgumentException(abnormals.size() + " abnormals overflow the count short");
        }
    }

    public static AbnormalStatusUpdate read(ByteBuf body) {
        return Bodies.parse("AbnormalStatusUpdate", body, in -> {
            in.skipBytes(2);
            final List<Abnormal> abnormals = new ArrayList<>();
            while (in.isReadable()) {
                final Abnormal.AbnormalBuilder abnormal = Abnormal.builder()
                        .skillId(in.readIntLE())
                        .skillLevel(in.readUnsignedShortLE())
                        .skillSubLevel(in.readUnsignedShortLE())
                        .abnormalType(in.readIntLE());
                final int remaining = in.readShortLE();
                abnormals.add(abnormal.remainingSec(remainingSec(remaining, in)).build());
            }
            return new AbnormalStatusUpdate(abnormals);
        });
    }

    private static Integer remainingSec(int remaining, ByteBuf in) {
        if (remaining == WIDE_REMAINING) {
            return in.readIntLE();
        }
        return (remaining == NO_REMAINING) ? null : remaining;
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.ABNORMAL_STATUS_UPDATE.opcode());
        out.writeShortLE(abnormals.size());
        for (Abnormal abnormal : abnormals) {
            out.writeIntLE(abnormal.skillId());
            out.writeShortLE(abnormal.skillLevel());
            out.writeShortLE(abnormal.skillSubLevel());
            out.writeIntLE(abnormal.abnormalType());
            final Integer remaining = abnormal.remainingSec();
            if (remaining == null) {
                out.writeShortLE(NO_REMAINING);
            } else if (remaining >= WIDE_REMAINING) {
                out.writeShortLE(WIDE_REMAINING);
                out.writeIntLE(remaining);
            } else {
                out.writeShortLE(remaining);
            }
        }
    }

    /** @param remainingSec null for an abnormal without a duration (an aura or a toggle) */
    @Builder(toBuilder = true)
    public record Abnormal(
            int skillId,
            int skillLevel,
            int skillSubLevel,
            int abnormalType,
            Integer remainingSec) {
        public Abnormal {
            if ((skillLevel < 0) || (skillLevel > 0xFFFF) || (skillSubLevel < 0) || (skillSubLevel > 0xFFFF)) {
                throw new IllegalArgumentException(
                        "Skill level " + skillLevel + "/" + skillSubLevel + " overflows its short");
            }
            if ((remainingSec != null) && (remainingSec < 0)) {
                throw new IllegalArgumentException("Remaining " + remainingSec + " s is negative");
            }
        }
    }
}
