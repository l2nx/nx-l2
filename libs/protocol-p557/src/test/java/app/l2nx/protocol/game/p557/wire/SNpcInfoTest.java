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

class SNpcInfoTest {
    /** The state and the name flag, which the reader of the library does not know in a mask. */
    private static final int LAST_MASK_BYTE = 12;

    private static final int STATE_AND_NAME_FLAG = 0x06;

    private static final SNpcInfo MONSTER = SNpcInfo.builder()
            .objectId(0x10000001)
            .attackable(true)
            .npcId(20120)
            .x(-119170)
            .y(244500)
            .z(-3104)
            .heading(27179)
            .attackSpeed(278)
            .castSpeed(333)
            .movementMultiplier(1.1)
            .attackSpeedMultiplier(1.2)
            .hp(62)
            .mp(44)
            .maxHp(62)
            .maxMp(44)
            .targetable(true)
            .nameShown(true)
            .visualEffectIds(List.of())
            .build();

    /** The layout of a frame a real client was sent, with other values: a monster without anything special. */
    @Test
    void write_shouldGiveTheFrameAClientConfirms() {
        assertThat(hex(MONSTER))
                .isEqualTo("0c" + "01000010" + "00" + "2800" + "edbc1cf00e" + "09" + "01" + "0000000000000000" + "4400"
                        + "d8900f00" + "7e2efeff" + "14bb0300" + "e0f3ffff" + "2b6a0000" + "16010000" + "4d010000"
                        + "cdcc8c3f" + "9a99993f" + "01" + "00" + "00000000" + "3e00000000000000" + "2c000000"
                        + "3e00000000000000" + "2c000000" + "0c" + "01" + "0000");
    }

    @Test
    void write_shouldBeReadByTheClientSideRecordOfTheLibrary() {
        final SNpcInfo guard = MONSTER.toBuilder()
                .summoned(true)
                .attackable(false)
                .name("Bob")
                .title("Guard")
                .rightHandItemId(15)
                .leftHandItemId(16)
                .dead(true)
                .running(true)
                .waterOrFlight(2)
                .team(1)
                .weaponEnchant(7)
                .displayEffect(3)
                .pvpFlag(1)
                .reputation(-240)
                .clan(SNpcInfo.Clan.builder()
                        .clanId(5)
                        .crestId(6)
                        .largeCrestId(7)
                        .allianceId(8)
                        .allianceCrestId(9)
                        .build())
                .inCombat(true)
                .visualEffectIds(List.of(1, 21))
                .build();
        final ByteBuf frame = write(guard);
        frame.setByte(LAST_MASK_BYTE, frame.getByte(LAST_MASK_BYTE) & ~STATE_AND_NAME_FLAG);
        frame.skipBytes(1);

        final var read = app.l2nx.protocol.game.p557.serverpackets.SNpcInfo.read(frame);

        assertThat(frame.isReadable()).isFalse();
        assertThat(read.spawnAnimation()).isEqualTo(2);
        assertThat(read.attackable()).isFalse();
        assertThat(read.name()).isEqualTo("Bob");
        assertThat(read.title()).isEqualTo("Guard");
        assertThat(read.npcId()).isEqualTo(20120);
        assertThat(read.equipment().rightHandId()).isEqualTo(15);
        assertThat(read.equipment().leftHandId()).isEqualTo(16);
        assertThat(read.alive()).isFalse();
        assertThat(read.running()).isTrue();
        assertThat(read.swimOrFly()).isEqualTo(2);
        assertThat(read.flying()).isEqualTo(1);
        assertThat(read.team()).isEqualTo(1);
        assertThat(read.enchantEffect()).isEqualTo(7);
        assertThat(read.displayEffect()).isEqualTo(3);
        assertThat(read.currentHp()).isEqualTo(62);
        assertThat(read.maxMp()).isEqualTo(44);
        assertThat(read.pvpFlag()).isEqualTo(1);
        assertThat(read.reputation()).isEqualTo(-240);
        assertThat(read.clan().largeCrestId()).isEqualTo(7);
        assertThat(read.clan().allianceCrestId()).isEqualTo(9);
        assertThat(read.visualState()).isEqualTo(15);
        assertThat(read.showName()).isTrue();
        assertThat(read.abnormalVisualEffects()).containsExactly(1, 21);
    }

    @Test
    void serverObject_shouldHaveTheLayoutOfHighFive_notConfirmedByAClient() {
        final SServerObjectInfo artefact = SServerObjectInfo.builder()
                .objectId(1)
                .npcId(35063)
                .attackable(true)
                .x(2)
                .y(-3)
                .z(4)
                .heading(5)
                .collisionRadius(1.0)
                .collisionHeight(1.0)
                .hp(6)
                .maxHp(7)
                .build();

        assertThat(hex(artefact))
                .isEqualTo("92" + "01000000" + "37cb0f00" + "0000" + "01000000" + "02000000" + "fdffffff" + "04000000"
                        + "05000000" + "000000000000f03f".repeat(4) + "06000000" + "07000000" + "01000000"
                        + "00000000");
    }

    private static ByteBuf write(WirePacket packet) {
        final ByteBuf frame = Unpooled.buffer();
        packet.write(frame);
        return frame;
    }

    private static String hex(WirePacket packet) {
        return ByteBufUtil.hexDump(write(packet));
    }
}
