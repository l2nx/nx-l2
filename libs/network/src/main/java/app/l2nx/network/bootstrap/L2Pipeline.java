/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.network.bootstrap;

import app.l2nx.network.channel.OutboundQueue;
import app.l2nx.network.channel.PipelineNames;
import app.l2nx.network.channel.guard.ConnectionDeadlines;
import app.l2nx.network.channel.guard.IdlePolicy;
import app.l2nx.network.channel.guard.RateLimit;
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
 * detection must precede the cipher decoder, which drops empty keep-alive frames, so keep-alives count as reads;
 * the outbound queue must sit above the frame encoder, so every queued packet is framed and encrypted.
 */
public final class L2Pipeline {
    private L2Pipeline() {}

    public static OutboundQueue install(
            ChannelPipeline pipeline, FrameCipher cipher, NetworkProperties properties, NetworkMetrics metrics) {
        pipeline.addLast(PipelineNames.FRAME_DECODER, frameDecoder((int)
                properties.maxFrame().toBytes()));
        pipeline.addLast(PipelineNames.RATE_LIMIT, new RateLimit(properties.rateLimit()));
        IdlePolicy.install(pipeline, properties);
        installCipher(pipeline, cipher, metrics);
        final OutboundQueue outbound = new OutboundQueue(properties, metrics);
        pipeline.addLast(PipelineNames.OUTBOUND, outbound);
        pipeline.addLast(
                PipelineNames.DEADLINES,
                new ConnectionDeadlines(properties.handshakeTimeout(), properties.authTimeout()));
        return outbound;
    }

    public static void installCodec(
            ChannelPipeline pipeline, FrameCipher cipher, int maxFrame, NetworkMetrics metrics) {
        pipeline.addLast(PipelineNames.FRAME_DECODER, frameDecoder(maxFrame));
        installCipher(pipeline, cipher, metrics);
    }

    private static void installCipher(ChannelPipeline pipeline, FrameCipher cipher, NetworkMetrics metrics) {
        pipeline.addLast(PipelineNames.CIPHER_DECODER, new CipherDecoder(cipher));
        pipeline.addLast(PipelineNames.FRAME_ENCODER, new FrameEncoder(cipher, metrics));
    }

    /** Hands out retained slices of the cumulation, which the cipher decrypts in place. */
    public static LengthFieldBasedFrameDecoder frameDecoder(int maxFrame) {
        return new LengthFieldBasedFrameDecoder(
                ByteOrder.LITTLE_ENDIAN, maxFrame, 0, Frames.HEADER, -Frames.HEADER, Frames.HEADER, true);
    }
}
