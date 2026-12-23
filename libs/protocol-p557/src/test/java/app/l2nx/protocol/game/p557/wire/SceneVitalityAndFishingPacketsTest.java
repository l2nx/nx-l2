/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class SceneVitalityAndFishingPacketsTest {
    private static final String ZERO = "00000000";

    @ParameterizedTest
    @MethodSource({"confirmedByAClient", "notConfirmedByAClient"})
    void write_shouldBeTheFrame(WirePacket packet, String expected) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> confirmedByAClient() {
        return Stream.of(
                argumentSet("gesture", new SSocialAction(7, 2), "27" + "07000000" + "02000000" + ZERO),
                argumentSet("sound", SPlaySound.of(0, "A"), "9e" + ZERO + "41000000" + ZERO.repeat(5)),
                argumentSet(
                        "recommendations",
                        new SExVoteSystemInfo(20, 3, 60, 50, 1),
                        "fecd00" + "14000000" + "03000000" + "3c000000" + "32000000" + "01000000"),
                argumentSet(
                        "screen line",
                        new SExShowScreenMessage(2, false, 5_000, false, -1, List.of("A")),
                        "fe3900" + "02000000" + "ffffffff" + "02000000" + ZERO.repeat(5) + "88130000" + ZERO
                                + "ffffffff" + "41000000"));
    }

    static Stream<Arguments> notConfirmedByAClient() {
        return Stream.of(
                argumentSet(
                        "gauge", new SSetupGauge(7, 1, 2, 3), "6b" + "07000000" + "01000000" + "02000000" + "03000000"),
                argumentSet("vitality", new SExVitalityPointInfo(300), "fea100" + "2c010000" + ZERO.repeat(3)),
                argumentSet("Nevit points", new SExNavitAdventPointInfo(300), "fee600" + "2c010000"),
                argumentSet("Nevit blessing", new SExNavitAdventEffect(180), "fee700" + "b4000000"),
                argumentSet("Nevit hunt", new SExNavitAdventTimeChange(true, 60), "fee800" + "01" + "3c000000"),
                argumentSet(
                        "earthquake",
                        new SEarthquake(1, 2, 3, 20, 90),
                        "d3" + "01000000" + "02000000" + "03000000" + "14000000" + "5a000000" + ZERO),
                argumentSet(
                        "camera",
                        new SSpecialCamera(1, 2, 3, 4, 5, 6, 7, 8, true, 9, 10),
                        "d6" + "01000000" + "02000000" + "03000000" + "04000000" + "05000000" + "06000000" + "07000000"
                                + "08000000" + "01000000" + "09000000" + "0a000000"),
                argumentSet(
                        "sound of an object",
                        new SPlaySound(1, "A", 7, 8, 9, 10),
                        "9e" + "01000000" + "41000000" + "01000000" + "07000000" + "08000000" + "09000000"
                                + "0a000000"),
                argumentSet(
                        "line with an effect",
                        new SExShowScreenMessage(8, true, 5_000, true, -1, List.of("A")),
                        "fe3900" + "02000000" + "ffffffff" + "08000000" + ZERO.repeat(4) + "01000000" + "88130000"
                                + "01000000" + "ffffffff" + "41000000"),
                argumentSet(
                        "radar",
                        new SRadarControl(2, 1, 7, 8, 9),
                        "f1" + "02000000" + "01000000" + "07000000" + "08000000" + "09000000"),
                argumentSet(
                        "line cast",
                        new SExFishingStart(7, 6, 1, 2, 3, true),
                        "fe1e00" + "07000000" + "06" + "01000000" + "02000000" + "03000000" + "01"),
                argumentSet("line reeled in", new SExFishingEnd(7, true), "fe1f00" + "07000000" + "01"),
                argumentSet(
                        "fish hooked",
                        new SExFishingStartCombat(7, 30, 500, true, 2, false),
                        "fe2700" + "07000000" + "1e000000" + "f4010000" + "01" + "02" + "00"),
                argumentSet(
                        "fish fought",
                        new SExFishingHpRegen(7, 30, 500, false, 1, 2, 6, true),
                        "fe2800" + "07000000" + "1e000000" + "f4010000" + "00" + "01" + "02" + "06000000" + "01"),
                argumentSet("sky", new SSsqInfo(0x102), "73" + "0201"),
                argumentSet(
                        "page of a quest",
                        new SExNpcQuestHtmlMessage(7, "A", 255),
                        "fe8e00" + "07000000" + "41000000" + "ff000000"),
                argumentSet("tutorial opened", new STutorialShowHtml("A"), "a6" + "01000000" + "41000000"),
                argumentSet("tutorial closed", STutorialCloseHtml.INSTANCE, "a9"));
    }
}
