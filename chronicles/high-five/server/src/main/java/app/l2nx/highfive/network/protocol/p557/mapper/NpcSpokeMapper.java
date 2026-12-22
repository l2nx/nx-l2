/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.network.protocol.p557.P557ChatTypes;
import app.l2nx.protocol.game.p557.wire.SNpcSay;
import org.springframework.stereotype.Component;

@Component
public final class NpcSpokeMapper implements OutboundMapper<NpcSpoke> {
    @Override
    public Class<NpcSpoke> eventType() {
        return NpcSpoke.class;
    }

    @Override
    public Object map(NpcSpoke event) {
        final SNpcSay.SNpcSayBuilder packet = SNpcSay.builder()
                .speakerId(event.npcHandle())
                .channel(P557ChatTypes.code(event.type()))
                .npcId(event.npcDisplayId());
        return switch (event.line()) {
            case NpcLine.Text(String text) -> packet.text(text).build();
            case NpcLine.Localized line ->
                P557NpcStrings.has(line.string().getId())
                        ? packet.stringId(line.string().getId())
                                .parameters(line.parameters())
                                .build()
                        : packet.text(text(line)).build();
        };
    }

    private static String text(NpcLine.Localized line) {
        String text = line.string().getText();
        for (int i = 0; i < line.parameters().size(); i++) {
            text = text.replace("$s" + (i + 1), line.parameters().get(i));
        }
        return text;
    }

    @Override
    public int sizeHint() {
        return 256;
    }
}
