/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import app.l2nx.protocol.game.p557.wire.SExColosseumFenceInfo;
import app.l2nx.protocol.game.p557.wire.SStaticObjectInfo;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReplicationMappersTest {
    private static final DoorShown GATE = DoorShown.builder()
            .handle(0x10000001)
            .doorId(19210001)
            .meshIndex(1)
            .targetable(true)
            .enemy(true)
            .showHp(true)
            .hp(750)
            .maxHp(1_000)
            .damage(2)
            .build();
    private static final FenceShown FENCE = FenceShown.builder()
            .handles(List.of(5, 6))
            .state(FenceState.CLOSED)
            .x(1)
            .y(-2)
            .z(3)
            .width(100)
            .length(200)
            .build();

    private static Object packet(ViewEvent event) {
        return Rows.packet(new ReplicationMappers().rows(), event);
    }

    @Test
    void door_shouldCarryItsStateInTheObjectAlone() {
        assertThat(packet(GATE))
                .isEqualTo(SStaticObjectInfo.builder()
                        .staticId(19210001)
                        .objectId(0x10000001)
                        .type(1)
                        .targetable(true)
                        .meshIndex(1)
                        .closed(true)
                        .enemy(true)
                        .hp(750)
                        .maxHp(1_000)
                        .showHp(true)
                        .damage(2)
                        .build());
    }

    @Test
    void staticObject_shouldBeATargetWithoutHp() {
        assertThat(packet(
                        StaticObjectShown.builder().handle(7).staticId(24190101).build()))
                .isEqualTo(SStaticObjectInfo.builder()
                        .staticId(24190101)
                        .objectId(7)
                        .targetable(true)
                        .build());
    }

    @Test
    void fence_shouldBeOnePacketPerLayer() {
        final SExColosseumFenceInfo layer = SExColosseumFenceInfo.builder()
                .objectId(5)
                .state(2)
                .x(1)
                .y(-2)
                .z(3)
                .width(100)
                .length(200)
                .build();

        assertThat(packet(FENCE))
                .isEqualTo(List.of(layer, layer.toBuilder().objectId(6).build()));
    }
}
