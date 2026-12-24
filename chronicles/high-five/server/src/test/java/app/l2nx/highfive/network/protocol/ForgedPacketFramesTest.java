/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.admin.view.PacketForged;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Frames;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Frames;
import org.junit.jupiter.api.Test;

class ForgedPacketFramesTest {
    private static PacketForged forged(String protocol) {
        return new PacketForged(protocol, new byte[] {(byte) 0xFE, 1, 2});
    }

    @Test
    void forged_shouldReachOnlyTheClientsItIsMeantFor_asItIs() {
        assertThat(P267Frames.of(forged("p267"))).isEqualTo("fe0102");
        assertThat(P267Frames.of(forged("p557"))).isEmpty();
        assertThat(P557Frames.of(forged("p557"))).isEqualTo("fe0102");
        assertThat(P557Frames.of(forged("p267"))).isEmpty();
    }
}
