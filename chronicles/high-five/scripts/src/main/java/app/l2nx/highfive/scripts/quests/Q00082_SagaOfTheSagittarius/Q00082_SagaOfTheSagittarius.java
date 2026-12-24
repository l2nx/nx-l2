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
package app.l2nx.highfive.scripts.quests.Q00082_SagaOfTheSagittarius;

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
 * Saga of the Sagittarius (82)
 * @author Emperorc
 */
@RequiredArgsConstructor
public final class Q00082_SagaOfTheSagittarius implements Script {
    private static final Saga SAGA = Saga.builder()
            .questId(82)
            .classes(Map.of(PlayerClass.HAWKEYE, PlayerClass.SAGITTARIUS))
            .firstLine(8250)
            .master(30702)
            .crystalSmith(31627)
            .informant(31604)
            .stoneReader(31640)
            .hunter(31641)
            .ally(31633)
            .tablets(List.of(31646, 31647, 31650, 31654, 31655, 31657))
            .letter(7105)
            .crystal(7519)
            .halishaMark(7497)
            .amulets(List.of(7280, 7311, 7342, 7373, 7404, 7435))
            .spectre(27296)
            .archon(27231)
            .rival(27305)
            .spectrePlace(new Location(191046, -40640, -3042))
            .rivalPlace(new Location(46066, -36396, -1685))
            .allyPlace(new Location(46066, -36396, -1685))
            .build();

    private final SagaCourse course;

    @Override
    public void register(ScriptRegistration on) {
        course.register(on, SAGA);
    }
}
