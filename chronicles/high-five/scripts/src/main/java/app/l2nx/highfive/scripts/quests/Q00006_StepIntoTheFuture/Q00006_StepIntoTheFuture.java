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
package app.l2nx.highfive.scripts.quests.Q00006_StepIntoTheFuture;

import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPass;
import app.l2nx.highfive.scripts.quests.travelerpass.TravelerPassCourse;
import lombok.RequiredArgsConstructor;

/**
 * Step Into the Future (6)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00006_StepIntoTheFuture implements Script {
    // NPCs
    private static final int ROXXY = 30006;
    private static final int BAULRO = 30033;
    private static final int SIR_COLLIN = 30311;

    // Item
    private static final int BAULRO_LETTER = 7571;

    private final TravelerPassCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                TravelerPass.builder()
                        .questId(6)
                        .race(Race.HUMAN)
                        .guide(ROXXY)
                        .sponsor(BAULRO)
                        .addressee(SIR_COLLIN)
                        .delivered(BAULRO_LETTER)
                        .offerPage("30006-02.htm")
                        .refusalPage("30006-01.html")
                        .build());
    }
}
