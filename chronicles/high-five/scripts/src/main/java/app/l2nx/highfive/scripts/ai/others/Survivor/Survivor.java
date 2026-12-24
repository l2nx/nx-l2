/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.ai.others.Survivor;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Gracia Survivor teleport AI.<br>
 * Original Jython script by Kerberos.
 *
 * @author Plim
 */
@RequiredArgsConstructor
public final class Survivor implements Script {
    private static final int SURVIVOR = 32632;
    private static final int MIN_LEVEL = 74;
    private static final int PRICE = 150000;
    private static final Location GLUDIO_AIRSHIP_WHARF = new Location(-149406, 255247, -80);

    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(SURVIVOR).talk(talk -> talk.open("32632-1.htm")).link("32632-2.htm", this::leave);
    }

    private void leave(Click click) {
        final Player player = click.player();
        if (player.getLevel() < MIN_LEVEL) {
            click.open("32632-3.htm");
        } else if (!items.take(player, Inventory.ADENA_ID, PRICE)) {
            click.open("32632-2.htm");
        } else {
            movements.teleport(player, GLUDIO_AIRSHIP_WHARF, GLUDIO_AIRSHIP_WHARF.getInstanceId());
        }
    }
}
