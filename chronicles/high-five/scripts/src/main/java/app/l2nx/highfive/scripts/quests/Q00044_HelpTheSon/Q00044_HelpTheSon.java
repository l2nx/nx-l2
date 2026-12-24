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
package app.l2nx.highfive.scripts.quests.Q00044_HelpTheSon;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketCourse;
import app.l2nx.highfive.scripts.quests.petticket.PetTicketErrand;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * Help The Son! (44)<br>
 * Original Jython script by zerghase.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00044_HelpTheSon implements Script {
    // NPCs
    private static final int LUNDY = 30827;
    private static final int DRIKUS = 30505;

    // Monsters
    private static final int MAILLE_GUARD = 20921;
    private static final int MAILLE_LIZARDMAN = 20919;
    private static final int MAILLE_SCOUT = 20920;

    // Items
    private static final int WORK_HAMMER = 168;
    private static final int GEMSTONE_FRAGMENT = 7552;
    private static final int GEMSTONE = 7553;
    private static final int PET_TICKET = 7585;

    private static final PetTicketErrand ERRAND = PetTicketErrand.builder()
            .questId(44)
            .npc(LUNDY)
            .helper(DRIKUS)
            .minLevel(24)
            .monsters(List.of(MAILLE_GUARD, MAILLE_LIZARDMAN, MAILLE_SCOUT))
            .tool(WORK_HAMMER)
            .noToolPage("30827-03a.html")
            .mapPiece(GEMSTONE_FRAGMENT)
            .map(GEMSTONE)
            .ticket(PET_TICKET)
            .build();

    private final PetTicketCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, ERRAND);
    }
}
