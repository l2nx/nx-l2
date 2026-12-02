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
        @Test
        void decode_shouldReadTheVersionAndIgnoreTheTail() {
            assertThat(read(d(557) + zeros(268), ProtocolVersion::decode)).isEqualTo(new ProtocolVersion(557));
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
                .hwid(HWID)
                .build();

        @Test
        void decode_shouldTakeTheLastBytesAsTheHwid_whenAClientExtensionPrecedesIt() {
            final String body = s("alice") + KEYS + d(1) + hex(pattern(12, 90)) + hex(HWID);

            assertThat(read(body, AuthLogin::decode)).isEqualTo(PACKET);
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
        @Test
        void decode_shouldIgnoreTheBody() {
            assertThat(read(zeros(104), EnterWorld::decode)).isSameAs(EnterWorld.INSTANCE);
        }
    }
}
