/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.network.protocol.ViewMapping;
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
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

// TODO: this client sees no ships yet.
@Component
final class VehicleMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return Stream.<Class<? extends ViewEvent>>of(
                        AirshipDestinationsShown.class,
                        BoatStarted.class,
                        PassengerBoarded.class,
                        PassengerStopped.class,
                        PassengerWalked.class,
                        VehicleSailed.class,
                        VehicleShown.class,
                        VehicleStopped.class,
                        VoyageAnnounced.class,
                        WentAshore.class)
                .<ViewMapping<?>>map(event -> shared(event, _ -> null))
                .toList();
    }
}
