/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ActionPacketsTest {
    @ParameterizedTest
    @MethodSource({"confirmedByAClient", "notConfirmedByAClient"})
    void write_shouldBeTheFrame(WirePacket packet, String expected) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> confirmedByAClient() {
        return Stream.of(
                argumentSet("heading", new SExRotation(7, 8), "fec500" + "07000000" + "08000000"),
                argumentSet(
                        "turn begins",
                        new SStartRotation(7, 8, -1, 0),
                        "7a" + "07000000" + "08000000" + "ffffffff" + "00000000"),
                argumentSet(
                        "turn ends",
                        new SStopRotation(7, 8, 0),
                        "61" + "07000000" + "08000000" + "00000000" + "00000000"),
                argumentSet(
                        "actions",
                        new SExBasicActionList(List.of(0, 26)),
                        "fe6000" + "02000000" + "00000000" + "1a000000"));
    }

    static Stream<Arguments> notConfirmedByAClient() {
        return Stream.of(
                argumentSet(
                        "question",
                        new SConfirmDlg(
                                new SSystemMsg(1_842, List.of(new SystemMessageParam.LongNumber(5))), 30_000, 7),
                        "f3" + "32070000" + "01000000" + "06000000" + "0500000000000000" + "30750000" + "07000000"),
                argumentSet("answer", new CDlgAnswer(1_842, 1, 7), "c6" + "32070000" + "01000000" + "07000000"),
                argumentSet("the weapon is raised", new SAutoAttackStart(7), "25" + "07000000"),
                argumentSet("the weapon is lowered", new SAutoAttackStop(7), "26" + "07000000"),
                argumentSet(
                        "posture",
                        new SChangeWaitType(7, 1, 2, -3, 4),
                        "29" + "07000000" + "01000000" + "02000000" + "fdffffff" + "04000000"),
                argumentSet("seat", new SChairSit(7, 8), "ed" + "07000000" + "08000000"),
                argumentSet("couple", new SExAskCoupleAction(16, 7), "febf00" + "10000000" + "07000000"));
    }
}
