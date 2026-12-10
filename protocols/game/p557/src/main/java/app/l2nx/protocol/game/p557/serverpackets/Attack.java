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
 * A physical attack of any creature in sight: {@code x} to {@code z} is the attacker's position, {@code targetX} to
 * {@code targetZ} the main target's. The first hit travels in the head, the hits after it (the second blade of dual
 * weapons) after the attacker's position.
 *
 * @param soulshotVisualSubstitute the item id of the jewel that replaces the shot glow, 0 for none
 * @param hits at least one: the first is on the main target
 */
@Builder(toBuilder = true)
public record Attack(
        int attackerId,
        int soulshotVisualSubstitute,
        List<Hit> hits,
        int x,
        int y,
        int z,
        int targetX,
        int targetY,
        int targetZ)
        implements GameServerPacket {
    private static final int HIT_BYTES = 4 * 4;

    public Attack {
        hits = List.copyOf(Objects.requireNonNull(hits, "hits"));
        if (hits.isEmpty()) {
            throw new IllegalArgumentException("An attack carries at least one hit");
        }
    }

    public static Attack read(ByteBuf body) {
        return Bodies.parse("Attack", body, in -> {
            final AttackBuilder packet = Attack.builder().attackerId(in.readIntLE());
            final int firstTargetId = in.readIntLE();
            packet.soulshotVisualSubstitute(in.readIntLE());
            final List<Hit> hits = new ArrayList<>();
            hits.add(Hit.builder()
                    .targetId(firstTargetId)
                    .damage(in.readIntLE())
                    .flags(in.readIntLE())
                    .grade(in.readIntLE())
                    .build());
            packet.x(in.readIntLE()).y(in.readIntLE()).z(in.readIntLE());
            final int more = Bodies.count(in.readUnsignedShortLE(), in, HIT_BYTES);
            for (int i = 0; i < more; i++) {
                hits.add(Hit.read(in));
            }
            return packet.hits(hits)
                    .targetX(in.readIntLE())
                    .targetY(in.readIntLE())
                    .targetZ(in.readIntLE())
                    .build();
        });
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(GameServerOpcode.ATTACK.opcode());
        out.writeIntLE(attackerId);
        final Hit first = hits.getFirst();
        out.writeIntLE(first.targetId());
        out.writeIntLE(soulshotVisualSubstitute);
        out.writeIntLE(first.damage());
        out.writeIntLE(first.flags());
        out.writeIntLE(first.grade());
        out.writeIntLE(x);
        out.writeIntLE(y);
        out.writeIntLE(z);
        out.writeShortLE(hits.size() - 1);
        for (Hit hit : hits.subList(1, hits.size())) {
            hit.write(out);
        }
        out.writeIntLE(targetX);
        out.writeIntLE(targetY);
        out.writeIntLE(targetZ);
    }

    /**
     * @param flags a set of {@link #MISSED} to {@link #SHOT_USED}
     * @param grade the grade of the shot used
     */
    @Builder(toBuilder = true)
    public record Hit(int targetId, int damage, int flags, int grade) {
        public static final int MISSED = 1;
        public static final int BLOCKED = 2;
        public static final int CRITICAL = 4;
        public static final int SHOT_USED = 8;

        private static Hit read(ByteBuf in) {
            return Hit.builder()
                    .targetId(in.readIntLE())
                    .damage(in.readIntLE())
                    .flags(in.readIntLE())
                    .grade(in.readIntLE())
                    .build();
        }

        private void write(ByteBuf out) {
            out.writeIntLE(targetId);
            out.writeIntLE(damage);
            out.writeIntLE(flags);
            out.writeIntLE(grade);
        }
    }
}
