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
package app.l2nx.highfive.scripts.quests.Q00118_ToLeadAndBeLed;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00123_TheLeaderAndTheFollower.Q00123_TheLeaderAndTheFollower;
import app.l2nx.highfive.scripts.quests.clanoath.ClanOath;
import app.l2nx.highfive.scripts.quests.clanoath.ClanOathCourse;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * To Lead And Be Led (118)
 * @author ivantotov
 */
@RequiredArgsConstructor
public final class Q00118_ToLeadAndBeLed implements Script {
    // NPC
    private static final int BLACKSMITH_PINTER = 30298;

    // Items
    private static final int BLOOD_OF_MAILLE_LIZARDMAN = 8062;
    private static final int LEG_OF_KING_ARANEID = 8063;

    // Monsters
    private static final int MAILLE_LIZARDMAN = 20919;
    private static final int MAILLE_LIZARDMAN_SCOUT = 20920;
    private static final int MAILLE_LIZARDMAN_GUARD = 20921;
    private static final int KING_OF_THE_ARANEID = 20927;

    private final ClanOathCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                ClanOath.builder()
                        .questId(118)
                        .otherQuest(Q00123_TheLeaderAndTheFollower.class)
                        .otherUnderWayPage("30298-02b.html")
                        .otherDonePage("30298-02a.htm")
                        .smith(BLACKSMITH_PINTER)
                        .lizardmen(List.of(MAILLE_LIZARDMAN, MAILLE_LIZARDMAN_SCOUT, MAILLE_LIZARDMAN_GUARD))
                        .blood(BLOOD_OF_MAILLE_LIZARDMAN)
                        .araneid(KING_OF_THE_ARANEID)
                        .leg(LEG_OF_KING_ARANEID)
                        .build());
    }
}
