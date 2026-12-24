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
package app.l2nx.highfive.scripts.quests.Q00007_ATripBegins;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPass;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPassCourse;
import lombok.RequiredArgsConstructor;

/**
 * A Trip Begins (7)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00007_ATripBegins implements Script {
    // NPCs
    private static final int MIRABEL = 30146;
    private static final int ARIEL = 30148;
    private static final int ASTERIOS = 30154;

    // Item
    private static final int ARIELS_RECOMMENDATION = 7572;

    private final TravelerPassCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                TravelerPass.builder()
                        .questId(7)
                        .race(Race.ELF)
                        .guide(MIRABEL)
                        .sponsor(ARIEL)
                        .addressee(ASTERIOS)
                        .delivered(ARIELS_RECOMMENDATION)
                        .offerPage("30146-01.htm")
                        .refusalPage("30146-02.html")
                        .build());
    }
}
