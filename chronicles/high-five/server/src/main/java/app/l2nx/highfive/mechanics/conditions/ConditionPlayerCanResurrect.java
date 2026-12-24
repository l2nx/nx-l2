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

import app.l2nx.highfive.combat.Resurrections;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.siege.Raises;

/**
 * Player Can Resurrect condition implementation.
 * @author UnAfraid
 */
public class ConditionPlayerCanResurrect extends Condition {
    private final boolean value;

    public ConditionPlayerCanResurrect(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        // Need skill rework for fix that properly.
        if (skill.getAffectRange() > 0) {
            return true;
        }

        if (effected == null) {
            return false;
        }

        boolean canResurrect = true;
        if (effected instanceof Player player) {
            if (!player.isDead()) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
                    msg.skill(skill.getId(), skill.getLevel());
                    effector.tell(msg.build());
                }
            } else if (player.isResurrectionBlocked()) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    effector.tell(MessageKey.REJECT_RESURRECTION);
                }
            } else if (Resurrections.isOffered(player)) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    effector.tell(MessageKey.RESURRECTION_HAS_ALREADY_BEEN_PROPOSED);
                }
            } else {
                canResurrect = isAllowedHere(effector, player, skill);
            }
        } else if (effected.isSummon()) {
            final Summon summon = effected.asSummon();
            final Player player = summon.getOwner();
            if (!summon.isDead()) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    final MessageShownBuilder msg =
                            MessageShown.builder(MessageKey.S1_CANNOT_BE_USED_DUE_TO_UNSUITABLE_TERMS);
                    msg.skill(skill.getId(), skill.getLevel());
                    effector.tell(msg.build());
                }
            } else if (summon.isResurrectionBlocked()) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    effector.tell(MessageKey.REJECT_RESURRECTION);
                }
            } else if ((player != null) && Resurrections.isOfferedForThePet(player)) {
                canResurrect = false;
                if (effector.isPlayer()) {
                    effector.tell(
                            MessageKey
                                    .RESURRECTION_HAS_ALREADY_BEEN_PROPOSED); // Resurrection is already been proposed.
                }
            } else {
                canResurrect = isAllowedHere(effector, summon, skill);
            }
        }

        return value == canResurrect;
    }

    private static boolean isAllowedHere(Creature healer, Playable dead, Skill skill) {
        final MessageKey refusal = Raises.refusal(dead, skill);
        if (refusal != null) {
            healer.tell(refusal);
        }
        return refusal == null;
    }
}
