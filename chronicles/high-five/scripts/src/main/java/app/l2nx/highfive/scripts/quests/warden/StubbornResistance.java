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
package app.l2nx.highfive.scripts.quests.warden;

import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.party.Parties;
import app.l2nx.highfive.script.Attack;
import app.l2nx.highfive.world.casting.Casting;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the monsters under the residences do instead of the curse of a raid: who is far above them loses the blessings. */
@Component
@RequiredArgsConstructor
public class StubbornResistance {
    private static final SkillHolder STUBBORN_RESISTANCE = new SkillHolder(5456, 1);
    private static final int LEVELS_ABOVE = 9;

    private final Parties parties;
    private final Casting casting;

    public void answer(Attack attack) {
        final Playable attacker = attack.attacker();
        if ((attacker.getLevel() - attack.npc().getLevel()) < LEVELS_ABOVE) {
            return;
        }

        final Player player = attack.player();
        if (isBlessed(attacker)) {
            casting.castBeside(attack.npc(), attacker, STUBBORN_RESISTANCE);
        } else if (player.getParty() != null) {
            parties.partyOf(player).stream()
                    .filter(StubbornResistance::isBlessed)
                    .forEach(member -> casting.castBeside(attack.npc(), member, STUBBORN_RESISTANCE));
        }
    }

    private static boolean isBlessed(Playable playable) {
        return (playable.getBuffCount() > 0) || (playable.getDanceCount() > 0);
    }
}
