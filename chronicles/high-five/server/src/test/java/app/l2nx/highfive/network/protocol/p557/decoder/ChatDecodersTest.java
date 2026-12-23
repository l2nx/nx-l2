/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.admin.command.UseAdminCommand;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class ChatDecodersTest {
    /** {@code //heal 5} in the chat, byte by byte. */
    @Test
    void adminCommand_shouldGiveTheLineBehindTheSlashes() {
        final ByteBuf frame = Unpooled.wrappedBuffer(
                HexFormat.ofDelimiter(" ").parseHex("68 00 65 00 61 00 6c 00 20 00 35 00 00 00"));

        assertThat(ChatDecoders.adminCommand(frame, null)).isEqualTo(new UseAdminCommand("heal 5"));
    }
}
