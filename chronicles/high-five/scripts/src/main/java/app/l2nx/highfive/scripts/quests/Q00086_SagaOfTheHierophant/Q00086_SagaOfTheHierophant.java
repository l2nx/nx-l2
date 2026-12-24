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
package app.l2nx.highfive.scripts.quests.Q00086_SagaOfTheHierophant;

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
 * Saga of the Hierophant (86)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00086_SagaOfTheHierophant implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(86)
            .classes(Map.of(PlayerClass.PROPHET, PlayerClass.HIEROPHANT))
            .firstLine(8650)
            .master(30191)
            .crystalSmith(31626)
            .informant(31588)
            .stoneReader(31280)
            .hunter(31280)
            .ally(31591)
            .tablets(List.of(31646, 31648, 31652, 31654, 31655, 31659))
            .letter(7089)
            .crystal(7523)
            .halishaMark(7501)
            .amulets(List.of(7284, 7315, 7346, 7377, 7408, 7439))
            .spectre(27269)
            .archon(27235)
            .rival(27275)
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
