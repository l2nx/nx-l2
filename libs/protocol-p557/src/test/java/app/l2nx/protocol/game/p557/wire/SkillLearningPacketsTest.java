/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** The layouts are those of the reference server. */
class SkillLearningPacketsTest {
    private static final SExAcquirableSkillListByClass.Offer OFFER = SExAcquirableSkillListByClass.Offer.builder()
            .skillId(370)
            .level(2)
            .characterLevel(5)
            .points(1500)
            .condition(4)
            .build();

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void serverPackets_shouldHaveTheLayoutOfTheClient(WirePacket packet, String expected) {
        assertThat(ByteBufUtil.hexDump(written(packet))).isEqualTo(expected);
    }

    static Stream<Arguments> serverPackets_shouldHaveTheLayoutOfTheClient() {
        final String offer = "72010000" + "0200" + "0200" + "05" + "dc05000000000000" + "04";
        return Stream.of(
                arguments(
                        new SExAcquirableSkillListByClass(2, false, List.of(OFFER)),
                        "fe" + "fd00" + "0200" + "0100" + offer),
                arguments(
                        new SExAcquirableSkillListByClass(3, true, List.of(OFFER)),
                        "fe" + "fd00" + "0300" + "0100" + offer + "0000"),
                arguments(
                        SAcquireSkillInfo.builder()
                                .skillId(370)
                                .level(2)
                                .points(1500)
                                .kind(2)
                                .items(List.of(new SAcquireSkillInfo.Item(8, 3)))
                                .build(),
                        "91" + "72010000" + "02000000" + "dc05000000000000" + "02000000" + "01000000" + "63000000"
                                + "08000000" + "0300000000000000" + "32000000"),
                arguments(new SAcquireSkillDone(), "94"),
                arguments(
                        new SExPledgeSkillList(
                                List.of(new SExPledgeSkillList.Skill(370, 2, 0)),
                                List.of(new SExPledgeSkillList.SubunitSkill(
                                        100, new SExPledgeSkillList.Skill(611, 1, 0)))),
                        "fe" + "3a00" + "01000000" + "01000000" + "72010000" + "0200" + "0000" + "64000000" + "63020000"
                                + "0100" + "0000"),
                arguments(
                        SExStorageMaxCount.builder()
                                .bag(1)
                                .warehouse(2)
                                .clanWarehouse(3)
                                .sellStore(4)
                                .buyStore(5)
                                .dwarvenRecipes(6)
                                .commonRecipes(7)
                                .bagFromSkills(8)
                                .questItems(9)
                                .build(),
                        "fe" + "2f00" + "01000000" + "02000000" + "03000000" + "04000000" + "05000000" + "06000000"
                                + "07000000" + "08000000" + "09000000" + "28000000" + "28000000" + "64000000"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void clientPackets_shouldBeReadAsTheyAreWritten(
            WirePacket packet, String expected, Function<ByteBuf, WirePacket> decoder) {
        final ByteBuf frame = written(packet);

        assertThat(ByteBufUtil.hexDump(frame)).isEqualTo(expected);
        assertThat(decoder.apply(frame.skipBytes(1))).isEqualTo(packet);
    }

    static Stream<Arguments> clientPackets_shouldBeReadAsTheyAreWritten() {
        final Function<ByteBuf, WirePacket> ask = CAcquireSkillInfo::decode;
        final Function<ByteBuf, WirePacket> learn = CReqAcquireSkill::decode;
        final CReqAcquireSkill clanSkill =
                CReqAcquireSkill.builder().skillId(370).level(2).kind(2).build();
        return Stream.of(
                arguments(new CAcquireSkillInfo(370, 2, 1), "73" + "72010000" + "02000000" + "01000000", ask),
                arguments(clanSkill, "7c" + "72010000" + "0200" + "0000" + "02000000", learn),
                arguments(
                        clanSkill.toBuilder()
                                .kind(CReqAcquireSkill.SQUAD_KIND)
                                .subunit(100)
                                .build(),
                        "7c" + "72010000" + "0200" + "0000" + "03000000" + "64000000",
                        learn));
    }

    private static ByteBuf written(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return out;
    }
}
