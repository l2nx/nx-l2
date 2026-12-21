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
import io.netty.buffer.ByteBufAllocator;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;

/**
 * A broadcast hands every session a {@link Frames#share} of one buffer, so a shared frame is copied before encryption;
 * the last holder encrypts in place.
 */
public final class FrameEncoder extends ChannelOutboundHandlerAdapter {
    private final FrameCipher cipher;
    private final NetworkMetrics metrics;

    public FrameEncoder(FrameCipher cipher, NetworkMetrics metrics) {
        this.cipher = cipher;
        this.metrics = metrics;
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
        if (!(msg instanceof ByteBuf frame)) {
            ctx.write(msg, promise);
            return;
        }

        final ByteBuf finished;
        try {
            finished = finish(ctx.alloc(), frame);
        } catch (RuntimeException e) {
            promise.setFailure(e);
            return;
        }
        metrics.bytes(Direction.OUT, finished.readableBytes());
        ctx.write(finished, promise);
    }

    /** Takes ownership of {@code frame}: it is released on every path except when it is returned. */
    ByteBuf finish(ByteBufAllocator alloc, ByteBuf frame) {
        ByteBuf target = null;
        try {
            final int length = Frames.sealedLength(frame, cipher);
            if (Frames.isShared(frame)
                    || frame.isReadOnly()
                    || (frame.maxWritableBytes() < (length - frame.readableBytes()))) {
                target = alloc.buffer(length);
                target.writeBytes(frame, frame.readerIndex(), frame.readableBytes());
            } else {
                target = frame;
            }

            Frames.seal(target, cipher);
            if (target != frame) {
                frame.release();
            }
            return target;
        } catch (RuntimeException e) {
            if ((target != null) && (target != frame)) {
                target.release();
            }
            frame.release();
            throw e;
        }
    }
}
