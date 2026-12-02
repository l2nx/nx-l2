/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec.crypt;

import static app.l2nx.codec.test.GoldenBytes.bytes;
import static org.assertj.core.api.Assertions.assertThat;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GameFrameCipherTest {
    private static final byte[] KEY = bytes("0102030405060708c8279301a16c3197");
    private static final byte[] PAYLOAD = {9, 8, 7};

    @Nested
    class Server {
        @Test
        void encrypt_shouldLeaveFramesClear_whenNoKeyIsSet() {
            final GameFrameCipher cipher = GameFrameCipher.server();

            assertThat(encrypt(cipher, PAYLOAD)).containsExactly(PAYLOAD);
            assertThat(cipher.isEnabled()).isFalse();
        }

        @Test
        void encrypt_shouldSendTheKeyPacketClearAndEncryptEveryLaterFrame() {
            final GameFrameCipher cipher = GameFrameCipher.server();
            cipher.setKey(KEY);

            assertThat(encrypt(cipher, PAYLOAD)).as("key packet").containsExactly(PAYLOAD);
            assertThat(cipher.isEnabled()).isTrue();
            assertThat(encrypt(cipher, PAYLOAD)).containsExactly(reference(PAYLOAD));
        }

        @Test
        void setKey_shouldKeepTheXorOn_whenTheKeyIsSetAgain() {
            final GameFrameCipher cipher = GameFrameCipher.server();
            cipher.setKey(KEY);
            encrypt(cipher, PAYLOAD);

            cipher.setKey(KEY);

            assertThat(cipher.isEnabled()).isTrue();
            assertThat(encrypt(cipher, PAYLOAD)).containsExactly(reference(PAYLOAD));
        }

        @Test
        void decrypt_shouldPassClearFrames_whenTheKeyPacketIsNotSentYet() {
            final GameFrameCipher cipher = GameFrameCipher.server();
            cipher.setKey(KEY);

            assertThat(decrypt(cipher, PAYLOAD)).containsExactly(PAYLOAD);
        }

        @Test
        void decrypt_shouldUndoTheClientsXor_whenTheKeyPacketIsSent() {
            final GameFrameCipher cipher = GameFrameCipher.server();
            cipher.setKey(KEY);
            encrypt(cipher, PAYLOAD);

            assertThat(decrypt(cipher, reference(PAYLOAD))).containsExactly(PAYLOAD);
        }
    }

    @Nested
    class Client {
        @Test
        void encrypt_shouldEncryptFromTheFirstFrame_whenTheKeyArrived() {
            final GameFrameCipher cipher = GameFrameCipher.client();
            cipher.setKey(KEY);

            assertThat(encrypt(cipher, PAYLOAD)).containsExactly(reference(PAYLOAD));
            assertThat(cipher.isEnabled()).isTrue();
        }

        @Test
        void decrypt_shouldReadTheServersFirstEncryptedFrame() {
            final GameFrameCipher server = GameFrameCipher.server();
            server.setKey(KEY);
            encrypt(server, PAYLOAD);
            final GameFrameCipher client = GameFrameCipher.client();
            client.setKey(KEY);

            assertThat(decrypt(client, encrypt(server, PAYLOAD))).containsExactly(PAYLOAD);
        }

        @Test
        void decrypt_shouldKeepTheKeyInStep_whenTheServerSendsAnEmptyFrame() {
            final GameFrameCipher client = GameFrameCipher.client();
            client.setKey(KEY);

            assertThat(decrypt(client, new byte[0])).isEmpty();

            assertThat(decrypt(client, reference(PAYLOAD))).containsExactly(PAYLOAD);
        }

        @Test
        void encrypt_shouldPassFramesClear_whenNoKeyIsSet() {
            final GameFrameCipher cipher = GameFrameCipher.client();

            assertThat(encrypt(cipher, PAYLOAD)).containsExactly(PAYLOAD);
            assertThat(decrypt(cipher, PAYLOAD)).containsExactly(PAYLOAD);
        }
    }

    private static byte[] reference(byte[] payload) {
        final GameXorCipher xor = new GameXorCipher();
        xor.setKey(KEY);
        final ByteBuf buf = Unpooled.wrappedBuffer(payload.clone());
        try {
            xor.encrypt(buf, 0, payload.length);
            return ByteBufUtil.getBytes(buf);
        } finally {
            buf.release();
        }
    }

    private static byte[] encrypt(GameFrameCipher cipher, byte[] payload) {
        final ByteBuf buf = Unpooled.wrappedBuffer(payload.clone());
        try {
            assertThat(cipher.encryptedLength(payload.length)).isEqualTo(payload.length);
            cipher.encrypt(buf, 0, payload.length);
            return ByteBufUtil.getBytes(buf);
        } finally {
            buf.release();
        }
    }

    private static byte[] decrypt(GameFrameCipher cipher, byte[] frame) {
        final ByteBuf buf = Unpooled.wrappedBuffer(frame.clone());
        try {
            assertThat(cipher.decrypt(buf, 0, frame.length)).isTrue();
            return ByteBufUtil.getBytes(buf);
        } finally {
            buf.release();
        }
    }
}
