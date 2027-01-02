/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.Posture;
import app.l2nx.highfive.movement.view.Flown;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.movement.view.PostureChanged;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.movement.view.SeatTaken;
import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.highfive.movement.view.TurnEnded;
import app.l2nx.highfive.movement.view.TurnStarted;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.network.protocol.Rows;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SMoveToLocation;
import app.l2nx.protocol.game.p557.serverpackets.SStopMove;
import app.l2nx.protocol.game.p557.serverpackets.STeleportToLocation;
import app.l2nx.protocol.game.p557.serverpackets.SValidateLocation;
import app.l2nx.protocol.game.p557.wire.SChairSit;
import app.l2nx.protocol.game.p557.wire.SChangeMoveType;
import app.l2nx.protocol.game.p557.wire.SChangeWaitType;
import app.l2nx.protocol.game.p557.wire.SExRotation;
import app.l2nx.protocol.game.p557.wire.SFlyToLocation;
import app.l2nx.protocol.game.p557.wire.SMoveToPawn;
import app.l2nx.protocol.game.p557.wire.SStartRotation;
import app.l2nx.protocol.game.p557.wire.SStopRotation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
                        .x(1)
                        .y(-2)
                        .z(3)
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

    @ParameterizedTest
    @CsvSource({"THROW_UP, 0", "THROW_HORIZONTAL, 1", "DUMMY, 2", "CHARGE, 3"})
    void flown_shouldHaveTheSpeedOfItsGesture(FlyType way, int type) {
        assertThat(packet(new Flown(HANDLE, 7, -8, 9, 1, -2, 3, way)))
                .isEqualTo(new SFlyToLocation(HANDLE, 7, -8, 9, 1, -2, 3, type, 0, 0, 333));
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
    void posture_shouldBeTheNumberAndThePlace() {
        assertThat(packet(new PostureChanged(HANDLE, Posture.GETS_UP, new Place(1, -2, 3, 4))))
                .isEqualTo(SChangeWaitType.builder()
                        .objectId(HANDLE)
                        .type(3)
                        .x(1)
                        .y(-2)
                        .z(3)
                        .build());
        assertThat(packet(new SeatTaken(HANDLE, 24_190_101))).isEqualTo(new SChairSit(HANDLE, 24_190_101));
        assertThat(packet(new Turned(HANDLE, 4))).isEqualTo(new SExRotation(HANDLE, 4));
        assertThat(packet(new TurnStarted(HANDLE, 4, -1, 0))).isEqualTo(new SStartRotation(HANDLE, 4, -1, 0));
        assertThat(packet(new TurnEnded(HANDLE, 4, 0))).isEqualTo(new SStopRotation(HANDLE, 4, 0));
    }

    @Test
    void running_shouldBeItsOwnPacket() {
        assertThat(packet(new RunningChanged(HANDLE, true))).isEqualTo(new SChangeMoveType(HANDLE, true));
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
