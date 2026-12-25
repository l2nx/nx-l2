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
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.StarStones;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.script.SkillSeen;
import app.l2nx.highfive.world.spawn.Spawns;
import lombok.RequiredArgsConstructor;

/**
 * The star stones of Gracia: what a gatherer gets depends on the color, whether it gets anything on its skill.
 *
 * @author Gigiikun
 */
@RequiredArgsConstructor
public final class StarStones implements Script {
    private static final int STAR_STONE_GATHERING = 932;
    private static final int RED_STAR_STONE = 14009;
    private static final int BLUE_STAR_STONE = 14010;
    private static final int GREEN_STAR_STONE = 14011;
    private static final int CHANCE_OF_TWO = 33;

    private final Items items;
    private final Spawns spawns;

    @Override
    public void register(ScriptRegistration on) {
        on.npc(18684, 18685, 18686).skillSeen(seen -> gather(seen, RED_STAR_STONE));
        on.npc(18687, 18688, 18689).skillSeen(seen -> gather(seen, BLUE_STAR_STONE));
        on.npc(18690, 18691, 18692).skillSeen(seen -> gather(seen, GREEN_STAR_STONE));
    }

    private void gather(SkillSeen seen, int stone) {
        if ((seen.skill().getId() != STAR_STONE_GATHERING) || !seen.targets().contains(seen.npc())) {
            return;
        }
        final int gathered = howMany(seen.skill().getLevel());
        seen.caster()
                .tell(gathered > 0 ? MessageKey.YOUR_COLLECTION_HAS_SUCCEEDED : MessageKey.THE_COLLECTION_HAS_FAILED);
        if (gathered > 0) {
            items.give(seen.caster(), stone, gathered);
        }
        spawns.despawn(seen.npc());
    }

    private static int howMany(int level) {
        if (ClockBridge.random().nextInt(100) < CHANCE_OF_TWO) {
            return 2;
        }
        final int chanceOfOne = switch (level) {
            case 1 -> 15;
            case 2 -> 50;
            case 3 -> 75;
            default -> 0;
        };
        return ClockBridge.random().nextInt(100) < chanceOfOne ? 1 : 0;
    }
}
