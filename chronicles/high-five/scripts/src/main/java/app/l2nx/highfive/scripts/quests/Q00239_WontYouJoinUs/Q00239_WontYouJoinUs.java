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
package app.l2nx.highfive.scripts.quests.Q00239_WontYouJoinUs;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00238_SuccessFailureOfBusiness.Q00238_SuccessFailureOfBusiness;
import app.l2nx.highfive.scripts.quests.reedfield.ReedFieldCourse;
import app.l2nx.highfive.scripts.quests.reedfield.ReedFieldErrand;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Won't You Join Us (239)<br>
 * Original Jython script by Bloodshed.
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00239_WontYouJoinUs implements Script {
    // NPC
    private static final int ATHENIA = 32643;

    // Mobs
    private static final int WASTE_LANDFILL_MACHINE = 18805;
    private static final int SUPPRESSOR = 22656;
    private static final int EXTERMINATOR = 22657;

    // Items
    private static final int SUPPORT_CERTIFICATE = 14866;
    private static final int DESTROYED_MACHINE_PIECE = 14869;
    private static final int ENCHANTED_GOLEM_FRAGMENT = 14870;

    private final ReedFieldCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                ReedFieldErrand.builder()
                        .questId(239)
                        .npc(ATHENIA)
                        .certificate(SUPPORT_CERTIFICATE)
                        .rival(Q00238_SuccessFailureOfBusiness.class)
                        .machine(WASTE_LANDFILL_MACHINE)
                        .piece(DESTROYED_MACHINE_PIECE)
                        .spirits(List.of(SUPPRESSOR, EXTERMINATOR))
                        .fragment(ENCHANTED_GOLEM_FRAGMENT)
                        .noPieceYetPage("32643-04.html")
                        .somePiecesPage("32643-05.html")
                        .piecesBroughtPage("32643-06.html")
                        .sentForFragmentsPage("32643-07.html")
                        .noFragmentYetPage("32643-09.html")
                        .someFragmentsPage("32643-08.html")
                        .rewardPage("32643-10.html")
                        .completedPage("32643-11.html")
                        .rivalCompletedPage("32643-12.html")
                        .build());
    }
}
