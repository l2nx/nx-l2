/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId.NSLocalisation;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.P267ChatTypes;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcSay;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import org.springframework.stereotype.Component;

@Component
public final class NpcSpokeMapper implements OutboundMapper<NpcSpoke> {
    private static final int NPC_ID_OFFSET = 1_000_000;

    @Override
    public Class<NpcSpoke> eventType() {
        return NpcSpoke.class;
    }

    @Override
    public boolean sharesFrames() {
        return !MultilingualSupportConfig.MULTILANG_ENABLE;
    }

    @Override
    public WirePacket map(NpcSpoke event, GameClient viewer) {
        final SNpcSay.SNpcSayBuilder packet = SNpcSay.builder()
                .speakerId(event.npcHandle())
                .channel(P267ChatTypes.channel(event.type()))
                .npcId(NPC_ID_OFFSET + event.npcDisplayId());
        return switch (event.line()) {
            case NpcLine.Text(String text) ->
                packet.stringId(SNpcSay.NO_STRING).text(text).build();
            case NpcLine.Localized line -> {
                final NSLocalisation translation = translation(line, viewer);
                yield (translation == null)
                        ? packet.stringId(line.string().getId())
                                .parameters(line.parameters())
                                .build()
                        : packet.stringId(SNpcSay.NO_STRING)
                                .text(translation.getLocalisation(
                                        line.parameters().toArray()))
                                .build();
            }
        };
    }

    private static NSLocalisation translation(NpcLine.Localized line, GameClient viewer) {
        final String language = SystemMessage.language(viewer);
        return (language == null) ? null : line.string().getLocalisation(language);
    }
}
