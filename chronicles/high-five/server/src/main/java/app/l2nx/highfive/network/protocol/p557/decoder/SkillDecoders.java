/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.p557.P557SkillTrees;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.command.AskSkillToLearn;
import app.l2nx.highfive.skill.command.LearnSkill;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.game.p557.wire.CAcquireSkillInfo;
import app.l2nx.protocol.game.p557.wire.CReqAcquireSkill;
import io.netty.buffer.ByteBuf;

public final class SkillDecoders {
    private SkillDecoders() {}

    public static Object askToLearn(ByteBuf frame, GameConnection connection) {
        final CAcquireSkillInfo packet = CAcquireSkillInfo.decode(frame);
        return new AskSkillToLearn(kind(packet.kind()), packet.skillId(), packet.level());
    }

    /** No trainer teaches an enchanted level, so the sub level is not asked for. */
    public static Object learn(ByteBuf frame, GameConnection connection) {
        final CReqAcquireSkill packet = CReqAcquireSkill.decode(frame);
        final SkillTreeKind kind = kind(packet.kind());
        return new LearnSkill(
                kind, packet.skillId(), packet.level(), kind == SkillTreeKind.SUBPLEDGE ? packet.subunit() : null);
    }

    private static SkillTreeKind kind(int number) {
        final SkillTreeKind kind = P557SkillTrees.kindOf(number);
        if (kind == null) {
            throw new PacketDecodeException("The kind " + number + " of a skill to learn");
        }
        return kind;
    }
}
