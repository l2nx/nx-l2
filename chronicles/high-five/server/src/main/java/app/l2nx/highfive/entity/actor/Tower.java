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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.world.combat.Disposition;

/**
 * This class is a super-class for ControlTower and FlameTower.
 * @author Zoey76
 */
@SingleWriter
public abstract class Tower extends Npc {
    public Tower(NpcTemplate template) {
        super(template);
        setDisposition(Disposition.FEATURE);
        setInvul(false);
    }

    @Override
    public boolean canBeAttacked() {
        WorldPartition.assertOwner();
        return (getCastle() != null)
                && (getCastle().getResidenceId() > 0)
                && getCastle().getSiege().isInProgress();
    }

    @Override
    public boolean isAutoAttackable(Creature attacker) {
        WorldPartition.assertOwner();
        return (attacker != null)
                && attacker.isPlayer()
                && (getCastle() != null)
                && (getCastle().getResidenceId() > 0)
                && getCastle().getSiege().isInProgress()
                && getCastle().getSiege().checkIsAttacker(attacker.asPlayer().getClan());
    }

    @Override
    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        if (!canTarget(player)) {
            return;
        }

        if (this != player.getTarget()) {
            player.setTarget(this);
        } else if (interact
                && isAutoAttackable(player)
                && (Math.abs(player.getZ() - getZ()) < 100)
                && Geo.canSee(player, this)) {
            player.getAI().setIntentionAttack(this);
        }

        player.sendPacket(ActionFailed.STATIC_PACKET);
    }

    @Override
    public void onForcedAttack(Player player) {
        WorldPartition.assertOwner();
        onAction(player);
    }
}
