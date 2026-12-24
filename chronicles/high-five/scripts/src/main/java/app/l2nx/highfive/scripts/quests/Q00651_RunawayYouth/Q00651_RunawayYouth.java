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
package app.l2nx.highfive.scripts.quests.Q00651_RunawayYouth;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.homeward.HomewardCourse;
import app.l2nx.highfive.scripts.quests.homeward.HomewardErrand;
import lombok.RequiredArgsConstructor;

/**
 * Runaway Youth (651)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00651_RunawayYouth implements Script {
    // NPCs
    private static final int BATIDAE = 31989;
    private static final int IVAN = 32014;

    // Item
    private static final int SOE = 736;

    // Misc
    private static final int MIN_LEVEL = 26;
    private static final int ADENA = 2883;

    private final HomewardCourse course;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                HomewardErrand.builder()
                        .questId(651)
                        .traveller(IVAN)
                        .family(BATIDAE)
                        .minLevel(MIN_LEVEL)
                        .need(Items.item(SOE, 1))
                        .startedPage("32014-02.html")
                        .acceptedPage(() -> "32014-04.htm")
                        .reward(this::pay)
                        .build());
    }

    private String pay(Player player) {
        items.rewardAdena(player, ADENA);
        return "31989-01.html";
    }
}
