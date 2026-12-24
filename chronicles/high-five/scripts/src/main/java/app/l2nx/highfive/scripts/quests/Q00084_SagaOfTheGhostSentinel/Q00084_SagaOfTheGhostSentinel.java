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
package app.l2nx.highfive.scripts.quests.Q00084_SagaOfTheGhostSentinel;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.script.Script;
import app.l2nx.highfive.script.ScriptRegistration;
import app.l2nx.highfive.scripts.quests.saga.Saga;
import app.l2nx.highfive.scripts.quests.saga.SagaCourse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;

/**
 * Saga of the Ghost Sentinel (84)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00084_SagaOfTheGhostSentinel implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(84)
            .classes(Map.of(PlayerClass.PHANTOM_RANGER, PlayerClass.GHOST_SENTINEL))
            .firstLine(8450)
            .master(30702)
            .crystalSmith(31587)
            .informant(31604)
            .stoneReader(31640)
            .hunter(31641)
            .ally(31635)
            .tablets(List.of(31646, 31649, 31652, 31654, 31655, 31659))
            .letter(7107)
            .crystal(7521)
            .halishaMark(7499)
            .amulets(List.of(7282, 7313, 7344, 7375, 7406, 7437))
            .spectre(27298)
            .archon(27233)
            .rival(27307)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(124376, 82127, -2796))
            .allyPlace(new Location(124376, 82127, -2796))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
