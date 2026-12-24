/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import org.springframework.stereotype.Component;

@Component
class WalkOnAirshipHandler implements ContextCommandHandler<Player, WalkOnAirship> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, WalkOnAirship command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            return;
        }

        if ((command.x() == command.originX())
                && (command.y() == command.originY())
                && (command.z() == command.originZ())) {
            if (Vehicle.isAboard(player)) {
                player.tell(PassengerStopped.of(player, command.airshipHandle()));
            }
            return;
        }

        if (isShooting(player)
                || player.isSitting()
                || player.isMovementDisabled()
                || !Vehicle.isOnAirship(player)
                || (Vehicle.of(player).getObjectId() != command.airshipHandle())
                || !Vehicle.isOnDeck(command.x(), command.y(), command.z())) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        Vehicle.of(player).setOnDeck(player, new Location(command.x(), command.y(), command.z()));
        Replication.emit(
                player,
                PassengerWalked.builder()
                        .handle(player.getObjectId())
                        .vehicleHandle(command.airshipHandle())
                        .kind(VehicleKind.AIRSHIP)
                        .x(command.x())
                        .y(command.y())
                        .z(command.z())
                        .originX(command.originX())
                        .originY(command.originY())
                        .originZ(command.originZ())
                        .heading(player.getHeading())
                        .build());
    }

    private static boolean isShooting(Player player) {
        return player.isAttackingNow()
                && (player.getActiveWeaponItem() != null)
                && (player.getActiveWeaponItem().getItemType() == WeaponType.BOW);
    }
}
