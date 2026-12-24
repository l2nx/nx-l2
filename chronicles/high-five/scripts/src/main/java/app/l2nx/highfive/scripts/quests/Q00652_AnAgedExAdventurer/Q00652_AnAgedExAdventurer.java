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
package app.l2nx.highfive.scripts.quests.Q00652_AnAgedExAdventurer;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.homeward.HomewardCourse;
import app.l2nx.highfive.scripts.quests.homeward.HomewardErrand;
import lombok.RequiredArgsConstructor;

/**
 * An Aged Ex-Adventurer (652)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00652_AnAgedExAdventurer implements Script {
    // NPCs
    private static final int TANTAN = 32012;
    private static final int SARA = 30180;

    // Items
    private static final int SOULSHOT_C = 1464;
    private static final int ENCHANT_ARMOR_D = 956;

    // Misc
    private static final int MIN_LEVEL = 46;
    private static final int SOULSHOTS = 100;
    private static final int ADENA_WITH_THE_SCROLL = 5026;
    private static final int ADENA_ALONE = 10000;

    private final HomewardCourse course;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                HomewardErrand.builder()
                        .questId(652)
                        .traveller(TANTAN)
                        .family(SARA)
                        .minLevel(MIN_LEVEL)
                        .need(Items.item(SOULSHOT_C, SOULSHOTS))
                        .startedPage("32012-02.html")
                        .acceptedPage(() -> "32012-04.htm")
                        .reward(this::pay)
                        .build());
    }

    private String pay(Player player) {
        if (ClockBridge.random().nextInt(10) <= 4) {
            items.give(player, ENCHANT_ARMOR_D, 1);
            items.rewardAdena(player, ADENA_WITH_THE_SCROLL);
            return "30180-01.html";
        }

        items.rewardAdena(player, ADENA_ALONE);
        return "30180-02.html";
    }
}
