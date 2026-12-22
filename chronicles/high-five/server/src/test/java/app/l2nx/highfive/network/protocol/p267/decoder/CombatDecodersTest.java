/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CombatDecodersTest {
    @ParameterizedTest
    @CsvSource({"0, TOWN", "1, CLAN_HALL", "2, CASTLE", "3, FORTRESS", "4, SIEGE_HQ", "5, IN_PLACE", "27, TOWN"})
    void restartPoint_shouldReadThePoint(int type, RestartPoint point) {
        assertThat(CombatDecoders.restartPoint(Unpooled.buffer().writeIntLE(type), null))
                .isEqualTo(new ReturnToRestartPoint(point));
    }
}
