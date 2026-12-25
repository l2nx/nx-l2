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
package app.l2nx.highfive.scripts.quests.Q00509_AClansFame;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidHunt;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidHuntCourse;
import app.l2nx.highfive.scripts.quests.clanhunt.RaidTarget;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A Clan's Fame (509)
 * @author Adry_85
 */
@RequiredArgsConstructor
public final class Q00509_AClansFame implements Script {
    private static final int VALDIS = 31331;
    private static final int MIN_CLAN_LEVEL = 6;

    // Daimon, Hestia, the Plague Golem and Falston
    private static final List<RaidTarget> TARGETS = List.of(
            RaidTarget.builder()
                    .boss(25290)
                    .lair(new Location(186304, -43744, -3193))
                    .trophy(8489)
                    .reputation(1378)
                    .build(),
            RaidTarget.builder()
                    .boss(25293)
                    .lair(new Location(134672, -115600, -1216))
                    .trophy(8490)
                    .reputation(1378)
                    .build(),
            RaidTarget.builder()
                    .boss(25523)
                    .lair(new Location(170000, -60000, -3500))
                    .trophy(8492)
                    .reputation(1070)
                    .build(),
            RaidTarget.builder()
                    .boss(25322)
                    .lair(new Location(93296, -75104, -1824))
                    .trophy(8492)
                    .reputation(782)
                    .build());

    private final RaidHuntCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                RaidHunt.builder()
                        .questId(509)
                        .npc(VALDIS)
                        .minClanLevel(MIN_CLAN_LEVEL)
                        .targets(TARGETS)
                        .quitPage("31331-5.html")
                        .deposedPage("31331-6.html")
                        .build());
    }
}
