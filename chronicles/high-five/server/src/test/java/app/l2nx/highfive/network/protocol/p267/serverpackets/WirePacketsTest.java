/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.serverpackets;

import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.network.codec.PacketWriter;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate;
import app.l2nx.protocol.game.p267.serverpackets.SStatusUpdate.Attribute;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class WirePacketsTest {
    private static final int ID = 5;

    @Nested
    class StatusUpdatePacket {
        @Test
        void writeImpl_shouldEqualTheWireRecord() {
            final StatusUpdate legacy = new StatusUpdate(ID);
            legacy.addAttribute(StatusUpdate.MAX_HP, 1000);
            legacy.addAttribute(StatusUpdate.CUR_HP, 750);
            final SStatusUpdate wire = SStatusUpdate.builder()
                    .objectId(ID)
                    .attributes(List.of(
                            Attribute.builder()
                                    .id(StatusUpdate.MAX_HP)
                                    .value(1000)
                                    .build(),
                            Attribute.builder()
                                    .id(StatusUpdate.CUR_HP)
                                    .value(750)
                                    .build()))
                    .build();

            assertThat(hex(legacy)).isEqualTo(written(wire::write));
        }

        @Test
        void writeImpl_shouldEqualTheWireRecord_whenThereAreNoAttributes() {
            final SStatusUpdate wire =
                    SStatusUpdate.builder().objectId(ID).attributes(List.of()).build();

            assertThat(hex(new StatusUpdate(ID))).isEqualTo(written(wire::write));
        }
    }

    private static String hex(ServerPacket packet) {
        return written(out -> {
            try {
                packet.writeImpl(null, new PacketWriter(out));
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }
}
