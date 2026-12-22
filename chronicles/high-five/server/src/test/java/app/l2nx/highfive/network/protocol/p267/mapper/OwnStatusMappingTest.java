/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.character.view.OwnVitalsShown;
import app.l2nx.highfive.character.view.StatusIconsShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.world.view.VitalsView;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;

class OwnStatusMappingTest {
    private record Vitals(double hp, int maxHp, double mp, int maxMp, double cp, int maxCp) implements VitalsView {
        @Override
        public boolean looksDead() {
            return false;
        }

        @Override
        public double hpShare() {
            throw new AssertionError("the own client gets the numbers");
        }

        @Override
        public double cpShare() {
            throw new AssertionError("the own client gets the numbers");
        }
    }

    private static final OwnVitalsShown VITALS = new OwnVitalsShown(7, new Vitals(150.7, 300, 20.9, 40, 5.5, 60));
    private static final StatusIconsShown ICONS = StatusIconsShown.builder()
            .charges(1)
            .weightPenalty(2)
            .weaponPenalty(3)
            .armorPenalty(4)
            .deathPenalty(5)
            .souls(6)
            .chatBlocked(true)
            .charmOfCourage(true)
            .build();

    @Test
    void ownVitals_shouldBeTheSixPointsCutToWholeNumbers() {
        assertThat(frame(VITALS))
                .isEqualTo("1807000000" + "06000000"
                        + "0a0000002c010000" + "0900000096000000"
                        + "0c00000028000000" + "0b00000014000000"
                        + "220000003c000000" + "2100000005000000");
    }

    @Test
    void statusIcons_shouldKeepTheOrderOfTheClient() {
        assertThat(frame(ICONS))
                .isEqualTo("f9" + "01000000" + "02000000" + "01000000" + "00000000" + "03000000" + "04000000"
                        + "01000000" + "05000000" + "06000000");
    }

    private static String frame(ViewEvent event) {
        final ByteBuf frame = new P267Mappers(List.of(), List.of(new CharacterMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }
}
