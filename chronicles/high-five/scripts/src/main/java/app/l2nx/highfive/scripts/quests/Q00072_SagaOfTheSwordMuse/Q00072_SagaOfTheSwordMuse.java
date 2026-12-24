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
package app.l2nx.highfive.scripts.quests.Q00072_SagaOfTheSwordMuse;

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
 * Saga of the Sword Muse (72)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00072_SagaOfTheSwordMuse implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(72)
            .classes(Map.of(PlayerClass.SWORDSINGER, PlayerClass.SWORD_MUSE))
            .firstLine(7250)
            .master(30853)
            .crystalSmith(31624)
            .informant(31583)
            .stoneReader(31537)
            .hunter(31281)
            .ally(31618)
            .tablets(List.of(31646, 31649, 31652, 31654, 31655, 31659))
            .letter(7095)
            .crystal(7536)
            .halishaMark(7487)
            .amulets(List.of(7270, 7301, 7332, 7363, 7394, 7425))
            .material(6482)
            .spectre(27288)
            .archon(27221)
            .rival(27280)
            .spectrePlace(new Location(161719, -92823, -1893))
            .rivalPlace(new Location(124355, 82155, -2803))
            .allyPlace(new Location(124376, 82127, -2796))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
