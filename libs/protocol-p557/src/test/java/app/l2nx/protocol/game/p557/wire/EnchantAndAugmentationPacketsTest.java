/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

/** No real client has confirmed any of these. */
class EnchantAndAugmentationPacketsTest {
    private static final SExEnchantSkillInfo.Level ENCHANTED = new SExEnchantSkillInfo.Level(37, 1_002);

    @Test
    void skill_shouldBeALevelAndAnEnchantBesideIt() {
        final SExEnchantSkillInfo window = SExEnchantSkillInfo.builder()
                .skillId(345)
                .level(ENCHANTED)
                .steps(List.of(ENCHANTED, new SExEnchantSkillInfo.Level(37, 2_002)))
                .build();
        final SExEnchantSkillInfoDetail price = SExEnchantSkillInfoDetail.builder()
                .kind(1)
                .skillId(345)
                .level(ENCHANTED)
                .sp(500)
                .chance(66)
                .adena(1_000)
                .bookTemplateId(9_627)
                .books(1)
                .build();

        assertThat(hex(window))
                .isEqualTo("fe2a00" + "59010000" + "2500ea03" + "01000000" + "01000000" + "02000000" + "2500ea03"
                        + "2500d207");
        assertThat(hex(price))
                .isEqualTo("fe5f00" + "01000000" + "59010000" + "2500ea03" + "f401000000000000" + "42000000"
                        + "02000000" + "39000000" + "e8030000" + "9b250000" + "01000000");
        assertThat(hex(new SExEnchantSkillResult(true))).isEqualTo("fea800" + "01000000");
    }

    @Test
    void augmentation_shouldNameTheItemsInItsWindow() {
        assertThat(hex(new SExShowVariationWindow(false))).isEqualTo("fe5200" + "00" + "64000000" + "64000000");
        assertThat(hex(new SExShowVariationWindow(true))).isEqualTo("fe5300");
        assertThat(hex(new SExPutVariationItemResult(7, 8))).isEqualTo("fe5400" + "07000000" + "08000000" + "01000000");
        assertThat(hex(new SExPutVariationStoneResult(7, 8, 9, 25)))
                .isEqualTo("fe5500" + "07000000" + "08000000" + "09000000" + "1900000000000000" + "01000000");
        assertThat(hex(new SExPutVariationFeeResult(7, 8, 25)))
                .isEqualTo("fe5600" + "07000000" + "08000000" + "1900000000000000" + "0000000000000000" + "01000000");
        assertThat(hex(new SExPutVariationCancelResult(7, 8, 1, 2, 9)))
                .isEqualTo("fe5800" + "07000000" + "08000000" + "01000000" + "02000000" + "00000000"
                        + "0900000000000000" + "01000000");
        assertThat(hex(new SExVariationCancelResult(true))).isEqualTo("fe5900" + "01000000");
    }

    private static String hex(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return ByteBufUtil.hexDump(out);
    }
}
