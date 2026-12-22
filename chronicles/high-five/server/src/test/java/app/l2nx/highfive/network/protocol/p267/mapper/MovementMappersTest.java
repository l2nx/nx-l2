/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.codec.Frames;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SMoveToPawn;
import app.l2nx.protocol.game.p267.serverpackets.SStopMove;
import app.l2nx.protocol.game.p267.serverpackets.STeleportToLocation;
import app.l2nx.protocol.game.p267.serverpackets.SValidateLocation;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.UnpooledByteBufAllocator;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovementMappersTest {
    private static final int HANDLE = 0x10000001;

    private record Place(int x, int y, int z, int heading) implements PlaceView {
        @Override
        public Integer vehicle() {
            return null;
        }
    }

    private static Object packet(ViewEvent event) {
        return Rows.packet(new MovementMappers().rows(), event);
    }

    private static Object started(Destination destination) {
        return packet(MovementStarted.builder()
                .handle(HANDLE)
                .place(new Place(1, -2, 3, 4))
                .destination(destination)
                .build());
    }

    @Test
    void started_shouldGoFromThePlaceToThePoint() {
        assertThat(started(Destination.Point.builder().x(7).y(-8).z(9).build()))
                .isEqualTo(SMoveToLocation.builder()
                        .objectId(HANDLE)
                        .targetX(7)
                        .targetY(-8)
                        .targetZ(9)
                        .originX(1)
                        .originY(-2)
                        .originZ(3)
                        .build());
    }

    @Test
    void started_shouldStopBeforeTheTarget() {
        assertThat(started(Destination.Target.builder()
                        .handle(5)
                        .distance(40)
                        .place(new Place(7, -8, 9, 0))
                        .build()))
                .isEqualTo(SMoveToPawn.builder()
                        .objectId(HANDLE)
                        .targetObjectId(5)
                        .distance(40)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .targetX(7)
                        .targetY(-8)
                        .targetZ(9)
                        .build());
    }

    @Test
    void stopped_shouldCarryThePlaceAndTheHeading() {
        assertThat(packet(new MovementStopped(HANDLE, new Place(1, -2, 3, 4))))
                .isEqualTo(SStopMove.builder()
                        .objectId(HANDLE)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .heading(4)
                        .build());
    }

    @Test
    void teleported_shouldCarryTheNewPlace() {
        final Teleported event =
                Teleported.builder().handle(HANDLE).x(7).y(-8).z(9).heading(4).build();

        assertThat(packet(event))
                .isEqualTo(STeleportToLocation.builder()
                        .objectId(HANDLE)
                        .x(7)
                        .y(-8)
                        .z(9)
                        .heading(4)
                        .build());
    }

    @Test
    void running_shouldBeItsOwnPacket() {
        assertThat(changeMoveType(true)).isEqualTo("28" + "01000010" + "01000000" + "00000000");
        assertThat(changeMoveType(false)).isEqualTo("28" + "01000010" + "00000000" + "00000000");
    }

    private static String changeMoveType(boolean running) {
        final ByteBuf frame = new P267Mappers(List.of(), List.of(new MovementMappers()))
                .serialize(
                        new RunningChanged(HANDLE, running), mock(GameClient.class), UnpooledByteBufAllocator.DEFAULT)
                .getFirst();
        try {
            return ByteBufUtil.hexDump(frame, Frames.HEADER, frame.readableBytes() - Frames.HEADER);
        } finally {
            frame.release();
        }
    }

    @Test
    void corrected_shouldCarryThePlaceOfTheObject() {
        final PositionCorrected event = PositionCorrected.builder()
                .handle(HANDLE)
                .x(1)
                .y(-2)
                .z(3)
                .heading(4)
                .build();

        assertThat(packet(event))
                .isEqualTo(SValidateLocation.builder()
                        .objectId(HANDLE)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .heading(4)
                        .build());
    }
}
