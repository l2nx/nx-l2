/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.scripts.custom.events;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.playerevent.EventPlayers;

/** What the manager of an event does for a player in the arena. */
public final class EventBuffs {
    private static final SkillHolder[] FIGHTER_BUFFS = {
        new SkillHolder(4322, 1), // Wind Walk
        new SkillHolder(4323, 1), // Shield
        new SkillHolder(5637, 1), // Magic Barrier
        new SkillHolder(4324, 1), // Bless the Body
        new SkillHolder(4325, 1), // Vampiric Rage
        new SkillHolder(4326, 1), // Regeneration
        new SkillHolder(5632, 1), // Haste
    };
    private static final SkillHolder[] MAGE_BUFFS = {
        new SkillHolder(4322, 1), // Wind Walk
        new SkillHolder(4323, 1), // Shield
        new SkillHolder(5637, 1), // Magic Barrier
        new SkillHolder(4328, 1), // Bless the Soul
        new SkillHolder(4329, 1), // Acumen
        new SkillHolder(4330, 1), // Concentration
        new SkillHolder(4331, 1), // Empower
    };

    private EventBuffs() {}

    /**
     * Buffs and heals a participant or a game master, and nobody else.
     * @return {@code false} when the player has to leave the fight first
     */
    public static boolean buffHeal(Npc manager, Player player) {
        if (!EventPlayers.isOn(player) && !player.isGM()) {
            return true;
        }

        if (player.isInCombat()) {
            return false;
        }

        for (SkillHolder skill : player.isMageClass() ? MAGE_BUFFS : FIGHTER_BUFFS) {
            manager.setTarget(player);
            manager.doCast(skill.getSkill());
        }

        Health.fill(player);
        return true;
    }
}
