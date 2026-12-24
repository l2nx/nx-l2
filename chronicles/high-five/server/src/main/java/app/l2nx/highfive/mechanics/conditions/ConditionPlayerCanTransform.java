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
package app.l2nx.highfive.mechanics.conditions;

import app.l2nx.highfive.cursedweapon.CursedHolders;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.movement.Breath;
import app.l2nx.highfive.movement.Seats;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.shape.Shapes;

/**
 * Player Can Transform condition implementation.
 * @author Adry_85
 */
public class ConditionPlayerCanTransform extends Condition {
    private final boolean value;

    public ConditionPlayerCanTransform(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        boolean canTransform = true;
        final Player player = effector.controller();
        if ((player == null) || player.isAlikeDead() || CursedHolders.isHolder(player)) {
            canTransform = false;
        } else if (Seats.isSitting(player)) {
            player.tell(MessageKey.YOU_CANNOT_TRANSFORM_WHILE_SITTING);
            canTransform = false;
        } else if (Shapes.isTransformed(player) || Shapes.isInStance(player)) {
            player.tell(MessageKey.YOU_ALREADY_POLYMORPHED_AND_CANNOT_POLYMORPH_AGAIN);
            canTransform = false;
        } else if (Breath.isHeld(player)) {
            player.tell(MessageKey.YOU_CANNOT_POLYMORPH_INTO_THE_DESIRED_FORM_IN_WATER);
            canTransform = false;
        } else if (player.isFlyingMounted() || player.isMounted()) {
            player.tell(MessageKey.YOU_CANNOT_POLYMORPH_WHILE_RIDING_A_PET);
            canTransform = false;
        } else if (EventPlayers.isRegistered(player)) {
            player.tell(ServerText.CANNOT_TRANSFORM_IN_EVENT);
            canTransform = false;
        }

        return value == canTransform;
    }
}
