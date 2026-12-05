/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import static app.l2nx.codec.test.GoldenBytes.pattern;
import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.s;
import static app.l2nx.codec.test.WireHex.zeros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ClientInfoPacketsTest {
    @Nested
    class GameGuardReplyCodec {
        private static final GameGuardReply PACKET = new GameGuardReply(pattern(GameGuardReply.REPLY_BYTES, 21));

        @Test
        void constructor_shouldRefuseAReplyOfAnotherLength() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new GameGuardReply(new byte[GameGuardReply.REPLY_BYTES - 5]));
        }

        @Test
        void toString_shouldPrintNoneOfTheAntiCheatValues() {
            assertThat(PACKET.toString()).isEqualTo("GameGuardReply[]");
        }
    }

    @Nested
    class RequestHardWareInfoCodec {
        private static final RequestHardWareInfo PACKET = RequestHardWareInfo.builder()
                .macAddress("SYNTHETIC-ID-0001")
                .unknown1(pattern(RequestHardWareInfo.UNKNOWN1_BYTES, 31))
                .cpuName("Synthetic CPU 8-Core Model")
                .cpuCoreCount(8)
                .vgaName("Synthetic GPU 4000 Graphics")
                .vgaDriverVersion("10.2.3.4567")
                .build();

        @Test
        void decode_shouldReadAnEmptyTextAsNull() {
            final String fixedAfterMac = zeros((6 * 4) + RequestHardWareInfo.UNKNOWN1_BYTES);
            final String fixedAfterCpu = zeros(4 + 1 + (6 * 4) + 1 + (2 * 4) + 2);
            final String body = s("") + fixedAfterMac + s("") + fixedAfterCpu + s("") + s("");

            assertThat(read(body, RequestHardWareInfo::decode))
                    .isEqualTo(RequestHardWareInfo.builder()
                            .unknown1(new byte[RequestHardWareInfo.UNKNOWN1_BYTES])
                            .build());
        }

        @Test
        void decode_shouldRefuseATextOverItsCap() {
            final String body = s("a".repeat(RequestHardWareInfo.MAX_TEXT + 1));

            assertThatExceptionOfType(PacketDecodeException.class)
                    .isThrownBy(() -> read(body, RequestHardWareInfo::decode));
        }

        @Test
        void constructor_shouldRefuseAnEmptyText() {
            final RequestHardWareInfo.RequestHardWareInfoBuilder packet =
                    PACKET.toBuilder().cpuName("");

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void constructor_shouldRefuseAnUnknown1OfAnotherLength() {
            final RequestHardWareInfo.RequestHardWareInfoBuilder packet =
                    PACKET.toBuilder().unknown1(new byte[RequestHardWareInfo.UNKNOWN1_BYTES + 1]);

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void toString_shouldPrintNoneOfTheMachineValues() {
            assertThat(PACKET.toString()).isEqualTo("RequestHardWareInfo[]");
        }
    }
}
