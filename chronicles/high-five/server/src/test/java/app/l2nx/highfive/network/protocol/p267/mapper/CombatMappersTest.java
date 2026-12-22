/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.RestartPoint;
import app.l2nx.highfive.combat.view.AttackStanceChanged;
import app.l2nx.highfive.combat.view.AttackStarted;
import app.l2nx.highfive.combat.view.AttackStarted.Blow;
import app.l2nx.highfive.combat.view.DeathShown;
import app.l2nx.highfive.combat.view.Revived;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.network.protocol.p267.wire.SAutoAttackStart;
import app.l2nx.highfive.network.protocol.p267.wire.SAutoAttackStop;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p267.serverpackets.SAttack;
import app.l2nx.protocol.game.p267.serverpackets.SDie;
import app.l2nx.protocol.game.p267.serverpackets.SRevive;
import java.util.EnumSet;
import java.util.List;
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
                        "a blow of a critical hit into a shield with a soulshot of the grade 3",
                        attack(new Blow(8, 120, false, true, true, 3)),
                        packet(new SAttack.Hit(8, 120, 0x73))),
                argumentSet(
                        "a pair of blows, the second misses",
                        attack(new Blow(8, 60, false, false, false, null), new Blow(8, 0, true, false, false, null)),
                        packet(new SAttack.Hit(8, 60, 0), new SAttack.Hit(8, 0, 0x80))),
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
                argumentSet("the weapon is raised", new AttackStanceChanged(7, true), new SAutoAttackStart(7)),
                argumentSet("the weapon is lowered", new AttackStanceChanged(7, false), new SAutoAttackStop(7)),
                argumentSet("revival", new Revived(7), new SRevive(7)));
    }

    private static AttackStarted attack(Blow... blows) {
        return new AttackStarted(7, place(1, -2, 3), place(4, -5, 6), List.of(blows));
    }

    private static SAttack packet(SAttack.Hit... hits) {
        return SAttack.builder()
                .attackerObjectId(7)
                .hit(hits[0])
                .extraHits(List.of(hits).subList(1, hits.length))
                .x(1)
                .y(-2)
                .z(3)
                .targetX(4)
                .targetY(-5)
                .targetZ(6)
                .build();
    }

    private static PlaceView place(int x, int y, int z) {
        final PlaceView place = mock(PlaceView.class);
        when(place.x()).thenReturn(x);
        when(place.y()).thenReturn(y);
        when(place.z()).thenReturn(z);
        return place;
    }
}
