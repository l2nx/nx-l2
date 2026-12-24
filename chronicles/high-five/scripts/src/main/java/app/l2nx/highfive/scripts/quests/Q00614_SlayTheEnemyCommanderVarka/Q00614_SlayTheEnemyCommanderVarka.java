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
package app.l2nx.highfive.scripts.quests.Q00614_SlayTheEnemyCommanderVarka;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.commander.Commander;
import app.l2nx.highfive.scripts.quests.commander.CommanderCourse;
import lombok.RequiredArgsConstructor;

/**
 * Slay the Enemy Commander! (Varka) (614)
 * @author malyelfik
 */
@RequiredArgsConstructor
public final class Q00614_SlayTheEnemyCommanderVarka implements Script {
    // NPC
    private static final int ASHAS = 31377;

    // Monster
    private static final int TAYR = 25302;

    // Items
    private static final int TAYR_HEAD = 7241;
    private static final int WISDOM_FEATHER = 7230;
    private static final int VARKA_ALLIANCE_FOUR = 7224;

    private static final Commander COMMANDER = Commander.builder()
            .questId(614)
            .npc(ASHAS)
            .monster(TAYR)
            .head(TAYR_HEAD)
            .reward(WISDOM_FEATHER)
            .alliance(VARKA_ALLIANCE_FOUR)
            .build();

    private final CommanderCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, COMMANDER);
    }
}
