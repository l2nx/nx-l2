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
package app.l2nx.highfive.subclass;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.ItemTransfers;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.AuditLog;
import app.l2nx.highfive.mechanics.skill.LearnedSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillLearn;
import app.l2nx.highfive.script.CharacterValue;
import app.l2nx.highfive.skill.SkillCheckSettings;
import app.l2nx.highfive.skill.SkillLearning;
import app.l2nx.highfive.skill.SkillSource;
import app.l2nx.highfive.skill.Skills;
import java.util.Collection;
import java.util.Map;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A skill of another healer class costs one Holy Pomander: pomanders held and such skills learned add up to the number
 * given with the class.
 *
 * @author Zoey76
 */
@Component
@RequiredArgsConstructor
public class HolyPomanders implements PlayerLifecycle {
    // The stored keys say "SkillTransfer": renaming them would give characters their pomanders again.
    private static final Map<PlayerClass, Pomander> BY_CLASS = Map.of(
            PlayerClass.CARDINAL, pomander(15307, 1, CharacterValue.named("SkillTransfer", "givenToCardinal")),
            PlayerClass.EVA_SAINT, pomander(15308, 1, CharacterValue.named("SkillTransfer", "givenToEvaSaint")),
            PlayerClass.SHILLIEN_SAINT,
                    pomander(15309, 4, CharacterValue.named("SkillTransfer", "givenToShillienSaint")));

    private final Items items;
    private final SkillLearning learning;

    @Builder(toBuilder = true)
    private record Pomander(int itemId, long count, CharacterValue given) {}

    private static Pomander pomander(int itemId, long count, CharacterValue given) {
        return Pomander.builder().itemId(itemId).count(count).given(given).build();
    }

    @Override
    public void classChanged(Player player) {
        final Pomander pomander = BY_CLASS.get(player.getPlayerClass());
        if ((pomander != null) && (pomander.given().of(player) == 0)) {
            pomander.given().set(player, 1);
            items.give(player, pomander.itemId(), pomander.count());
        }
    }

    public static void takeBack(Player player, PlayerClass replaced) {
        final Pomander pomander = BY_CLASS.get(replaced);
        if (pomander == null) {
            return;
        }
        for (Item item : player.getInventory().getAllItemsByItemId(pomander.itemId())) {
            ItemTransfers.take(ItemProcessType.DESTROY, player, item, item.getCount(), null);
        }
        pomander.given().set(player, 0);
    }

    @Override
    public void entered(Player player) {
        final Pomander pomander = BY_CLASS.get(player.getPlayerClass());
        if ((pomander == null) || player.isInOfflineMode() || !isChecked(player)) {
            return;
        }

        final Collection<SkillLearn> transferSkills = learning.transferSkills(player.getPlayerClass());
        long left = pomander.count() - items.count(player, pomander.itemId());
        for (Skill skill : Skills.from(player, SkillSource.LEARNED).values()) {
            for (SkillLearn transfer : transferSkills) {
                if (transfer.getSkillId() == skill.getId()) {
                    left--;
                    if (left < 0) {
                        reportTooMany(player, transfer.getName(), skill);
                    }
                }
            }
        }
        ItemTransfers.give(ItemProcessType.COMPENSATE, player, pomander.itemId(), left, null);
    }

    private static boolean isChecked(Player player) {
        final SkillCheckSettings settings = GameSettings.SKILL_CHECK.get();
        return settings.enabled() && (!player.isGM() || settings.gameMasters());
    }

    private static void reportTooMany(Player player, String skillName, Skill skill) {
        final String className =
                ClassListData.getInstance().getClass(player.getPlayerClass()).className();
        final String found = player + " has too many transfered skills or items, skill:" + skillName + " ("
                + skill.getId() + "/" + skill.getLevel() + "), class:" + className;
        AuditLog.found(player, found);
        GmListTable.getInstance().broadcastMessageToGMs(found);
        if (GameSettings.SKILL_CHECK.get().takesAway()) {
            LearnedSkills.forget(player, skill.getId());
        }
    }
}
