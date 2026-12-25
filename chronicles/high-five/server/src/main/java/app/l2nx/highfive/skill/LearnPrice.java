/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.mechanics.skill.CommonSkill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import java.util.List;

/**
 * What a player pays for a skill now. The windows and the learning itself ask here, so none can name another price.
 *
 * @param points SP, or the reputation of the clan
 */
public record LearnPrice(int points, List<ItemHolder> items) {
    public LearnPrice {
        items = List.copyOf(items);
    }

    public static LearnPrice of(Player player, SkillTreeKind kind, SkillLearn learn) {
        return new LearnPrice(
                kind == SkillTreeKind.CLASS
                        ? learn.getCalculatedLevelUpSp(player.getPlayerClass(), SkillLearning.classOf(player))
                        : learn.getLevelUpSp(),
                asksForItems(kind, learn) ? List.copyOf(learn.getRequiredItems()) : List.of());
    }

    private static boolean asksForItems(SkillTreeKind kind, SkillLearn learn) {
        final SkillLearningSettings settings = GameSettings.SKILL_LEARNING.get();
        if (kind == SkillTreeKind.PLEDGE) {
            return settings.clanNeedsItems();
        }
        return settings.divineInspirationNeedsBook() || (learn.getSkillId() != CommonSkill.DIVINE_INSPIRATION.getId());
    }
}
