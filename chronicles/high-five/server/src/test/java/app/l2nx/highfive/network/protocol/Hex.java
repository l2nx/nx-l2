/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import java.util.List;
import java.util.stream.Collectors;

/** Frames as a test writes them down. */
public final class Hex {
    private Hex() {}

    /** Without the length, several behind one another with a bar between them; releases the frames. */
    public static String of(List<ByteBuf> frames) {
        return frames.stream().map(Hex::of).collect(Collectors.joining("|"));
    }

    private static String of(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER);
        } finally {
            frame.release();
        }
    }
}
