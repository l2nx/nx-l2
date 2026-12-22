/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.decoder;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.command.AttackTarget;
import app.l2nx.highfive.combat.command.ReturnToRestartPoint;
import app.l2nx.protocol.game.p557.clientpackets.CRestartPoint;
import app.l2nx.protocol.game.p557.wire.CAttack;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class CombatDecodersTest {
    @Test
    void attack_shouldReadTheTarget() {
        final ByteBuf frame = Unpooled.buffer();
        new CAttack(7, 1, 2, 3, false).write(frame);

        assertThat(CombatDecoders.attack(frame.skipBytes(1), null)).isEqualTo(new AttackTarget(7));
    }

    @ParameterizedTest
    @MethodSource("points")
    void restartPoint_shouldReadThePoint(int type, RestartPoint point) {
        assertThat(CombatDecoders.restartPoint(Unpooled.buffer().writeIntLE(type), null))
                .isEqualTo(new ReturnToRestartPoint(point));
    }

    static Stream<Arguments> points() {
        return Stream.of(
                Arguments.of(CRestartPoint.TOWN, RestartPoint.TOWN),
                Arguments.of(CRestartPoint.CLAN_HALL, RestartPoint.CLAN_HALL),
                Arguments.of(CRestartPoint.CASTLE, RestartPoint.CASTLE),
                Arguments.of(CRestartPoint.FORTRESS, RestartPoint.FORTRESS),
                Arguments.of(CRestartPoint.SIEGE_HQ, RestartPoint.SIEGE_HQ),
                Arguments.of(CRestartPoint.IN_PLACE, RestartPoint.IN_PLACE),
                Arguments.of(99, RestartPoint.TOWN));
    }
}
