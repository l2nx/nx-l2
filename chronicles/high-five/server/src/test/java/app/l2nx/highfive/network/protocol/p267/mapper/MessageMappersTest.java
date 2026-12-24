/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SetupGauge;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.game.p267.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p267.serverpackets.SystemMessageParam;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class MessageMappersTest {
    /** {@code $s1}: the client shows the parameter as it is. */
    private static final int PLAIN_TEXT = 1_983;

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
                    .isEqualTo(new SSystemMsg(PLAIN_TEXT, List.of(new SystemMessageParam.Text("Rápido"))));
        }
    }

    @Nested
    class MessageShownMapping {
        private final MessageShownMapper mapper =
                new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class));

        @Test
        void map_shouldBeTheSystemMessageOfTheKey_whenThereAreNoParameters() {
            final MessageShown event = MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT);

            assertThat(mapper.map(event, null)).isEqualTo(new SSystemMsg(102, List.of()));
        }

        @Test
        void map_shouldWriteTheAccountKickMessage() {
            final MessageShown event = MessageShown.of(MessageKey.ACCOUNT_LOGGED_IN_ELSEWHERE);

            assertThat(mapper.map(event, null)).isEqualTo(new SSystemMsg(421, List.of()));
        }

        @ParameterizedTest
        @MethodSource("parameters")
        void map_shouldTurnTheParametersIntoTheirWireParameters(
                MessageShown.MessageShownBuilder event, List<SystemMessageParam> expected) {
            final SSystemMsg actual = mapper.map(event.build());

            assertThat(actual.params()).isEqualTo(expected);
        }

        @Test
        void map_shouldShowTheTextOfTheServer_asItIs() {
            assertThat(mapper.map(MessageShown.of(MessageKey.PLAIN_TEXT, new MessageParam.Text("hi")), null))
                    .isEqualTo(new SSystemMsg(1983, List.of(new SystemMessageParam.Text("hi"))));
        }

        static Stream<Arguments> parameters() {
            return Stream.of(
                    argumentSet(
                            "text",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).text("x"),
                            List.of(new SystemMessageParam.Text("x"))),
                    argumentSet(
                            "player name",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).player("Alice"),
                            List.of(new SystemMessageParam.PlayerName("Alice"))),
                    argumentSet(
                            "an amount of adena has 64 bits",
                            MessageShown.builder(MessageKey.S1_ADENA_DISAPPEARED)
                                    .number(5),
                            List.of(new SystemMessageParam.LongNumber(5))),
                    argumentSet(
                            "any other number has 32",
                            MessageShown.builder(MessageKey.YOU_HIT_FOR_S1_DAMAGE)
                                    .number(5),
                            List.of(new SystemMessageParam.IntNumber(5))),
                    argumentSet(
                            "the count has 32, the price behind it 64",
                            MessageShown.builder(MessageKey.C1_CREATED_S2_S3_AT_THE_PRICE_OF_S4_ADENA)
                                    .text("Alice")
                                    .number(2)
                                    .text("Sword")
                                    .number(100),
                            List.of(
                                    new SystemMessageParam.Text("Alice"),
                                    new SystemMessageParam.IntNumber(2),
                                    new SystemMessageParam.Text("Sword"),
                                    new SystemMessageParam.LongNumber(100))),
                    argumentSet(
                            "residence",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).residence(3),
                            List.of(new SystemMessageParam.CastleName(3))),
                    argumentSet(
                            "instance",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).instance(57),
                            List.of(new SystemMessageParam.InstanceName(57))),
                    argumentSet(
                            "place",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).place(1, 2, 3),
                            List.of(SystemMessageParam.ZoneName.builder()
                                    .x(1)
                                    .y(2)
                                    .z(3)
                                    .build())),
                    argumentSet(
                            "element",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).element(2),
                            List.of(new SystemMessageParam.ElementName(2))),
                    argumentSet(
                            "string of the client",
                            MessageShown.builder(MessageKey.PLAIN_TEXT).clientString(1031),
                            List.of(new SystemMessageParam.SystemString(1031))));
        }

        @Test
        void serialize_shouldWriteTheIdAndAnEmptyParameterList() {
            final ByteBuf frame = new P267Mappers(List.of(mapper))
                    .serialize(
                            MessageShown.of(MessageKey.CANNOT_RESTART_IN_COMBAT),
                            null,
                            UnpooledByteBufAllocator.DEFAULT)
                    .getFirst();

            assertThat(payload(frame)).isEqualTo("62" + littleEndian(102) + "00000000");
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
            final SSystemMsg message = mapper.map(MessageShown.of(MessageKey.PLAIN_TEXT, param));
            assertThat(message.params()).hasSize(1);
            return message.params().getFirst();
        }
    }

    @Nested
    class Id {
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
