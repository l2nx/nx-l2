/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.channel;

public enum CloseReason {
    IDLE("idle"),
    TIMEOUT("timeout"),
    FLOOD("flood"),
    SLOW("slow"),
    OUTBOUND_LIMIT("outbound-limit"),
    /** An {@code IOException} of the socket, also wrapped by a decoder: the peer reset the connection. */
    RESET("reset"),
    /** The protocol turned the connection away before it started. */
    REFUSED("refused"),
    /** The launcher's server ping. */
    PROBE("probe"),
    /** Input the client got wrong: a bad frame, a failed decryption or checksum, a packet that fails to decode. */
    MALFORMED("malformed"),
    /** Any other exception: a server fault. */
    ERROR("error");

    private final String tag;

    CloseReason(String tag) {
        this.tag = tag;
    }

    public String tag() {
        return tag;
    }
}
