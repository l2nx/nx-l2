/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.protocol.game.p267.serverpackets.SDie;
import app.l2nx.protocol.game.p267.serverpackets.SRevive;
import java.util.EnumSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CombatMappersTest {
    @ParameterizedTest
    @MethodSource("events")
    void event_shouldBeItsPacket(ViewEvent event, Object packet) {
        assertThat(WorldLoopExtension.callInPass(() -> Rows.packet(new CombatMappers().rows(), event)))
                .isEqualTo(packet);
    }

    static Stream<Arguments> events() {
        return Stream.of(
                argumentSet(
                        "a body to sweep, only the town",
                        new DeathShown(7, EnumSet.of(RestartPoint.TOWN), true),
                        SDie.builder()
                                .objectId(7)
                                .canTeleport(true)
                                .sweepable(true)
                                .build()),
                argumentSet(
                        "every restart point",
                        new DeathShown(7, EnumSet.allOf(RestartPoint.class), false),
                        SDie.builder()
                                .objectId(7)
                                .canTeleport(true)
                                .toClanHall(true)
                                .toCastle(true)
                                .toSiegeFlag(true)
                                .toFixed(true)
                                .toFortress(true)
                                .build()),
                argumentSet("revival", new Revived(7), new SRevive(7)));
    }
}
