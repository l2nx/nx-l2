/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.wire;

import static app.l2nx.protocol.codec.test.GoldenBytes.read;
import static app.l2nx.protocol.codec.test.GoldenBytes.written;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The bytes were captured from the legacy packets these records replace. */
class DialogPacketsTest {
    private static final String HTML = "<html><body>Hi</body></html>";
    private static final String HTML_BYTES =
            "3c00680074006d006c003e003c0062006f00640079003e00480069003c002f0062006f00640079003e003c002f00680074006d00"
                    + "6c003e000000";
    private static final int NPC = 0x10000001;
    private static final String NPC_BYTES = "01000010";

    @Test
    void npcHtmlMessage_shouldKeepTheLegacyBytes() {
        final SNpcHtmlMessage packet = new SNpcHtmlMessage(NPC, HTML, 57);

        assertThat(written(packet::write)).isEqualTo("19" + NPC_BYTES + HTML_BYTES + "39000000");
        assertThat(read(NPC_BYTES + HTML_BYTES + "39000000", SNpcHtmlMessage::read))
                .isEqualTo(packet);
    }

    @Test
    void npcQuestHtmlMessage_shouldKeepTheLegacyBytes() {
        final SExNpcQuestHtmlMessage packet = new SExNpcQuestHtmlMessage(NPC, HTML, 255);

        assertThat(written(packet::write)).isEqualTo("fe8d00" + NPC_BYTES + HTML_BYTES + "ff000000");
        assertThat(read(NPC_BYTES + HTML_BYTES + "ff000000", SExNpcQuestHtmlMessage::read))
                .isEqualTo(packet);
    }

    @Test
    void tutorialShowHtml_shouldKeepTheLegacyBytes() {
        final STutorialShowHtml packet = new STutorialShowHtml(HTML);

        assertThat(written(packet::write)).isEqualTo("a6" + HTML_BYTES);
        assertThat(read(HTML_BYTES, STutorialShowHtml::read)).isEqualTo(packet);
    }

    @Test
    void tutorialCloseHtml_shouldBeTheOpcodeOnly() {
        assertThat(written(STutorialCloseHtml.INSTANCE::write)).isEqualTo("a9");
        assertThat(read("", STutorialCloseHtml::read)).isSameAs(STutorialCloseHtml.INSTANCE);
    }

    @Test
    void ssqInfo_shouldKeepTheLegacyBytes() {
        assertThat(written(new SSsqInfo(0x102)::write)).isEqualTo("730201");
        assertThat(read("0201", SSsqInfo::read)).isEqualTo(new SSsqInfo(0x102));
    }
}
