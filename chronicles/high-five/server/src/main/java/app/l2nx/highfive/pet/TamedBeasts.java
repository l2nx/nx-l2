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
package app.l2nx.highfive.pet;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.TamedBeast;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.DomainEvents;
import java.util.List;
import lombok.Builder;
import org.springframework.stereotype.Component;

@Component
public class TamedBeasts {
    /** @param food the item it eats out of the bag of its owner */
    @Builder(toBuilder = true)
    public record Beast(int npcId, int food, String name, List<SkillHolder> abilities) {}

    /** In the open world, whatever reflection the place names. */
    public void tame(Player tamer, Location place, Beast beast) {
        final TamedBeast tamed =
                new TamedBeast(beast.npcId(), tamer, beast.food(), place.getX(), place.getY(), place.getZ(), true);
        tamed.setName(beast.name());
        tamed.broadcastInfo();
        tamed.setRunning();
        beast.abilities().forEach(ability -> tamed.addBeastSkill(ability.getSkill()));

        DomainEvents.publish(new BeastTamed(tamer));
    }
}
