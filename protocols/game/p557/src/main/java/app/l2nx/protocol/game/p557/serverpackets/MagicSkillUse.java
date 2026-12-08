/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.serverpackets;

import app.l2nx.codec.Bodies;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import lombok.Builder;

/**
 * @param castingType the client cast bar the cast shows on
 * @param hitTime the cast time in milliseconds
 * @param reuseDelay the reuse delay in milliseconds
 * @param groundTarget the ground flag as sent, 0xFFFF for a ground skill
 * @param groundPoint the point a ground skill aims at, null when the caster gave none
 * @param fromAction the action flag as sent, nonzero when the cast came from an action
 * @param actionId the action id as sent, whatever the action flag says
 */
@Builder(toBuilder = true)
public record MagicSkillUse(
        int castingType,
        int objectId,
        int targetId,
        int skillId,
        int skillLevel,
        int hitTime,
        int reuseGroup,
        int reuseDelay,
        Point position,
        int groundTarget,
        Point groundPoint,
        Point targetPosition,
        int fromAction,
        int actionId)
        implements GameServerPacket {
    private static final int NO_GROUND_POINT_END = -1;

    public MagicSkillUse {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(targetPosition, "targetPosition");
    }

    public static MagicSkillUse read(ByteBuf body) {
        return Bodies.parse("MagicSkillUse", body, in -> {
            final MagicSkillUseBuilder packet = MagicSkillUse.builder()
                    .castingType(in.readIntLE())
                    .objectId(in.readIntLE())
                    .targetId(in.readIntLE())
                    .skillId(in.readIntLE())
                    .skillLevel(in.readIntLE())
                    .hitTime(in.readIntLE())
                    .reuseGroup(in.readIntLE())
                    .reuseDelay(in.readIntLE())
                    .position(Point.read(in))
                    .groundTarget(in.readUnsignedShortLE());
            final boolean hasGroundPoint = in.readUnsignedShortLE() != 0;
            if (hasGroundPoint) {
                packet.groundPoint(Point.read(in));
            }
            packet.targetPosition(Point.read(in));
            packet.fromAction(in.readIntLE()).actionId(in.readIntLE());
            return packet.build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.MAGIC_SKILL_USE.opcode());
        out.writeIntLE(castingType);
        out.writeIntLE(objectId);
        out.writeIntLE(targetId);
        out.writeIntLE(skillId);
        out.writeIntLE(skillLevel);
        out.writeIntLE(hitTime);
        out.writeIntLE(reuseGroup);
        out.writeIntLE(reuseDelay);
        position.write(out);
        out.writeShortLE(groundTarget);
        if (groundPoint == null) {
            out.writeShortLE(0);
        } else {
            out.writeShortLE(1);
            groundPoint.write(out);
        }
        targetPosition.write(out);
        out.writeIntLE(fromAction);
        out.writeIntLE(actionId);
        if (groundPoint == null) {
            out.writeIntLE(NO_GROUND_POINT_END);
        }
    }

    @Builder(toBuilder = true)
    public record Point(int x, int y, int z) {
        private static Point read(ByteBuf in) {
            return Point.builder()
                    .x(in.readIntLE())
                    .y(in.readIntLE())
                    .z(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(x);
            out.writeIntLE(y);
            out.writeIntLE(z);
        }
    }
}
