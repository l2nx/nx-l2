/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.codec;

/** Malformed input from the peer: a short frame, an unterminated or over-long string, an unknown wire value. */
public final class PacketDecodeException extends RuntimeException {
    public PacketDecodeException(String message) {
        super(message);
    }

    public PacketDecodeException(String message, Throwable cause) {
        super(message, cause);
    }
}
