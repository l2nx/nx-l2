/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.serverpackets.SNpcHtmlMessage;
import app.l2nx.protocol.game.p557.wire.SExNpcQuestHtmlMessage;
import app.l2nx.protocol.game.p557.wire.STutorialShowHtml;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class HtmlMappersTest {
    private static final String HTML = "<html><body>Hi</body></html>";
    private static final int NPC = 0x10000001;

    @ParameterizedTest
    @MethodSource("dialogs")
    void dialog_shouldBeThePacketOfItsWindow(HtmlDialog dialog, Object packet) {
        assertThat(Rows.packet(new HtmlMappers().rows(), dialog.shown())).isEqualTo(packet);
    }

    static Stream<Arguments> dialogs() {
        final HtmlDialog quest = HtmlDialog.ofQuest(NPC, 255);
        quest.setHtml(HTML);
        return Stream.of(
                argumentSet(
                        "NPC",
                        new HtmlDialog(NPC, HTML),
                        SNpcHtmlMessage.builder().npcObjectId(NPC).html(HTML).build()),
                argumentSet(
                        "item",
                        HtmlDialog.ofItem(57, HTML),
                        SNpcHtmlMessage.builder().html(HTML).itemId(57).build()),
                argumentSet("quest", quest, new SExNpcQuestHtmlMessage(NPC, HTML, 255)),
                argumentSet("tutorial", HtmlDialog.tutorial(HTML), new STutorialShowHtml(HTML)));
    }
}
