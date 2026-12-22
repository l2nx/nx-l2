/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.wire.SNpcSay;
import app.l2nx.protocol.game.p267.ChatChannel;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Isolated("toggles MultilingualSupportConfig.MULTILANG_ENABLE")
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
        assertThat(mapper.map(TEXT, null))
                .isEqualTo(PACKET.toBuilder().text("Hi").build());
    }

    @Test
    void map_shouldNameTheClientStringWithItsParameters() {
        final NpcSpoke event = TEXT.toBuilder()
                .line(NpcLine.localized(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE, "A", null, "B"))
                .build();

        assertThat(mapper.map(event, null))
                .isEqualTo(PACKET.toBuilder()
                        .stringId(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE.getId())
                        .parameters(List.of("A", "B"))
                        .build());
    }

    @Test
    void map_shouldSendTheTranslation_whenTheViewerReadsAnotherLanguage() {
        final NpcStringId string = NpcStringId.getNpcStringId(999_999);
        string.attachLocalizedText("ru", "Привет, $s1");
        final NpcSpoke event =
                TEXT.toBuilder().line(NpcLine.localized(string, "Bob")).build();
        final GameClient viewer = mock(GameClient.class);
        final Player reader = mock(Player.class);
        when(viewer.getPlayer()).thenReturn(reader);
        when(reader.getLang()).thenReturn("ru");
        final boolean multilang = MultilingualSupportConfig.MULTILANG_ENABLE;
        MultilingualSupportConfig.MULTILANG_ENABLE = true;
        try {
            assertThat(mapper.map(event, viewer))
                    .isEqualTo(PACKET.toBuilder().text("Привет, Bob").build());
        } finally {
            MultilingualSupportConfig.MULTILANG_ENABLE = multilang;
        }
    }

    @ParameterizedTest(name = "multilang {0}")
    @ValueSource(booleans = {true, false})
    void sharesFrames_shouldBeTrueOnlyWhileEverybodyReadsOneLanguage(boolean enabled) {
        final MessageShownMapper messages =
                new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class));
        final ViewMapping<?> screenLine = new ChatMappers(null).rows().getLast();
        final boolean multilang = MultilingualSupportConfig.MULTILANG_ENABLE;
        MultilingualSupportConfig.MULTILANG_ENABLE = enabled;
        try {
            assertThat(mapper.sharesFrames()).isEqualTo(!enabled);
            assertThat(messages.sharesFrames()).isEqualTo(!enabled);
            assertThat(screenLine.variant(ScreenLineShown.of("A", Duration.ofSeconds(1)), null) != null)
                    .isEqualTo(!enabled);
        } finally {
            MultilingualSupportConfig.MULTILANG_ENABLE = multilang;
        }
    }
}
