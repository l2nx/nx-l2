/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.network.protocol.p267.P267ChatTypes;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcSay;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import org.springframework.stereotype.Component;

@Component
public final class NpcSpokeMapper implements SharedMapper<NpcSpoke> {
    private static final int NPC_ID_OFFSET = 1_000_000;

    @Override
    public Class<NpcSpoke> eventType() {
        return NpcSpoke.class;
    }

    @Override
    public WirePacket map(NpcSpoke event) {
        final SNpcSay.SNpcSayBuilder packet = SNpcSay.builder()
                .speakerId(event.npcHandle())
                .channel(P267ChatTypes.channel(event.type()))
                .npcId(NPC_ID_OFFSET + event.npcDisplayId());
        return switch (event.line()) {
            case NpcLine.Text(String text) ->
                packet.stringId(SNpcSay.NO_STRING).text(text).build();
            case NpcLine.Localized line ->
                packet.stringId(line.string().getId())
                        .parameters(line.parameters())
                        .build();
        };
    }
}
