/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.skill.SkillTreeKind;
import app.l2nx.highfive.skill.command.AskSkillToLearn;
import app.l2nx.highfive.skill.command.DispelAbnormal;
import app.l2nx.highfive.skill.command.LearnSkill;
import app.l2nx.highfive.skill.command.UseSkill;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkillDecodersTest {
    private static final String SKILL = "72010000" + "02000000";

    @Test
    void askToLearn_shouldNameTheSkillAndItsTree() {
        assertThat(SkillDecoders.askToLearn(body(SKILL + "01000000"), null))
                .isEqualTo(new AskSkillToLearn(SkillTreeKind.FISHING, 370, 2));
    }

    @Test
    void learn_shouldNameASubunit_onlyForASquadSkill() {
        assertThat(SkillDecoders.learn(body(SKILL + "03000000" + "64000000"), null))
                .isEqualTo(new LearnSkill(SkillTreeKind.SUBPLEDGE, 370, 2, 100));
        assertThat(SkillDecoders.learn(body(SKILL + "02000000"), null))
                .isEqualTo(new LearnSkill(SkillTreeKind.PLEDGE, 370, 2, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"08000000", "ffffffff"})
    void learn_shouldRejectATreeNobodyHas(String kind) {
        assertThatThrownBy(() -> SkillDecoders.learn(body(SKILL + kind), null))
                .isInstanceOf(PacketDecodeException.class);
        assertThatThrownBy(() -> SkillDecoders.askToLearn(body(SKILL + kind), null))
                .isInstanceOf(PacketDecodeException.class);
    }

    @Test
    void use_shouldReadTheSkillAndTheKeysHeld() {
        assertThat(SkillDecoders.use(body("72010000" + "01000000" + "00"), null))
                .isEqualTo(new UseSkill(370, null, true, false));
    }

    @Test
    void useOnTheGround_shouldReadThePointFirst() {
        assertThat(SkillDecoders.useOnTheGround(
                        body("01000000" + "feffffff" + "03000000" + "72010000" + "00000000" + "01"), null))
                .isEqualTo(new UseSkill(370, new CastPoint(1, -2, 3), false, true));
    }

    @Test
    void dispel_shouldNotAskForTheLevel() {
        assertThat(SkillDecoders.dispel(body("01000000" + "b4040000" + "02000000"), null))
                .isEqualTo(new DispelAbnormal(1, 1_204));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
