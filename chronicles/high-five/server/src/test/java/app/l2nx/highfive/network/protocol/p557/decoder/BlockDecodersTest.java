/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.block.BlockAction;
import app.l2nx.highfive.block.command.UseBlockList;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.HexFormat;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class BlockDecodersTest {
    @ParameterizedTest
    @CsvSource({
        "0000000042006f0062000000, BLOCK, Bob",
        "0100000042006f0062000000, UNBLOCK, Bob",
        "02000000, SHOW,",
        "03000000, REFUSE_ALL,",
        "04000000, ACCEPT_ALL,",
        "05000000,,"
    })
    void block_shouldReadTheAction_andANameOnlyWhereThereIsOne(String body, BlockAction action, String name) {
        assertThat(BlockDecoders.block(body(body), null)).isEqualTo(new UseBlockList(action, name));
    }

    private static ByteBuf body(String hex) {
        return Unpooled.wrappedBuffer(HexFormat.of().parseHex(hex));
    }
}
