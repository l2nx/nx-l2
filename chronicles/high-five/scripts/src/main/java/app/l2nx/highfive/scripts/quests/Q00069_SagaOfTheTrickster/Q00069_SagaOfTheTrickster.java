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
package app.l2nx.highfive.scripts.quests.Q00069_SagaOfTheTrickster;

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
 * Saga of the Trickster (69)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00069_SagaOfTheTrickster implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(69)
            .classes(Map.of(PlayerClass.ARBALESTER, PlayerClass.TRICKSTER))
            .firstLine(6950)
            .master(32138)
            .crystalSmith(31270)
            .informant(31282)
            .stoneReader(32228)
            .hunter(31283)
            .ally(32263)
            .tablets(List.of(31646, 31649, 31653, 31654, 31655, 31659))
            .letter(9718)
            .crystal(9761)
            .halishaMark(9742)
            .amulets(List.of(9724, 9727, 9730, 9733, 9736, 9739))
            .spectre(27333)
            .archon(27334)
            .rival(27335)
            .spectrePlace(new Location(164014, -74733, -3093))
            .rivalPlace(new Location(124355, 82155, -2803))
            .allyPlace(new Location(124376, 82127, -2796))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
