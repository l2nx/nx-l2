/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.communityboard.view.BoardClosed;
import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.protocol.BoardParts;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ShowBoard;
import app.l2nx.highfive.network.protocol.p267.wire.SExNpcQuestHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialCloseHtml;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialShowHtml;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class HtmlMappers implements P267Table {
    private static final int PAGE_BYTES = 4_096;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(HtmlDialogShown.class, HtmlMappers::dialog).sizeHint(PAGE_BYTES),
                shared(
                                BoardShown.class,
                                event -> BoardParts.of(event).stream()
                                        .map(ShowBoard::part)
                                        .toList())
                        .sizeHint(PAGE_BYTES),
                shared(BoardClosed.class, _ -> ShowBoard.closed()),
                shared(TutorialClosed.class, _ -> STutorialCloseHtml.INSTANCE));
    }

    private static WirePacket dialog(HtmlDialogShown event) {
        return switch (event.scope()) {
            case NPC_HTML, NPC_ITEM_HTML ->
                SNpcHtmlMessage.builder()
                        .npcId(event.npcHandle())
                        .html(event.html())
                        .itemId(event.itemId())
                        .build();
            case NPC_QUEST_HTML ->
                SExNpcQuestHtmlMessage.builder()
                        .npcId(event.npcHandle())
                        .html(event.html())
                        .questId(event.questId())
                        .build();
            case TUTORIAL_HTML -> new STutorialShowHtml(event.html());
            case COMM_BOARD_HTML -> throw new IllegalArgumentException("The community board is no dialog");
        };
    }
}
