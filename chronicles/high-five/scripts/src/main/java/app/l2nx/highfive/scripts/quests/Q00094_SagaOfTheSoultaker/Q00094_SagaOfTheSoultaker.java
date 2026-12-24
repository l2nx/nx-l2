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
package app.l2nx.highfive.scripts.quests.Q00094_SagaOfTheSoultaker;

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
 * Saga of the Soultaker (94)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00094_SagaOfTheSoultaker implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(94)
            .classes(Map.of(PlayerClass.NECROMANCER, PlayerClass.SOULTAKER))
            .firstLine(9450)
            .master(30832)
            .crystalSmith(31623)
            .informant(31279)
            .stoneReader(31279)
            .hunter(31279)
            .ally(31645)
            .tablets(List.of(31646, 31648, 31650, 31654, 31655, 31657))
            .letter(7085)
            .crystal(7533)
            .halishaMark(7509)
            .amulets(List.of(7292, 7323, 7354, 7385, 7416, 7447))
            .spectre(27257)
            .archon(27243)
            .rival(27265)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(46066, -36396, -1685))
            .allyPlace(new Location(46087, -36372, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
