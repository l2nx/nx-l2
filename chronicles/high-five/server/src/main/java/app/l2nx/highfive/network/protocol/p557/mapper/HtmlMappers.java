/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.communityboard.view.BoardClosed;
import app.l2nx.highfive.communityboard.view.BoardShown;
import app.l2nx.highfive.handler.CommunityBoardHandler;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.protocol.BoardParts;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.serverpackets.SNpcHtmlMessage;
import app.l2nx.protocol.game.p557.serverpackets.SShowBoard;
import app.l2nx.protocol.game.p557.wire.SExNpcQuestHtmlMessage;
import app.l2nx.protocol.game.p557.wire.STutorialCloseHtml;
import app.l2nx.protocol.game.p557.wire.STutorialShowHtml;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
final class HtmlMappers implements P557Table {
    private static final List<String> TABS =
            CommunityBoardHandler.TABS.stream().map(tab -> "bypass " + tab).toList();

    private static final int PAGE_BYTES = 4_096;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(HtmlDialogShown.class, HtmlMappers::dialog).sizeHint(PAGE_BYTES),
                shared(
                                BoardShown.class,
                                event -> BoardParts.of(event).stream()
                                        .map(part -> new SShowBoard(true, TABS, part))
                                        .toList())
                        .sizeHint(PAGE_BYTES),
                shared(BoardClosed.class, _ -> new SShowBoard(false, TABS, "")),
                shared(TutorialClosed.class, _ -> STutorialCloseHtml.INSTANCE));
    }

    private static Object dialog(HtmlDialogShown event) {
        return switch (event.scope()) {
            case NPC_HTML, NPC_ITEM_HTML ->
                SNpcHtmlMessage.builder()
                        .npcObjectId(event.npcHandle())
                        .html(StringUtils.trimToNull(event.html()))
                        .itemId(event.itemId())
                        .build();
            case NPC_QUEST_HTML ->
                SExNpcQuestHtmlMessage.builder()
                        .npcObjectId(event.npcHandle())
                        .html(event.html())
                        .questId(event.questId())
                        .build();
            case TUTORIAL_HTML -> new STutorialShowHtml(event.html());
            case COMM_BOARD_HTML -> throw new IllegalArgumentException("The community board is no dialog");
        };
    }
}
