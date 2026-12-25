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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import java.util.List;

/**
 * Checks Sweeper conditions:
 * <ul>
 * <li>Minimum checks, player not null, skill not null.</li>
 * <li>Checks if the target isn't null, is dead and spoiled.</li>
 * <li>Checks if the sweeper player is the target spoiler, or is in the spoiler party.</li>
 * <li>Checks if the corpse is too old.</li>
 * <li>Checks inventory limit and weight max load won't be exceed after sweep.</li>
 * </ul>
 * If two or more conditions aren't meet at the same time, one message per condition will be shown.
 * @author Zoey76
 */
public class ConditionPlayerCanSweep extends Condition {
    private final boolean value;

    public ConditionPlayerCanSweep(boolean value) {
        this.value = value;
    }

    @Override
    public boolean testImpl(Creature effector, Damageable effected, Skill skill, ItemTemplate item) {
        boolean canSweep = false;
        if ((effector instanceof Player sweeper) && (skill != null)) {
            final List<WorldObject> targets = skill.getTargetList(sweeper);
            if (targets != null) {
                Attackable target;
                for (WorldObject objTarget : targets) {
                    if ((objTarget != null) && objTarget.isAttackable()) {
                        target = objTarget.asAttackable();
                        if (target.isDead()) {
                            if (target.isSpoiled()) {
                                canSweep = target.checkSpoilOwner(sweeper, true);
                                canSweep &= !target.isOldCorpse(
                                        sweeper,
                                        (int) GameSettings.MONSTER
                                                .get()
                                                .corpse()
                                                .unusableBefore()
                                                .toMillis(),
                                        true);
                                canSweep &= sweeper.getInventory()
                                        .checkInventorySlotsAndWeight(target.getSpoilLootItems(), true, true);
                            } else {
                                sweeper.tell(MessageKey.SWEEPER_FAILED_TARGET_NOT_SPOILED);
                            }
                        }
                    }
                }
            }
        }

        return value == canSweep;
    }
}
