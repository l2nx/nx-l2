/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.block.view.BlockedShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.wire.WirePacket;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import org.junit.jupiter.api.Test;

class BlockMappersTest {
    @Test
    void window_shouldHaveAnEmptyMemoBehindEachName() {
        final ByteBuf out = Unpooled.buffer();
        ((WirePacket) Rows.packet(new BlockMappers().rows(), new BlockedShown(List.of("A", "B")))).write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo("d5" + "02000000" + "41000000" + "0000" + "42000000" + "0000");
    }
}
