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
package app.l2nx.highfive.scripts.quests.Q00123_TheLeaderAndTheFollower;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00118_ToLeadAndBeLed.Q00118_ToLeadAndBeLed;
import app.l2nx.highfive.scripts.quests.clanoath.ClanOath;
import app.l2nx.highfive.scripts.quests.clanoath.ClanOathCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * The Leader And The Follower (123)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00123_TheLeaderAndTheFollower implements Script {
    // NPC
    private static final int HEAD_BLACKSMITH_NEWYEAR = 31961;

    // Items
    private static final int BRUIN_LIZARDMAN_BLOOD = 8549;
    private static final int PICOT_ARANEIDS_LEG = 8550;

    // Monsters
    private static final int BRUIN_LIZARDMAN = 27321;
    private static final int PICOT_ARANEID = 27322;

    private final ClanOathCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                ClanOath.builder()
                        .questId(123)
                        .otherQuest(Q00118_ToLeadAndBeLed.class)
                        .otherUnderWayPage("31961-02b.htm")
                        .otherDonePage("31961-02a.html")
                        .smith(HEAD_BLACKSMITH_NEWYEAR)
                        .lizardmen(List.of(BRUIN_LIZARDMAN))
                        .blood(BRUIN_LIZARDMAN_BLOOD)
                        .araneid(PICOT_ARANEID)
                        .leg(PICOT_ARANEIDS_LEG)
                        .build());
    }
}
