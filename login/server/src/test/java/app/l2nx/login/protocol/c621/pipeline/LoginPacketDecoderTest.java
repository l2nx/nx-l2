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
package app.l2nx.login.protocol.c621.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.login.network.LoginClient;
import app.l2nx.login.protocol.c621.LoginRoutes;
import app.l2nx.login.protocol.c621.handler.AuthGameGuardHandler;
import app.l2nx.login.protocol.c621.handler.RequestAuthLoginHandler;
import app.l2nx.login.protocol.c621.handler.RequestServerListHandler;
import app.l2nx.login.protocol.c621.handler.RequestServerLoginHandler;
import app.l2nx.login.protocol.c621.model.ConnectionState;
import app.l2nx.login.protocol.c621.model.LoginRoute;
import app.l2nx.network.channel.CloseReason;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.TailExceptionHandler;
import app.l2nx.network.metrics.model.DropReason;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.login.c621.clientpackets.LoginClientOpcode;
import io.micrometer.core.instrument.Counter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class LoginPacketDecoderTest {
    private static final int AUTH_GAME_GUARD = 0x07;
    private static final int REQUEST_SERVER_LIST = 0x05;

    private final LoginClient client = mock(LoginClient.class);
    private final LoginRoutes routes = new LoginRoutes(
            mock(AuthGameGuardHandler.class),
            mock(RequestAuthLoginHandler.class),
            mock(RequestServerLoginHandler.class),
            mock(RequestServerListHandler.class));
    private final EmbeddedChannel channel = TestChannels.embedded(new LoginPacketDecoder(routes));

    LoginPacketDecoderTest() {
        channel.attr(LoginClient.KEY).set(client);
        when(client.getConnectionState()).thenReturn(ConnectionState.CONNECTED);
    }

    @AfterEach
    void tearDown() {
        channel.finishAndReleaseAll();
    }

    @Nested
    class ChannelRead {
        @Test
        void channelRead_shouldReleaseTheFrameBeforeHandingThePacketToTheLane() {
            final ByteBuf frame = payload(AUTH_GAME_GUARD, 20);
            final AtomicInteger refCntOnLane = new AtomicInteger(-1);
            doAnswer(invocation -> {
                        refCntOnLane.set(frame.refCnt());
                        return null;
                    })
                    .when(client)
                    .execute(any(Runnable.class));

            channel.writeInbound(frame);

            verify(client).execute(any(Runnable.class));
            assertThat(refCntOnLane).hasValue(0);
        }

        @Test
        void channelRead_shouldCloseWithErrorThroughTheTail_notCountAsADecodeError_whenTheHandOffToTheLaneThrows() {
            channel.pipeline().addLast(TailExceptionHandler.INSTANCE);
            final ByteBuf frame = payload(AUTH_GAME_GUARD, 20);
            doThrow(new IllegalStateException("lane")).when(client).execute(any(Runnable.class));

            channel.writeInbound(frame);

            assertThat(frame.refCnt()).isZero();
            assertThat(channel.isOpen()).isFalse();
            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.ERROR);
            assertThat(TestChannels.registry(channel)
                            .find("l2nx.network.decode.errors")
                            .counter())
                    .isNull();
        }

        @Test
        void channelRead_shouldCloseWithErrorThroughTheTail_notCountAsADecodeError_whenTheDecoderHasABug() {
            final LoginRoutes buggy = mock(LoginRoutes.class);
            when(buggy.route(LoginClientOpcode.AUTH_GAME_GUARD))
                    .thenReturn(LoginRoute.builder()
                            .opcode(LoginClientOpcode.AUTH_GAME_GUARD)
                            .decoder(body -> {
                                throw new NullPointerException("bug");
                            })
                            .accepted(Set.of(ConnectionState.CONNECTED))
                            .build());
            final EmbeddedChannel buggyChannel =
                    TestChannels.embedded(new LoginPacketDecoder(buggy), TailExceptionHandler.INSTANCE);
            buggyChannel.attr(LoginClient.KEY).set(client);
            final ByteBuf frame = payload(AUTH_GAME_GUARD, 20);
            try {
                buggyChannel.writeInbound(frame);

                assertThat(frame.refCnt()).isZero();
                assertThat(Connections.closeReason(buggyChannel)).isEqualTo(CloseReason.ERROR);
                assertThat(TestChannels.registry(buggyChannel)
                                .find("l2nx.network.decode.errors")
                                .counter())
                        .isNull();
            } finally {
                buggyChannel.finishAndReleaseAll();
            }
        }

        @Test
        void channelRead_shouldReleaseTheFrameOnce_whenTheOpcodeIsUnknown() {
            final ByteBuf frame = payload(0x55, 0);

            channel.writeInbound(frame);

            assertThat(frame.refCnt()).isZero();
            verify(client, never()).execute(any(Runnable.class));
        }

        @Test
        void channelRead_shouldHandThePacketToTheLane_whateverTheState() {
            final ByteBuf frame = payload(REQUEST_SERVER_LIST, 8);

            channel.writeInbound(frame);

            assertThat(frame.refCnt()).isZero();
            assertThat(dropped()).isZero();
            verify(client).execute(any(Runnable.class));
        }

        @Test
        void channelRead_shouldReleaseTheFrameOnce_whenTheDecodeFails() {
            final ByteBuf frame = payload(AUTH_GAME_GUARD, 1);

            channel.writeInbound(frame);

            assertThat(frame.refCnt()).isZero();
            assertThat(channel.isOpen()).isFalse();
            verify(client, never()).execute(any(Runnable.class));
        }
    }

    @Nested
    class UnknownOpcodes {
        @Test
        void channelRead_shouldCloseAsMalformed_whenMoreThanFiveUnknownOpcodesArriveWithinAMinute() {
            for (int i = 0; i < 5; i++) {
                channel.writeInbound(payload(0x55, 0));
            }
            assertThat(channel.isOpen()).isTrue();

            channel.writeInbound(payload(0x55, 0));

            assertThat(Connections.closeReason(channel)).isEqualTo(CloseReason.MALFORMED);
        }

        @Test
        void channelRead_shouldNotCountIgnoredOpcodesTowardsTheUnknownOpcodeLimit() {
            when(client.getConnectionState()).thenReturn(ConnectionState.AUTHED_LOGIN);

            for (int i = 0; i < 6; i++) {
                channel.writeInbound(payload(0x0E, 4));
            }

            assertThat(channel.isOpen()).isTrue();
        }
    }

    @Nested
    class IgnoredOpcodes {
        @ParameterizedTest(name = "opcode {0}")
        @ValueSource(ints = {0x0E, 0x0F})
        void channelRead_shouldCountAsIgnored_whenThePiAgreementOpcodeArrivesAuthed(int opcode) {
            when(client.getConnectionState()).thenReturn(ConnectionState.AUTHED_LOGIN);
            final ByteBuf frame = payload(opcode, 4);

            channel.writeInbound(frame);

            assertThat(frame.refCnt()).isZero();
            assertThat(channel.isOpen()).isTrue();
            assertThat(dropped()).isEqualTo(1.0);
            assertThat(TestChannels.registry(channel)
                            .get("l2nx.network.dropped")
                            .tag("reason", DropReason.IGNORED.tag())
                            .counter()
                            .count())
                    .isEqualTo(1.0);
            verify(client, never()).execute(any(Runnable.class));
        }

        @ParameterizedTest
        @EnumSource(
                value = ConnectionState.class,
                names = {"CONNECTED", "AUTHED_GG"})
        void channelRead_shouldCountAsIgnored_whenThePiAgreementOpcodeArrivesBeforeLogin(ConnectionState state) {
            when(client.getConnectionState()).thenReturn(state);

            channel.writeInbound(payload(0x0E, 0));

            assertThat(TestChannels.registry(channel)
                            .get("l2nx.network.dropped")
                            .tag("reason", DropReason.IGNORED.tag())
                            .counter()
                            .count())
                    .isEqualTo(1.0);
            verify(client, never()).execute(any(Runnable.class));
        }
    }

    private double dropped() {
        return TestChannels.registry(channel).find("l2nx.network.dropped").counters().stream()
                .mapToDouble(Counter::count)
                .sum();
    }

    private static ByteBuf payload(int opcode, int body) {
        return Unpooled.buffer().writeByte(opcode).writeZero(body);
    }
}
