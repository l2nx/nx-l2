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
package app.l2nx.highfive.scripts.quests.Q00008_AnAdventureBegins;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPass;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPassCourse;
import lombok.RequiredArgsConstructor;

/**
 * An Adventure Begins (8)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00008_AnAdventureBegins implements Script {
    // NPCs
    private static final int JASMINE = 30134;
    private static final int ROSELYN = 30355;
    private static final int HARNE = 30144;

    // Item
    private static final int ROSELYNS_NOTE = 7573;

    private final TravelerPassCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                TravelerPass.builder()
                        .questId(8)
                        .race(Race.DARK_ELF)
                        .guide(JASMINE)
                        .sponsor(ROSELYN)
                        .addressee(HARNE)
                        .delivered(ROSELYNS_NOTE)
                        .offerPage("30134-02.htm")
                        .refusalPage("30134-01.html")
                        .build());
    }
}
