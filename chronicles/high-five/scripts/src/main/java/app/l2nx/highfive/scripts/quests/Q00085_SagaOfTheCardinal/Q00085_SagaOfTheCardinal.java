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
package app.l2nx.highfive.scripts.quests.Q00085_SagaOfTheCardinal;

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
 * Saga of the Cardinal (85)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00085_SagaOfTheCardinal implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(85)
            .classes(Map.of(PlayerClass.BISHOP, PlayerClass.CARDINAL))
            .firstLine(8550)
            .master(30191)
            .crystalSmith(31626)
            .informant(31588)
            .stoneReader(31280)
            .hunter(31280)
            .ally(31644)
            .tablets(List.of(31646, 31647, 31651, 31654, 31655, 31658))
            .letter(7087)
            .crystal(7522)
            .halishaMark(7500)
            .amulets(List.of(7283, 7314, 7345, 7376, 7407, 7438))
            .spectre(27267)
            .archon(27234)
            .rival(27274)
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
