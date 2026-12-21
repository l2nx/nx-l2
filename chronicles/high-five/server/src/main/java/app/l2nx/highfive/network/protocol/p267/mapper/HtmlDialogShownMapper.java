/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.wire.SExNpcQuestHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcHtmlMessage;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialShowHtml;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import org.springframework.stereotype.Component;

@Component
public final class HtmlDialogShownMapper implements OutboundMapper<HtmlDialogShown> {
    @Override
    public Class<HtmlDialogShown> eventType() {
        return HtmlDialogShown.class;
    }

    @Override
    public WirePacket map(HtmlDialogShown event, GameClient viewer) {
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

    @Override
    public int sizeHint() {
        return 4_096;
    }
}
