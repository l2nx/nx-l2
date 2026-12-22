/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.quest.command.AbandonQuest;
import app.l2nx.protocol.codec.PacketDecodeException;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class QuestDecodersTest {
    @Test
    void abort_shouldReadTheQuest() {
        assertThat(QuestDecoders.abort(Unpooled.wrappedBuffer(new byte[] {2, 1, 0, 0}), null))
                .isEqualTo(new AbandonQuest(258));
    }

    @Test
    void abort_shouldRefuseABodyCutShort() {
        assertThatThrownBy(() -> QuestDecoders.abort(Unpooled.wrappedBuffer(new byte[] {2, 1}), null))
                .isInstanceOf(PacketDecodeException.class);
    }
}
