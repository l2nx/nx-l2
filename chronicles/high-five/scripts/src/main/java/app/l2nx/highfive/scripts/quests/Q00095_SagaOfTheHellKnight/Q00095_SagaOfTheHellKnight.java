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
package app.l2nx.highfive.scripts.quests.Q00095_SagaOfTheHellKnight;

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
 * Saga of the Hell Knight (95)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00095_SagaOfTheHellKnight implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(95)
            .classes(Map.of(PlayerClass.DARK_AVENGER, PlayerClass.HELL_KNIGHT))
            .firstLine(9550)
            .master(31582)
            .crystalSmith(31623)
            .informant(31297)
            .stoneReader(31297)
            .hunter(31297)
            .ally(31599)
            .tablets(List.of(31646, 31647, 31653, 31654, 31655, 31656))
            .letter(7086)
            .crystal(7532)
            .halishaMark(7510)
            .amulets(List.of(7293, 7324, 7355, 7386, 7417, 7448))
            .spectre(27258)
            .archon(27244)
            .rival(27263)
            .spectrePlace(new Location(164650, -74121, -2871))
            .rivalPlace(new Location(47391, -56929, -2370))
            .allyPlace(new Location(47429, -56923, -2383))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
