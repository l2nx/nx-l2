/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SExCursedWeaponList;
import app.l2nx.protocol.game.p557.wire.SExExistingCursedWeaponLocation;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CursedWeaponMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(CursedWeaponsListed.class, event -> new SExCursedWeaponList(event.itemTemplateIds())),
                shared(CursedWeaponsLocated.class, CursedWeaponMappers::places));
    }

    private static SExExistingCursedWeaponLocation places(CursedWeaponsLocated event) {
        return new SExExistingCursedWeaponLocation(event.places().stream()
                .map(place -> SExExistingCursedWeaponLocation.Weapon.builder()
                        .itemId(place.itemTemplateId())
                        .held(place.held())
                        .x(place.x())
                        .y(place.y())
                        .z(place.z())
                        .build())
                .toList());
    }
}
