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
package app.l2nx.highfive.entity.actor.instance;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * Olympiad NPCs Instance
 * @author godson
 */
@SingleWriter
public class OlympiadManager extends Npc {
    public OlympiadManager(NpcTemplate template) {
        super(template);
        setInstanceType(InstanceType.OlympiadManager);
    }

    public void showChatWindow(Player player, int value, String suffix) {
        WorldPartition.assertOwner();
        String filename = Olympiad.OLYMPIAD_HTML_PATH;
        filename += "noble_desc" + value;
        filename += (suffix != null) ? suffix + ".htm" : ".htm";
        if (filename.equals(Olympiad.OLYMPIAD_HTML_PATH + "noble_desc0.htm")) {
            filename = Olympiad.OLYMPIAD_HTML_PATH + "noble_main.htm";
        }

        showChatWindow(player, filename);
    }
}
