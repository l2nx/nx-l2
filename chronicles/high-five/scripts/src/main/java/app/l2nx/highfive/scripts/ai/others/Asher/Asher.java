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
package app.l2nx.highfive.scripts.ai.others.Asher;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Click;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * The gatekeeper Asher takes players to one place, for a price.
 *
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Asher implements Script {
    private static final int ASHER = 32714;
    private static final Location DESTINATION = new Location(43835, -47749, -792);
    private static final int PRICE = 50_000;

    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(ASHER).firstTalk("32714.html").pages("32714-01.html").link("teleport", this::teleport);
    }

    private void teleport(Click click) {
        if (items.take(click.player(), Inventory.ADENA_ID, PRICE)) {
            movements.teleport(click.player(), DESTINATION);
        } else {
            click.open("32714-02.html");
        }
    }
}
