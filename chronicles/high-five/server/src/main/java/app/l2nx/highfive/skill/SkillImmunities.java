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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.holders.creature.InvulSkillHolder;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/** The skills that cannot touch a creature. */
public final class SkillImmunities {
    private static final ComponentKey<Immune> IMMUNE = ComponentKey.of(Immune.class);

    private SkillImmunities() {}

    private record Immune(Int2ObjectOpenHashMap<InvulSkillHolder> bySkill) {}

    /** @param skill of a level below 1 for every level of it. Each call needs a {@link #remove} of its own. */
    public static void add(Creature creature, SkillHolder skill) {
        Immune immune = IMMUNE.get(creature);
        if (immune == null) {
            immune = new Immune(new Int2ObjectOpenHashMap<>(1));
            IMMUNE.attach(creature, immune);
        }
        final InvulSkillHolder known = immune.bySkill().get(skill.getSkillId());
        if (known != null) {
            known.increaseInstances();
        } else {
            immune.bySkill().put(skill.getSkillId(), new InvulSkillHolder(skill.getSkillId(), skill.getSkillLevel()));
        }
    }

    public static void remove(Creature creature, SkillHolder skill) {
        final Immune immune = IMMUNE.get(creature);
        if (immune == null) {
            return;
        }
        final InvulSkillHolder known = immune.bySkill().get(skill.getSkillId());
        if ((known != null) && (known.decreaseInstances() < 1)) {
            immune.bySkill().remove(skill.getSkillId());
            if (immune.bySkill().isEmpty()) {
                IMMUNE.detach(creature);
            }
        }
    }

    public static boolean isImmune(Creature creature, int skillId, int skillLevel) {
        final Immune immune = IMMUNE.get(creature);
        if (immune == null) {
            return false;
        }
        final SkillHolder known = immune.bySkill().get(skillId);
        return (known != null) && ((known.getSkillLevel() < 1) || (known.getSkillLevel() == skillLevel));
    }
}
