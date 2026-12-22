/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.command.AskSkillToLearn;
import app.l2nx.highfive.skill.command.LearnSkill;
import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;

public final class SkillDecoders {
    private SkillDecoders() {}

    public static Object askToLearn(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAcquireSkillInfo", frame, in -> {
            final int skillId = in.readIntLE();
            final int level = in.readIntLE();
            return new AskSkillToLearn(kind(in.readIntLE()), skillId, level);
        });
    }

    public static Object learn(ByteBuf frame, GameConnection connection) {
        return Bodies.parse("RequestAcquireSkill", frame, in -> {
            final int skillId = in.readIntLE();
            final int level = in.readIntLE();
            final SkillTreeKind kind = kind(in.readIntLE());
            return new LearnSkill(kind, skillId, level, kind == SkillTreeKind.SUBPLEDGE ? in.readIntLE() : null);
        });
    }

    private static SkillTreeKind kind(int number) {
        final SkillTreeKind kind = SkillTreeKind.findByNumber(number);
        if (kind == null) {
            throw new PacketDecodeException("The kind " + number + " of a skill to learn");
        }
        return kind;
    }
}
