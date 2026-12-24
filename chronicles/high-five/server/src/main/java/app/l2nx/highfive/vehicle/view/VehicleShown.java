/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
