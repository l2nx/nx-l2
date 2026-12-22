/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ConfirmDlg;
import app.l2nx.highfive.question.view.QuestionAsked;
import app.l2nx.network.codec.PacketWriter;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class QuestionMappersTest {
    private static final QuestionAsked SUMMON = new QuestionAsked(
            MessageShown.of(
                    MessageKey.C1_WISHES_TO_SUMMON_YOU_FROM_S2_DO_YOU_ACCEPT,
                    new MessageParam.Text("A"),
                    new MessageParam.Place(1, 2, 3)),
            7,
            Duration.ofSeconds(30));

    /** The text, its parameters with their kinds, the time and the number that comes back. */
    @Test
    void question_shouldHaveTheLayoutOfTheClient() {
        final MessageShownMapper messages =
                new MessageShownMapper(mock(NpcData.class), mock(SkillData.class), mock(ItemData.class));

        final ByteBuf out = Unpooled.buffer();
        ((ConfirmDlg) Rows.packet(new QuestionMappers(messages).rows(), SUMMON)).writeImpl(null, new PacketWriter(out));

        assertThat(ByteBufUtil.hexDump(out))
                .isEqualTo("f3" + "32070000" + "02000000" + "00000000" + "41000000" + "07000000"
                        + "010000000200000003000000" + "30750000" + "07000000");
    }
}
