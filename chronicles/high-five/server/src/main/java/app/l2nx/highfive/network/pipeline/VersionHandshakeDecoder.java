/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.network.pipeline;

import app.l2nx.engine.core.session.SessionState;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.GameProtocolAdapter;
import app.l2nx.highfive.network.protocol.GameProtocolRegistry;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.logging.RateLimitedLog;
import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.ReferenceCountUtil;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class VersionHandshakeDecoder extends ChannelInboundHandlerAdapter {
    private static final int PROTOCOL_VERSION = 0x0E;
    // Clients probe a server with this version and close at once; it is not worth a log line.
    private static final int PING_VERSION = -2;
    private static final RateLimitedLog RATE = RateLimitedLog.everyTenSeconds();

    private final GameProtocolRegistry registry;
    private final Supplier<byte[]> keys;
    private boolean refused;

    public VersionHandshakeDecoder(GameProtocolRegistry registry, Supplier<byte[]> keys) {
        this.registry = registry;
        this.keys = keys;
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        if (refused) {
            ReferenceCountUtil.release(msg);
            return;
        }
        if (!(msg instanceof ByteBuf frame)) {
            ctx.fireChannelRead(msg);
            return;
        }
        final GameConnection connection = GameConnection.of(ctx.channel());

        final int version;
        try {
            if (!frame.isReadable() || (frame.readUnsignedByte() != PROTOCOL_VERSION)) {
                refused = true;
                Connections.metrics(ctx.channel()).decodeError(SessionState.CONNECTED.name());
                Connections.close(ctx.channel(), CloseReason.REFUSED);
                return;
            }
            if (frame.readableBytes() < 4) {
                if (RATE.tryAcquire("short-version")) {
                    log.info(
                            "Refused a version frame of {} bytes from {}",
                            frame.readableBytes() + 1,
                            ctx.channel().remoteAddress());
                }
                refuse(ctx, connection);
                return;
            }
            version = frame.readIntLE();
        } finally {
            frame.release();
        }

        if (version == PING_VERSION) {
            refused = true;
            Connections.close(ctx.channel(), CloseReason.PROBE);
            return;
        }

        final Optional<GameProtocolAdapter> adapter = registry.find(version);
        if (adapter.isEmpty()) {
            if (RATE.tryAcquire("unknown-version")) {
                log.info(
                        "Refused protocol version {} from {}",
                        version,
                        ctx.channel().remoteAddress());
            }
            refuse(ctx, connection);
            return;
        }

        connection.accept(adapter.get(), version);
        final byte[] key = keys.get();
        connection.cipher().setKey(key);
        connection.outbound().send(adapter.get().keyFrame(ctx.alloc(), key));
        ctx.pipeline().remove(this);
    }

    private void refuse(ChannelHandlerContext ctx, GameConnection connection) {
        refused = true;
        Connections.closing(ctx.channel(), CloseReason.REFUSED);
        connection.outbound().sendAndClose(P557Adapter.refusalFrame(ctx.alloc()));
    }
}
