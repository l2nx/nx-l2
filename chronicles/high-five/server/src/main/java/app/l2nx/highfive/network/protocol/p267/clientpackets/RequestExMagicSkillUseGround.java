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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;

/**
 * Format:(ch) dddddc
 * @author -Wooden-
 */
public class RequestExMagicSkillUseGround extends ClientPacket {
    private int x;
    private int y;
    private int z;
    private int skillId;
    private boolean ctrlPressed;
    private boolean shiftPressed;

    @Override
    protected void readImpl() {
        x = readInt();
        y = readInt();
        z = readInt();
        skillId = readInt();
        ctrlPressed = readInt() != 0;
        shiftPressed = readByte() != 0;
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Skill skill = player.getKnownSkill(skillId);
        final Location point = GroundPoint.onTheMap(x, y, z);
        if ((skill == null) || (skill.getTargetType() != TargetType.GROUND) || (point == null)) {
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        if (!SkillRequest.isAllowed(player, skill)) {
            return;
        }

        player.onActionRequest();
        GroundPoint.cast(player, skill, point, ctrlPressed, shiftPressed);
    }
}
