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
package app.l2nx.highfive.scripts.quests.Q00238_SuccessFailureOfBusiness;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.Q00239_WontYouJoinUs.Q00239_WontYouJoinUs;
import app.l2nx.highfive.scripts.quests.reedfield.ReedFieldCourse;
import app.l2nx.highfive.scripts.quests.reedfield.ReedFieldErrand;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Success/Failure Of Business (238)<br>
 * Original Jython script by Bloodshed.
 * @author Joxit
 */
@RequiredArgsConstructor
public final class Q00238_SuccessFailureOfBusiness implements Script {
    // NPC
    private static final int HELVETICA = 32641;

    // Mobs
    private static final int BRAZIER_OF_PURITY = 18806;
    private static final int EVIL_SPIRITS = 22658;
    private static final int GUARDIAN_SPIRITS = 22659;

    // Items
    private static final int VICINITY_OF_FOS = 14865;
    private static final int BROKEN_PIECE_OF_MAGIC_FORCE = 14867;
    private static final int GUARDIAN_SPIRIT_FRAGMENT = 14868;

    private final ReedFieldCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                ReedFieldErrand.builder()
                        .questId(238)
                        .npc(HELVETICA)
                        .certificate(VICINITY_OF_FOS)
                        .rival(Q00239_WontYouJoinUs.class)
                        .machine(BRAZIER_OF_PURITY)
                        .piece(BROKEN_PIECE_OF_MAGIC_FORCE)
                        .spirits(List.of(EVIL_SPIRITS, GUARDIAN_SPIRITS))
                        .fragment(GUARDIAN_SPIRIT_FRAGMENT)
                        .noPieceYetPage("32641-04.html")
                        .somePiecesPage("32641-04.html")
                        .piecesBroughtPage("32641-05.html")
                        .sentForFragmentsPage("32641-06.html")
                        .noFragmentYetPage("32641-07.html")
                        .someFragmentsPage("32641-07.html")
                        .rewardPage("32641-08.html")
                        .completedPage("32641-09.html")
                        .rivalCompletedPage("32641-10.html")
                        .build());
    }
}
