/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.wire.SExNpcQuestHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.SSsqInfo;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialCloseHtml;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialShowHtml;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import app.l2nx.highfive.sevensigns.SevenSignsSky;
import app.l2nx.highfive.sevensigns.view.SevenSignsSkyShown;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.codec.test.GoldenBytes;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class HtmlMappersTest {
    private static final String HTML = "<html><body>Hi</body></html>";
    private static final int NPC = 0x10000001;

    @Nested
    class HtmlDialogShownMapping {
        private final HtmlDialogShownMapper mapper = new HtmlDialogShownMapper();

        @ParameterizedTest
        @MethodSource("dialogs")
        void map_shouldBeThePacketOfTheWindow(HtmlDialog dialog, WirePacket expected) {
            assertThat(mapper.map(dialog.shown())).isEqualTo(expected);
        }

        static Stream<Arguments> dialogs() {
            return Stream.of(
                    argumentSet("NPC", new HtmlDialog(NPC, HTML), new SNpcHtmlMessage(NPC, HTML, 0)),
                    argumentSet("item", HtmlDialog.ofItem(57, HTML), new SNpcHtmlMessage(0, HTML, 57)),
                    argumentSet("quest", quest(), new SExNpcQuestHtmlMessage(NPC, HTML, 255)),
                    argumentSet("tutorial", HtmlDialog.tutorial(HTML), new STutorialShowHtml(HTML)));
        }

        private static HtmlDialog quest() {
            final HtmlDialog dialog = HtmlDialog.ofQuest(NPC, 255);
            dialog.setHtml(HTML);
            return dialog;
        }

        @Test
        void serialize_shouldWriteAServerSideRecordThroughTheAdapterTable() {
            final ByteBuf frame = new P267Mappers(List.of(mapper))
                    .serialize(new HtmlDialog(NPC, HTML).shown(), null, UnpooledByteBufAllocator.DEFAULT)
                    .getFirst();
            try {
                assertThat(GoldenBytes.hex(
                                ByteBufUtil.getBytes(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER)))
                        .isEqualTo(GoldenBytes.written(new SNpcHtmlMessage(NPC, HTML, 0)::write));
            } finally {
                frame.release();
            }
        }
    }

    @Test
    void map_shouldCloseTheTutorialWindow() {
        assertThat(Rows.packet(new HtmlMappers().rows(), TutorialClosed.INSTANCE))
                .isSameAs(STutorialCloseHtml.INSTANCE);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"NORMAL, 256", "DUSK, 257", "DAWN, 258"})
    void map_shouldColourTheSky(SevenSignsSky sky, int expected) {
        assertThat(Rows.packet(new SevenSignsMappers().rows(), new SevenSignsSkyShown(sky)))
                .isEqualTo(new SSsqInfo(expected));
    }
}
