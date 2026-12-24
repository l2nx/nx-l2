/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.AirshipDestinationsShown;
import app.l2nx.highfive.vehicle.view.BoatStarted;
import app.l2nx.highfive.vehicle.view.PassengerBoarded;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import app.l2nx.highfive.vehicle.view.VehicleStopped;
import app.l2nx.highfive.vehicle.view.VoyageAnnounced;
import app.l2nx.highfive.vehicle.view.WentAshore;
import app.l2nx.highfive.world.view.PlaceView;
import app.l2nx.protocol.game.p557.serverpackets.SSystemMsg;
import app.l2nx.protocol.game.p557.wire.SExAirshipInfo;
import app.l2nx.protocol.game.p557.wire.SExAirshipTeleportList;
import app.l2nx.protocol.game.p557.wire.SExGetoffAirship;
import app.l2nx.protocol.game.p557.wire.SExGetonAirship;
import app.l2nx.protocol.game.p557.wire.SExMoveToLocationAirship;
import app.l2nx.protocol.game.p557.wire.SExMoveToLocationInAirship;
import app.l2nx.protocol.game.p557.wire.SExStopMoveAirship;
import app.l2nx.protocol.game.p557.wire.SGetoffVehicle;
import app.l2nx.protocol.game.p557.wire.SGetonVehicle;
import app.l2nx.protocol.game.p557.wire.SMoveToLocationInVehicle;
import app.l2nx.protocol.game.p557.wire.SStopMoveInVehicle;
import app.l2nx.protocol.game.p557.wire.SVehicleDeparture;
import app.l2nx.protocol.game.p557.wire.SVehicleInfo;
import app.l2nx.protocol.game.p557.wire.SVehicleStart;
import java.util.List;
import org.springframework.stereotype.Component;

/** No real client confirms these packets. */
@Component
final class VehicleMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        VehicleShown.class,
                        event -> isBoat(event.kind()) ? boat(event.handle(), event.place()) : airship(event)),
                shared(BoatStarted.class, event -> new SVehicleStart(event.handle(), true)),
                shared(VehicleSailed.class, VehicleMappers::sailed),
                shared(VehicleStopped.class, VehicleMappers::stopped),
                shared(PassengerBoarded.class, VehicleMappers::boarded),
                shared(PassengerWalked.class, VehicleMappers::walked),
                shared(
                        PassengerStopped.class,
                        event -> SStopMoveInVehicle.builder()
                                .objectId(event.handle())
                                .vehicleId(event.vehicleHandle())
                                .x(event.x())
                                .y(event.y())
                                .z(event.z())
                                .heading(event.heading())
                                .build()),
                shared(WentAshore.class, VehicleMappers::ashore),
                shared(
                        AirshipDestinationsShown.class,
                        event -> new SExAirshipTeleportList(
                                event.dock(),
                                event.destinations().stream()
                                        .map(VehicleMappers::destination)
                                        .toList())),
                // This client has no known way to name the harbour as the speaker.
                shared(VoyageAnnounced.class, event -> new SSystemMsg(P557Messages.id(event.line()), List.of())));
    }

    private static SVehicleInfo boat(int handle, PlaceView place) {
        return SVehicleInfo.builder()
                .objectId(handle)
                .x(place.x())
                .y(place.y())
                .z(place.z())
                .heading(place.heading())
                .build();
    }

    private static SExAirshipInfo airship(VehicleShown event) {
        final VehicleShown.HelmView helm = event.helm();
        return SExAirshipInfo.builder()
                .objectId(event.handle())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .speed(event.speed())
                .rotationSpeed(event.rotationSpeed())
                .helm(
                        helm == null
                                ? null
                                : SExAirshipInfo.Helm.builder()
                                        .objectId(helm.handle())
                                        .captainId(helm.captain())
                                        .fuel(helm.fuel())
                                        .maxFuel(helm.maxFuel())
                                        .build())
                .build();
    }

    private static Object sailed(VehicleSailed event) {
        if (isBoat(event.kind())) {
            return SVehicleDeparture.builder()
                    .objectId(event.handle())
                    .speed(event.speed())
                    .rotationSpeed(event.rotationSpeed())
                    .targetX(event.x())
                    .targetY(event.y())
                    .targetZ(event.z())
                    .build();
        }
        return SExMoveToLocationAirship.builder()
                .objectId(event.handle())
                .targetX(event.x())
                .targetY(event.y())
                .targetZ(event.z())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .build();
    }

    private static Object stopped(VehicleStopped event) {
        if (isBoat(event.kind())) {
            return List.of(new SVehicleStart(event.handle(), false), boat(event.handle(), event.place()));
        }
        return SExStopMoveAirship.builder()
                .objectId(event.handle())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .build();
    }

    private static Object boarded(PassengerBoarded event) {
        if (isBoat(event.kind())) {
            return SGetonVehicle.builder()
                    .objectId(event.handle())
                    .vehicleId(event.vehicleHandle())
                    .x(event.x())
                    .y(event.y())
                    .z(event.z())
                    .build();
        }
        return SExGetonAirship.builder()
                .objectId(event.handle())
                .airshipId(event.vehicleHandle())
                .x(event.x())
                .y(event.y())
                .z(event.z())
                .build();
    }

    private static Object walked(PassengerWalked event) {
        if (isBoat(event.kind())) {
            return SMoveToLocationInVehicle.builder()
                    .objectId(event.handle())
                    .vehicleId(event.vehicleHandle())
                    .targetX(event.x())
                    .targetY(event.y())
                    .targetZ(event.z())
                    .x(event.originX())
                    .y(event.originY())
                    .z(event.originZ())
                    .build();
        }
        return SExMoveToLocationInAirship.builder()
                .objectId(event.handle())
                .airshipId(event.vehicleHandle())
                .targetX(event.x())
                .targetY(event.y())
                .targetZ(event.z())
                .heading(event.heading())
                .build();
    }

    private static Object ashore(WentAshore event) {
        if (isBoat(event.kind())) {
            return SGetoffVehicle.builder()
                    .objectId(event.handle())
                    .vehicleId(event.vehicleHandle())
                    .x(event.x())
                    .y(event.y())
                    .z(event.z())
                    .build();
        }
        return SExGetoffAirship.builder()
                .objectId(event.handle())
                .airshipId(event.vehicleHandle())
                .x(event.x())
                .y(event.y())
                .z(event.z())
                .build();
    }

    private static SExAirshipTeleportList.Destination destination(AirshipDestinationsShown.Destination destination) {
        return SExAirshipTeleportList.Destination.builder()
                .number(destination.number())
                .fuel(destination.fuel())
                .x(destination.x())
                .y(destination.y())
                .z(destination.z())
                .build();
    }

    private static boolean isBoat(VehicleKind kind) {
        return kind == VehicleKind.BOAT;
    }
}
