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
package app.l2nx.highfive.scripts.quests.Q00078_SagaOfTheDoomcryer;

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
 * Saga of the Doomcryer (78)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00078_SagaOfTheDoomcryer implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(78)
            .classes(Map.of(PlayerClass.WARCRYER, PlayerClass.DOOMCRYER))
            .firstLine(7850)
            .master(31336)
            .crystalSmith(31624)
            .informant(31589)
            .stoneReader(31290)
            .hunter(31290)
            .ally(31642)
            .tablets(List.of(31646, 31649, 31650, 31654, 31655, 31657))
            .letter(7101)
            .crystal(7539)
            .halishaMark(7493)
            .amulets(List.of(7276, 7307, 7338, 7369, 7400, 7431))
            .spectre(27295)
            .archon(27227)
            .rival(27285)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(46087, -36372, -1685))
            .allyPlace(new Location(46066, -36396, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
