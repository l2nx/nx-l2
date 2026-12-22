/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown;
import app.l2nx.highfive.vitality.view.RecommendationsShown.BonusTime;
import app.l2nx.highfive.vitality.view.VitalityShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VitalityMappersTest {
    private static final P267Mappers MAPPERS = new P267Mappers(List.of(
            new NevitBlessingShownMapper(),
            new NevitHuntShownMapper(),
            new NevitPointsShownMapper(),
            new RecommendationsShownMapper(),
            new VitalityShownMapper()));

    @Test
    void vitality_shouldBeItsPoints() {
        assertThat(wire(new VitalityShown(20_000))).isEqualTo("fea000" + "204e0000");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"RUNNING, 00000000", "PAUSED, 01000000", "OVER, 0a000000"})
    void recommendations_shouldTellHowTheBonusTimeStands(BonusTime time, String expected) {
        final RecommendationsShown event = RecommendationsShown.builder()
                .leftToGive(20)
                .received(3)
                .bonusSecondsLeft(3_600)
                .bonusPercent(50)
                .bonusTime(time)
                .build();

        assertThat(wire(event)).isEqualTo("fec900" + "14000000" + "03000000" + "100e0000" + "32000000" + expected);
    }

    @Test
    void nevit_shouldTellThePointsTheBlessingAndTheHuntingTime() {
        assertThat(wire(new NevitPointsShown(300))).isEqualTo("fedf00" + "2c010000");
        assertThat(wire(new NevitBlessingShown(180))).isEqualTo("fee000" + "b4000000");
        assertThat(wire(new NevitHuntShown(60, true))).isEqualTo("fee100" + "00" + "3c000000");
        assertThat(wire(new NevitHuntShown(60, false))).isEqualTo("fee100" + "01" + "3c000000");
    }

    private static String wire(ViewEvent event) {
        final ByteBuf frame = MAPPERS.serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
