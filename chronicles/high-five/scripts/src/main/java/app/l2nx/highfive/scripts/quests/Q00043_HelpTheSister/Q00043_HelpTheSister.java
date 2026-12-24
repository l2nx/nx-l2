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
package app.l2nx.highfive.scripts.quests.Q00043_HelpTheSister;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketCourse;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketErrand;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Help The Sister! (43)<br>
 * Original Jython script by zerghase.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00043_HelpTheSister implements Script {
    // NPCs
    private static final int COOPER = 30829;
    private static final int GALLADUCCI = 30097;

    // Monsters
    private static final int SORROW_MAIDEN = 20197;
    private static final int SPECTER = 20171;

    // Items
    private static final int CRAFTED_DAGGER = 220;
    private static final int MAP_PIECE = 7550;
    private static final int MAP = 7551;
    private static final int PET_TICKET = 7584;

    private static final PetTicketErrand ERRAND = PetTicketErrand.builder()
            .questId(43)
            .npc(COOPER)
            .helper(GALLADUCCI)
            .minLevel(26)
            .monsters(List.of(SORROW_MAIDEN, SPECTER))
            .tool(CRAFTED_DAGGER)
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
