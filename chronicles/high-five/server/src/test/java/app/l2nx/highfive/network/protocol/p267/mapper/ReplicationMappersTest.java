/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.DoorShown;
import app.l2nx.highfive.replication.view.EmitterSwitched;
import app.l2nx.highfive.replication.view.FenceShown;
import app.l2nx.highfive.replication.view.HealthShown;
import app.l2nx.highfive.replication.view.StaticObjectShown;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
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

    private static List<String> frames(ViewEvent event) {
        return new P267Mappers(List.of(), List.of(new ReplicationMappers()))
                .serialize(event, mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT).stream()
                        .map(ReplicationMappersTest::hex)
                        .toList();
    }

    private static String hex(ByteBuf frame) {
        try {
            return ByteBufUtil.hexDump(frame, 2, frame.readableBytes() - 2);
        } finally {
            frame.release();
        }
    }

    @Test
    void despawned_shouldBeTheDeleteObjectOfTheHandle() {
        assertThat(frames(new Despawned(0x10000001))).containsExactly("0801000010" + "01000000");
    }

    @Test
    void door_shouldBeTheObjectAndThenItsStatus() {
        assertThat(frames(GATE))
                .containsExactly(
                        "9f111f2501010000100100000001000000010000000100000001000000ee020000e80300000100000002000000",
                        "4d01000010010000000200000001000000111f2501ee020000e8030000");
    }

    @Test
    void health_shouldBeTheMaximumAndThenTheHp() {
        assertThat(frames(new HealthShown(0x10000001, 150, 300)))
                .containsExactly("1801000010" + "02000000" + "0a0000002c010000" + "0900000096000000");
    }

    @Test
    void staticObject_shouldBeATargetWithoutHp() {
        final StaticObjectShown sign = StaticObjectShown.builder()
                .handle(7)
                .staticId(24190101)
                .meshIndex(1)
                .build();

        assertThat(frames(sign))
                .containsExactly(
                        "9f951c710107000000000000000100000001000000000000000000000000000000000000000000000000000000");
    }

    @Test
    void fence_shouldBeOnePacketPerLayer() {
        assertThat(frames(FENCE))
                .containsExactly(
                        "fe0300050000000200000001000000feffffff0300000064000000c8000000",
                        "fe0300060000000200000001000000feffffff0300000064000000c8000000");
    }

    @Test
    void emitter_shouldBeSwitchedByItsId() {
        assertThat(frames(new EmitterSwitched(17, true))).containsExactly("cf1100000001");
    }
}
