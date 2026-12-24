/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.view;

import app.l2nx.highfive.entity.ObjectPlace;
import app.l2nx.highfive.entity.actor.Helm;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.view.MovementEvent;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.world.view.PlaceView;
import lombok.Builder;

/** @param helm {@code null} for a vehicle that nobody steers */
@Builder(toBuilder = true)
public record VehicleShown(int handle, VehicleKind kind, PlaceView place, int speed, int rotationSpeed, HelmView helm)
        implements MovementEvent {
    /** @param captain its handle, {@code null} while the helm is free */
    @Builder(toBuilder = true)
    public record HelmView(int handle, Integer captain, int fuel, int maxFuel) {}

    public static VehicleShown of(Vehicle vehicle) {
        return VehicleShown.builder()
                .handle(vehicle.getObjectId())
                .kind(vehicle.kind())
                .place(new ObjectPlace(vehicle))
                .speed((int) vehicle.speed())
                .rotationSpeed(vehicle.rotationSpeed())
                .helm(vehicle.helm() == null ? null : view(vehicle.helm()))
                .build();
    }

    private static HelmView view(Helm helm) {
        return HelmView.builder()
                .handle(helm.handle())
                .captain(helm.captain() == null ? null : helm.captain().getObjectId())
                .fuel(helm.fuel())
                .maxFuel(Helm.MAX_FUEL)
                .build();
    }
}
