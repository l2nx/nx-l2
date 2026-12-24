/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.vehicle.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.item.type.WeaponType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.Boarding;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.PassengerStopped;
import app.l2nx.highfive.vehicle.view.PassengerWalked;
import org.springframework.stereotype.Component;

@Component
class WalkOnBoatHandler implements ContextCommandHandler<Player, WalkOnBoat> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, WalkOnBoat command) {
        if (!player.getClient().getFloodProtectors().admits(PacketLimit.DECK)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if ((PlayerConfig.PLAYER_MOVEMENT_BLOCK_TIME > 0)
                && !player.isGM()
                && (player.getNotMoveUntil() > ClockBridge.gameMillis())) {
            player.tell(MessageKey.CANNOT_MOVE_WHILE_SPEAKING_TO_NPC);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if ((command.x() == command.originX())
                && (command.y() == command.originY())
                && (command.z() == command.originZ())) {
            if (Vehicle.isAboard(player)) {
                player.tell(PassengerStopped.of(player, command.boatHandle()));
            }
            return;
        }

        if (player.isAttackingNow()
                && (player.getActiveWeaponItem() != null)
                && (player.getActiveWeaponItem().getItemType() == WeaponType.BOW)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (player.isSitting()
                || player.isMovementDisabled()
                || (player.getStat().getMoveSpeed() <= 0)) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (player.hasSummon()) {
            player.tell(
                    MessageKey
                            .YOU_SHOULD_RELEASE_YOUR_PET_OR_SERVITOR_SO_THAT_IT_DOES_NOT_FALL_OFF_OF_THE_BOAT_AND_DROWN);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (player.isTransformed()) {
            player.tell(MessageKey.YOU_CANNOT_POLYMORPH_WHILE_RIDING_A_BOAT);
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (!Vehicle.isOnDeck(command.x(), command.y(), command.z())
                || !Vehicle.isOnDeck(command.originX(), command.originY(), command.originZ())) {
            player.tell(ActionCancelled.INSTANCE);
            return;
        }

        if (Vehicle.isOnBoat(player) && (Vehicle.of(player).getObjectId() == command.boatHandle())) {
            Vehicle.of(player).setOnDeck(player, new Location(command.x(), command.y(), command.z()));
        } else {
            final Vehicle boat = BoatManager.getInstance().getBoat(command.boatHandle());
            if ((boat == null) || !Boarding.admits(boat, player)) {
                player.tell(ActionCancelled.INSTANCE);
                return;
            }
            Boarding.expect(
                    boat,
                    player,
                    Math.hypot((double) command.x() - command.originX(), (double) command.y() - command.originY()));
        }

        Replication.emit(
                player,
                PassengerWalked.builder()
                        .handle(player.getObjectId())
                        .vehicleHandle(command.boatHandle())
                        .kind(VehicleKind.BOAT)
                        .x(command.x())
                        .y(command.y())
                        .z(command.z())
                        .originX(command.originX())
                        .originY(command.originY())
                        .originZ(command.originZ())
                        .heading(player.getHeading())
                        .build());
    }
}
