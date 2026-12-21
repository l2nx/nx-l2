/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.codec;

import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.metrics.model.Direction;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;

/** Seals each frame in place, so the writer must be its only holder. */
public final class FrameEncoder extends ChannelOutboundHandlerAdapter {
    private final FrameCipher cipher;
    private final NetworkMetrics metrics;

    public FrameEncoder(FrameCipher cipher, NetworkMetrics metrics) {
        this.cipher = cipher;
        this.metrics = metrics;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (msg instanceof ByteBuf frame) {
            try {
                Frames.seal(frame, cipher);
            } catch (RuntimeException e) {
                frame.release();
                promise.setFailure(e);
                return;
            }
            metrics.bytes(Direction.OUT, frame.readableBytes());
        }
        ctx.write(msg, promise);
    }
}
