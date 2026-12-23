/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnStatePacketsTest {
    private static final int HEAD_BYTES = 1 + 4 + 4 + 2 + 4;
    private static final int RELATION_BYTES = 4;
    /** Of the components after the relation that a real 557 client confirms, without the letters of the name and the title. */
    private static final List<Integer> RECORDED_SIZES =
            List.of(23, 18, 14, 39, 7, 19, 6, 76, 14, 18, 18, 18, 18, 5, 32, 34, 19, 16, 4, 10, 17);

    private static SUserInfo.SUserInfoBuilder state() {
        return SUserInfo.builder()
                .objectId(0x10000001)
                .relation(0x40)
                .identity(SUserInfo.Identity.builder().name("").level(40).build())
                .baseStats(SUserInfo.BaseStats.builder().build())
                .points(SUserInfo.Points.builder().hp(150).maxHp(300).build())
                .progress(SUserInfo.Progress.builder().exp(77).build())
                .looks(SUserInfo.Looks.builder().build())
                .combatStats(SUserInfo.CombatStats.builder()
                        .elementDefence(SUserInfo.ElementDefence.builder().build())
                        .build())
                .place(SUserInfo.Place.builder().x(1).y(-2).z(3).build())
                .speeds(SUserInfo.Speeds.builder().run(120).build())
                .clan(SUserInfo.Clan.builder().build())
                .social(SUserInfo.Social.builder().reputation(-240).build());
    }

    @Test
    void userInfo_shouldHaveEveryComponentAtTheSizeAClientConfirms() {
        assertThat(sizes(written(state().build()))).isEqualTo(RECORDED_SIZES);
    }

    @Test
    void userInfo_shouldGrowByTheLettersOfTheNameAndTheTitle() {
        final SUserInfo bare = state().build();
        final ByteBuf named = written(bare.toBuilder()
                .identity(bare.identity().toBuilder().name("Alice").build())
                .clan(bare.clan().toBuilder().title("Hi").build())
                .build());

        assertThat(sizes(named).getFirst()).isEqualTo(23 + (2 * 5));
        assertThat(sizes(named).get(14)).isEqualTo(32 + (2 * 2));
    }

    @Test
    void userInfo_shouldTellItsSizeAndComponentsAsAClientConfirms() {
        final ByteBuf frame = written(state().build());

        assertThat(ByteBufUtil.hexDump(frame, 0, 5)).isEqualTo("3201000010");
        assertThat(frame.getIntLE(5)).isEqualTo(frame.readableBytes() - 10);
        assertThat(ByteBufUtil.hexDump(frame, 9, 6)).isEqualTo("1e00" + "fffffc00");
        assertThat(frame.getIntLE(HEAD_BYTES)).isEqualTo(0x40);
    }

    @Test
    void userInfo_shouldBeReadByTheClientSideRecordOfTheLibrary() {
        final ByteBuf frame = written(state().build());

        final var read = app.l2nx.protocol.game.p557.serverpackets.SUserInfo.read(frame.skipBytes(1));

        assertThat(read.objectId()).isEqualTo(0x10000001);
        assertThat(frame.isReadable()).isFalse();
    }

    @Test
    void combatStats_shouldTellAnAttackWithoutAnElement() {
        final ByteBuf frame = written(state().build());

        assertThat(component(frame, 13).getByte(2)).isEqualTo((byte) -2);
    }

    @Test
    void equipSlot_shouldNameItsSlotsInTheMask() {
        final SExUserInfoEquipSlot packet = SExUserInfoEquipSlot.builder()
                .objectId(5)
                .slots(List.of(
                        SExUserInfoEquipSlot.Slot.builder().slot(0).build(),
                        SExUserInfoEquipSlot.Slot.builder()
                                .slot(9)
                                .itemObjectId(6)
                                .itemId(7)
                                .augmentationOption1(8)
                                .augmentationOption2(9)
                                .build()))
                .build();

        assertThat(ByteBufUtil.hexDump(written(packet)))
                .isEqualTo("fe5901" + "05000000" + "3c00" + "8040000000000000"
                        + "1a00" + "00".repeat(24)
                        + "1a00" + "06000000" + "07000000" + "08000000" + "09000000" + "00".repeat(8));
    }

    @Test
    void equipSlot_shouldRefuseSlotsOutOfOrder() {
        final SExUserInfoEquipSlot.Slot slot =
                SExUserInfoEquipSlot.Slot.builder().slot(4).build();

        assertThatIllegalArgumentException().isThrownBy(() -> new SExUserInfoEquipSlot(5, List.of(slot, slot)));
    }

    @Test
    void cubic_shouldTellTheAgathionAndTheCubics() {
        assertThat(ByteBufUtil.hexDump(written(new SExUserInfoCubic(5, 6, List.of(7, 8)))))
                .isEqualTo("fe5a01" + "05000000" + "06000000" + "00000000" + "02000000" + "07000800");
    }

    @Test
    void abnormalVisualEffect_shouldTellTheTransformationAndTheEffects() {
        assertThat(ByteBufUtil.hexDump(written(new SExUserInfoAbnormalVisualEffect(5, 6, List.of(21)))))
                .isEqualTo("fe5b01" + "05000000" + "06000000" + "01000000" + "1500");
    }

    @Test
    void etcStatusUpdate_shouldPackTheSwitchesIntoOneByte() {
        final SEtcStatusUpdate packet = SEtcStatusUpdate.builder()
                .charges(1)
                .weightPenalty(2)
                .weaponPenalty(3)
                .armorPenalty(4)
                .deathPenalty(5)
                .souls(6)
                .chatBlocked(true)
                .charmOfCourage(true)
                .build();

        assertThat(ByteBufUtil.hexDump(written(packet)))
                .isEqualTo("f9" + "01" + "02000000" + "03040506" + "05" + "0000");
    }

    private static List<Integer> sizes(ByteBuf frame) {
        final List<Integer> sizes = new ArrayList<>();
        int at = HEAD_BYTES + RELATION_BYTES;
        while (at < frame.writerIndex()) {
            sizes.add(frame.getUnsignedShortLE(at));
            at += frame.getUnsignedShortLE(at);
        }
        assertThat(at).isEqualTo(frame.writerIndex());
        return sizes;
    }

    private static ByteBuf component(ByteBuf frame, int index) {
        final List<Integer> sizes = sizes(frame);
        final int start = HEAD_BYTES
                + RELATION_BYTES
                + sizes.subList(0, index).stream().mapToInt(Integer::intValue).sum();
        return frame.slice(start, sizes.get(index));
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
