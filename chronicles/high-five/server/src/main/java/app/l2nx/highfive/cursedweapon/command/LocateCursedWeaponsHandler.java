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
package app.l2nx.highfive.cursedweapon.command;

import app.l2nx.engine.core.session.command.ContextCommandHandler;
import app.l2nx.engine.core.session.command.ContextResolver;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated.Place;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
class LocateCursedWeaponsHandler implements ContextCommandHandler<Player, LocateCursedWeapons> {
    @Override
    public ContextResolver<Player> context() {
        return GameContexts.WORLD;
    }

    @Override
    public void handle(Player player, LocateCursedWeapons command) {
        final List<Place> places = CursedWeaponsManager.getInstance().getCursedWeapons().stream()
                .filter(weapon -> weapon.isActive() && (weapon.getWorldPosition() != null))
                .map(LocateCursedWeaponsHandler::place)
                .toList();
        // The client keeps its last marks when none has appeared, as it always did.
        if (!places.isEmpty()) {
            player.tell(new CursedWeaponsLocated(places));
        }
    }

    private static Place place(CursedWeapon weapon) {
        final Location location = weapon.getWorldPosition();
        return Place.builder()
                .itemTemplateId(weapon.getItemId())
                .held(weapon.isActivated())
                .x(location.getX())
                .y(location.getY())
                .z(location.getZ())
                .build();
    }
}
