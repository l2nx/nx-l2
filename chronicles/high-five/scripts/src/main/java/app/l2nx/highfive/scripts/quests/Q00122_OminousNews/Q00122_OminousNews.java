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
package app.l2nx.highfive.scripts.quests.Q00122_OminousNews;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.errand.Errand;
import app.l2nx.highfive.scripts.quests.errand.ErrandCourse;
import lombok.RequiredArgsConstructor;

/**
 * Ominous News (122)<br>
 * Original Jython script by Polo.
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00122_OminousNews implements Script {
    // NPCs
    private static final int MOIRA = 31979;
    private static final int KARUDA = 32017;

    private final ErrandCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                Errand.builder()
                        .questId(122)
                        .sender(MOIRA)
                        .receiver(KARUDA)
                        .minLevel(20)
                        .adena(8923)
                        .exp(45151)
                        .sp(2310)
                        .build());
    }
}
