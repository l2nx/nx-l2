/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcSay;
import app.l2nx.protocol.game.p267.ChatChannel;
import java.util.List;
import org.junit.jupiter.api.Test;

class NpcSpokeMapperTest {
    private static final NpcSpoke TEXT = NpcSpoke.builder()
            .npcHandle(0x10000001)
            .npcDisplayId(20_120)
            .type(ChatType.NPC_GENERAL)
            .line(new NpcLine.Text("Hi"))
            .build();
    private static final SNpcSay PACKET = SNpcSay.builder()
            .speakerId(0x10000001)
            .channel(ChatChannel.of(22))
            .npcId(1_020_120)
            .stringId(SNpcSay.NO_STRING)
            .build();

    private final NpcSpokeMapper mapper = new NpcSpokeMapper();

    @Test
    void map_shouldCarryAText() {
        assertThat(mapper.map(TEXT)).isEqualTo(PACKET.toBuilder().text("Hi").build());
    }

    @Test
    void map_shouldNameTheClientStringWithItsParameters() {
        final NpcSpoke event = TEXT.toBuilder()
                .line(NpcLine.localized(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE, "A", null, "B"))
                .build();

        assertThat(mapper.map(event))
                .isEqualTo(PACKET.toBuilder()
                        .stringId(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE.getId())
                        .parameters(List.of("A", "B"))
                        .build());
    }
}
