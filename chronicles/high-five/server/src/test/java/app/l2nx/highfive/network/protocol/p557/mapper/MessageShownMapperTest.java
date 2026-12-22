/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam.ItemName;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam.LongNumber;
import app.l2nx.protocol.game.p557.serverpackets.SystemMessageParam.Text;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MessageShownMapperTest {
    private static final int TEXT_AS_IT_IS = 1983;

    private final SkillData skills = mock(SkillData.class);
    private final ServerTexts texts = mock(ServerTexts.class);
    private final GameClient viewer = mock(GameClient.class);
    private final MessageShownMapper mapper = new MessageShownMapper(skills, texts);

    static Stream<Arguments> parameters() {
        return Stream.of(
                argumentSet("text", MessageShown.builder(MessageKey.PLAIN_TEXT).text("hi"), new Text("hi")),
                argumentSet(
                        "number", MessageShown.builder(MessageKey.PLAIN_TEXT).number(5), new LongNumber(5)),
                argumentSet(
                        "player",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).player("Alice"),
                        new SystemMessageParam.PlayerName("Alice")),
                argumentSet(
                        "npc",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).npc(30001),
                        new SystemMessageParam.NpcName(1_030_001)),
                argumentSet("item", MessageShown.builder(MessageKey.PLAIN_TEXT).item(57), new ItemName(57)),
                argumentSet(
                        "residence",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).residence(3),
                        new SystemMessageParam.CastleName(3)),
                argumentSet(
                        "instance",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).instance(57),
                        new SystemMessageParam.InstanceName(57)),
                argumentSet(
                        "place",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).place(1, 2, 3),
                        SystemMessageParam.ZoneName.builder().x(1).y(2).z(3).build()),
                argumentSet(
                        "element",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).element(2),
                        new SystemMessageParam.ElementName(2)),
                argumentSet(
                        "string of the client",
                        MessageShown.builder(MessageKey.PLAIN_TEXT).clientString(1031),
                        new SystemMessageParam.SystemString(1031)));
    }

    @ParameterizedTest
    @MethodSource("parameters")
    void map_shouldTurnTheParameterIntoItsWireParameter(MessageShownBuilder event, SystemMessageParam expected) {
        assertThat(mapper.map(event.build(), null)).isEqualTo(new SSystemMsg(TEXT_AS_IT_IS, List.of(expected)));
    }

    @Test
    void map_shouldNameAnEnchantedSkillByItsLastLevelAndTheEnchant() {
        when(skills.getMaxLevel(3)).thenReturn(37);

        assertThat(mapper.map(
                        MessageShown.builder(MessageKey.PLAIN_TEXT)
                                .skill(3, 102)
                                .build(),
                        null))
                .isEqualTo(new SSystemMsg(
                        TEXT_AS_IT_IS,
                        List.of(SystemMessageParam.SkillName.builder()
                                .id(3)
                                .level(37)
                                .subLevel(1002)
                                .build())));
    }

    static Stream<Arguments> otherMeaning() {
        return Stream.of(
                argumentSet(
                        "the item before its count",
                        MessageShown.builder(MessageKey.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA)
                                .text("Alice")
                                .number(2)
                                .item(57)
                                .number(100),
                        List.of(new Text("Alice"), new ItemName(57), new LongNumber(2), new LongNumber(100))),
                argumentSet(
                        "karma as a reputation",
                        MessageShown.builder(MessageKey.YOUR_KARMA_HAS_BEEN_CHANGED_TO_S1)
                                .number(240),
                        List.of(new LongNumber(-240))),
                argumentSet(
                        "the size of the block list",
                        MessageShown.builder(MessageKey.YOU_CAN_ONLY_ENTER_UP_TO_128_NAMES_IN_YOUR_BLOCK_LIST),
                        List.of(new LongNumber(128))));
    }

    @ParameterizedTest
    @MethodSource("otherMeaning")
    void map_shouldFillTheTextOfThisClient_whenItAsksForOtherParameters(
            MessageShownBuilder event, List<SystemMessageParam> expected) {
        assertThat(mapper.map(event.build(), null).params()).isEqualTo(expected);
    }

    @Test
    void map_shouldSendOurWordsFilledIn_whenTheClientHasNoTextForTheMessage() {
        final MessageShown event = MessageShown.builder(MessageKey.S1_HAS_DECLARED_A_CLAN_WAR)
                .text("Wolves")
                .build();
        when(viewer.language()).thenReturn("ru");
        when(texts.text("p557", "S1_HAS_DECLARED_A_CLAN_WAR", event.params(), "ru"))
                .thenReturn("Клан Wolves");

        assertThat(mapper.map(event, viewer))
                .isEqualTo(new SSystemMsg(TEXT_AS_IT_IS, List.of(new Text("Клан Wolves"))));
    }

    @Test
    void map_shouldSendATextOfTheServerInTheLanguageOfTheViewer() {
        when(viewer.language()).thenReturn("es");
        when(texts.text(ServerText.TRADING_TOO_FAST, List.of(), "es")).thenReturn("Rápido");

        assertThat(mapper.map(ServerTextShown.of(ServerText.TRADING_TOO_FAST), viewer))
                .isEqualTo(new SSystemMsg(TEXT_AS_IT_IS, List.of(new Text("Rápido"))));
    }

    @Test
    void ownTexts_shouldAllBeInTheLanguageFile() throws IOException {
        final Properties english = new Properties();
        try (Reader file = Files.newBufferedReader(Path.of("data/lang/p557_en.properties"))) {
            english.load(file);
        }

        assertThat(english.stringPropertyNames())
                .containsExactlyInAnyOrderElementsOf(Stream.of(MessageKey.values())
                        .filter(P557Messages::isOwnText)
                        .map(Enum::name)
                        .toList());
    }

    @Test
    void id_shouldBeTheTextAsItIs_onlyForTheMessagesWithWordsOfOurs() {
        assertThat(MessageKey.values())
                .filteredOn(key -> P557Messages.id(key) == TEXT_AS_IT_IS)
                .containsExactlyInAnyOrderElementsOf(Stream.concat(
                                Stream.of(MessageKey.PLAIN_TEXT),
                                Stream.of(MessageKey.values()).filter(P557Messages::isOwnText))
                        .toList());
    }
}
