/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.protocol.game.p557.serverpackets.SNpcHtmlMessage;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public final class HtmlDialogShownMapper implements OutboundMapper<HtmlDialogShown> {
    @Override
    public Class<HtmlDialogShown> eventType() {
        return HtmlDialogShown.class;
    }

    @Override
    public Object map(HtmlDialogShown event, GameClient viewer) {
        return switch (event.scope()) {
            case NPC_HTML, NPC_ITEM_HTML ->
                SNpcHtmlMessage.builder()
                        .npcObjectId(event.npcHandle())
                        .html(StringUtils.trimToNull(event.html()))
                        .itemId(event.itemId())
                        .build();
            // TODO: quest and tutorial windows come with their slices (#28).
            case NPC_QUEST_HTML, TUTORIAL_HTML, COMM_BOARD_HTML -> null;
        };
    }

    @Override
    public int sizeHint() {
        return 4_096;
    }
}
