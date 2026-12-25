/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.mechanics.options;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.item.enums.ItemSkillType;
import app.l2nx.highfive.mechanics.skill.Skill;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The skills that what a creature wears casts by itself, by chance, with its blows and skills. */
public final class SkillTriggers {
    private static final ComponentKey<Worn> WORN = ComponentKey.of(Worn.class);

    private SkillTriggers() {}

    private record Worn(List<OptionSkillHolder> triggers) {}

    /** Those of before are gone. Of two with the same skill the last one counts. */
    public static void set(Creature creature, List<OptionSkillHolder> triggers) {
        if (triggers.isEmpty()) {
            WORN.detach(creature);
            return;
        }
        final Map<Integer, OptionSkillHolder> bySkill = new LinkedHashMap<>();
        triggers.forEach(trigger -> bySkill.put(trigger.skill().getId(), trigger));
        WORN.attach(creature, new Worn(List.copyOf(bySkill.values())));
    }

    public static void castWithAHit(Creature caster, Damageable target, boolean critical) {
        final Worn worn = WORN.get(caster);
        if (worn == null) {
            return;
        }
        final ItemSkillType type =
                critical ? ItemSkillType.ON_NORMAL_ATTACK_CRITICAL_HIT : ItemSkillType.ON_PHYSICAL_HIT;
        // A trigger cast can put on or take off an item: that sets other triggers, these are cast to the end.
        for (OptionSkillHolder trigger : worn.triggers()) {
            if ((trigger.skillType() == type) && happens(trigger)) {
                caster.makeTriggerCast(trigger.skill(), target);
            }
        }
    }

    public static void castWithASkill(Creature caster, Skill skill, Damageable target) {
        final Worn worn = WORN.get(caster);
        if (worn == null) {
            return;
        }
        for (OptionSkillHolder trigger : worn.triggers()) {
            if (((skill.isMagic() && (trigger.skillType() == ItemSkillType.ON_MAGIC_SKILL_CAST))
                            || (skill.isPhysical() && (trigger.skillType() == ItemSkillType.ON_PHYSICAL_HIT)))
                    && happens(trigger)) {
                caster.makeTriggerCast(trigger.skill(), target);
            }
        }
    }

    private static boolean happens(OptionSkillHolder trigger) {
        return ClockBridge.random().nextInt(100) < trigger.chance();
    }
}
