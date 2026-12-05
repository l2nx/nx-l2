/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.clientpackets;

import static app.l2nx.codec.test.GoldenBytes.hex;
import static app.l2nx.codec.test.GoldenBytes.pattern;
import static app.l2nx.codec.test.GoldenBytes.read;
import static app.l2nx.codec.test.WireHex.d;
import static app.l2nx.codec.test.WireHex.s;
import static app.l2nx.codec.test.WireHex.zeros;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.codec.PacketDecodeException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LoginPacketsTest {
    @Nested
    class ProtocolVersionCodec {
        private static final ProtocolVersion PACKET = ProtocolVersion.builder()
                .version(557)
                .unknown1(0)
                .playOk2(2)
                .aacBlock(pattern(ProtocolVersion.AAC_BLOCK_BYTES, 5))
                .build();

        @Test
        void decode_shouldReadOnlyTheVersion_whenTheBodyIsShorterThanTheStockForm() {
            assertThat(read(d(267) + zeros(256), ProtocolVersion::decode))
                    .isEqualTo(ProtocolVersion.builder()
                            .version(267)
                            .aacBlock(new byte[0])
                            .build());
        }

        @Test
        void constructor_shouldRefuseAnAacBlockOfAnotherLength() {
            final ProtocolVersion.ProtocolVersionBuilder packet =
                    PACKET.toBuilder().aacBlock(new byte[ProtocolVersion.AAC_BLOCK_BYTES - 1]);

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void constructor_shouldRefuseFieldsAfterTheVersion_whenTheAacBlockIsEmpty() {
            final ProtocolVersion.ProtocolVersionBuilder packet =
                    PACKET.toBuilder().aacBlock(new byte[0]);

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void toString_shouldPrintNeitherTheSessionKeyNorTheAacBlock() {
            assertThat(PACKET.toString()).isEqualTo("ProtocolVersion[version=557]");
        }
    }

    @Nested
    class AuthLoginCodec {
        private static final byte[] HWID = pattern(AuthLogin.HWID_BYTES, 3);
        private static final String KEYS = d(2) + d(1) + d(3) + d(4);
        private static final AuthLogin PACKET = AuthLogin.builder()
                .login("alice")
                .playOk2(2)
                .playOk1(1)
                .loginOk1(3)
                .loginOk2(4)
                .language(1)
                .extension(new byte[0])
                .hwid(HWID)
                .build();

        @Test
        void decode_shouldReadAnEmptyExtension_whenTheHwidFollowsTheLanguage() {
            final String body = s("alice") + KEYS + d(1) + hex(HWID);

            assertThat(read(body, AuthLogin::decode)).isEqualTo(PACKET);
        }

        @Test
        void decode_shouldFail_whenTheExtensionIsLongerThanAnyClientSends() {
            final String body = s("alice") + KEYS + d(1) + zeros(AuthLogin.MAX_EXTENSION + 1) + hex(HWID);

            assertThatThrownBy(() -> read(body, AuthLogin::decode)).isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void decode_shouldFail_whenTheHwidIsShort() {
            final String body = s("alice") + KEYS + d(1) + zeros(AuthLogin.HWID_BYTES - 1);

            assertThatThrownBy(() -> read(body, AuthLogin::decode)).isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void decode_shouldFail_whenTheLoginIsTooLong() {
            final String body = s("a".repeat(AuthLogin.MAX_LOGIN + 1)) + KEYS + d(1) + hex(HWID);

            assertThatThrownBy(() -> read(body, AuthLogin::decode)).isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void constructor_shouldRefuseAnExtensionLongerThanAnyClientSends() {
            final AuthLogin.AuthLoginBuilder packet =
                    PACKET.toBuilder().extension(new byte[AuthLogin.MAX_EXTENSION + 1]);

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void constructor_shouldRefuseAHwidOfAnotherLength() {
            final AuthLogin.AuthLoginBuilder packet = PACKET.toBuilder().hwid(new byte[16]);

            assertThatIllegalArgumentException().isThrownBy(packet::build);
        }

        @Test
        void toString_shouldPrintNeitherTheSessionKeyNorTheHwid() {
            assertThat(PACKET.toString()).isEqualTo("AuthLogin[login=alice, language=1]");
        }
    }

    @Nested
    class EnterWorldCodec {
        private static final EnterWorld PACKET = EnterWorld.builder()
                .tracert(pattern(EnterWorld.TRACERT_BYTES, 11))
                .unknown1(1)
                .unknown2(2)
                .unknown3(3)
                .unknown4(4)
                .unknown5(pattern(EnterWorld.UNKNOWN5_BYTES, 17))
                .unknown6(6)
                .build();

        @Test
        void decode_shouldFail_whenTheBodyIsShorterThanTheStockForm() {
            assertThatThrownBy(() -> read(zeros(103), EnterWorld::decode)).isInstanceOf(PacketDecodeException.class);
        }

        @Test
        void constructor_shouldRefuseBlocksOfAnotherLength() {
            final EnterWorld.EnterWorldBuilder tracert =
                    PACKET.toBuilder().tracert(new byte[EnterWorld.TRACERT_BYTES - 1]);
            final EnterWorld.EnterWorldBuilder unknown5 =
                    PACKET.toBuilder().unknown5(new byte[EnterWorld.UNKNOWN5_BYTES + 1]);

            assertThatIllegalArgumentException().isThrownBy(tracert::build);
            assertThatIllegalArgumentException().isThrownBy(unknown5::build);
        }

        @Test
        void toString_shouldPrintNoneOfTheClientValues() {
            assertThat(PACKET.toString()).isEqualTo("EnterWorld[]");
        }
    }
}
