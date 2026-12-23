/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.LoopSettings;
import app.l2nx.engine.core.loop.PassPhase;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.LegacyPacket;
import app.l2nx.highfive.network.protocol.StubAdapter;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.channel.outbound.OutboundQueue;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.metrics.NetworkMetrics;
import app.l2nx.network.test.RecordingExecutor;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.concurrent.EventExecutor;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class GameClientAdapterTest {
    private final RecordingExecutor executor = new RecordingExecutor();
    private EmbeddedChannel channel;
    private GameConnection connection;
    private GameClientAdapter port;

    @BeforeEach
    void setUp() {
        channel = TestChannels.embedded();
        final NetworkMetrics metrics = Connections.metrics(channel);
        final GameFrameCipher cipher = GameFrameCipher.server();
        final OutboundQueue outbound = new OutboundQueue(cipher, NetworkProperties.defaults(), metrics);
        channel.pipeline().addLast(executor, outbound);
        connection = new GameConnection(channel, cipher, outbound, metrics, NetworkProperties.defaults());
        connection.accept(new StubAdapter("stub", 273), 273);
        port = new GameClientAdapter(connection);
    }

    @AfterEach
    void tearDown() {
        executor.runAll();
        channel.finishAndReleaseAll();
    }

    @Nested
    class EmitToMany {
        private final StubAdapter shared = spy(new StubAdapter("stub", 273));
        private final List<EmbeddedChannel> channels = new ArrayList<>();

        @AfterEach
        void closeChannels() {
            channels.forEach(EmbeddedChannel::finishAndReleaseAll);
        }

        private ClientPort viewer(StubAdapter adapter) {
            return viewer(adapter, null);
        }

        /** @param eventLoop {@code null} for the channel's own */
        private ClientPort viewer(StubAdapter adapter, EventExecutor eventLoop) {
            final EmbeddedChannel viewer = TestChannels.embedded();
            channels.add(viewer);
            final NetworkMetrics metrics = Connections.metrics(viewer);
            final GameFrameCipher cipher = GameFrameCipher.server();
            final OutboundQueue outbound = new OutboundQueue(cipher, NetworkProperties.defaults(), metrics);
            viewer.pipeline().addLast(eventLoop, outbound);
            final GameConnection connection =
                    new GameConnection(viewer, cipher, outbound, metrics, NetworkProperties.defaults());
            connection.accept(adapter, 273);
            return new GameClientAdapter(connection);
        }

        /** All on the event loop of the adapter test: only then are they one group. */
        private ClientPort group(int size) {
            final ClientPort[] ports = new ClientPort[size];
            for (int i = 0; i < size; i++) {
                ports[i] = viewer(shared, executor);
            }
            return new GameClientGroup(ports);
        }

        private List<String> received() {
            executor.runAll();
            return channels.stream()
                    .map(viewer -> {
                        viewer.runPendingTasks();
                        final ByteBuf frame = viewer.readOutbound();
                        try {
                            return ByteBufUtil.hexDump(frame);
                        } finally {
                            frame.release();
                        }
                    })
                    .toList();
        }

        @Test
        void emit_shouldSerializeOncePerProtocol_andReachEveryViewer() {
            viewer(new StubAdapter("sole", 273)).emit(new StubAdapter.Shown(1));
            final String expected = received().getFirst();
            channels.removeFirst().finishAndReleaseAll();
            final StubAdapter other = spy(new StubAdapter("other", 273));
            final List<ClientPort> viewers = List.of(viewer(shared), viewer(other), viewer(shared), viewer(other));

            Audience.emit(new StubAdapter.Shown(1), viewers::forEach);

            assertThat(received()).hasSize(4).containsOnly(expected);
            verify(shared).serialize(any(), any(), any());
            verify(other).serialize(any(), any(), any());
        }

        @Test
        void emit_shouldSerializeOncePerLanguage_whenTheProtocolTellsTheViewersApartByIt() {
            when(shared.frameVariant(any(), any())).thenReturn("ru", "en", "ru", "en", "ru");
            final List<ClientPort> viewers =
                    Stream.generate(() -> viewer(shared)).limit(5).toList();

            Audience.emit(new StubAdapter.Shown(1), viewers::forEach);

            assertThat(received()).hasSize(5);
            verify(shared, times(2)).serialize(any(), any(), any());
        }

        @Test
        void emit_shouldCountNothing_whenTheClientGetsNoFrame() {
            doReturn(List.of()).when(shared).serialize(any(), any(), any());

            viewer(shared).emit(new StubAdapter.Shown(1));

            assertThat(TestChannels.registry(channels.getFirst())
                            .find("l2nx.network.view.events")
                            .counter())
                    .isNull();
        }

        /** Of all viewers together: each has a registry of its own. */
        private double count(String meter) {
            return channels.stream()
                    .map(viewer -> TestChannels.registry(viewer)
                            .find(meter)
                            .tag("type", StubAdapter.Shown.class.getName())
                            .counter())
                    .filter(Objects::nonNull)
                    .mapToDouble(Counter::count)
                    .sum();
        }

        @Test
        void emit_shouldReachEveryMember_whenThePortIsAGroup() {
            final ClientPort group = group(3);

            inPass(() -> Audience.emit(new StubAdapter.Shown(1), send -> send.accept(group)));

            assertThat(count("l2nx.network.view.events")).as("written").isEqualTo(1);
            assertThat(count("l2nx.network.view.deliveries")).as("sent to").isEqualTo(3);
            final List<String> actual = received();
            assertThat(actual).hasSize(3);
            assertThat(Set.copyOf(actual)).as("the same frame").hasSize(1);
            verify(shared).serialize(any(), any(), any());
        }

        /** The event loop reads who gets a frame after the world loop has gone on. */
        @Test
        void emit_shouldReachWhoWasInTheGroupThen_whenItChangesInTheSamePass() {
            final ClientPort[] ports = {viewer(shared, executor), viewer(shared, executor), viewer(shared, executor)};
            final ClientPort late = viewer(shared, executor);
            final GameClientGroup group = new GameClientGroup(ports);

            inPass(() -> {
                Audience.emit(new StubAdapter.Shown(1), send -> send.accept(group));
                group.remove(0);
                group.add(late);
                Audience.emit(new StubAdapter.Shown(2), send -> send.accept(group));
            });
            executor.runAll();

            final List<Integer> actual =
                    channels.stream().map(this::bytesSentTo).toList();
            final int one = actual.getFirst();
            assertThat(one).isPositive();
            assertThat(actual).containsExactly(one, 2 * one, 2 * one, one);
        }

        private int bytesSentTo(EmbeddedChannel viewer) {
            viewer.runPendingTasks();
            int bytes = 0;
            for (ByteBuf out = viewer.readOutbound(); out != null; out = viewer.readOutbound()) {
                bytes += out.readableBytes();
                out.release();
            }
            return bytes;
        }

        @Test
        void emit_shouldReachEveryMember_whenNoPassIsRunning() {
            final ClientPort group = group(2);

            Audience.emit(new StubAdapter.Shown(1), send -> send.accept(group));

            assertThat(received()).hasSize(2);
        }

        @Test
        void emit_shouldSerializeForEachMember_whenTheProtocolSaysTheBytesDiffer() {
            when(shared.frameVariant(any(), any())).thenReturn(null);
            final ClientPort group = group(2);

            inPass(() -> Audience.emit(new StubAdapter.Shown(1), send -> send.accept(group)));

            assertThat(received()).hasSize(2);
            verify(shared, times(2)).serialize(any(), any(), any());
        }

        @Test
        void legacy_shouldReachEveryMember_whenThePacketIsShared() {
            final ByteBuf frame =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 1).writeByte(0x77);
            // Nothing for the first: its client is on its way out.
            doReturn(null, frame).when(shared).serializeLegacy(any(), any(), any());
            final ClientPort group = group(2);

            inPass(() -> group.legacy(new LegacyPacket() {}));

            assertThat(received()).hasSize(2).allSatisfy(hex -> assertThat(hex).endsWith("77"));
            assertThat(frame.refCnt()).isZero();
        }

        @Test
        void emit_shouldSerializeForEachViewer_whenTheProtocolSaysTheBytesDiffer() {
            when(shared.frameVariant(any(), any())).thenReturn(null);
            final List<ClientPort> viewers = List.of(viewer(shared), viewer(shared));

            Audience.emit(new StubAdapter.Shown(1), viewers::forEach);

            assertThat(received()).hasSize(2);
            verify(shared, times(2)).serialize(any(), any(), any());
        }

        @Test
        void emit_shouldAskAgain_whenTheFirstViewerGetsNothing() {
            final ByteBuf frame =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 1).writeByte(0x77);
            doReturn(List.of(), List.of(frame)).when(shared).serialize(any(), any(), any());
            final ClientPort first = viewer(shared);
            channels.clear();
            final List<ClientPort> viewers = List.of(first, viewer(shared));

            Audience.emit(new StubAdapter.Shown(1), viewers::forEach);

            assertThat(received()).singleElement().asString().endsWith("77");
        }

        @Test
        void emit_shouldReleaseTheSharedFrame_whenTheWalkFails() {
            final ByteBuf frame =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 1).writeByte(0x77);
            doReturn(List.of(frame)).when(shared).serialize(any(), any(), any());
            final ClientPort viewer = viewer(shared);

            assertThatThrownBy(() -> Audience.emit(new StubAdapter.Shown(1), send -> {
                        send.accept(viewer);
                        throw new IllegalStateException("walk failed");
                    }))
                    .hasMessage("walk failed");
            received();

            assertThat(frame.refCnt()).isZero();
        }

        @Test
        void emit_shouldReleaseTheSharedFrame_whenEveryViewerHasGotIt() {
            final ByteBuf frame =
                    Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 1).writeByte(0x77);
            doReturn(List.of(frame)).when(shared).serialize(any(), any(), any());
            final List<ClientPort> viewers = List.of(viewer(shared), viewer(shared));

            Audience.emit(new StubAdapter.Shown(1), viewers::forEach);
            received();

            assertThat(frame.refCnt()).isZero();
        }
    }

    @Nested
    class SeveralFrames {
        private final StubAdapter adapter = spy(new StubAdapter("several", 273));

        @BeforeEach
        void twoFrames() {
            doAnswer(_ -> List.of(frame(0x01), frame(0x02))).when(adapter).serialize(any(), any(), any());
            connection.accept(adapter, 273);
        }

        private static ByteBuf frame(int opcode) {
            return Frames.allocate(UnpooledByteBufAllocator.DEFAULT, 1).writeByte(opcode);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("emissions")
        void emission_shouldSendEveryFrameInOrder(String name, boolean closes, Consumer<ClientPort> emission) {
            emission.accept(port);
            executor.runAll();

            final ByteBuf sent = channel.readOutbound();
            try {
                assertThat(ByteBufUtil.hexDump(sent)).isEqualTo("030001" + "030002");
                assertThat(channel.isOpen()).isEqualTo(!closes);
            } finally {
                sent.release();
            }
        }

        static Stream<Arguments> emissions() {
            final StubAdapter.Shown event = new StubAdapter.Shown(1);
            return Stream.of(
                    Arguments.of("to one", false, (Consumer<ClientPort>) port -> port.emit(event)),
                    Arguments.of("to many", false, (Consumer<ClientPort>)
                            port -> Audience.emit(event, send -> send.accept(port))),
                    Arguments.of("before the close", true, (Consumer<ClientPort>) port -> port.emitAndClose(event)));
        }
    }

    @Nested
    class Emit {
        @Test
        void emit_shouldWakeTheEventLoopInTheFlush_whenCalledInALivePass() {
            final Loop loop = loop();
            final List<Integer> wakeUpsBeforeFlush = new ArrayList<>();
            loop.addHook(PassPhase.FLUSH, (l, now) -> wakeUpsBeforeFlush.add(executor.immediate()));
            loop.offer(l -> port.emit(new StubAdapter.Shown(1)));

            loop.runPass(loop.getPassTime());

            assertThat(wakeUpsBeforeFlush).containsExactly(0);
            assertThat(executor.immediate()).isEqualTo(1);
        }

        @Test
        void emit_shouldWakeTheEventLoopAtOnce_whenCalledOffAnyLoop() {
            port.emit(new StubAdapter.Shown(1));

            assertThat(executor.immediate()).isEqualTo(1);
        }
    }

    private static void inPass(Runnable body) {
        final Loop loop = loop();
        loop.offer(l -> body.run());
        loop.runPass(loop.getPassTime());
    }

    private static Loop loop() {
        return new Loop(
                "world",
                new ManualGameClock(Instant.parse("2026-11-08T12:00:00Z"), ZoneOffset.UTC),
                1L,
                LoopSettings.unhurried(),
                new SimpleMeterRegistry());
    }
}
