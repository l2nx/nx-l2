/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.integration.client;

import io.netty.buffer.ByteBuf;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * The last packets that told a client where its own character is, for a test that ends with the two at odds. Written on
 * the event loop, read from any thread.
 */
final class OwnPackets {
    private static final int KEPT = 8;
    private static final int NUMBERS = 9;
    private static final int USER_INFO = 0x32;
    /** A refusal says why. */
    private static final int SYSTEM_MESSAGE = 0x62;

    /** Each begins with the id of whom it is about, but for the two that always go to the client's own. */
    private static final Map<Integer, String> NAMES = Map.of(
            0x22,
            "Teleport",
            0x2F,
            "MoveToLocation",
            USER_INFO,
            "UserInfo",
            SYSTEM_MESSAGE,
            "SystemMessage",
            0x33,
            "Attack",
            0x47,
            "StopMove",
            0x48,
            "MagicSkillUse",
            0x72,
            "MoveToPawn",
            0x79,
            "ValidateLocation");

    private final Deque<String> last = new ArrayDeque<>();

    /** @param body without the opcode; its reader index stays */
    void received(int objectId, int opcode, ByteBuf body) {
        final String name = NAMES.get(opcode);
        final boolean always = (opcode == USER_INFO) || (opcode == SYSTEM_MESSAGE);
        if ((name == null) || (!always && (body.getIntLE(body.readerIndex()) != objectId))) {
            return;
        }
        final StringBuilder packet =
                new StringBuilder().append(Instant.now()).append(' ').append(name);
        final int end = Math.min(body.writerIndex(), body.readerIndex() + (NUMBERS * Integer.BYTES));
        for (int at = body.readerIndex(); (at + Integer.BYTES) <= end; at += Integer.BYTES) {
            packet.append(' ').append(body.getIntLE(at));
        }
        synchronized (last) {
            if (last.size() == KEPT) {
                last.removeFirst();
            }
            last.addLast(packet.toString());
        }
    }

    @Override
    public String toString() {
        synchronized (last) {
            return last.toString();
        }
    }
}
