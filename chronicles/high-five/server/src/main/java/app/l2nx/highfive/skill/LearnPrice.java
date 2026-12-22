/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.config.PlayerConfig;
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
                        ? learn.getCalculatedLevelUpSp(player.getPlayerClass(), player.getLearningClass())
                        : learn.getLevelUpSp(),
                asksForItems(kind, learn) ? List.copyOf(learn.getRequiredItems()) : List.of());
    }

    private static boolean asksForItems(SkillTreeKind kind, SkillLearn learn) {
        if (kind == SkillTreeKind.PLEDGE) {
            return PlayerConfig.LIFE_CRYSTAL_NEEDED;
        }
        return PlayerConfig.DIVINE_SP_BOOK_NEEDED || (learn.getSkillId() != CommonSkill.DIVINE_INSPIRATION.getId());
    }
}
