/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Not confirmed by a client: no capture has these frames, and the layouts come from servers of protocols near 557. */
class QuestPacketsTest {
    @ParameterizedTest(name = "{argumentSetName}")
    @MethodSource("frames")
    void write_shouldBeTheFrame(WirePacket packet, String expected) {
        final ByteBuf out = Unpooled.buffer();
        packet.write(out);

        assertThat(ByteBufUtil.hexDump(out)).isEqualTo(expected);
    }

    static Stream<Arguments> frames() {
        return Stream.of(
                argumentSet(
                        "list",
                        new SQuestlist(List.of(new SQuestlist.Quest(255, 4))),
                        "860100" + "ff00000004000000" + "00".repeat(256)),
                argumentSet("mark", new SExShowQuestMark(255, 4), "fe2100" + "ff00000004000000"),
                argumentSet(
                        "kills",
                        new SExQuestNpcLogList(458, List.of(new SExQuestNpcLogList.Kills(18_879, 3))),
                        "fec900" + "ca010000" + "01" + "ff8b0f00" + "00" + "03000000"),
                argumentSet("guide", SExShowQuestInfo.INSTANCE, "fe2000"),
                argumentSet("tutorial mark", new SShowTutorialMark(1_001), "a7" + "00" + "e9030000"),
                argumentSet("abandon", new CDestroyQuest(255), "63" + "ff000000"));
    }
}
