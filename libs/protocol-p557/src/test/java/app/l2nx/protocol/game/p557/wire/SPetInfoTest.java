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

class SPetInfoTest {
    private static final SPetInfo WOLF = SPetInfo.builder()
            .pet(true)
            .objectId(7)
            .npcId(16_025)
            .speeds(SPetInfo.Speeds.builder()
                    .run(120)
                    .walk(60)
                    .attack(300)
                    .cast(200)
                    .build())
            .name("Fang")
            .title("Bob")
            .level(65)
            .hp(900)
            .maxHp(1_000)
            .combat(SPetInfo.Combat.builder().physicalAttack(50).build())
            .form(2)
            .visualEffectIds(List.of(4, 9))
            .running(true)
            .build();

    @Test
    void write_shouldPutEveryPartInItsPlace() {
        final ByteBuf out = Unpooled.buffer();
        WOLF.write(out);

        assertThat(out.readUnsignedByte()).isEqualTo((short) 0xB2);
        assertThat(out.readByte()).isEqualTo((byte) 2);
        assertThat(out.readIntLE()).isEqualTo(7);
        assertThat(out.readIntLE()).isEqualTo(1_016_025);
        out.skipBytes(4 * 4);
        assertThat(out.readIntLE()).as("speed of casting").isEqualTo(200);
        assertThat(out.readIntLE()).as("speed of the blows").isEqualTo(300);
        assertThat(out.readShortLE()).isEqualTo((short) 120);
        out.skipBytes(7 * 2 + 4 * 8 + 3 * 4);
        assertThat(out.readByte()).as("a change of one in view").isEqualTo((byte) 1);
        out.skipBytes(4 + 2 * 5 + 4 + 2 * 4);
        out.skipBytes(1 + 4 + 2 * 4);
        assertThat(out.readIntLE()).as("HP").isEqualTo(900);
        out.skipBytes(3 * 4 + 8);
        assertThat(out.readShortLE()).as("level").isEqualTo((short) 65);
        out.skipBytes(3 * 8 + 2 * 4);
        assertThat(out.readIntLE()).as("P. Atk.").isEqualTo(50);
        out.skipBytes(12 * 4 + 4);
        assertThat(out.readIntLE()).as("form").isEqualTo(2);
        out.skipBytes(4 + 2);
        assertThat(out.readShortLE()).as("effects").isEqualTo((short) 2);
        out.skipBytes(2 * 2);
        assertThat(out.readByte()).as("state").isEqualTo((byte) 0x06);
        assertThat(out.readableBytes()).as("evolution").isEqualTo(5 * 4);
    }

    /** Behind its opcode the summon of another is an NPC, whose layout a real 557 client confirms; only how it appears is told apart. */
    @Test
    void write_shouldShowTheSummonOfAnotherLikeAnNpc() {
        final SNpcInfo looks = SNpcInfo.builder()
                .objectId(7)
                .npcId(16_025)
                .name("Fang")
                .title("Bob")
                .chestItemId(3_891)
                .petForm(2)
                .hp(35)
                .maxHp(100)
                .visualEffectIds(List.of(4))
                .build();
        final ByteBuf npc = Unpooled.buffer();
        looks.write(npc);

        final ByteBuf changed = Unpooled.buffer();
        new SExPetInfo(looks, false).write(changed);

        assertThat(ByteBufUtil.hexDump(changed, 0, 3)).isEqualTo("fe6101");
        assertThat(ByteBufUtil.hexDump(changed, 3, 5)).isEqualTo("07000000" + "01");
        assertThat(ByteBufUtil.hexDump(changed, 8, changed.readableBytes() - 8))
                .isEqualTo(ByteBufUtil.hexDump(npc, 6, npc.readableBytes() - 6))
                .contains("330f0000");
    }
}
