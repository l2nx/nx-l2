/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.GivenSkills;
import app.l2nx.highfive.item.ItemSkills;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.skill.view.CooldownsShown;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ItemSkillGrants implements ItemSkills {
    @Override
    public void give(Player player, GivenSkills given) {
        final SkillSource source = switch (given.giver()) {
            case WORN -> SkillSource.ITEM;
            case RUNES -> SkillSource.RUNE;
        };
        final Map<Integer, Skill> before =
                given.putOn().isEmpty() || given.anew() ? Map.of() : Skills.from(player, source);
        if (Skills.grant(player, source, given.skills())) {
            SkillList.showSoon(player);
        }
        if (!given.putOn().isEmpty()) {
            delayNew(player, given.putOn(), before, Skills.from(player, source));
        }
    }

    @Override
    public boolean isCasting(Player player, Item item) {
        return Casts.skillsOf(player).stream().anyMatch(item::gives);
    }

    /** Unless it waits already. */
    private static void delayNew(Player player, List<Item> putOn, Map<Integer, Skill> before, Map<Integer, Skill> now) {
        now.values().removeIf(skill -> !skill.isActive() || before.containsKey(skill.getId()));
        if (now.isEmpty()) {
            return;
        }

        for (Item item : putOn) {
            final SkillHolder[] holders = item.getTemplate().getSkills();
            if ((item.getEquipReuseDelay() == 0) || (holders == null)) {
                continue;
            }
            for (SkillHolder holder : holders) {
                final Skill skill = now.get(holder.getSkillId());
                if ((skill != null) && (Cooldowns.leftMillis(player, skill) == 0)) {
                    Cooldowns.start(player, skill, item.getEquipReuseDelay());
                }
            }
        }
        player.tell(CooldownsShown.of(player));
    }
}
