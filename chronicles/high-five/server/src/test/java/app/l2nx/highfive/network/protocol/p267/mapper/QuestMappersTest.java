/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.quest.view.QuestGuideOpened;
import app.l2nx.highfive.quest.view.QuestKillsShown;
import app.l2nx.highfive.quest.view.QuestLogShown;
import app.l2nx.highfive.quest.view.QuestMarked;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class QuestMappersTest {
    private static final int STEPS_1_AND_4 = 0x80000009;

    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void map_shouldWriteTheFrame(ViewEvent event, String expected) {
        final ByteBuf frame = new P267Mappers(List.of(), List.of(new QuestMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            assertThat(ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2)).isEqualTo(expected);
        } finally {
            frame.release();
        }
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet("no quests", new QuestLogShown(List.of()), "860000" + "00".repeat(128)),
                argumentSet(
                        "two quests",
                        new QuestLogShown(List.of(
                                new QuestLogShown.Entry(1, 2, 0), new QuestLogShown.Entry(255, 4, STEPS_1_AND_4))),
                        "860200" + "0100000002000000" + "ff00000009000080" + "00".repeat(128)),
                argumentSet("mark", new QuestMarked(255, 4), "fe2100" + "ff000000"),
                argumentSet(
                        "kills",
                        new QuestKillsShown(458, List.of(new QuestKillsShown.Kills(18_879, 3))),
                        "fec500" + "ca010000" + "01" + "ff8b0f00" + "00" + "03000000"),
                argumentSet("guide", QuestGuideOpened.INSTANCE, "fe2000"),
                argumentSet("tutorial mark", new TutorialMarkShown(1_001), "a7" + "e9030000"));
    }
}
