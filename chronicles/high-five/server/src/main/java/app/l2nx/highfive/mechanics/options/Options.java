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
package app.l2nx.highfive.mechanics.options;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.ModifierTemplate;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/**
 * @author UnAfraid
 */
public class Options {
    @Getter
    private final int id;

    private final List<ModifierTemplate> modifiers = new ArrayList<>();

    @Setter
    private Skill activeSkill = null;

    @Setter
    private Skill passiveSkill = null;

    private final List<OptionSkillHolder> activationSkills = new ArrayList<>();

    public Options(int id) {
        this.id = id;
    }

    public List<Modifier> modifiers(Player player) {
        return ModifierTemplate.bind(modifiers, player, player, player, null);
    }

    public void addModifier(ModifierTemplate modifier) {
        modifiers.add(modifier);
    }

    public boolean hasActiveSkill() {
        return activeSkill != null;
    }

    public Skill getActiveSkill() {
        return activeSkill;
    }

    public boolean hasPassiveSkill() {
        return passiveSkill != null;
    }

    public Skill getPassiveSkill() {
        return passiveSkill;
    }

    public boolean hasActivationSkills() {
        return !activationSkills.isEmpty();
    }

    public List<OptionSkillHolder> getActivationSkills() {
        return activationSkills;
    }

    public void addActivationSkill(OptionSkillHolder holder) {
        activationSkills.add(holder);
    }
}
