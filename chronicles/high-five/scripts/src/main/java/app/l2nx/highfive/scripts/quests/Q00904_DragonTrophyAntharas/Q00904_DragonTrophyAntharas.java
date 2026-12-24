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
package app.l2nx.highfive.scripts.quests.Q00904_DragonTrophyAntharas;

import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.dragontrophy.DragonTrophy;
import app.l2nx.highfive.scripts.quests.dragontrophy.DragonTrophyCourse;
import lombok.RequiredArgsConstructor;

/**
 * Dragon Trophy - Antharas (904)
 * @author Zoey76
 */
@RequiredArgsConstructor
public final class Q00904_DragonTrophyAntharas implements Script {
    // NPC
    private static final int THEODRIC = 30755;

    // Monster
    private static final int ANTHARAS = 29068;

    // Item
    private static final int PORTAL_STONE = 3865;

    private final DragonTrophyCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(
                on,
                DragonTrophy.builder()
                        .questId(904)
                        .npcId(THEODRIC)
                        .dragonId(ANTHARAS)
                        .entryItem(PORTAL_STONE)
                        .build());
    }
}
