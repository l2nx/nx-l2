/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.world.view.PlaceView;

/** Where the others see a player: on a boat or an airship the place on its deck, else the place in the world. */
public record PlayerPlace(Player player) implements PlaceView {
    @Override
    public int x() {
        return aboard() ? player.getInVehiclePosition().getX() : player.getX();
    }

    @Override
    public int y() {
        return aboard() ? player.getInVehiclePosition().getY() : player.getY();
    }

    @Override
    public int z() {
        return aboard() ? player.getInVehiclePosition().getZ() : player.getZ();
    }

    @Override
    public int heading() {
        return player.getHeading();
    }

    @Override
    public Integer vehicle() {
        return aboard() ? player.getVehicle().getObjectId() : null;
    }

    private boolean aboard() {
        return player.getVehicle() != null && player.getInVehiclePosition() != null;
    }
}
