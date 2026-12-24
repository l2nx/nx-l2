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
package app.l2nx.highfive.scripts.quests.Q00121_PavelTheGiant;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.errand.Errand;
import app.l2nx.highfive.scripts.quests.errand.ErrandCourse;
import lombok.RequiredArgsConstructor;

/**
 * Pavel the Giants (121)<br>
 * Original Jython script by Ethernaly.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00121_PavelTheGiant implements Script {
    // NPCs
    private static final int NEWYEAR = 31961;
    private static final int YUMI = 32041;

    private final ErrandCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                Errand.builder()
                        .questId(121)
                        .sender(NEWYEAR)
                        .receiver(YUMI)
                        .minLevel(70)
                        .exp(346320)
                        .sp(26069)
                        .build());
    }
}
