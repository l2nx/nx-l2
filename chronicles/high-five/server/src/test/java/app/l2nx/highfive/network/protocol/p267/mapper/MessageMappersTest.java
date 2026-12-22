/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetupGauge;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.game.p267.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p267.serverpackets.SystemMessageParam;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class MessageMappersTest {
    @Nested
    class ServerTextMapping {
        @Test
        void text_shouldBeTheSameForEveryoneWhoReadsTheLanguage() {
            final ServerTexts texts = mock(ServerTexts.class);
            when(texts.text(ServerText.TRADING_TOO_FAST, List.of(), "es")).thenReturn("Rápido");
            final GameClient viewer = mock(GameClient.class);
            when(viewer.language()).thenReturn("es");
            final ServerTextShown event = ServerTextShown.of(ServerText.TRADING_TOO_FAST);
            final P267Mappers mappers = new P267Mappers(
                    List.of(),
                    List.of(new MessageMappers(
                            new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class)),
                            texts)));

            assertThat(mappers.frameVariant(event, viewer)).isEqualTo("es");
            assertThat(Rows.packet(
                            new MessageMappers(
                                            new MessageShownMapper(
                                                    mock(NpcData.class), mock(SkillData.class), mock(ItemData.class)),
                                            texts)
                                    .rows(),
                            event,
                            viewer))
                    .isEqualTo(new SSystemMsg(
                            SystemMessageId.S1_2.getId(), List.of(new SystemMessageParam.Text("Rápido"))));
        }
    }

    @Nested
    class MessageShownMapping {
        private final MessageShownMapper mapper =
                new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class));

        @Test
        void map_shouldBeTheSystemMessageOfTheKey_whenThereAreNoParameters() {
            final MessageShown event = MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT);

            assertThat(mapper.map(event, null))
                    .isEqualTo(new SSystemMsg(SystemMessageId.YOU_CANNOT_RESTART_WHILE_IN_COMBAT.getId(), List.of()));
        }

        @Test
        void map_shouldWriteTheAccountKickMessage() {
            final MessageShown event = MessageShown.of(MessageKey.ACCOUNT_LOGGED_IN_ELSEWHERE);

            assertThat(mapper.map(event, null))
                    .isEqualTo(new SSystemMsg(
                            SystemMessageId.ANOTHER_PERSON_HAS_LOGGED_IN_WITH_THE_SAME_ACCOUNT.getId(), List.of()));
        }

        // S1_2 ("$s1") takes one parameter, so filling it never grows a shared message id's parameter count.
        @ParameterizedTest
        @MethodSource("parameters")
        void map_shouldTurnTheParameterIntoItsWireParameter(MessageParam param, SystemMessageParam expected) {
            assertThat(mapper.map(SystemMessageId.S1_2, List.of(param)))
                    .isEqualTo(new SSystemMsg(SystemMessageId.S1_2.getId(), List.of(expected)));
        }

        @Test
        void map_shouldShowTheTextOfTheServer_asItIs() {
            assertThat(mapper.map(MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text("hi")), null))
                    .isEqualTo(new SSystemMsg(1983, List.of(new SystemMessageParam.Text("hi"))));
        }

        static Stream<Arguments> parameters() {
            return Stream.of(
                    argumentSet("text", new MessageParam.Text("x"), new SystemMessageParam.Text("x")),
                    argumentSet("number", new MessageParam.Numeric(5), new SystemMessageParam.LongNumber(5)),
                    argumentSet(
                            "player name",
                            new MessageParam.PlayerName("Alice"),
                            new SystemMessageParam.PlayerName("Alice")));
        }

        static Stream<Arguments> likeTheLegacyMessage() {
            return Stream.of(
                    argumentSet(
                            "an amount of adena has 64 bits",
                            MessageShown.builder(MessageKey.S1_ADENA_DISAPPEARED)
                                    .number(5),
                            new SystemMessage(SystemMessageId.S1_ADENA_DISAPPEARED).addLong(5)),
                    argumentSet(
                            "any other number has 32",
                            MessageShown.builder(MessageKey.YOU_HIT_FOR_S1_DAMAGE)
                                    .number(5),
                            new SystemMessage(SystemMessageId.YOU_HIT_FOR_S1_DAMAGE).addInt(5)),
                    argumentSet(
                            "the count has 32, the price behind it 64",
                            MessageShown.builder(MessageKey.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA)
                                    .text("Alice")
                                    .number(2)
                                    .text("Sword")
                                    .number(100),
                            new SystemMessage(SystemMessageId.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA)
                                    .addString("Alice")
                                    .addInt(2)
                                    .addString("Sword")
                                    .addLong(100)),
                    argumentSet(
                            "residence",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).residence(3),
                            new SystemMessage(SystemMessageId.S1_2).addCastleId(3)),
                    argumentSet(
                            "instance",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).instance(57),
                            new SystemMessage(SystemMessageId.S1_2).addInstanceName(57)),
                    argumentSet(
                            "place",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).place(1, 2, 3),
                            new SystemMessage(SystemMessageId.S1_2).addZoneName(1, 2, 3)),
                    argumentSet(
                            "element",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).element(2),
                            new SystemMessage(SystemMessageId.S1_2).addElemental(2)),
                    argumentSet(
                            "string of the client",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).clientString(1031),
                            new SystemMessage(SystemMessageId.S1_2).addSystemString(1031)));
        }

        @ParameterizedTest
        @MethodSource("likeTheLegacyMessage")
        void map_shouldBeWhatTheLegacyMessageWas(MessageShown.MessageShownBuilder event, SystemMessage legacy) {
            assertThat(mapper.map(event.build())).isEqualTo(legacy.toWire());
        }

        @Test
        void serialize_shouldWriteTheIdAndAnEmptyParameterList() {
            final ByteBuf frame = new P267Mappers(List.of(mapper))
                    .serialize(
                            MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT),
                            null,
                            UnpooledByteBufAllocator.DEFAULT)
                    .getFirst();

            assertThat(payload(frame))
                    .isEqualTo("62" + littleEndian(SystemMessageId.YOU_CANNOT_RESTART_WHILE_IN_COMBAT.getId())
                            + "00000000");
        }
    }

    @Nested
    class TemplateParameters {
        private static final int ID = 20;

        private final NpcData npcs = mock(NpcData.class);
        private final SkillData skills = mock(SkillData.class);
        private final ItemData items = mock(ItemData.class);
        private final MessageShownMapper mapper = new MessageShownMapper(npcs, skills, items);

        @Test
        void map_shouldWriteTheServerSideName_whenTheNpcUsesOne() {
            final NpcTemplate template = mock(NpcTemplate.class);
            when(template.isUsingServerSideName()).thenReturn(true);
            when(template.getName()).thenReturn("Custom Guard");
            when(npcs.getTemplate(ID)).thenReturn(template);

            assertThat(map(new MessageParam.NpcTemplate(ID))).isEqualTo(new SystemMessageParam.Text("Custom Guard"));
        }

        @Test
        void map_shouldWriteTheOffsetNpcId_whenTheClientNamesTheNpc() {
            final NpcTemplate template = mock(NpcTemplate.class);
            when(template.getId()).thenReturn(ID);
            when(npcs.getTemplate(ID)).thenReturn(template);

            assertThat(map(new MessageParam.NpcTemplate(ID))).isEqualTo(new SystemMessageParam.NpcName(1_000_000 + ID));
        }

        @Test
        void map_shouldWriteTheOffsetNpcId_whenTheNpcIsUnknown() {
            assertThat(map(new MessageParam.NpcTemplate(ID))).isEqualTo(new SystemMessageParam.NpcName(1_000_000 + ID));
        }

        @Test
        void map_shouldWriteTheServerSideName_whenTheSkillShowsAsAnother() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(ID);
            when(skill.getDisplayId()).thenReturn(ID + 1);
            when(skill.getName()).thenReturn("Custom Strike");
            when(skills.getSkill(ID, 3)).thenReturn(skill);

            assertThat(map(skill(ID, 3))).isEqualTo(new SystemMessageParam.Text("Custom Strike"));
        }

        @Test
        void map_shouldWriteTheSkillIdAndLevel_whenTheClientNamesTheSkill() {
            final Skill skill = mock(Skill.class);
            when(skill.getId()).thenReturn(ID);
            when(skill.getDisplayId()).thenReturn(ID);
            when(skill.getLevel()).thenReturn(3);
            when(skills.getSkill(ID, 3)).thenReturn(skill);

            assertThat(map(skill(ID, 3)))
                    .isEqualTo(SystemMessageParam.SkillName.builder()
                            .id(ID)
                            .level(3)
                            .build());
        }

        @Test
        void map_shouldWriteTheSkillIdAndLevel_whenTheSkillIsUnknown() {
            assertThat(map(skill(ID, 3)))
                    .isEqualTo(SystemMessageParam.SkillName.builder()
                            .id(ID)
                            .level(3)
                            .build());
        }

        @Test
        void map_shouldWriteTheServerSideName_whenTheItemShowsAsAnother() {
            final ItemTemplate template = mock(ItemTemplate.class);
            when(template.getDisplayId()).thenReturn(ID + 1);
            when(template.getName()).thenReturn("Custom Sword");
            when(items.getTemplate(ID)).thenReturn(template);

            assertThat(map(new MessageParam.ItemTemplate(ID))).isEqualTo(new SystemMessageParam.Text("Custom Sword"));
        }

        @Test
        void map_shouldWriteTheItemId_whenTheClientNamesTheItem() {
            final ItemTemplate template = mock(ItemTemplate.class);
            when(template.getDisplayId()).thenReturn(ID);
            when(items.getTemplate(ID)).thenReturn(template);

            assertThat(map(new MessageParam.ItemTemplate(ID))).isEqualTo(new SystemMessageParam.ItemName(ID));
        }

        @Test
        void map_shouldWriteTheBareItemId_whenTheItemIsUnknown() {
            assertThat(map(new MessageParam.ItemTemplate(ID))).isEqualTo(new SystemMessageParam.ItemName(ID));
        }

        private static MessageParam.Skill skill(int id, int level) {
            return MessageParam.Skill.builder().id(id).level(level).build();
        }

        private SystemMessageParam map(MessageParam param) {
            final SSystemMsg message = (SSystemMsg) mapper.map(SystemMessageId.S1_2, List.of(param));
            assertThat(message.params()).hasSize(1);
            return message.params().getFirst();
        }
    }

    @Nested
    class Id {
        @Test
        void id_shouldMapEveryKeyToAHighFiveMessage() {
            assertThat(MessageKey.values())
                    .allSatisfy(key -> assertThat(P267Messages.id(key)).isNotNull());
        }

        @Test
        void id_shouldFollowTheNameOfTheKey_exceptForTheTwoWhoseNameIsTaken() {
            final List<MessageKey> named = Stream.of(MessageKey.values())
                    .filter(key -> key.compareTo(MessageKey.ITEM_CANNOT_BE_DESTROYED) > 0)
                    .toList();
            final Map<MessageKey, SystemMessageId> renamed = Map.of(
                    MessageKey.IN_MESSAGE_REFUSAL_MODE, SystemMessageId.MESSAGE_REFUSAL_MODE,
                    MessageKey.WRONG_ITEM_COUNT, SystemMessageId.INCORRECT_ITEM_COUNT);

            assertThat(named)
                    .allSatisfy(key -> assertThat(P267Messages.id(key))
                            .isSameAs(renamed.getOrDefault(key, SystemMessageId.getSystemMessageId(key.name()))));
        }

        /** The messages the game sent with 64-bit numbers before the width was a matter of this table. */
        @ParameterizedTest
        @EnumSource(
                value = MessageKey.class,
                names = {
                    "ADENA_EARNED",
                    "RECOMMENDATIONS_OBTAINED",
                    "PURCHASE_AGAIN_IN_HOURS_AND_MINUTES",
                    "PURCHASE_AGAIN_IN_MINUTES",
                    "PUMPING_HURTS_FISH",
                    "PUMPING_HEALS_FISH",
                    "PUMPING_PENALTY",
                    "REELING_HURTS_FISH",
                    "REELING_HEALS_FISH",
                    "REELING_PENALTY"
                })
        void isLong_shouldHoldForTheNumbersOfTheEarlierEvents(MessageKey key) {
            assertThat(P267Messages.isLong(key, 0)).isTrue();
        }

        @Test
        void isLong_shouldHoldForTheCountOfItems() {
            assertThat(P267Messages.isLong(MessageKey.ITEMS_EARNED, 1)).isTrue();
        }
    }

    private static String payload(ByteBuf frame) {
        try {
            return HexFormat.of().formatHex(ByteBufUtil.getBytes(frame, 2, frame.readableBytes() - 2));
        } finally {
            frame.release();
        }
    }

    private static String littleEndian(int value) {
        return HexFormat.of()
                .formatHex(new byte[] {(byte) value, (byte) (value >> 8), (byte) (value >> 16), (byte) (value >> 24)});
    }

    @Test
    void gauge_shouldSayWhatIsLeftAndTheWhole() {
        final ByteBuf frame = new SetupGauge(GaugeShown.builder()
                        .handle(7)
                        .gauge(Gauge.MOUNT)
                        .remaining(Duration.ofMillis(1_500))
                        .whole(Duration.ofSeconds(2))
                        .build())
                .serialize(mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT);

        assertThat(ByteBufUtil.hexDump(frame)).endsWith("07000000" + "03000000" + "dc050000" + "d0070000");
        frame.release();
    }
}
