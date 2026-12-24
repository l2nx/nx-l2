/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.instance.AirShip;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/** @param helm {@code null} for a vehicle that nobody steers */
@Builder(toBuilder = true)
public record VehicleShown(int handle, VehicleKind kind, PlaceView place, int speed, int rotationSpeed, HelmView helm)
        implements VehicleEvent {
    /** @param captain its handle, {@code null} while the helm is free */
    @Builder(toBuilder = true)
    public record HelmView(int handle, Integer captain, int fuel, int maxFuel) {}

    public static VehicleShown of(Boat boat) {
        return VehicleShown.builder()
                .handle(boat.getObjectId())
                .kind(VehicleKind.BOAT)
                .place(new ObjectPlace(boat))
                .speed((int) boat.getStat().getMoveSpeed())
                .rotationSpeed((int) boat.getStat().getRotationSpeed())
                .build();
    }

    public static VehicleShown of(AirShip airship) {
        return VehicleShown.builder()
                .handle(airship.getObjectId())
                .kind(VehicleKind.AIRSHIP)
                .place(new ObjectPlace(airship))
                .speed((int) airship.getStat().getMoveSpeed())
                .rotationSpeed((int) airship.getStat().getRotationSpeed())
                .helm(helm(airship))
                .build();
    }

    private static HelmView helm(AirShip airship) {
        if (airship.getHelmObjectId() == 0) {
            return null;
        }
        return HelmView.builder()
                .handle(airship.getHelmObjectId())
                .captain(airship.getCaptainId() == 0 ? null : airship.getCaptainId())
                .fuel(airship.getFuel())
                .maxFuel(airship.getMaxFuel())
                .build();
    }
}
