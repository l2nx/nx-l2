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
package app.l2nx.highfive.scripts.ai.others.TeleportWithCharm;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.Talk;
import app.l2nx.highfive.world.movement.Movements;
import lombok.RequiredArgsConstructor;

/**
 * Wirphy and Tamil teleport to Gludio for a token or a charm of the gatekeeper.
 *
 * @author Plim
 */
@RequiredArgsConstructor
public final class TeleportWithCharm implements Script {
    private static final int WHIRPY = 30540;
    private static final int TAMIL = 30576;
    private static final int ORC_GATEKEEPER_CHARM = 1658;
    private static final int DWARF_GATEKEEPER_TOKEN = 1659;

    private static final Location GLUDIO = new Location(-80826, 149775, -3043);

    private final Items items;
    private final Movements movements;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(WHIRPY).talk(talk -> teleportFor(talk, DWARF_GATEKEEPER_TOKEN, "30540-01.htm"));
        on.npc(TAMIL).talk(talk -> teleportFor(talk, ORC_GATEKEEPER_CHARM, "30576-01.htm"));
    }

    private void teleportFor(Talk talk, int item, String pageWithout) {
        final Player player = talk.player();
        if (!items.has(player, item)) {
            talk.open(pageWithout);
            return;
        }
        items.take(player, item, 1);
        movements.teleport(player, GLUDIO, 0);
    }
}
