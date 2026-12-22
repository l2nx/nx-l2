/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
