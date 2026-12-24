/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.mail.view.MailBox;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.GameConnection;
import app.l2nx.highfive.network.protocol.OpcodeTable.Route;
import app.l2nx.highfive.network.protocol.OpcodeTable.RouteKind;
import app.l2nx.highfive.network.protocol.mail.MailNumbers;
import app.l2nx.highfive.network.protocol.p267.P267Adapter;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Mappers;
import app.l2nx.highfive.network.protocol.p557.P557Adapter;
import app.l2nx.highfive.network.protocol.p557.mapper.P557Mappers;
import app.l2nx.network.channel.Connections;
import app.l2nx.network.config.NetworkProperties;
import app.l2nx.network.test.TestChannels;
import app.l2nx.protocol.codec.PacketDecodeException;
import app.l2nx.protocol.codec.crypt.GameFrameCipher;
import com.sun.management.ThreadMXBean;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.io.ByteArrayOutputStream;
import java.lang.management.ManagementFactory;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.EdgeCasesMode;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.lifecycle.AfterContainer;
import net.jqwik.api.lifecycle.BeforeContainer;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

class InboundRoutesPropertyTest {
    private static final List<GameProtocolAdapter> ADAPTERS =
            List.of(new P267Adapter(new P267Mappers(List.of())), new P557Adapter(new P557Mappers(List.of())));
    private static final int MAX_ITEMS = 250;

    private static final List<Integer> ELEMENT_SIZES = List.of(4, 8, 12, 16, 20, 21, 24, 28, 32, 40);

    private static final long ALLOCATION_PER_BYTE = 32;
    private static final long ALLOCATION_BASE = 64 * 1024;
    private static final ThreadMXBean THREADS = (ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static final List<InboundRoute> ROUTES = ADAPTERS.stream()
            .flatMap(adapter -> adapter.inboundRoutes().stream()
                    .filter(route -> route.kind() != RouteKind.IGNORE)
                    .map(route -> new InboundRoute(adapter, route)))
            .toList();

    private static int previousMaxItems;

    private record InboundRoute(GameProtocolAdapter adapter, Route route) {
        @Override
        public String toString() {
            return "%s 0x%02x:%x %s".formatted(adapter.id(), route.opcode(), route.exOpcode(), route.kind());
        }
    }

    // An unread configuration leaves the limit 0, and the readers bounded by it then read no element.
    @BeforeContainer
    static void allowLists() {
        previousMaxItems = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = MAX_ITEMS;
    }

    @AfterContainer
    static void restoreTheLimit() {
        PlayerConfig.MAX_ITEM_IN_PACKET = previousMaxItems;
    }

    @Example
    void adapters_shouldAllBeCovered() {
        final var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AssignableTypeFilter(GameProtocolAdapter.class));
        final Set<String> expected = scanner.findCandidateComponents("app.l2nx.highfive.network.protocol").stream()
                .map(candidate -> candidate.getBeanClassName())
                .filter(name -> !name.endsWith("StubAdapter"))
                .collect(Collectors.toSet());

        assertThat(ADAPTERS.stream().map(adapter -> adapter.getClass().getName()))
                .containsExactlyInAnyOrderElementsOf(expected);
    }

    // Fixed seed: a run that reaches the list readers only by luck proves little.
    // little.
    @Property(tries = 1_000, seed = "334", edgeCases = EdgeCasesMode.NONE)
    void decode_shouldGiveAnInputOrADecodeError_whateverTheBody(@ForAll("bodies") byte[] body) {
        final EmbeddedChannel channel = TestChannels.embedded();
        try {
            final GameConnection connection = connection(channel);
            for (InboundRoute route : ROUTES) {
                // The first decode of a class also pays for loading it.
                final long allocated = Math.min(decode(route, body, connection), decode(route, body, connection));

                assertThat(allocated)
                        .as("bytes allocated by %s for a body of %d", route, body.length)
                        .isLessThan(ALLOCATION_BASE + (ALLOCATION_PER_BYTE * body.length));
            }
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    private static long decode(InboundRoute route, byte[] body, GameConnection connection) {
        final ByteBuf frame = frame(route.route(), body);
        final long before = THREADS.getCurrentThreadAllocatedBytes();
        try {
            final Object input = route.adapter().lookup(frame).decoder().decode(frame, connection);
            // One of several that share an opcode may have nothing to do.
            if ((route.route().kind() == RouteKind.COMMAND) && (input != OpcodeTable.IGNORED)) {
                assertThat(input)
                        .as("input of %s", route)
                        .isInstanceOf(route.route().command());
            } else {
                assertThat(input).as("input of %s", route).isNotNull();
            }
        } catch (PacketDecodeException refused) {
        } catch (RuntimeException e) {
            throw new AssertionError("%s threw %s".formatted(route, e), e);
        }
        final long allocated = THREADS.getCurrentThreadAllocatedBytes() - before;
        assertThat(frame.refCnt()).as("references of the frame after %s", route).isEqualTo(1);
        frame.release();
        return allocated;
    }

    private static ByteBuf frame(Route route, byte[] body) {
        final ByteBuf frame = Unpooled.buffer().writeByte(route.opcode());
        if (route.exOpcode() != Route.NO_EX_OPCODE) {
            frame.writeShortLE(route.exOpcode());
        }
        return frame.writeBytes(body);
    }

    private static GameConnection connection(EmbeddedChannel channel) {
        // A decoder sends nothing, so the connection needs no outbound queue.
        final GameConnection connection = new GameConnection(
                channel, GameFrameCipher.server(), null, Connections.metrics(channel), NetworkProperties.defaults());
        connection.bind(null, new GameClient(connection));
        // Without a mail shown before, every mail number is unknown, so no body gets a mail id out of the table.
        MailNumbers.of(connection)
                .show(
                        MailBox.RECEIVED,
                        Stream.generate(UUID::randomUUID).limit(8).toList());
        return connection;
    }

    @Provide
    Arbitrary<byte[]> bodies() {
        final Arbitrary<byte[]> fields = field().list().ofMaxSize(12).map(InboundRoutesPropertyTest::join);
        final Arbitrary<byte[]> list = Combinators.combine(
                        number(4).list().ofMaxSize(3).map(InboundRoutesPropertyTest::join),
                        Arbitraries.integers().between(1, 3),
                        Arbitraries.of(ELEMENT_SIZES),
                        Arbitraries.bytes().array(byte[].class).ofSize(3 * Collections.max(ELEMENT_SIZES)))
                .as((prefix, count, size, bytes) ->
                        join(List.of(prefix, littleEndian(count, 4), Arrays.copyOf(bytes, count * size))));
        final Arbitrary<byte[]> shapeless =
                Arbitraries.bytes().array(byte[].class).ofMaxSize(300);
        return Arbitraries.oneOf(fields, list, list, shapeless);
    }

    private static Arbitrary<byte[]> field() {
        return Arbitraries.oneOf(
                number(1),
                number(2),
                number(4),
                number(8),
                Arbitraries.strings().ofMaxLength(8).map(text -> string(text, true)),
                Arbitraries.strings().ofMaxLength(8).map(text -> string(text, false)));
    }

    private static Arbitrary<byte[]> number(int size) {
        final Arbitrary<Long> values = Arbitraries.oneOf(
                Arbitraries.longs().between(0, 8),
                Arbitraries.of(
                        -1L,
                        -128L,
                        127L,
                        (long) Short.MIN_VALUE,
                        (long) Integer.MIN_VALUE,
                        (long) Integer.MAX_VALUE,
                        Long.MIN_VALUE,
                        Long.MAX_VALUE,
                        MAX_ITEMS - 1L,
                        (long) MAX_ITEMS,
                        MAX_ITEMS + 1L),
                Arbitraries.longs());
        return values.map(value -> littleEndian(value, size));
    }

    private static byte[] littleEndian(long value, int size) {
        return Arrays.copyOf(
                ByteBuffer.allocate(Long.BYTES)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .putLong(value)
                        .array(),
                size);
    }

    private static byte[] string(String text, boolean terminated) {
        final byte[] units = text.getBytes(StandardCharsets.UTF_16LE);
        return terminated ? Arrays.copyOf(units, units.length + 2) : units;
    }

    private static byte[] join(List<byte[]> parts) {
        final ByteArrayOutputStream joined = new ByteArrayOutputStream();
        parts.forEach(joined::writeBytes);
        return joined.toByteArray();
    }
}
