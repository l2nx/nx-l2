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
package app.l2nx.highfive.scripts.quests.Q00653_WildMaiden;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.homeward.HomewardCourse;
import app.l2nx.highfive.scripts.quests.homeward.HomewardErrand;
import lombok.RequiredArgsConstructor;

/**
 * Wild Maiden (653)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00653_WildMaiden implements Script {
    // NPCs
    private static final int GALIBREDO = 30181;
    private static final int SUKI = 32013;

    // Item
    private static final int SOE = 736;

    // Misc
    private static final int MIN_LEVEL = 36;
    private static final int ADENA = 2553;

    private final HomewardCourse course;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                HomewardErrand.builder()
                        .questId(653)
                        .traveller(SUKI)
                        .family(GALIBREDO)
                        .minLevel(MIN_LEVEL)
                        .need(Items.item(SOE, 1))
                        .startedPage("32013-02.htm")
                        .acceptedPage(() -> ClockBridge.random().nextInt(2) == 0 ? "32013-04.htm" : "32013-04a.htm")
                        .reward(this::pay)
                        .build());
    }

    private String pay(Player player) {
        items.rewardAdena(player, ADENA);
        return "30181-01.html";
    }
}
