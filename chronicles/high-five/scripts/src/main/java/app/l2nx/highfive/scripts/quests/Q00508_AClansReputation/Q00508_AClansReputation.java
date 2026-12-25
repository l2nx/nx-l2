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
package app.l2nx.highfive.scripts.quests.Q00508_AClansReputation;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidHunt;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidHuntCourse;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidTarget;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A Clan's Reputation (508)<br>
 * Original Jython script by chris_00, @katmai and DrLecter.
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00508_AClansReputation implements Script {
    private static final int SIR_ERIC_RODEMAI = 30868;
    private static final int MIN_CLAN_LEVEL = 5;

    // Themis, Hisilrome, Tiphon, Glaki, Rahha and the Flamestone Giant
    private static final List<RaidTarget> TARGETS = List.of(
            RaidTarget.builder()
                    .boss(25252)
                    .lair(new Location(192376, 22087, -3608))
                    .trophy(8277)
                    .reputation(560)
                    .build(),
            RaidTarget.builder()
                    .boss(25478)
                    .lair(new Location(168288, 28368, -3632))
                    .trophy(14883)
                    .reputation(584)
                    .build(),
            RaidTarget.builder()
                    .boss(25255)
                    .lair(new Location(170048, -24896, -3440))
                    .trophy(8280)
                    .reputation(602)
                    .build(),
            RaidTarget.builder()
                    .boss(25245)
                    .lair(new Location(188809, 47780, -5968))
                    .trophy(8281)
                    .reputation(784)
                    .build(),
            RaidTarget.builder()
                    .boss(25051)
                    .lair(new Location(117760, -9072, -3264))
                    .trophy(8282)
                    .reputation(558)
                    .build(),
            RaidTarget.builder()
                    .boss(25524)
                    .lair(new Location(144600, -5500, -4100))
                    .trophy(8494)
                    .reputation(768)
                    .build());

    private final RaidHuntCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                RaidHunt.builder()
                        .questId(508)
                        .npc(SIR_ERIC_RODEMAI)
                        .minClanLevel(MIN_CLAN_LEVEL)
                        .targets(TARGETS)
                        .quitPage("30868-7.html")
                        .deposedPage("30868-8.html")
                        .build());
    }
}
