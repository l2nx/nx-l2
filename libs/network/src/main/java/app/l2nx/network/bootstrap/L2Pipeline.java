/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.bootstrap;

import app.l2nx.network.channel.PipelineNames;
import app.l2nx.network.channel.guard.ConnectionDeadlines;
import app.l2nx.network.channel.guard.IdlePolicy;
import app.l2nx.network.channel.guard.RateLimit;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.codec.CipherDecoder;
import app.l2nx.network.codec.FrameEncoder;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.protocol.codec.FrameCipher;
import app.l2nx.protocol.codec.Frames;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.codec.LengthFieldBasedFrameDecoder;
import java.nio.ByteOrder;

/**
 * The rate limit sits right behind the frame decoder, so every frame pays before any handler can drop it. Idle
 * detection must precede the cipher decoder, which drops empty keep-alive frames, so keep-alives count as reads.
 */
public final class L2Pipeline {
    private L2Pipeline() {}

    public static OutboundQueue install(
            ChannelPipeline pipeline, FrameCipher cipher, NetworkProperties properties, NetworkMetrics metrics) {
        pipeline.addLast(PipelineNames.FRAME_DECODER, frameDecoder((int)
                properties.maxFrame().toBytes()));
        pipeline.addLast(PipelineNames.RATE_LIMIT, new RateLimit(properties.rateLimit()));
        IdlePolicy.install(pipeline, properties);
        pipeline.addLast(PipelineNames.CIPHER_DECODER, new CipherDecoder(cipher));
        final OutboundQueue outbound = new OutboundQueue(cipher, properties, metrics);
        pipeline.addLast(PipelineNames.OUTBOUND, outbound);
        pipeline.addLast(
                PipelineNames.DEADLINES,
                new ConnectionDeadlines(properties.handshakeTimeout(), properties.authTimeout()));
        return outbound;
    }

    public static void installCodec(
            ChannelPipeline pipeline, FrameCipher cipher, int maxFrame, NetworkMetrics metrics) {
        pipeline.addLast(PipelineNames.FRAME_DECODER, frameDecoder(maxFrame));
        pipeline.addLast(PipelineNames.CIPHER_DECODER, new CipherDecoder(cipher));
        pipeline.addLast(PipelineNames.FRAME_ENCODER, new FrameEncoder(cipher, metrics));
    }

    /** Hands out retained slices of the cumulation, which the cipher decrypts in place. */
    public static LengthFieldBasedFrameDecoder frameDecoder(int maxFrame) {
        return new LengthFieldBasedFrameDecoder(
                ByteOrder.LITTLE_ENDIAN, maxFrame, 0, Frames.HEADER, -Frames.HEADER, Frames.HEADER, true);
    }
}
