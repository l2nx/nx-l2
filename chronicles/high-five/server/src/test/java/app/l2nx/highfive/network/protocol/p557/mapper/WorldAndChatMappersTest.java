/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.view.WorldEntered;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.NpcSpoke;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import app.l2nx.protocol.game.p557.wire.SExEnterWorld;
import app.l2nx.protocol.game.p557.wire.SExUiSetting;
import app.l2nx.protocol.game.p557.wire.SNpcSay;
import app.l2nx.protocol.game.p557.wire.SSay2;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorldAndChatMappersTest {
    @Test
    void message_shouldNameAnEnchantedSkillByItsLastLevelAndTheEnchant() {
        final SkillData skills = mock(SkillData.class);
        when(skills.getMaxLevel(3)).thenReturn(37);

        assertThat(new MessageShownMapper(skills)
                        .map(MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Skill(3, 102))))
                .isEqualTo(new SSystemMsg(
                        1983,
                        List.of(SystemMessageParam.SkillName.builder()
                                .id(3)
                                .level(37)
                                .subLevel(1002)
                                .build())));
    }

    @Test
    void message_shouldShowTheTextOfTheServer_asItIs() {
        assertThat(new MessageShownMapper(mock(SkillData.class))
                        .map(MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text("hi"))))
                .isEqualTo(new SSystemMsg(1983, List.of(new SystemMessageParam.Text("hi"))));
    }

    @Test
    void entered_shouldCarryTheServersOffsetAndItsDaylightPart() {
        final ZonedDateTime summer = ZonedDateTime.of(2026, 7, 1, 12, 0, 0, 0, ZoneId.of("Europe/Warsaw"));

        assertThat(new WorldEnteredMapper().map(new WorldEntered(summer)))
                .isEqualTo(SExEnterWorld.builder()
                        .unixTime((int) summer.toEpochSecond())
                        .zoneOffsetSeconds(7200)
                        .daylightSeconds(3600)
                        .build());
    }

    @Test
    void keyMapping_shouldBeAnEmptyAnswer_whenNothingIsStored() {
        assertThat(new KeyMappingLoadedMapper().map(new KeyMappingLoaded(null)))
                .isEqualTo(new SExUiSetting(new byte[0]));
    }

    @Test
    void chat_shouldShowTheAddressee_whenAWhisperIsEchoed_andNoNameForTheServer() {
        final ChatMessage line = ChatMessage.builder()
                .senderHandle(1)
                .type(ChatType.WHISPER)
                .senderName("Alice")
                .text("hi")
                .build();

        assertThat(((SSay2) new ChatMessageMapper().map(line.echoTo("Bob"))).speaker())
                .isEqualTo("->Bob");
        assertThat(((SSay2) new ChatMessageMapper().map(ChatMessage.ofServer(ChatType.ANNOUNCEMENT, null, "hi")))
                        .speaker())
                .isNull();
    }

    @Test
    void npcLine_shouldBeTheText_whenItHasNoString() {
        final NpcSpoke text = new NpcSpoke(5, 30001, ChatType.NPC_GENERAL, new NpcLine.Text("hi"));

        assertThat(new NpcSpokeMapper().map(text))
                .isEqualTo(SNpcSay.builder()
                        .speakerId(5)
                        .channel(22)
                        .npcId(30001)
                        .text("hi")
                        .build());
    }

    @Test
    void npcLine_shouldKeepItsStringAndParameters_whenTheClientHasTheSameLine() {
        final NpcSpoke line = localized(NpcStringId.HELLO_I_AM_S1_YOU_ARE_S2_RIGHT_HEHEHE, "Alice", "Bob");

        assertThat(new NpcSpokeMapper().map(line))
                .isEqualTo(SNpcSay.builder()
                        .speakerId(5)
                        .channel(22)
                        .npcId(30001)
                        .stringId(1)
                        .parameters(List.of("Alice", "Bob"))
                        .build());
    }

    /** Under this id the client has the same line without the name. */
    @Test
    void npcLine_shouldBeTheFilledText_whenTheClientHasAnotherLineUnderTheId() {
        assertThat(((SNpcSay) new NpcSpokeMapper()
                                .map(localized(NpcStringId.HOW_DARE_YOU_WAKE_ME_NOW_YOU_SHALL_DIE, "Alice")))
                        .text())
                .isEqualTo("Alice! How dare you wake me! Now you shall die!");
    }

    private static NpcSpoke localized(NpcStringId string, String... parameters) {
        return new NpcSpoke(5, 30001, ChatType.NPC_GENERAL, new NpcLine.Localized(string, List.of(parameters)));
    }

    @Test
    void message_shouldOffsetTheIdOfAnNpc() {
        assertThat(new MessageShownMapper(mock(SkillData.class))
                        .map(MessageShown.of(MessageKey.CLAN_HALL_AUCTION_ENDED, new MessageParam.NpcTemplate(30001))))
                .isEqualTo(new SSystemMsg(2173, List.of(new SystemMessageParam.NpcName(1_030_001))));
    }
}
