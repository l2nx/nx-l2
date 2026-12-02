/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec.crypt;

import app.l2nx.codec.FrameCipher;
import io.netty.buffer.ByteBuf;

/**
 * The rolling XOR of a game connection. On the server the first frame encoded after {@link #setKey} is the key packet:
 * it passes in clear and switches the XOR on for both directions. The client switches it on at {@code setKey}.
 */
public final class GameFrameCipher implements FrameCipher {
    private final GameXorCipher xor = new GameXorCipher();
    private final boolean clientSide;
    private boolean keyed;
    private boolean enabled;

    private GameFrameCipher(boolean clientSide) {
        this.clientSide = clientSide;
    }

    public static GameFrameCipher server() {
        return new GameFrameCipher(false);
    }

    /**
     * Enabled as soon as keyed, so key it only when the key packet says the client encrypts; an unkeyed cipher passes
     * everything in clear.
     */
    public static GameFrameCipher client() {
        return new GameFrameCipher(true);
    }

    public void setKey(byte[] key) {
        xor.setKey(key);
        keyed = true;
        if (clientSide) {
            enabled = true;
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public int encryptedLength(int payloadLength) {
        return payloadLength;
    }

    @Override
    public void encrypt(ByteBuf buf, int index, int payloadLength) {
        if (!keyed) {
            return;
        }
        if (!enabled) {
            enabled = true;
            return;
        }
        xor.encrypt(buf, index, payloadLength);
    }

    @Override
    public boolean decrypt(ByteBuf buf, int index, int length) {
        if (enabled) {
            xor.decrypt(buf, index, length);
        }
        return true;
    }
}
