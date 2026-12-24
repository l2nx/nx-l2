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
package app.l2nx.highfive.scripts.quests.Q00042_HelpTheUncle;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketCourse;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketErrand;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Help The Uncle! (42)<br>
 * Original Jython script by zerghase.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00042_HelpTheUncle implements Script {
    // NPCs
    private static final int WATERS = 30828;
    private static final int SOPHYA = 30735;

    // Monsters
    private static final int MONSTER_EYE_DESTROYER = 20068;
    private static final int MONSTER_EYE_GAZER = 20266;

    // Items
    private static final int TRIDENT = 291;
    private static final int MAP_PIECE = 7548;
    private static final int MAP = 7549;
    private static final int PET_TICKET = 7583;

    private static final PetTicketErrand ERRAND = PetTicketErrand.builder()
            .questId(42)
            .npc(WATERS)
            .helper(SOPHYA)
            .minLevel(25)
            .monsters(List.of(MONSTER_EYE_DESTROYER, MONSTER_EYE_GAZER))
            .tool(TRIDENT)
            .noToolPage("30828-03a.html")
            .mapPiece(MAP_PIECE)
            .map(MAP)
            .ticket(PET_TICKET)
            .build();

    private final PetTicketCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ERRAND);
    }
}
