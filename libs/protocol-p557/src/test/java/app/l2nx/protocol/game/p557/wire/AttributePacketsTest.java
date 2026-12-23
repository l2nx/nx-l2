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

/** No real client confirms any of these. */
class AttributePacketsTest {
    @Test
    void window_shouldNameThePriceOfEachItem() {
        assertThat(hex(new SExShowBaseAttributeCancelWindow(
                        List.of(new SExShowBaseAttributeCancelWindow.Row(7, 50_000)))))
                .isEqualTo("fe7500" + "01000000" + "07000000" + "50c3000000000000");
    }

    @Test
    void result_shouldNameTheItemAndTheAttribute() {
        assertThat(hex(new SExBaseAttributeCancelResult(7, 5)))
                .isEqualTo("fe7600" + "01000000" + "07000000" + "05000000");
    }

    private static String hex(WirePacket packet) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);
        return ByteBufUtil.hexDump(out);
    }
}
