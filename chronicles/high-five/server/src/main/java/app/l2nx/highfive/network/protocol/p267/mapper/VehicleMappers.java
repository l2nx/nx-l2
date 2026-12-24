/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAirShipInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExAirShipTeleportList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetOffAirShip;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExGetOnAirShip;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMoveToLocationAirShip;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExMoveToLocationInAirShip;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExStopMoveAirShip;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetOffVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.GetOnVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.MoveToLocationInVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.StopMoveInVehicle;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleDeparture;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.VehicleStarted;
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
import app.l2nx.protocol.game.p267.ChatChannel;
import app.l2nx.protocol.game.p267.serverpackets.SSay2;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class VehicleMappers implements P267Table {
    /** Who speaks, as a system string of the client. */
    private static final int HARBOUR = 801;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(
                        VehicleShown.class,
                        event -> isBoat(event.kind()) ? new VehicleInfo(event) : new ExAirShipInfo(event)),
                shared(BoatStarted.class, event -> new VehicleStarted(event.handle(), true)),
                shared(
                        VehicleSailed.class,
                        event -> isBoat(event.kind())
                                ? new VehicleDeparture(event)
                                : new ExMoveToLocationAirShip(event)),
                shared(VehicleStopped.class, VehicleMappers::stopped),
                shared(
                        PassengerBoarded.class,
                        event -> isBoat(event.kind()) ? new GetOnVehicle(event) : new ExGetOnAirShip(event)),
                shared(
                        PassengerWalked.class,
                        event -> isBoat(event.kind())
                                ? new MoveToLocationInVehicle(event)
                                : new ExMoveToLocationInAirShip(event)),
                shared(PassengerStopped.class, StopMoveInVehicle::new),
                shared(
                        WentAshore.class,
                        event -> isBoat(event.kind()) ? new GetOffVehicle(event) : new ExGetOffAirShip(event)),
                shared(AirshipDestinationsShown.class, ExAirShipTeleportList::new),
                shared(
                        VoyageAnnounced.class,
                        event -> SSay2.builder()
                                .channel(ChatChannel.BOAT)
                                .senderNameId(HARBOUR)
                                .messageId(P267Messages.id(event.line()).getId())
                                .build()));
    }

    private static Object stopped(VehicleStopped event) {
        if (!isBoat(event.kind())) {
            return new ExStopMoveAirShip(event);
        }
        final VehicleShown shown = VehicleShown.builder()
                .handle(event.handle())
                .kind(event.kind())
                .place(event.place())
                .build();
        return List.of(new VehicleStarted(event.handle(), false), new VehicleInfo(shown));
    }

    private static boolean isBoat(VehicleKind kind) {
        return kind == VehicleKind.BOAT;
    }
}
