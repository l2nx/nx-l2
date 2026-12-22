/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.cursedweapon.view.CursedWeaponsListed;
import app.l2nx.highfive.cursedweapon.view.CursedWeaponsLocated;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExCursedWeaponList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExCursedWeaponLocation;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class CursedWeaponMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(CursedWeaponsListed.class, ExCursedWeaponList::new),
                shared(CursedWeaponsLocated.class, ExCursedWeaponLocation::new));
    }
}
