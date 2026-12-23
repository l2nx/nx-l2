/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.admin.view.ZoneBordersShown;
import app.l2nx.highfive.admin.view.ZoneBordersShown.Edge;
import app.l2nx.highfive.network.GameClient;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AdminMappersTest {
    private static final int HEIGHT = -3500;
    private static final int LARGEST_FRAME = 65_535;

    @Nested
    class ZoneBorders {
        /** As many as lie over each other in the datapack at most. */
        @Test
        void map_shouldSplitTheLinesOverTheFrames_whenOneCannotHoldThem() {
            final List<Edge> edges = IntStream.range(0, 44 * 44)
                    .mapToObj(number -> new Edge(number, 1, 2, 3))
                    .toList();

            final List<Drawing> actual = drawings(edges);

            assertThat(lines(actual))
                    .containsExactlyInAnyOrderElementsOf(edges.stream()
                            .map(edge -> new Line(edge.fromX(), 1, HEIGHT, 2, 3, HEIGHT))
                            .toList());
            assertThat(actual).allSatisfy(drawing -> assertThat(drawing.bytes()).isLessThanOrEqualTo(LARGEST_FRAME));
        }

        @Test
        void map_shouldReplaceEveryDrawing_whenThereIsNoEdge() {
            final List<Drawing> actual = drawings(List.of());

            assertThat(actual)
                    .extracting(Drawing::name)
                    .containsExactlyElementsOf(drawings(List.of(new Edge(0, 1, 2, 3))).stream()
                            .map(Drawing::name)
                            .toList());
            assertThat(actual)
                    .allSatisfy(drawing -> assertThat(drawing.unseen()).isEqualTo(1));
            assertThat(lines(actual)).isEmpty();
        }
    }

    private static List<Line> lines(List<Drawing> drawings) {
        return drawings.stream().flatMap(drawing -> drawing.lines().stream()).toList();
    }

    private static List<Drawing> drawings(List<Edge> edges) {
        return new P267Mappers(List.of(), List.of(new AdminMappers()))
                        .serialize(
                                new ZoneBordersShown(10, 20, HEIGHT, edges),
                                mock(GameClient.class),
                                UnpooledByteBufAllocator.DEFAULT)
                        .stream()
                        .map(AdminMappersTest::read)
                        .toList();
    }

    private static Drawing read(ByteBuf frame) {
        final int bytes = frame.readableBytes();
        // The length and the opcode.
        frame.skipBytes(5);
        final String name = readString(frame);
        frame.skipBytes(5 * Integer.BYTES);
        final int count = frame.readIntLE();
        final List<Line> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            assertThat(frame.readByte()).as("a line").isEqualTo((byte) 2);
            readString(frame);
            final int colour = frame.readIntLE() + frame.readIntLE() + frame.readIntLE();
            frame.skipBytes(Integer.BYTES);
            final Line line = new Line(
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE(),
                    frame.readIntLE());
            if (colour != 0) {
                lines.add(line);
            }
        }
        assertThat(frame.isReadable()).as("bytes left").isFalse();
        frame.release();
        return new Drawing(name, bytes, count - lines.size(), lines);
    }

    private static String readString(ByteBuf frame) {
        final StringBuilder text = new StringBuilder();
        for (char next = (char) frame.readShortLE(); next != 0; next = (char) frame.readShortLE()) {
            text.append(next);
        }
        return text.toString();
    }

    private record Line(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {}

    /** @param unseen the lines far below the ground */
    private record Drawing(String name, int bytes, int unseen, List<Line> lines) {}
}
