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

/** Not confirmed by a client: no capture has these frames, and the layouts come from servers of protocols near 557. */
class ShopPacketsTest {
    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void write_shouldBeTheFrame(WirePacket packet, String expected) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet(
                        "buy",
                        new CBuyList(9, List.of(new CBuyList.Row(57, 3))),
                        "40" + "09000000" + "01000000" + "39000000" + "0300000000000000"),
                argumentSet(
                        "sell",
                        new CSellList(9, List.of(new CSellList.Row(7, 57, 3))),
                        "37" + "09000000" + "01000000" + "07000000" + "39000000" + "0300000000000000"),
                argumentSet(
                        "take back",
                        new CExRefundReq(9, List.of(1, 0)),
                        "d07500" + "09000000" + "02000000" + "01000000" + "00000000"));
    }
}
