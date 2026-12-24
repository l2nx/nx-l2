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
package app.l2nx.highfive.scripts.quests.Q00613_ProveYourCourageVarka;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.commander.Commander;
import app.l2nx.highfive.scripts.quests.commander.CommanderCourse;
import lombok.RequiredArgsConstructor;

/**
 * Prove Your Courage! (Varka) (613)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00613_ProveYourCourageVarka implements Script {
    // NPC
    private static final int ASHAS = 31377;

    // Monster
    private static final int HEKATON = 25299;

    // Items
    private static final int HEKATON_HEAD = 7240;
    private static final int VALOR_FEATHER = 7229;
    private static final int VARKA_ALLIANCE_THREE = 7223;

    private static final Commander COMMANDER = Commander.builder()
            .questId(613)
            .npc(ASHAS)
            .monster(HEKATON)
            .head(HEKATON_HEAD)
            .reward(VALOR_FEATHER)
            .alliance(VARKA_ALLIANCE_THREE)
            .build();

    private final CommanderCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, COMMANDER);
    }
}
