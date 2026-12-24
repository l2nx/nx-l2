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
package app.l2nx.highfive.scripts.quests.Q00075_SagaOfTheTitan;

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
 * Saga of the Titan (75)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00075_SagaOfTheTitan implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(75)
            .classes(Map.of(PlayerClass.DESTROYER, PlayerClass.TITAN))
            .firstLine(7550)
            .master(31327)
            .crystalSmith(31624)
            .informant(31289)
            .stoneReader(31290)
            .hunter(31290)
            .ally(31607)
            .tablets(List.of(31646, 31649, 31651, 31654, 31655, 31658))
            .letter(7098)
            .crystal(7539)
            .halishaMark(7490)
            .amulets(List.of(7273, 7304, 7335, 7366, 7397, 7428))
            .spectre(27292)
            .archon(27224)
            .rival(27283)
            .spectrePlace(new Location(119518, -28658, -3811))
            .rivalPlace(new Location(181215, 36676, -4812))
            .allyPlace(new Location(181227, 36703, -4816))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
