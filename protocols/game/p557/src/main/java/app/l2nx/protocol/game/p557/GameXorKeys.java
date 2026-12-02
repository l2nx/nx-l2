/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557;

import java.security.SecureRandom;

/** The 16-byte rolling XOR key: the {@link #SENT_BYTES} bytes the key packet carries, then a tail both sides know. */
public final class GameXorKeys {
    public static final int SENT_BYTES = 8;

    private static final byte[] TAIL = {(byte) 0xC8, 0x27, (byte) 0x93, 0x01, (byte) 0xA1, 0x6C, 0x31, (byte) 0x97};
    private static final SecureRandom RANDOM = new SecureRandom();

    private GameXorKeys() {}

    public static byte[] random() {
        final byte[] sent = new byte[SENT_BYTES];
        RANDOM.nextBytes(sent);
        return fromSent(sent);
    }

    public static byte[] fromSent(byte[] sent) {
        if ((sent == null) || (sent.length != SENT_BYTES)) {
            throw new IllegalArgumentException("The key packet carries " + SENT_BYTES + " key bytes");
        }
        final byte[] key = new byte[SENT_BYTES + TAIL.length];
        System.arraycopy(sent, 0, key, 0, SENT_BYTES);
        System.arraycopy(TAIL, 0, key, SENT_BYTES, TAIL.length);
        return key;
    }
}
