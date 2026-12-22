/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.protocol.game.p557.wire.SHennaInfo;
import java.util.List;
import org.junit.jupiter.api.Test;

class HennaMappersTest {
    @Test
    void hennas_shouldKeepEachStatInItsPlace() {
        final HennasShown event = HennasShown.builder()
                .intel(1)
                .str(2)
                .con(3)
                .men(4)
                .dex(5)
                .wit(6)
                .dyes(List.of(80))
                .build();

        assertThat(Rows.packet(new HennaMappers().rows(), event))
                .isEqualTo(SHennaInfo.builder()
                        .intel(1)
                        .str(2)
                        .con(3)
                        .men(4)
                        .dex(5)
                        .wit(6)
                        .dyes(List.of(80))
                        .build());
    }
}
